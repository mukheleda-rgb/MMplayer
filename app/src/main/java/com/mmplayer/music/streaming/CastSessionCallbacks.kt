package com.mmplayer.music.streaming

import com.google.android.gms.cast.framework.CastSession
import com.google.android.gms.cast.framework.SessionManagerListener

/** All callbacks run on the main thread, per the Cast sender SDK. */
internal abstract class CastSessionCallbacks : SessionManagerListener<CastSession> {
    override fun onSessionStarting(session: CastSession) = Unit
    override fun onSessionStarted(session: CastSession, id: String) = Unit
    override fun onSessionStartFailed(session: CastSession, error: Int) = Unit
    override fun onSessionEnding(session: CastSession) = Unit
    override fun onSessionEnded(session: CastSession, error: Int) = Unit
    override fun onSessionResuming(session: CastSession, id: String) = Unit
    override fun onSessionResumed(session: CastSession, suspended: Boolean) = Unit
    override fun onSessionResumeFailed(session: CastSession, error: Int) = Unit
    override fun onSessionSuspended(session: CastSession, reason: Int) = Unit
}
