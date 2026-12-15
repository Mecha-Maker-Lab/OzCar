# بنية OzCar

Clean Architecture بثلاث طبقات + MVVM. الاعتماد يتجه دائمًا نحو `:core:domain` (Kotlin خالص بلا Android).
اختبارات Konsist في `:konsist` تمنع كسر هذه القواعد.

## الوحدات

```mermaid
graph TD
    app[":app"] --> car[":feature:car"]
    app --> settings[":feature:settings"]
    app --> root[":core:root"]
    app --> data[":core:data"]
    app --> ds[":designsystem"]
    car --> data
    car --> ds
    settings --> data
    settings --> ds
    data --> domain[":core:domain"]
    root --> domain
    car --> domain
    settings --> domain
```

- الميزات لا تعرف بعضها. `:app` يربطها بـ Hilt والتنقل.
- `RootGateway` واجهة في المجال؛ تنفيذها `RootClient` في `:core:root`.
- `SettingsHost` واجهة في ميزة الإعدادات لكل ما يحتاج Activity (Drive، الإعلانات، المشاركة)؛ ينفذها `:app`.

## مسار البث إلى السيارة

```mermaid
sequenceDiagram
    participant AA as Android Auto
    participant S as OzCarSession (feature:car)
    participant C as StreamController
    participant R as RootClient
    participant D as RootDaemon (uid 0)
    AA->>S: Surface (NAVIGATION template)
    S->>C: onSurfaceAvailable(surface, w, h, dpi)
    C->>R: ensureRunning()
    R->>D: su → app_process (Binder عبر ContentProvider)
    C->>R: createDisplay(surface, 1920×≤1080, 30fps)
    R->>D: VirtualDisplay آمنة (OWN_CONTENT_ONLY, TRUSTED)
    C->>R: launch(pkg, displayId)
    AA->>S: onClick / onScroll / onFling / onScale
    S->>C: إيماءات
    C->>C: TouchTranslator → Down/Move/Up/Tap/Pinch
    C->>R: inject(displayId, command) بالترتيب
    AA-->>S: انقطاع
    S->>C: onDisconnect → moveToPhone ثم releaseDisplay
```

### لماذا عملية root منفصلة؟
إنشاء شاشة افتراضية موثوقة (TRUSTED) تعرض تطبيقات أخرى وحقن اللمس فيها يحتاج صلاحيات النظام. نشغّل
`RootDaemon` بـ `app_process` تحت `su`، وتسلّم Binder الخاص بها للتطبيق عبر `RootBinderProvider` (غير مُصدَّر،
يقبل uid 0 فقط). كل استدعاء AIDL يتحقق أن المتصل هو uid التطبيق. العملية تموت مع التطبيق (موت الـ token أو EOF).

### البديل بلا root: Shizuku
إن لم يتوفر root، يطلب `RootClient` إذن Shizuku ثم يشغّل `ShizukuEntry` (نفس `RootService`) عبر
`Shizuku.bindUserService`، فتعمل بصلاحية shell (ADB). الفروق في `Displays.flags()`: لا شاشة آمنة (FLAG_SECURE)
فتظهر التطبيقات المحمية سوداء، والشاشة الموثوقة من Android 13 فقط. تعديل تفضيلات Android Auto يحتاج root فيفشل
بأمان ويُرشد المستخدم للتفعيل اليدوي. المجال يعرف المصدر عبر `RootGateway.mode` (`AccessMode.ROOT` / `SHIZUKU`).

### اللمس
مكتبة السيارة لا تعطي أحداث لمس خام. `TouchTranslator` يحوّل الإيماءات إلى إصبع افتراضي يبدأ من آخر نقرة
(أو المنتصف)، ويرفعه بعد 120ms من التوقف. القرص يُحاكى بإصبعين.

### صحة البث
`StreamWatchdog` يفحص كل ثانيتين: السطح، الشاشة، وعملية التطبيق. عند الخلل تظهر رسالة بزر "إعادة التشغيل".

## البيانات والمزامنة

```mermaid
graph LR
    UI[ViewModel] --> UC[UseCase]
    UC --> Repo[(DataStore)]
    UC --> Sync[DriveSyncRepository]
    Sync --> Merger[SyncMerger]
    Sync --> Drive[(Drive appDataFolder)]
    Worker[SyncWorker 15s + شبكة] --> Sync
```

- الإعدادات والمفضلة في DataStore؛ المفضلة JSON بمعرّفات UUID و`updatedAt` UTC وعلامات حذف ناعم.
- نسخة احتياطية من المفضلة تُستعاد تلقائيًا إن تلف الملف.
- المزامنة اختيارية: نطاق `drive.appdata` فقط، ملفات gzip JSON، آخر كتابة تفوز، علامات الحذف تبقى 30 يومًا،
  أحدث نسخة + 3 سابقة، وصيغة أحدث = "حدّث التطبيق" دون لمس البيانات.
- النسخ الاحتياطي التلقائي من Android يشمل الإعدادات والمفضلة فقط.

## الحالة والأخطاء
- كل شاشة: `UiState` واحد غير قابل للتعديل كـ `StateFlow` + `onEvent`.
- `Outcome` (نجاح/فشل بـ `AppError`) بين الطبقات؛ لا استثناءات عابرة للطبقات.
- الموزّعات (Dispatchers) محقونة بمؤهلات `@IoDispatcher` و`@DefaultDispatcher` و`@MainDispatcher`.

## الإقلاع والوضع الآمن
`CrashGuard` يسجّل الأعطال محليًا (بيانات تقنية فقط، بلا رسائل الاستثناءات) ويعدّ أعطال البدء المتتالية؛
بعد عطلين يدخل الوضع الآمن: لا إعلانات ولا مزامنة في تلك الجلسة.
