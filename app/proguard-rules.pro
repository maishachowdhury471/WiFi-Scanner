# WiFi Scanner release rules.
# Keep the app's own classes readable so crash reports stay useful
# (the in-app crash dialog is how real-device bugs get diagnosed).
-keep class com.maisha.wifiscanner.app.** { *; }
# ZXing is pure Java; keep it whole to be safe with its internal tables.
-keep class com.google.zxing.** { *; }
-keepattributes SourceFile,LineNumberTable
-dontwarn com.google.zxing.**
