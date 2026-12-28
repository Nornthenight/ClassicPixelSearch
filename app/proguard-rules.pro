# Add project specific ProGuard rules here.

# Shizuku API & reflection (ShizukuHelper invokes Shizuku.newProcess reflectively)
-keep class rikka.shizuku.Shizuku { *; }
-keep class rikka.shizuku.Shizuku$* { *; }
-keep class rikka.shizuku.ShizukuProvider { *; }
-keep class moe.shizuku.server.** { *; }
-dontwarn rikka.shizuku.**
-dontwarn moe.shizuku.**
