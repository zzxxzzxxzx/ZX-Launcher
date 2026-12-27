# The rules from AOSP are located in proguard.flags file, we can just maintain Lawnchair related rules here.

# Optimization options.
-allowaccessmodification
-dontusemixedcaseclassnames
-keepattributes InnerClasses, *Annotation*, Signature, SourceFile, LineNumberTable

# Remove some Kotlin overhead
-processkotlinnullchecks remove

# Common rules.
-keep class android.window.** { *; }
-keep class android.view.** { *; }

-keepclassmembers class * implements android.os.Parcelable {
  public static final ** CREATOR;
}

-keepclassmembers enum * {
    public static **[] values();
    public static ** valueOf(java.lang.String);
}

# Lawnchair specific rules.
-keep,allowshrinking,allowoptimization class app.lawnchair.LawnchairProto$* { *; }
-keep,allowshrinking,allowoptimization class app.lawnchair.LawnchairApp { *; }
-keep,allowshrinking,allowoptimization class app.lawnchair.LawnchairLauncher { *; }
-keep,allowshrinking,allowoptimization class app.lawnchair.compatlib.** { *; }
# Shizuku starts it by name in its own process.
-keep class app.lawnchair.blur.WallpaperCaptureService { <init>(); }

-keepclassmembers class app.lawnchair.compatlib.** implements android.app.ActivityOptions$OnAnimationStartedListener {
    public void onAnimationStarted(...);
}

-keepclassmembers class app.lawnchair.compatlib.** implements android.app.ActivityOptions$OnAnimationFinishedListener {
    public void onAnimationFinished(...);
}

# Keep Android 17 (API 37) 2-arg IOnBackInvokedCallback.onBackStarted overload
-keepclassmembers class * extends android.window.IOnBackInvokedCallback$Stub {
    public void onBackStarted(android.window.BackMotionEvent, boolean);
}

# Keep Android 17 (API 37) IDisplayWindowListener.onDisplayAnimationsDisabledChanged callback
-keepclassmembers class * extends android.view.IDisplayWindowListener$Stub {
    public void onDisplayAnimationsDisabledChanged(int, boolean);
}

-keep,allowshrinking,allowoptimization class com.google.protobuf.Timestamp { *; }
-keep class * extends com.google.protobuf.GeneratedMessageLite { *; }

# We intentionally remove it to replace Smartspacer's widget popup with our own Launcher3 popup
-dontwarn com.skydoves.balloon.*

# This shouldn't concern us much
-dontwarn androidx.window.extensions.**
-dontwarn androidx.window.sidecar.**

# Activities & Navigation
-keep class app.lawnchair.ui.preferences.PreferenceActivity { *; }
-keep class app.lawnchair.ui.ApplyIconPackActivity { *; }

# ZX Minimal Glance AppWidget
-keep class app.lawnchair.widget.zxglance.ZxMinimalGlanceProvider { *; }
-keep class app.lawnchair.widget.zxglance.ZxMinimalGlanceConfigureActivity { *; }

# App Lock & Biometric
-keep class androidx.biometric.** { *; }
-keep class app.lawnchair.applock.** { *; }

# App Drawer Custom Tabs & Kotlinx Serialization
-keep class app.lawnchair.allapps.tabs.** { *; }
-keepclassmembers class app.lawnchair.allapps.tabs.** { *; }
-keep class app.lawnchair.allapps.tabs.*$$serializer { *; }
-keep class app.lawnchair.allapps.tabs.*$Companion { *; }
-keep class app.lawnchair.allapps.views.** { *; }
-keep class app.lawnchair.allapps.LawnchairAlphabeticalAppsList { *; }
-keep class app.lawnchair.ui.preferences.navigation.** { *; }
-keep class app.lawnchair.ui.preferences.navigation.*$$serializer { *; }
-keep class app.lawnchair.ui.preferences.navigation.*$Companion { *; }
-keepclassmembers class * {
    @kotlinx.serialization.Serializable <fields>;
}
-if @kotlinx.serialization.Serializable class **
-keepclassmembers class <1> {
    static <1>$Companion Companion;
}
-if @kotlinx.serialization.Serializable class **
-keepclassmembers class <1>$Companion {
    kotlinx.serialization.KSerializer serializer(...);
}

# In-App Crash Catcher
-keep class app.lawnchair.ui.crash.CrashActivity { *; }
-keep class app.lawnchair.util.CrashHandler { *; }

# ZX Native Widget Suite & JobScheduler Update Service
-keep class com.zzxxzzxxzx.zxlauncher.widgets.** { *; }
-keepclassmembers class com.zzxxzzxxzx.zxlauncher.widgets.** { *; }
-keep class * extends android.app.job.JobService { *; }
-keep class * extends android.appwidget.AppWidgetProvider { *; }

# ZX Launcher In-App GitHub Updater & Offline Version Changelog
-keep class com.zzxxzzxxzx.zxlauncher.updater.** { *; }
-keepclassmembers class com.zzxxzzxxzx.zxlauncher.updater.** { *; }
-keep class com.zzxxzzxxzx.zxlauncher.updater.VersionChangelogProvider { *; }
-keep class com.zzxxzzxxzx.zxlauncher.updater.VersionChangelogEntry { *; }
-keep class com.zzxxzzxxzx.zxlauncher.updater.ChangelogSections { *; }

