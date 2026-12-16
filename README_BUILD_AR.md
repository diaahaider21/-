# دليل بناء وتثبيت لعبة الفرقة المجوقلة (AL-FIRQAH AL-MUJAWWALAH) على Android

هذا الدليل العملي يشرح خطوة بخطوة كيفية فتح مشروع Android الأصلي وبناء ملف APK (Debug و Release) وتثبيته على هاتف Android أو المحاكي خارج بيئة Google AI Studio.

---

## 1. المتطلبات الأساسية وإصدارات التوافق
- **Android Studio**: إصدار **Koala | 2024.1.1** أو أحدث (يدعم AGP `8.5.2`).
- **إصدار JDK المطلوب**: **JDK 17** (مطلوب لأن المشروع يضبط `sourceCompatibility = JavaVersion.VERSION_17` و`jvmTarget = "17"`).
- **إصدار Android SDK المطلوب**:
  - **Compile SDK / Target SDK**: **Android 15 (API Level 35)**
  - **Minimum SDK**: **Android 7.0 (API Level 24)**
  - **Android SDK Build-Tools**: **35.0.0** (أو أحدث إصدار من سلسلة 35)
- **Gradle و AGP و Kotlin و LibGDX**:
  - **Gradle Wrapper**: `8.7` (مرفق عبر `gradlew` و`gradlew.bat` و`gradle/wrapper/gradle-wrapper.jar`)
  - **Android Gradle Plugin (AGP)**: `8.5.2`
  - **Kotlin Android Plugin**: `2.0.21`
  - **LibGDX**: `1.12.1` (`gdx`, `gdx-backend-android`, `gdx-freetype`, مع مكتبات `.so` لـ `armeabi-v7a`, `arm64-v8a`, `x86_64`)

---

## 2. كيفية فتح المشروع في Android Studio
1. صدّر مجلد المشروع كاملاً من Google AI Studio أو استنسخه محلياً على جهازك.
2. افتح **Android Studio** واختر **File > Open...**.
3. اختر **المجلد الجذري للمشروع** (الذي يحتوي على `settings.gradle.kts` و`build.gradle.kts` و`gradlew`).
4. تأكد من أن **Gradle JDK** مضبوط على **JDK 17**:
   - انتقل إلى **Settings / Preferences > Build, Execution, Deployment > Build Tools > Gradle**.
   - من قائمة **Gradle JDK** اختر **17** (مثل JetBrains Runtime 17 أو Temurin 17).
5. تأكد من تثبيت **Android SDK Platform 35** من:
   - **Tools > SDK Manager > SDK Platforms** -> فعِّل **Android 15.0 ("VanillaIceCream" / API 35)**.
   - ومن تبويب **SDK Tools** تأكد من تثبيت **Android SDK Build-Tools 35** و**Android SDK Platform-Tools** (`adb`).

---

## 3. كيفية مزامنة Gradle (Gradle Sync)
1. بمجرد فتح المشروع، سيبدأ Android Studio عملية **Gradle Sync** تلقائياً، وينشئ ملف `local.properties` محلياً بمسار `sdk.dir`.
2. إذا لم تبدأ المزامنة تلقائياً، اضغط أيقونة الفيل (**Sync Project with Gradle Files**) أو من القائمة **File > Sync Project with Gradle Files**.
3. تأكد من توفر اتصال بالإنترنت في المرة الأولى لتنزيل تبعيات LibGDX `1.12.1` و`androidx.datastore` وKotlin `2.0.21`.
4. أثناء التحضير للبناء، ستعمل مهمة `copyAndroidNatives` داخل `app/build.gradle.kts` تلقائياً على فك ضغط مكتبات LibGDX الأصلية (`libgdx.so` و`libgdx-freetype.so`) إلى المجلد `app/libs/` لكل معمارية.

---

## 4. كيفية إصلاح أخطاء البناء الشائعة (إن ظهرت)
- **خطأ `SDK location not found` أو `Unsupported class file major version`**:
  - احذف أي إعداد JDK قديم واجعل **Gradle JDK = 17** من إعدادات Gradle، ثم أعد تشغيل **Sync**.
- **خطأ عدم العثور على `Android SDK 35`**:
  - افتح **Tools > SDK Manager** وثبّت **Android API 35** و**Build-Tools 35**.
