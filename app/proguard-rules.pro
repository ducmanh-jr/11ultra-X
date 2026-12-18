# Keep rules for 11ultra-X
-keep class com.ducmanh.ultra11x.data.** { *; }
-keep class com.ducmanh.ultra11x.display.** { *; }
-keep class com.ducmanh.ultra11x.service.** { *; }
-keep class com.ducmanh.ultra11x.mirror.** { *; }
-keep class com.ducmanh.ultra11x.updater.** { *; }

# Shizuku
-keep class rikka.shizuku.** { *; }
-keep class moe.shizuku.** { *; }
-keep class com.ducmanh.ultra11x.shizuku.** { *; }
-keepclassmembers class com.ducmanh.ultra11x.shizuku.RearShellUserService {
    public <init>();
}
