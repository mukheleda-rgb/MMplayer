package com.mmplayer.music

import android.content.Context
import android.media.AudioFormat
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.net.Uri
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.audio.BaseAudioProcessor
import androidx.media3.effect.Presentation
import androidx.media3.transformer.*
import java.io.File
import java.io.RandomAccessFile
import java.nio.ByteOrder
import java.util.Locale
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlin.math.roundToInt

internal fun mediaTime(ms:Long):String {
    val seconds=ms.coerceAtLeast(0)/1000
    return if(seconds>=3600)String.format(Locale.ROOT,"%d:%02d:%02d",seconds/3600,seconds/60%60,seconds%60)
    else String.format(Locale.ROOT,"%d:%02d",seconds/60,seconds%60)
}

internal fun mediaRange(duration:Long,start:Float,end:Float):LongRange? {
    if(duration<=0||!start.isFinite()||!end.isFinite())return null
    val from=(duration.toDouble()*start.coerceIn(0f,1f)).toLong()
    val to=(duration.toDouble()*end.coerceIn(0f,1f)).toLong()
    return if(to>from)from..to else null
}

internal enum class EditFormat(val extension:String,val mime:String,val audioOnly:Boolean) {
    MP4("mp4","video/mp4",false), AAC("m4a","audio/mp4",true), WAV("wav","audio/wav",true)
}

@androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
private class PcmGain(private val gain:Float): BaseAudioProcessor() {
    override fun onConfigure(inputAudioFormat:AudioProcessor.AudioFormat):AudioProcessor.AudioFormat {
        if(inputAudioFormat.encoding!=C.ENCODING_PCM_16BIT)throw AudioProcessor.UnhandledAudioFormatException(inputAudioFormat)
        return inputAudioFormat
    }
    override fun queueInput(inputBuffer:java.nio.ByteBuffer) {
        inputBuffer.order(ByteOrder.nativeOrder())
        val output=replaceOutputBuffer(inputBuffer.remaining()).order(ByteOrder.nativeOrder())
        while(inputBuffer.remaining()>=2) output.putShort((inputBuffer.short*gain).roundToInt().coerceIn(-32768,32767).toShort())
        inputBuffer.position(inputBuffer.limit())
        output.flip()
    }
}

@androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
internal fun runMediaExport(ctx:Context,source:Uri,range:LongRange,append:List<Uri>,format:EditFormat,height:Int,bitrate:Int,gain:Float,file:File,listener:Transformer.Listener):Transformer {
    fun item(uri:Uri,clip:LongRange?):EditedMediaItem {
        val b=MediaItem.Builder().setUri(uri)
        if(clip!=null)b.setClippingConfiguration(MediaItem.ClippingConfiguration.Builder().setStartPositionMs(clip.first).setEndPositionMs(clip.last).build())
        val audio=if(gain==1f)emptyList()else listOf(PcmGain(gain))
        val video=if(format.audioOnly||height==0)emptyList()else listOf(Presentation.createForHeight(height))
        return EditedMediaItem.Builder(b.build()).setRemoveVideo(format.audioOnly).setEffects(Effects(audio,video)).build()
    }
    val t=Transformer.Builder(ctx).setAudioMimeType(MimeTypes.AUDIO_AAC).apply{
        if(!format.audioOnly){
            setVideoMimeType(MimeTypes.VIDEO_H264)
            if(bitrate>0)setEncoderFactory(DefaultEncoderFactory.Builder(ctx)
                .setRequestedVideoEncoderSettings(VideoEncoderSettings.Builder().setBitrate(bitrate).build()).build())
        }
    }.addListener(listener).build()
    val first=item(source,range)
    if(format.audioOnly&&append.isNotEmpty())t.start(Composition.Builder(EditedMediaItemSequence.Builder(listOf(first)+append.map{item(it,null)}).build()).build(),file.path)
    else t.start(first,file.path)
    return t
}

