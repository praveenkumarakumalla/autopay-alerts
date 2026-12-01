# AutoPay Alerts R8 rules
# Keep receivers / app class referenced from the manifest (R8 keeps these automatically, listed for clarity)
-keep class com.autopay.alerts.receivers.** { *; }
-keep class com.autopay.alerts.App { *; }
# Kotlin coroutines
-dontwarn kotlinx.coroutines.**
# Keep line numbers for readable crash logs
-keepattributes SourceFile,LineNumberTable
