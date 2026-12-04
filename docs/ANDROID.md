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
