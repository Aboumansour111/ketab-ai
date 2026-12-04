# استقرار روی سرور

سرور فعلی: Ubuntu 26.04، ۱ هسته، ۲ گیگ رم، پایتون 3.14. مسیر برنامه: `/opt/ketab`، سرویس: `ketab` (پورت 8000).

## اولین بار
```bash
apt install -y python3-venv
./tools/deploy.sh root@185.206.168.30
ssh root@185.206.168.30
nano /opt/ketab/.env        # GEMINI_API_KEY=... (فرمت: KEY=VALUE)
chmod 600 /opt/ketab/.env && systemctl restart ketab
```

## کارهای روزمره
```bash
systemctl status ketab            # وضعیت
journalctl -u ketab -f            # لاگ زنده
systemctl restart ketab           # بعد از تغییر کد/کتاب/.env
sqlite3 /opt/ketab/state.db "select day,sum(n) from usage group by day"   # مصرف روزانه
sqlite3 /opt/ketab/state.db "delete from cache"                           # پاک کردن کش پاسخ‌ها
```

## HTTPS (قدم بعدی)
یک دامنه به IP سرور اشاره دهید، سپس با Caddy:
```bash
apt install -y caddy
echo 'api.example.com { reverse_proxy localhost:8000 }' > /etc/caddy/Caddyfile && systemctl reload caddy
```
بعد پورت 8000 را از بیرون ببندید (`ufw allow 22,80,443/tcp && ufw enable`) و آدرس اپ را عوض کنید.

## نکته امنیتی
- کلید فقط در `/opt/ketab/.env` (chmod 600) است؛ هرگز در گیت یا اپ قرار نگیرد.
- ورود SSH با کلید؛ پیشنهاد: `PasswordAuthentication no` در `/etc/ssh/sshd_config`.
