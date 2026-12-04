# API سرور

آدرس پایه فعلی: `http://185.206.168.30:8000` (بعداً HTTPS با دامنه). مستندات تعاملی: `/docs`.

### `GET /health`
`{"ok":true,"books":9,"chunks":12345,"model":"gemini-3.1-flash-lite","key":true}`

### `GET /books`
لیست کتاب‌ها: `[{"id","title","author","pages"}]`

### `GET /books/{id}/pages?start=1&count=10`
متن صفحات (حداکثر ۵۰ در هر درخواست) برای نمایشگر اپ و دانلود آفلاین: `[{"page":1,"text":"..."}]`

### `GET /search?q=...&k=10&book=<id اختیاری>`
جستجوی کلیدواژه‌ای رایگان (بدون هوش مصنوعی و بدون مصرف سهمیه):
`[{"book","title","page","score","text"}]`

### `POST /ask`
هدر: `X-Device-Id: <شناسه یکتای نصب اپ>` — بدنه: `{"question":"...","book":null}`
(`book` اختیاری؛ برای محدود کردن به یک کتاب)

پاسخ:
```json
{"answer":"... (یوم الحسین، جلد اول، ص ۳۵۲)","sources":[{"book":"yawm-alhossain-1","title":"...","page":352}],"remaining":18}
```
- پاسخ از کش: `"cached": true` و سهمیه مصرف نمی‌شود.
- خطاها: `429` سهمیه تمام (پیام فارسی در `detail`)، `502` هوش مصنوعی در دسترس نیست، `503` کلید تنظیم نشده.

### تنظیمات (متغیرهای محیطی)
| نام | پیش‌فرض | |
|---|---|---|
| `GEMINI_API_KEY` | — | الزامی برای /ask |
| `GEMINI_MODEL` | gemini-3.1-flash-lite | |
| `USER_DAILY_LIMIT` | 20 | پرسش روزانه هر دستگاه |
| `GLOBAL_DAILY_LIMIT` | 1000 | سقف کل روزانه (کنترل هزینه) |

پرامپت سیستمی در `SYSTEM` داخل `app.py` است.