# ZX Launcher Phase 1: Backup, Auto-Categorize Tabs, Home Auto-Pack
-keep class com.zzxxzzxxzx.zxlauncher.backup.** { *; }
-keepclassmembers class com.zzxxzzxxzx.zxlauncher.backup.** { *; }
-keep class com.zzxxzzxxzx.zxlauncher.backup.*$$serializer { *; }
-keep class com.zzxxzzxxzx.zxlauncher.backup.*$Companion { *; }
-keep class com.zzxxzzxxzx.zxlauncher.tabs.** { *; }
-keepclassmembers class com.zzxxzzxxzx.zxlauncher.tabs.** { *; }
-keepclassmembers enum com.zzxxzzxxzx.zxlauncher.tabs.** {
    public static **[] values();
    public static ** valueOf(java.lang.String);
}
-keep class com.zzxxzzxxzx.zxlauncher.tabs.*$$serializer { *; }
-keep class com.zzxxzzxxzx.zxlauncher.tabs.*$Companion { *; }
-keep class com.zzxxzzxxzx.zxlauncher.workspace.** { *; }
-keepclassmembers class com.zzxxzzxxzx.zxlauncher.workspace.** { *; }
-keep class com.zzxxzzxxzx.zxlauncher.tools.** { *; }
-keepclassmembers class com.zzxxzzxxzx.zxlauncher.tools.** { *; }
-keep class com.zzxxzzxxzx.zxlauncher.effects.** { *; }
-keepclassmembers class com.zzxxzzxxzx.zxlauncher.effects.** { *; }
-keepclassmembers enum com.zzxxzzxxzx.zxlauncher.effects.** {
    public static **[] values();
    public static ** valueOf(java.lang.String);
}
-keep class com.zzxxzzxxzx.zxlauncher.effects.*$$serializer { *; }
-keep class com.zzxxzzxxzx.zxlauncher.effects.*$Companion { *; }
-keep class com.zzxxzzxxzx.zxlauncher.smartfolder.** { *; }
-keepclassmembers class com.zzxxzzxxzx.zxlauncher.smartfolder.** { *; }
-keep class com.zzxxzzxxzx.zxlauncher.media_notify.** { *; }
-keepclassmembers class com.zzxxzzxxzx.zxlauncher.media_notify.** { *; }
-keep class com.zzxxzzxxzx.zxlauncher.media_notify.*$$serializer { *; }
-keep class com.zzxxzzxxzx.zxlauncher.media_notify.*$Companion { *; }
-keep class com.zzxxzzxxzx.zxlauncher.sidebar.** { *; }
-keepclassmembers class com.zzxxzzxxzx.zxlauncher.sidebar.** { *; }
-keep class com.zzxxzzxxzx.zxlauncher.sidebar.*$$serializer { *; }
-keep class com.zzxxzzxxzx.zxlauncher.sidebar.*$Companion { *; }
-keep class com.zzxxzzxxzx.zxlauncher.privacy.** { *; }
-keepclassmembers class com.zzxxzzxxzx.zxlauncher.privacy.** { *; }
-keep class com.zzxxzzxxzx.zxlauncher.privacy.*$$serializer { *; }
-keep class com.zzxxzzxxzx.zxlauncher.privacy.*$Companion { *; }
-keep class com.zzxxzzxxzx.zxlauncher.settings.** { *; }
-keepclassmembers class com.zzxxzzxxzx.zxlauncher.settings.** { *; }
-keep class com.zzxxzzxxzx.zxlauncher.ui.motion.** { *; }
-keepclassmembers class com.zzxxzzxxzx.zxlauncher.ui.motion.** { *; }
-keep class com.zzxxzzxxzx.zxlauncher.ui.accessibility.** { *; }
-keepclassmembers class com.zzxxzzxxzx.zxlauncher.ui.accessibility.** { *; }
-keep class com.zzxxzzxxzx.zxlauncher.tools.power.** { *; }
-keepclassmembers class com.zzxxzzxxzx.zxlauncher.tools.power.** { *; }
-keep class com.zzxxzzxxzx.zxlauncher.webapps.** { *; }
-keepclassmembers class com.zzxxzzxxzx.zxlauncher.webapps.** { *; }
-keep class com.zzxxzzxxzx.zxlauncher.webapps.*$$serializer { *; }
-keep class com.zzxxzzxxzx.zxlauncher.webapps.*$Companion { *; }
-keep class * extends android.service.notification.NotificationListenerService { *; }

# Keep Material 3 UI design system & icon LRU cache
-keep class com.zzxxzzxxzx.zxlauncher.ui.m3.** { *; }
-keep class com.zzxxzzxxzx.zxlauncher.ui.cache.** { *; }
-keepclassmembers class com.zzxxzzxxzx.zxlauncher.ui.cache.** { *; }

