<div align="center">
<img width="1200" height="475" alt="PilingNotes" src="https://ai.google.dev/static/site-assets/images/share-ais-513315318.png" />
</div>

# ملاحظات الحفر — PilingNotes

تطبيق ميداني عربي (RTL) لتسجيل ملاحظات الخوازيق والمسافات وميل الحفر في مشاريع الطاقة الشمسية، مع تخزين محلي كامل (Room + DataStore) وتقارير PDF وExcel.

- الحزمة: `com.aistudio.pilingnotes.kqvxmr`
- الحد الأدنى: Android 7.0 (API 24) — الهدف: API 36
- الواجهة: Jetpack Compose (Material 3)، بدون أي اتصال بالشبكة
- `applicationId` و`namespace` مختلفان (`com.example`) — لا تغيّرهما بعد أول نشر

## المتطلبات

- JDK 17 (تم اختبار البناء عليه)
- Android SDK مع Platform `android-36.1` (يُثبَّت تلقائيًا عند أول بناء) و Build-Tools 36
- لا حاجة لـ Gemini أو أي مفتاح API: التطبيق يعمل محليًا بالكامل

## البناء

```bash
# Windows
gradlew.bat :app:assembleDebug

# Linux / macOS
./gradlew :app:assembleDebug
```

> **مهم (أجهزة بغة عربية):** أضف `-Duser.language=en -Duser.country=US` إلى `org.gradle.jvmargs`
> (موجودة بالفعل في `gradle.properties`). بدونها يولّد Room/KSP أرقامًا عربية داخل الكود
> المولَّد فيفشل الترجمة.

الاختبارات:

```bash
gradlew.bat :app:testDebugUnitTest
```

تتطلب اختبارات Robolectric `@Config(sdk = [36])` إصدار JDK 21 أو أحدث؛ إن كنت على JDK 17
غيّر الـ SDK إلى 35 في `PilingCoreTest`.

## التوقيع (Release)

يقرأ المشروع التوقيع من متغيرات البيئة:

| المتغير | القيمة |
|---|---|
| `KEYSTORE_PATH` | مسار ملف `.jks` (الافتراضي `my-upload-key.jks` في الجذر) |
| `STORE_PASSWORD` | كلمة مرور المخزن |
| `KEY_PASSWORD` | كلمة مرور المفتاح |

Alias المفتاح: `upload`. ملف `debug.keystore` موجود للتطوير فقط ولا يجب استبداله بعد النشر
(تحديثات AI Studio تعتمد على ثبات مفتاح الديبج).

**لا تحذف** أسطر `signingConfig` في `app/build.gradle.kts`؛ حذفها يقطع سلسلة تحديث التطبيق.

## البنية

```
app/src/main/java/com/example/
├── data/local/     Room entities + DAO + repository + serialization + preferences
├── data/export/    PDF/PNG reports, spreadsheet import/codec, storage (SAF/MediaStore)
├── domain/model/   PilingMath (geometry + DP solver), models, defaults
├── ui/             PilingViewModel + Compose screens/sheets
└── ui/theme/       colors, typography, Arabic/English strings
```

البيانات محلية بالكامل: قاعدة `piling_notes.db`، إعدادات في DataStore، وتصدير عند طلب المستخدم.
