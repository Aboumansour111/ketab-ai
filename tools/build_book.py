"""تبدیل PDF کتاب به JSON صفحه‌به‌صفحه برای سرور.

استفاده:
  python3 tools/build_book.py "کتاب.pdf" --id yawm-alhossain-1 --title "یوم الحسین، جلد اول" [--author "..."] [--ocr]

--ocr برای PDFهایی که فونتشان به‌هم‌ریخته است (متن استخراجی ناخوانا). نیازمند:
  sudo apt install poppler-utils tesseract-ocr
  و فایل fas.traineddata از https://github.com/tesseract-ocr/tessdata_best در پوشه --tessdata
خروجی: server/books/<id>.json  →  بعد: systemctl restart ketab
"""
import subprocess, re, json, os, argparse
from concurrent.futures import ThreadPoolExecutor

HDR = re.compile(r'^.*(انتشارات انصار|احکام نورانی اسلام|\.{6,}).*$', re.M)  # سرصفحه‌ها؛ برای کتاب‌های دیگر ویرایش کنید

def fix_ocr_commas(t):
    # tesseract ویرگول فارسی را گاهی » می‌خواند؛ » بدون « متناظر را ، می‌کنیم
    out = []
    for l in t.split('\n'):
        s, d = '', 0
        for ch in l:
            if ch == '«': d += 1
            if ch == '»':
                if d: d -= 1
                else: ch = '،'
            s += ch
        out.append(s)
    return '\n'.join(out)

def clean(t, ocr):
    t = re.sub('[\u202a-\u202e\u200e\u200f\uf000-\uf8ff]', '', t)
    t = t.replace('األ', 'الأ').replace('اإل', 'الإ').replace('اختالف', 'اختلاف').replace('ي', 'ی').replace('ك', 'ک')
    if ocr: t = fix_ocr_commas(t)
    t = HDR.sub('', t, count=1)
    t = re.sub(r'[ \t]+', ' ', t); t = re.sub(r'\n\s*\n+', '\n', t)
    return t.strip()

def page_text(f, p, ocr, tessdata):
    if not ocr:
        return subprocess.run(['pdftotext', '-f', str(p), '-l', str(p), f, '-'], capture_output=True).stdout.decode()
    base = f'/tmp/ocr_{os.getpid()}_{p}'
    subprocess.run(['pdftoppm', '-r', '300', '-gray', '-singlefile', '-f', str(p), '-l', str(p), f, base])
    r = subprocess.run(['tesseract', base + '.pgm', '-', '--tessdata-dir', tessdata, '-l', 'fas', '--psm', '6'], capture_output=True).stdout.decode()
    os.remove(base + '.pgm'); return r

if __name__ == '__main__':
    a = argparse.ArgumentParser()
    a.add_argument('pdf'); a.add_argument('--id', required=True); a.add_argument('--title', required=True)
    a.add_argument('--author', default='دکتر علاء سالم'); a.add_argument('--ocr', action='store_true')
    a.add_argument('--tessdata', default='/usr/share/tesseract-ocr/5/tessdata'); a.add_argument('--out', default='server/books')
    x = a.parse_args()
    n = int(subprocess.check_output(['pdfinfo', x.pdf]).decode().split('Pages:')[1].split()[0])
    with ThreadPoolExecutor(2 if x.ocr else 4) as ex:
        texts = list(ex.map(lambda p: page_text(x.pdf, p, x.ocr, x.tessdata), range(1, n + 1)))
    pages = [{'page': i + 1, 'text': clean(t, x.ocr)} for i, t in enumerate(texts)]
    os.makedirs(x.out, exist_ok=True)
    json.dump({'id': x.id, 'title': x.title, 'author': x.author, 'ocr': x.ocr, 'pages': pages},
              open(os.path.join(x.out, x.id + '.json'), 'w'), ensure_ascii=False)
    print(x.id, n, 'pages')