# Keep Quick Settings Tiles & Caffeine Foreground Service
-keep class com.zzxxzzxxzx.zxlauncher.tiles.** { *; }
-keepclassmembers class com.zzxxzzxxzx.zxlauncher.tiles.** { *; }
-keep class * extends android.service.quicksettings.TileService { *; }

# Keep Background Blur controller, settings UI, backup model & QuickstepLauncher depth field
-keep class com.zzxxzzxxzx.zxlauncher.palette.** { *; }
-keepclassmembers class com.zzxxzzxxzx.zxlauncher.palette.** { *; }
-keep class com.zzxxzzxxzx.zxlauncher.backup.ZxBackgroundBlurBackup { *; }
-keep class com.zzxxzzxxzx.zxlauncher.backup.ZxBackgroundBlurBackup$$serializer { *; }
-keep class com.zzxxzzxxzx.zxlauncher.backup.ZxBackgroundBlurBackup$Companion { *; }
-keepclassmembers class com.android.launcher3.uioverrides.QuickstepLauncher {
    private com.android.launcher3.statehandlers.DepthController mDepthController;
}

# Keep ZX Smart Routines, Onboarding Wizard, Mindful Launch & Smart Stack serialization
-keep class com.zzxxzzxxzx.zxlauncher.routines.** { *; }
-keepclassmembers class com.zzxxzzxxzx.zxlauncher.routines.** { *; }
-keepclassmembers enum com.zzxxzzxxzx.zxlauncher.routines.** {
    public static **[] values();
    public static ** valueOf(java.lang.String);
}
-keep class com.zzxxzzxxzx.zxlauncher.routines.*$$serializer { *; }
-keep class com.zzxxzzxxzx.zxlauncher.routines.*$Companion { *; }
-keep class com.zzxxzzxxzx.zxlauncher.onboarding.** { *; }
-keepclassmembers class com.zzxxzzxxzx.zxlauncher.onboarding.** { *; }
-keepclassmembers enum com.zzxxzzxxzx.zxlauncher.tools.** {
    public static **[] values();
    public static ** valueOf(java.lang.String);
}
-keep class com.zzxxzzxxzx.zxlauncher.tools.**$$serializer { *; }
-keep class com.zzxxzzxxzx.zxlauncher.tools.**$Companion { *; }
-keepclassmembers enum com.zzxxzzxxzx.zxlauncher.widgets.** {
    public static **[] values();
    public static ** valueOf(java.lang.String);
}
-keep class com.zzxxzzxxzx.zxlauncher.widgets.**$$serializer { *; }
-keep class com.zzxxzzxxzx.zxlauncher.widgets.**$Companion { *; }

# Keep Command Palette 2.0, Preset Recipes, Notification Digest, Focus Session, Workspace & Gesture Handlers
-keepclassmembers enum com.zzxxzzxxzx.zxlauncher.palette.** {
    public static **[] values();
    public static ** valueOf(java.lang.String);
}
-keep class com.zzxxzzxxzx.zxlauncher.palette.**$$serializer { *; }
-keep class com.zzxxzzxxzx.zxlauncher.palette.**$Companion { *; }
-keep class com.zzxxzzxxzx.zxlauncher.effects.** { *; }
-keepclassmembers class com.zzxxzzxxzx.zxlauncher.effects.** { *; }
-keepclassmembers enum com.zzxxzzxxzx.zxlauncher.effects.** {
    public static **[] values();
    public static ** valueOf(java.lang.String);
}
-keep class com.zzxxzzxxzx.zxlauncher.effects.**$$serializer { *; }
-keep class com.zzxxzzxxzx.zxlauncher.effects.**$Companion { *; }
-keep class com.zzxxzzxxzx.zxlauncher.media_notify.** { *; }
-keepclassmembers class com.zzxxzzxxzx.zxlauncher.media_notify.** { *; }
-keepclassmembers enum com.zzxxzzxxzx.zxlauncher.media_notify.** {
    public static **[] values();
    public static ** valueOf(java.lang.String);
}
-keep class com.zzxxzzxxzx.zxlauncher.media_notify.**$$serializer { *; }
-keep class com.zzxxzzxxzx.zxlauncher.media_notify.**$Companion { *; }
-keep class com.zzxxzzxxzx.zxlauncher.workspace.** { *; }
-keepclassmembers class com.zzxxzzxxzx.zxlauncher.workspace.** { *; }
-keep class com.zzxxzzxxzx.zxlauncher.tools.wellbeing.** { *; }
-keepclassmembers class com.zzxxzzxxzx.zxlauncher.tools.wellbeing.** { *; }
-keep class app.lawnchair.gestures.config.GestureHandlerConfig** { *; }
-keepclassmembers class app.lawnchair.gestures.config.GestureHandlerConfig** { *; }
-keep class app.lawnchair.gestures.config.GestureHandlerConfig**$$serializer { *; }
-keep class app.lawnchair.gestures.config.GestureHandlerConfig**$Companion { *; }
-keep class app.lawnchair.gestures.handlers.*GestureHandler { *; }