// Transformer supplies the trimmed/merged AAC intermediate; write decoded PCM as a standard WAVE file.
internal suspend fun exportPcmWave(input:File,output:File) {
    val extractor=MediaExtractor()
    var decoder:MediaCodec?=null
    try {
        extractor.setDataSource(input.path)
        val index=(0 until extractor.trackCount).firstOrNull{extractor.getTrackFormat(it).getString(MediaFormat.KEY_MIME)?.startsWith("audio/")==true}
            ?:error("No audio track")
        extractor.selectTrack(index)
        val format=extractor.getTrackFormat(index)
        format.setInteger(MediaFormat.KEY_PCM_ENCODING,AudioFormat.ENCODING_PCM_16BIT)
        val codec=MediaCodec.createDecoderByType(checkNotNull(format.getString(MediaFormat.KEY_MIME)))
        decoder=codec
        codec.configure(format,null,null,0)
        codec.start()
        RandomAccessFile(output,"rw").use { out ->
            out.setLength(0);out.write(ByteArray(44))
            val info=MediaCodec.BufferInfo()
            val buffer=ByteArray(32768)
            var count=0L
            var channels=0
            var rate=0
            var sawInputEnd=false
            var sawOutputEnd=false
            var lastProgress=android.os.SystemClock.elapsedRealtime()
            while(!sawOutputEnd){
                currentCoroutineContext().ensureActive()
                if(android.os.SystemClock.elapsedRealtime()-lastProgress>20_000)error("Audio decoder timed out")
                if(!sawInputEnd){
                    val i=codec.dequeueInputBuffer(10_000)
                    if(i>=0){
                        val b=checkNotNull(codec.getInputBuffer(i))
                        val size=extractor.readSampleData(b,0)
                        if(size<0){codec.queueInputBuffer(i,0,0,0,MediaCodec.BUFFER_FLAG_END_OF_STREAM);sawInputEnd=true}
                        else {codec.queueInputBuffer(i,0,size,extractor.sampleTime,0);extractor.advance()}
                        lastProgress=android.os.SystemClock.elapsedRealtime()
                    }
                }
                val ix=codec.dequeueOutputBuffer(info,10_000)
                if(ix==MediaCodec.INFO_OUTPUT_FORMAT_CHANGED){
                    val f=codec.outputFormat
                    check(!f.containsKey(MediaFormat.KEY_PCM_ENCODING)||f.getInteger(MediaFormat.KEY_PCM_ENCODING)==AudioFormat.ENCODING_PCM_16BIT)
                    val newChannels=f.getInteger(MediaFormat.KEY_CHANNEL_COUNT)
                    val newRate=f.getInteger(MediaFormat.KEY_SAMPLE_RATE)
                    check(count==0L||(channels==newChannels&&rate==newRate))
                    channels=newChannels;rate=newRate
                }else if(ix>=0){
                    try {
                        val data=codec.getOutputBuffer(ix)
                        if(data!=null&&info.size>0){
                            check(count+info.size<=2_147_000_000L){"WAV file too large"}
                            data.position(info.offset);data.limit(info.offset+info.size)
                            while(data.hasRemaining()){val n=minOf(buffer.size,data.remaining());data.get(buffer,0,n);out.write(buffer,0,n)}
                            count+=info.size
                        }
                        sawOutputEnd=(info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM)!=0
                        lastProgress=android.os.SystemClock.elapsedRealtime()
                    }finally{codec.releaseOutputBuffer(ix,false)}
                }
            }
            check(count>0&&rate>0&&channels in 1..8)
            out.seek(0);out.write(waveHeader(count.toInt(),rate,channels))
        }
    }finally{
        decoder?.let{runCatching{it.stop()};it.release()}
        extractor.release()
    }
}
internal fun waveHeader(bytes:Int,rate:Int,channels:Int):ByteArray =
    java.nio.ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN).apply {
        put("RIFF".toByteArray());putInt(bytes+36);put("WAVEfmt ".toByteArray());putInt(16)
        putShort(1);putShort(channels.toShort());putInt(rate);putInt(rate*channels*2)
        putShort((channels*2).toShort());putShort(16);put("data".toByteArray());putInt(bytes)
    }.array()
