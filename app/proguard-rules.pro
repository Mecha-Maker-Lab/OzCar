# قواعد R8 لتطبيق OzCar

# نحذف كل سجلات Log من نسخة الإصدار حتى لا يتسرب أي شيء إلى logcat
-assumenosideeffects class android.util.Log {
    public static int v(...);
    public static int d(...);
    public static int i(...);
    public static int w(...);
    public static int e(...);
}

# عملية root تُشغَّل بـ app_process من نفس الـ APK: نحافظ على نقطة الدخول وواجهة AIDL
# (القواعد الأساسية في core/root/consumer-rules.pro)
-keep class com.ozcar.core.root.daemon.RootDaemon { public static void main(java.lang.String[]); }

# أسماء الأصناف المسلسلة
-keepattributes *Annotation*, InnerClasses
-keepclassmembers @kotlinx.serialization.Serializable class ** { *; }

# نحافظ على أرقام الأسطر لتقارير الأعطال (mapping.txt يحوّلها)
-keepattributes SourceFile, LineNumberTable
-renamesourcefileattribute SourceFile
