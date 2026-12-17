# OzCar

مشغّل تطبيقات لـ Android Auto: شبكة بتطبيقاتك المفضلة على شاشة السيارة، والضغط على أي تطبيق يشغّله على
شاشة افتراضية (VirtualDisplay) ويبثها إلى شاشة السيارة مع التحكم باللمس. من Mecha Maker Lab.

- الحزمة: `com.ozcar.app.full` — الإصدار `1.0.0` (versionCode 1) — نسخة **full** فقط (خارج المتجر، تتطلب root)
- Kotlin + Jetpack Compose، Car App Library، Clean Architecture + MVVM + Hilt
- minSdk 29 (Android 10)، targetSdk 37، compileSdk 37.2

> ⚠️ **السلامة أولًا:** هذه النسخة لا تفرض قيود القيادة. لا تستخدم التطبيقات أثناء القيادة؛ اجعل الراكب يتحكم أو استخدمها والسيارة متوقفة.

## البنية

| الوحدة | المحتوى |
|---|---|
| `:app` | شاشة البداية، الترحيب، التنقل، الإعلانات، ربط Drive، التوقيع |
| `:feature:car` | خدمة Android Auto، شبكة المفضلة على السيارة، البث واللمس وشريط التنقل |
| `:feature:settings` | شاشات الهاتف: المفضلة وترتيبها، اختيار التطبيقات، الإعدادات |
| `:core:domain` | منطق Kotlin خالص: حالات الاستخدام، ترجمة اللمس، الدمج، السياسات |
| `:core:data` | DataStore، المزامنة مع Drive، سجل الأعطال، قائمة التطبيقات |
| `:core:root` | عملية root منفصلة (app_process) تنشئ الشاشة الافتراضية وتحقن اللمس |
| `:designsystem` | ألوان وخطوط ومكوّنات عائلة MMLab، الروبوت أوز |
| `:konsist` | اختبارات البنية والنصوص |

التفاصيل في [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md)، ونظام التصميم في [docs/DESIGN_SYSTEM.md](docs/DESIGN_SYSTEM.md)، وما تعلّمناه في [LEARNING.md](LEARNING.md).

## التجهيز على Fedora

```bash
sudo dnf install java-21-openjdk-devel
```
يثبّت JDK 21 اللازم لتشغيل Gradle.

```bash
sudo dnf install android-tools
```
يثبّت `adb` لتثبيت التطبيق على الهاتف.

ثبّت Android SDK (عبر Android Studio أو `sdkmanager`) مع المنصة 37.2، ثم عرّف مكانه:

```bash
echo "sdk.dir=$HOME/Android/Sdk" > local.properties
```
يخبر Gradle بمكان الـ SDK.

## مفتاح التوقيع (مهم جدًا)

مخزن المفاتيح `keystore/ozcar-upload.p12` وكلمة مروره في ملف `.env` بجذر المشروع. **الملفان لا يُرفعان إلى git أبدًا.**
احفظ نسخة منهما في مكانين آمنين (مثل مدير كلمات مرور + قرص خارجي). إن ضاعا لن تستطيع تحديث التطبيق المثبت؛
ستضطر لحذفه وتثبيت نسخة بمفتاح جديد.

```bash
chmod 600 .env keystore/ozcar-upload.p12
```
يجعل الملفين مقروءين لك وحدك.

`.env.example` يوضح المتغيرات المطلوبة. Gradle يقرأ التوقيع من متغيرات البيئة أولًا ثم من `.env`.

## البناء

```bash
./gradlew :app:assembleFullRelease
```
يبني APK الإصدار الموقّع في `app/build/outputs/apk/full/release/app-full-release.apk`.

```bash
./gradlew :app:assembleFullDebug
```
يبني نسخة التطوير.

```bash
./gradlew test
```
يشغّل كل اختبارات الوحدة والبنية والتباين والنصوص.

```bash
./gradlew :core:domain:koverVerify :core:data:koverVerifyOzcar :core:domain:pitest
```
يتحقق من التغطية (المجال 80%، البيانات 70%) واختبار الطفرات (60%).

```bash
./gradlew detekt spotlessCheck :app:lintFullDebug
```
فحص جودة الشيفرة والتنسيق وLint.

```bash
./gradlew recordRoborazziDebug
```
يسجّل لقطات الشاشات المرجعية (ثم `verifyRoborazziDebug` للمقارنة).

## التثبيت على الهاتف

فعّل "خيارات المطوّر" ثم "تصحيح USB" على الهاتف، ووصّله بالكابل:

```bash
adb install -r app/build/outputs/apk/full/release/app-full-release.apk
```
يثبّت التطبيق أو يحدّثه.

لاسلكيًا (Android 11+): خيارات المطوّر › تصحيح الأخطاء اللاسلكي › الإقران برمز، ثم:

```bash
adb pair 192.168.1.20:37000
```
يقرن الهاتف (استبدل العنوان والمنفذ بما يظهر على الهاتف، ثم أدخل الرمز).

```bash
adb connect 192.168.1.20:41000
```
يتصل بالهاتف (العنوان والمنفذ من شاشة "تصحيح الأخطاء اللاسلكي").

## منح صلاحية التحكم (root أو Shizuku)

يحتاج OzCar صلاحية خاصة ليعرض التطبيقات على شاشة السيارة ويتحكم فيها باللمس. يجرّب root أولًا، ثم Shizuku تلقائيًا.

| | root | Shizuku (بلا root) |
|---|---|---|
| عرض التطبيقات واللمس | ✅ | ✅ |
| التطبيقات المحمية (Netflix، البنوك) | ✅ تظهر | ❌ تظهر سوداء |
| تفعيل إعدادات مطوّر Android Auto تلقائيًا | ✅ | ❌ يدويًا |
| بعد إعادة تشغيل الجوال | لا شيء | شغّل Shizuku مرة أخرى |

