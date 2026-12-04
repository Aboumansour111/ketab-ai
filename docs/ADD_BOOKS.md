# افزودن کتاب جدید

```bash
# PDF سالم (متن قابل انتخاب)
python3 tools/build_book.py "کتاب.pdf" --id book-id --title "عنوان کتاب"

# PDF با فونت به‌هم‌ریخته (اگر متن pdftotext ناخواناست)
python3 tools/build_book.py "کتاب.pdf" --id book-id --title "عنوان" --ocr --tessdata /path/to/tessdata

./tools/deploy.sh      # یا فقط scp فایل JSON به /opt/ketab/books و systemctl restart ketab
```

**تشخیص فونت خراب:** `pdftotext -f 20 -l 20 کتاب.pdf - | head` — اگر حروف بی‌معنی دیدید، `--ocr` لازم است. OCR حدود ۲ ثانیه برای هر صفحه طول می‌کشد.

**سرصفحه‌ها:** عبارت منظم `HDR` در `build_book.py` خط سرصفحه (مثل «انتشارات انصار امام مهدی ـ روز حسین») را حذف می‌کند تا در جستجو مزاحم نشود. برای کتاب‌های ناشر دیگر آن را به‌روز کنید.

**قالب JSON:**
```json
{"id":"yawm-alhossain-1","title":"یوم الحسین، جلد اول","author":"دکتر علاء سالم","ocr":false,
 "pages":[{"page":1,"text":"..."}]}
```

برای ۵۰ کتاب هم همین روش کافی است؛ جستجوی BM25 در حافظه برای چند ده هزار تکه سریع است. اگر بیش از ~۲۰۰ کتاب شد، سراغ SQLite FTS5 یا پایگاه برداری بروید.
