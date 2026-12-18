# Cloud Launcher R8 Obfuscation & Protection Rules
-dontwarn **
-ignorewarnings

# Hide original source filenames
-renamesourcefileattribute CloudLauncher
-keepattributes Signature,InnerClasses,EnclosingMethod,*Annotation*

# Protect all JNI native methods
-keepclasseswithmembers class * {
    native <methods>;
}

# Protect Minecraft / Pojav / LWJGL / AWT runtime classes
-keep class java.awt.** { *; }
-keep class javax.** { *; }
-keep class sun.** { *; }
-keep class org.lwjgl.** { *; }
-keep class net.kdt.pojavlaunch.** { *; }
-keep class com.oracle.** { *; }

# Protect Gson / Retrofit / Reflection models
-keep class com.google.gson.** { *; }
-keep class retrofit2.** { *; }
-keep class okhttp3.** { *; }
-keep class net.objecthunter.exp4j.ExpressionBuilder** { *; }
-keep class com.movtery.zalithlauncher.InfoDistributor { *; }
-keep class com.movtery.zalithlauncher.setting.** { *; }
-keep class com.movtery.zalithlauncher.feature.accounts.** { *; }
-keep class com.movtery.zalithlauncher.feature.login.** { *; }
-keep class com.movtery.zalithlauncher.feature.notice.** { *; }
-keep class com.movtery.zalithlauncher.feature.mod.models.** { *; }
-keep class com.movtery.zalithlauncher.feature.download.** { *; }
-keep class com.movtery.zalithlauncher.feature.version.** { *; }
-keepclassmembers class * {
    @com.google.gson.annotations.SerializedName <fields>;
    public <init>();
}

# Protect Android Views & Parcels
-keepclassmembers class * extends android.view.View {
    public <init>(android.content.Context);
    public <init>(android.content.Context, android.util.AttributeSet);
    public <init>(android.content.Context, android.util.AttributeSet, int);
}
-keepclassmembers class * implements android.os.Parcelable {
    public static final ** CREATOR;
}
-keepclassmembers enum * {
    public static **[] values();
    public static ** valueOf(java.lang.String);
}