### الطريقة أ: Shizuku (لا يحتاج root)
1. ثبّت تطبيق **Shizuku** من Google Play (أو من الزر «فتح Shizuku» في إعدادات OzCar).
2. فعّل خيارات المطوّر: الإعدادات › حول الهاتف › معلومات البرنامج › اضغط **رقم الإصدار** 7 مرات.
3. اتصل بشبكة Wi-Fi (أي شبكة، حتى نقطة اتصال).
4. افتح Shizuku › **Start via Wireless debugging** › **Pairing**، واتبع التعليمات:
   الإعدادات › خيارات المطوّر › **Wireless debugging** › فعّله › **Pair device with pairing code**،
   ثم اكتب الرمز في إشعار Shizuku.
5. في Shizuku اضغط **Start**. يظهر "Shizuku is running".
6. افتح OzCar › الإعدادات › «منح الصلاحية» › **Allow** في نافذة Shizuku.

> بعد كل إعادة تشغيل للجوال: افتح Shizuku واضغط **Start** فقط (لا حاجة للإقران مرة أخرى). بعد التشغيل يمكن قطع الـ Wi-Fi.

### الطريقة ب: root
1. الهاتف يحتاج Magisk أو KernelSU أو APatch.
2. افتح OzCar › الإعدادات › «منح الصلاحية»:
   - **Magisk:** وافق في نافذة Superuser.
   - **KernelSU أو APatch:** لا تظهر نافذة؛ افتح تطبيقه › Superuser › فعّل OzCar، ثم اضغط «منح الصلاحية» مرة أخرى.

### بعد منح الصلاحية
1. "إعدادات مطوّر Android Auto" › "تفعيل تلقائي" (root فقط). مع Shizuku أو عند الفشل فعّلها يدويًا (الخطوة التالية).
2. "السماح بالعمل في الخلفية": يستثني OzCar من تحسين البطارية في One UI (يعمل مع root وShizuku).

## تفعيل OzCar في Android Auto

1. افتح إعدادات Android Auto على الهاتف (الإعدادات › الأجهزة المتصلة › Android Auto).
2. اضغط على "الإصدار" في الأسفل 10 مرات حتى يظهر "وضع المطوّر".
3. القائمة (⋮) › إعدادات المطوّر › فعّل **مصادر غير معروفة (Unknown sources)**.
4. في إعدادات Android Auto › "تخصيص المشغّل" تأكد أن OzCar ظاهر.

## التجربة في السيارة

1. على الهاتف: أضف تطبيقاتك المفضلة من الشاشة الرئيسية لـ OzCar.
2. وصّل الهاتف بالسيارة (سلكي أو لاسلكي) وافتح OzCar من مشغّل Android Auto.
3. اضغط تطبيقًا: يظهر على شاشة السيارة. النقر والسحب والقذف والتكبير تعمل.
4. شريط التنقل: رجوع، الرئيسية (العودة للشبكة)، التطبيقات الأخيرة، الميكروفون (إن فُعّل الإدخال الصوتي).
5. فعّل "طبقة التصحيح" من الإعدادات لرؤية FPS والدقة ومعرّف الشاشة.
6. عند فصل السيارة يعود التطبيق المفتوح إلى شاشة الهاتف.

إن تجمّد التطبيق أو انقطع البث تظهر رسالة بزر "إعادة التشغيل".

## Firebase (اختياري)

ضع ملف `google-services.json` من مشروعك في Firebase داخل `app/` ثم أعد البناء؛ يتفعّل Crashlytics والتحليلات البسيطة
(أسماء الشاشات فقط، بلا بيانات شخصية) تلقائيًا. بدون الملف يعمل التطبيق بلا Firebase.

## AdMob

بدون إعداد يستخدم التطبيق معرّفات الاختبار الرسمية من Google. لاستخدام معرّفاتك ضع في `.env`:
`OZCAR_ADMOB_APP_ID` و`OZCAR_ADMOB_BANNER_ID` و`OZCAR_ADMOB_REWARDED_ID`، وارفع `docs/app-ads.txt` بعد وضع معرّف الناشر.
الإعلانات على الهاتف فقط، ولا تظهر على شاشة السيارة، ولا في الجلسة الأولى.

## النشر عبر GitHub Actions (اختياري)

عند الدمج في `main` يبني `release.yml` APK موقّعًا وينشره كإصدار على GitHub. أضف الأسرار من جهازك (القيم تُقرأ من الملفات، لا تُكتب):

```bash
base64 -w0 keystore/ozcar-upload.p12 | gh secret set OZCAR_KEYSTORE_BASE64
```
يرفع مخزن المفاتيح مشفّرًا كسر في GitHub.

```bash
grep '^OZCAR_KEYSTORE_PASSWORD=' .env | cut -d= -f2- | gh secret set OZCAR_KEYSTORE_PASSWORD
```
يرفع كلمة المرور من `.env` دون أن تظهر على الشاشة.

## خارطة الطريق (المرحلة 2)

- تقسيم الشاشة 50/50 و70/30 و30/70 (البنية جاهزة: كل بث له شاشة افتراضية مستقلة).
- أوامر صوتية بالعربية والإنجليزية بزر ميكروفون (ميكروفون السيارة إن توفر، وإلا الهاتف).
- أزرار المقود ووحدة التحكم الدوّارة.
- مفضلة بلا حد (موجود أصلًا في نسخة full؛ الحد مخصص لطبقة مجانية مستقبلية).

## الترخيص

ملكية خاصة © 2026 Mecha Maker Lab — انظر [LICENSE](LICENSE) و[THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md).
