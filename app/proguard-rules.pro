# AGP contributes merged manifest keep rules. These explicit app entry points
# are also used by launchers and Media3 sessions, and must remain addressable.
-keep,allowoptimization class com.mmplayer.music.MainActivity { public <init>(); }
-keep,allowoptimization class com.mmplayer.music.VideoActivity { public <init>(); }
-keep,allowoptimization class com.mmplayer.music.PlaybackService { public <init>(); }
-keep,allowoptimization class com.mmplayer.music.MiraPlayerWidgetProvider { public <init>(); }
-keep,allowoptimization class com.mmplayer.music.MiraPlayerWidgetRemoteViewsService { public <init>(); }
-keep,allowoptimization class com.mmplayer.music.MiraWidgetActionReceiver { public <init>(); }

# Media3 and Coil package their own consumer rules for library internals.
# This app uses their APIs directly and does not load custom extensions by name;
# do not blanket-keep those libraries or disable optimization.
