# عملية الجذر تُشغَّل بالاسم الكامل عبر app_process، وتتواصل بـ AIDL: لا يجوز إعادة تسميتها
-keep class com.ozcar.core.root.daemon.RootDaemon { public static void main(java.lang.String[]); }
-keep class com.ozcar.core.root.daemon.** { *; }
-keep class com.ozcar.core.root.IOzRootService** { *; }
