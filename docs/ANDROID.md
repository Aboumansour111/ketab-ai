# اپ اندروید (طرح)

**فناوری:** Kotlin، Jetpack Compose، Retrofit/OkHttp + kotlinx.serialization، Room برای کتاب‌های آفلاین، DataStore برای تنظیمات. minSdk 24، راست‌به‌چپ (`supportsRtl=true`)، فونت وزیرمتن.

## صفحه‌ها
1. **کتابخانه:** لیست از `GET /books`، دکمه دانلود آفلاین هر کتاب (صفحات را با `/books/{id}/pages` دسته‌های ۵۰تایی می‌گیرد و در Room ذخیره می‌کند).
2. **کتاب‌خوان:** نمایش متن صفحه‌به‌صفحه (HorizontalPager)، رفتن به صفحه، اندازه فونت، حالت شب، نشانک. (اختیاری: نمایش PDF اصلی با `PdfRenderer`).
3. **پرسش:** کادر سؤال، انتخاب «همه کتاب‌ها» یا یک کتاب، `POST /ask`؛ پاسخ با چیپ‌های منبع («یوم الحسین ۱، ص ۳۵۲») که با لمس، کتاب‌خوان را روی همان صفحه باز می‌کنند. نمایش سهمیه باقی‌مانده.
4. **جستجو:** `GET /search` بدون مصرف سهمیه، با هایلایت.

## شناسه دستگاه
اولین اجرا یک UUID بسازید و در DataStore نگه دارید؛ در هدر `X-Device-Id` همه درخواست‌های `/ask` بفرستید.

## ساختار پیشنهادی
```
app/src/main/java/.../
  data/   Api.kt (Retrofit)  Models.kt  BookDao.kt  Repository.kt
  ui/     LibraryScreen.kt  ReaderScreen.kt  AskScreen.kt  SearchScreen.kt  Nav.kt
  MainActivity.kt
```
آدرس سرور را در `BuildConfig.API_BASE` بگذارید؛ تا HTTPS راه نیفتاده `usesCleartextTraffic` برای IP سرور لازم است.

## وضعیت پیاده‌سازی (نسخه 0.1)
کد در `android/`: `Data.kt` (API + کش آفلاین + تنظیمات)، `AppVM.kt` (وضعیت)، `Screens.kt` (پرسش، کتابخانه، جستجو، کتاب‌خوان)، `Theme.kt` (رنگ‌ها، فونت وزیرمتن، markdown ساده)، `MainActivity.kt` (ناوبری).

**بیلد:** هر push روی `android/**` → GitHub Actions (`.github/workflows/android.yml`) فونت وزیرمتن را دانلود، APK را با کلید debug امضا و در Releases منتشر می‌کند. لوکال: Android Studio → پوشه `android` را باز کنید (فونت‌ها را در `app/src/main/res/font` با نام‌های `vazirmatn_regular.ttf` و `vazirmatn_bold.ttf` بگذارید).

**امضا:** APK با `app/ketab-release.p12` امضا می‌شود (رمز در `app/build.gradle.kts`) تا آپدیت‌ها روی نسخه قبلی نصب شوند. برای انتشار عمومی، رمز را به GitHub Secrets منتقل کنید؛ این فایل را گم نکنید.


## تست‌ها و اسکرین‌شات طراحی
- `gradle testDebugUnitTest`: تست‌های واحد (ارقام فارسی، متن سهمیه، ذخیره/بازخوانی تاریخچهٔ گفتگو، markdown).
- `gradle recordRoborazziDebug`: اسکرین‌شات صفحه‌ها (۳۶۰dp، راست‌به‌چپ) در `app/build/outputs/roborazzi` — در CI با نام artifact `screenshots`.
- تاریخچهٔ گفتگو در `filesDir/chat.json` (آخرین ۲۰۰ پیام) ذخیره می‌شود و «گفتگوی تازه» آن را پاک می‌کند.
- سرور: `cd server && pip install -r requirements-dev.txt && python -m pytest tests -q`.