- **خطأ فشل تنزيل تبعيات LibGDX أو انقطاع الشبكة**:
  - تأكد من عدم تفعيل **Offline Mode** في نافذة Gradle، ثم شغِّل من الطرفية:
    ```bash
    ./gradlew --refresh-dependencies
    ```
- **خطأ نقص مكتبات `.so` عند التشغيل (`UnsatisfiedLinkError: couldn't find "libgdx.so"`)**:
  - نفّذ المهمة التالية يدوياً ثم أعد البناء:
    ```bash
    ./gradlew :app:copyAndroidNatives
    ```
- **اختبار الوحدات البرمجية قبل التجميع**:
  ```bash
  ./gradlew testDebugUnitTest
  ```

---

## 5. كيفية إنشاء APK Debug
### الطريقة الأولى: من واجهة Android Studio
1. من القائمة العلوية اختر **Build > Build Bundle(s) / APK(s) > Build APK(s)**.
2. عند انتهاء البناء سيظهر إشعار يحتوي على رابط **locate** للوصول المباشر إلى الملف.

### الطريقة الثانية: من الطرفية (Terminal)
- على Linux / macOS:
  ```bash
  ./gradlew assembleDebug
  ```
- على Windows (CMD / PowerShell):
  ```bat
  gradlew.bat assembleDebug
  ```

---

## 6. كيفية إنشاء APK Release (موقّع للنشر أو التوزيع)
يحتوي ملف `app/build.gradle.kts` على إعدادات `release` مع تفعيل `isMinifyEnabled = true` و`isShrinkResources = true` وقواعد `app/proguard-rules.pro` لحماية فئات LibGDX وجميع فئات اللعبة.

### الطريقة الموصى بها في Android Studio:
1. اختر **Build > Generate Signed Bundle / APK...**.
2. اختر **APK** ثم اضغط **Next**.
3. أنشئ Keystore جديداً (**Create new...**) أو اختر Keystore موجوداً وأدخل كلمات المرور وAlias.
4. اختر Build Variant: **release** ثم اضغط **Create**.

### أو عبر الطرفية (لنسخة غير موقّعة أو بعد ربط `signingConfigs`):
```bash
./gradlew assembleRelease
```

---

## 7. مكان ملفات APK الناتجة
بعد اكتمال البناء بنجاح ستجد الملفات في المسارات التالية داخل مجلد المشروع:
- **APK التجريبي (Debug)**:
  ```text
  app/build/outputs/apk/debug/app-debug.apk
  ```
- **APK الإصدار النهائي (Release الموقّع)**:
  ```text
  app/build/outputs/apk/release/app-release.apk
  ```
  *(إذا تم البناء دون إعداد `signingConfig` فسيكون اسم الملف `app-release-unsigned.apk` ولا يمكن تثبيته على الهاتف قبل التوقيع).*

---

## 8. كيفية تثبيت APK على هاتف Android
### الطريقة الأولى: التشغيل المباشر عبر USB (Android Studio)
1. على الهاتف: فعِّل **خيارات المطور (Developer Options)** ثم فعِّل **تصحيح أخطاء USB (USB Debugging)**.
2. صِل الهاتف بالحاسوب عبر كابل USB واقبل رسالة التفويض على شاشة الهاتف.
3. في Android Studio اختر الهاتف من قائمة الأجهزة ثم اضغط زر التشغيل الأخضر (**Run 'app'**).

### الطريقة الثانية: عبر أداة `adb` من الطرفية
```bash
adb devices
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

### الطريقة الثالثة: النقل المباشر على الهاتف
1. انسخ ملف `app-debug.apk` (أو `app-release.apk` الموقّع) إلى ذاكرة الهاتف.
2. افتح الملف من مدير الملفات على الهاتف واسمح بتثبيت التطبيقات من هذا المصدر، ثم اضغط **تثبيت (Install)**.
3. بعد الفتح، ستعمل شاشة Android `MainActivity` بوضع ملء الشاشة الأفقي وتُطلق محرك **LibGDX 3D** مباشرة (القائمة الرئيسية -> الحملة / المناوشة / التدريب -> ساحة المعركة ثلاثية الأبعاد).
