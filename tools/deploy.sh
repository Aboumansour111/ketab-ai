#!/usr/bin/env bash
# آپلود کد و کتاب‌ها روی سرور و ری‌استارت.  استفاده: ./tools/deploy.sh root@185.206.168.30
set -e
H=${1:-root@185.206.168.30}
ssh $H 'mkdir -p /opt/ketab/books'
scp server/app.py server/requirements.txt $H:/opt/ketab/
scp server/books/*.json $H:/opt/ketab/books/ 2>/dev/null || true
scp server/ketab.service $H:/etc/systemd/system/ketab.service
ssh $H 'cd /opt/ketab && [ -d venv ] || python3 -m venv venv; venv/bin/pip -q install -r requirements.txt; systemctl daemon-reload; systemctl enable ketab; systemctl restart ketab; sleep 3; curl -s localhost:8000/health'
