import os, re, json, math, glob, time, sqlite3, hashlib, collections
import httpx

HTTP = httpx.Client(timeout=httpx.Timeout(60.0, connect=10.0))  # اتصال پایدار؛ برای هر فراخوانی TLS تازه ساخته نمی‌شود
from fastapi import FastAPI, HTTPException, Header, Query
from pydantic import BaseModel

BASE = os.path.dirname(os.path.abspath(__file__))
MODEL = os.environ.get('GEMINI_MODEL', 'gemini-3.1-flash-lite')
KEY = os.environ.get('GEMINI_API_KEY', '')
ALT_BASE = os.environ.get('ALT_BASE_URL', '').rstrip('/')
ALT_KEY = os.environ.get('ALT_API_KEY', '')
ALT_MODEL = os.environ.get('ALT_MODEL', '')
# مدل اصلی (OpenAI-compatible، مثلاً sandbase رایگان)؛ اگر خطا داد یا سهمیه‌اش پر شد → ALT → Gemini
PRI_BASE = os.environ.get('PRIMARY_BASE_URL', '').rstrip('/')
PRI_KEY = os.environ.get('PRIMARY_API_KEY', '')
PRI_MODEL = os.environ.get('PRIMARY_MODEL', '')
PRI_TIMEOUT = float(os.environ.get('PRIMARY_TIMEOUT', '30'))  # مدل رایگان گاهی صف دارد؛ زود سراغ پشتیبان برو
USER_DAILY = int(os.environ.get('USER_DAILY_LIMIT', '0'))  # 0 = بدون محدودیت
GLOBAL_DAILY = int(os.environ.get('GLOBAL_DAILY_LIMIT', '0'))  # 0 = بدون محدودیت

def norm(s):
    s = s.replace('\u200c', '').replace('ي', 'ی').replace('ك', 'ک').replace('ة', 'ه')
    s = re.sub('[أإآ]', 'ا', s); s = re.sub('[\u064b-\u065f\u0670]', '', s)
    return re.sub(r'ا?ل+ا?', 'ل', s)
STOP = set(norm(w) for w in 'نظر نویسنده درباره نقش چیست چه چی است بود در از به با که این آن را و یا هم برای کتاب چگونه چرا کیست کرد کردن میگوید می گوید دارد ها های حضرت امام علیه السلام'.split())

# books: books/<id>.json = {"id","title","author","pages":[{"page":n,"text":..}], "header_regex": optional}
BOOKS, CHUNKS = {}, []
TFS, LENS, DF = [], [], collections.Counter()
N, AVG = 1, 1

def chunk_book(b):
    """تکه‌تکه کردن صفحه‌های یک کتاب به قطعه‌های ~۴۵۰ نویسه‌ای"""
    out = []
    hdr = re.compile(b['header_regex'], re.M) if b.get('header_regex') else None
    for p in b['pages']:
        t = hdr.sub('', p['text']).strip() if hdr else p['text']
        buf = ''
        paras = []
        for x in [x for x in t.split('\n') if x.strip()]:
            paras += re.split(r'(?<=[.!؟?])\s+', x) if len(x) > 700 else [x]
        for para in paras:
            buf += para + ' '
            if len(buf) > 450: out.append((b['id'], p['page'], buf.strip())); buf = ''
        if buf.strip(): out.append((b['id'], p['page'], buf.strip()))
    return out

def build_index(books):
    """ساخت ایندکس BM25 از فهرست کتاب‌ها (برای سرور و تست‌ها)"""
    global N, AVG
    BOOKS.clear(); CHUNKS.clear(); TFS.clear(); LENS.clear(); DF.clear()
    for b in books:
        BOOKS[b['id']] = b; CHUNKS.extend(chunk_book(b))
    for c in CHUNKS:
        t = re.findall(r'\w+', norm(c[2])); tf = collections.Counter(t)
        TFS.append(tf); LENS.append(len(t)); DF.update(tf.keys())
    N = max(len(CHUNKS), 1); AVG = (sum(LENS) / N) if LENS else 1

def load_books(folder):
    out = []
    for f in sorted(glob.glob(os.path.join(folder, '*.json'))):
        b = json.load(open(f)); b['_v'] = int(os.path.getmtime(f)); out.append(b)
    return out

build_index(load_books(os.path.join(BASE, 'books')))

def search(q, k=6, book=None):
    qs = [w for w in re.findall(r'\w+', norm(q)) if w not in STOP] or re.findall(r'\w+', norm(q))
    sc = []
    for i, tf in enumerate(TFS):
        if book and CHUNKS[i][0] != book: continue
        s = 0.0
        for w in qs:
            if w in tf:
                s += math.log(1 + (N - DF[w] + .5) / (DF[w] + .5)) * tf[w] * 2.2 / (tf[w] + 1.2 * (.25 + .75 * LENS[i] / AVG))
        if s > 0: sc.append((s, i))
    sc.sort(reverse=True)
    return [{'book': CHUNKS[i][0], 'title': BOOKS[CHUNKS[i][0]]['title'], 'page': CHUNKS[i][1], 'score': round(s, 2), 'text': CHUNKS[i][2]} for s, i in sc[:k]]

db = sqlite3.connect(os.environ.get('KETAB_DB', os.path.join(BASE, 'state.db')), check_same_thread=False)
db.execute('create table if not exists usage(day text, device text, n int, primary key(day,device))')
db.execute('create table if not exists cache(h text primary key, answer text, sources text, ts int)')
db.commit()

def today(): return time.strftime('%Y-%m-%d', time.gmtime())

def quota_left(device):
    """سهمیه باقی‌مانده امروز بدون مصرف؛ None یعنی سهمیه خاموش است"""
    if not USER_DAILY: return None
    row = db.execute('select n from usage where day=? and device=?', (today(), device)).fetchone()
    return max(USER_DAILY - (row[0] if row else 0), 0)

def bump(device):
    day = today()
    tot = db.execute('select coalesce(sum(n),0) from usage where day=?', (day,)).fetchone()[0]
    left = quota_left(device)
    if GLOBAL_DAILY and tot >= GLOBAL_DAILY: raise HTTPException(429, 'سقف روزانه سرویس پر شده؛ فردا دوباره امتحان کنید.')
    if left is not None and left <= 0: raise HTTPException(429, f'سهمیه امروز شما ({USER_DAILY} پرسش) تمام شده.')
    db.execute('insert into usage values(?,?,1) on conflict(day,device) do update set n=n+1', (day, device)); db.commit()
    return None if left is None else left - 1

SYSTEM = (
    'تو پژوهشگری دقیق در کتاب‌های امام احمدالحسن ع و انصار ایشان هستی. فقط از متن‌های داده‌شده استفاده کن و از دانسته‌های بیرونی چیزی اضافه نکن.\n'
    '۱) اگر متن صریحاً به پرسش پاسخ داده، همان را دقیق و امانت‌دارانه بگو.\n'
    '۲) اگر پاسخ صریح نیست ولی قواعد، تعریف‌ها یا شرایط لازم در متن‌ها هست، استدلال کن: مقدمات را از متن بیاور و قدم‌به‌قدم به نتیجه برس، '
    'و نتیجه را با عبارت «طبق این متن‌ها نتیجه می‌شود که…» از نقل مستقیم جدا کن. مثلاً برای «بچه ۱۴ ساله باید نماز بخواند؟» نشانه‌ها و سن بلوغ و وجوب تکلیف را از متن پیدا کن و نتیجه بگیر.\n'
    'به همه شرایط، نشانه‌ها و استثناهای متن توجه کن؛ اگر حکم به حالت فرد بستگی دارد (مثلاً نشانه‌های دیگر، دختر یا پسر، سال قمری یا شمسی)، حالت‌ها را جدا بگو و حکم را بیش از متن تعمیم نده.\n'
    '۳) بعد از هر مطلب منبع را به شکل (نام کتاب، ص X) بیاور.\n'
    '۴) اگر متن‌ها برای پاسخ یا استدلال کافی نبود، صریح بگو در این کتاب‌ها پیدا نشد؛ حدس نزن.\n'
    'پاسخ فارسی، روان، اول جمع‌بندی کوتاه و بعد توضیح باشد.')

EXPAND = ('برای جستجوی کلیدواژه‌ای در کتاب‌های فقهی و تاریخی شیعه، از پرسش کاربر ۳ تا ۴ عبارت جستجوی کوتاه بساز: '
          'مفاهیم فقهی/تاریخی مرتبط، مترادف‌ها، و اصطلاحات کتابی (مثلاً «بچه ۱۴ ساله نماز» → «بلوغ»، «سن بلوغ پسر»، «نشانه‌های بلوغ»، «تکلیف»، «نماز کودک»، «احتلام»). '
          'فقط یک آرایه JSON از رشته‌ها برگردان.')

def gen_alt(system, prompt, max_tokens, temp, json_mode, base=None, key=None, model=None, timeout=90):
    base, key, model = base or ALT_BASE, key or ALT_KEY, model or ALT_MODEL
    body = {'model': model, 'temperature': temp, 'max_tokens': max_tokens + 2000,
            'messages': [{'role': 'system', 'content': system}, {'role': 'user', 'content': prompt}]}
    if os.environ.get('PRIMARY_THINKING', 'off') == 'off':
        if 'deepseek' in model.lower():
            body['thinking'] = {'type': 'disabled'}  # بدون استدلال: سریع‌تر و توکن کمتر
            body['max_tokens'] = max_tokens + 500
        elif 'glm' in model.lower():
            body['reasoning'] = {'enabled': False}
    resp = HTTP.post(base + '/chat/completions', json=body, timeout=timeout,
                     headers={'Authorization': 'Bearer ' + key, 'User-Agent': 'curl/8.5.0'})
    resp.raise_for_status()
    r = resp.json()
    t = (r['choices'][0]['message'].get('content') or '').strip()
    if not t: raise ValueError('empty')
    if json_mode:
        m = re.search(r'\[.*\]', t, re.S)
        if not m: raise ValueError('nojson')
        t = m.group(0)
    return t

def gen_gemini(system, prompt, max_tokens, temp, json_mode, timeout=30):
    cfg = {'temperature': temp, 'maxOutputTokens': max_tokens}
    if json_mode: cfg['responseMimeType'] = 'application/json'
    body = {'systemInstruction': {'parts': [{'text': system}]}, 'contents': [{'role': 'user', 'parts': [{'text': prompt}]}], 'generationConfig': cfg}
    resp = HTTP.post(f'https://generativelanguage.googleapis.com/v1beta/models/{MODEL}:generateContent',
                     json=body, timeout=timeout, headers={'x-goog-api-key': KEY})
    resp.raise_for_status()
    r = resp.json()
    return r['candidates'][0]['content']['parts'][0]['text']

LAST = {'provider': '', 'err': ''}
def _err(e): return (repr(e) + ' ' + (e.read()[:200].decode('utf-8','replace') if hasattr(e, 'read') else ''))[:300]
def _skippable(e):
    err = _err(e).lower()
    return isinstance(e, httpx.TimeoutException) or 'timeout' in err or '429' in err or '503' in err

def _chain(json_mode=False):
    # ترتیب (حالت تست سرعت، ۱۹ دسامبر): Gemini مستقیم ← مدل‌های رایگان Sandbase (DeepSeek) ← ALT.
    # وقتی سهمیهٔ رایگان تمام شود (429) آن مدل ۳۰ دقیقه کنار گذاشته می‌شود و Gemini جواب می‌دهد.
    # برای گسترش پرسش (JSON) DeepSeek کنار گذاشته می‌شود؛ Gemini JSON مطمئن‌تری می‌دهد.
    stages = []
    pri = [m.strip() for m in os.environ.get('PRIMARY_MODELS', '').split(',') if m.strip()] or ['deepseek/deepseek-v4.1-flash-1214:free', 'deepseek/deepseek-v4.1-flash:free']
    if KEY: stages.append(('gemini', MODEL, 30))
    if PRI_KEY and PRI_BASE:
        stages += [('pri', m, 15) for m in pri if not (json_mode and 'deepseek' in m.lower())]
    if ALT_KEY and ALT_BASE and ALT_MODEL: stages.append(('alt', ALT_MODEL, 8))
    return stages

def gen(system, prompt, max_tokens=900, temp=0.2, json_mode=False):
    skips = LAST.setdefault('skip', {})
    for kind, model, timeout in _chain(json_mode):
        key = f'{kind}:{model}'
        if time.time() < skips.get(key, 0): continue
        try:
            if kind == 'gemini':
                t = gen_gemini(system, prompt, max_tokens, temp, json_mode, timeout)
            elif kind == 'alt':
                t = gen_alt(system, prompt, max_tokens, temp, json_mode, timeout=timeout)
            else:
                t = gen_alt(system, prompt, max_tokens, temp, json_mode, PRI_BASE, PRI_KEY, model, timeout)
            LAST['provider'] = model; return t
        except Exception as e:
            LAST['err'] = _err(e); print(f'{key} failed:', LAST['err'], flush=True)
            if '404' in LAST['err']: skips[key] = time.time() + 3600
            elif '429' in LAST['err']: skips[key] = time.time() + 1800
            elif _skippable(e): skips[key] = time.time() + 600
    if not (KEY or ALT_KEY or PRI_KEY): raise HTTPException(503, 'کلید هوش مصنوعی روی سرور تنظیم نشده.')
    raise HTTPException(502, 'هوش مصنوعی فعلاً در دسترس نیست؛ نتایج جستجو را ببینید.')

def expand(q):
    try:
        x = json.loads(gen(EXPAND, q, 200, 0, True))
        return [str(i) for i in x if isinstance(i, str)][:3]
    except Exception:
        return []

def retrieve(q, book=None, k=10):
    """جستجوی ترکیبی: پرسش اصلی + عبارت‌های گسترش‌یافته، ادغام با Reciprocal Rank Fusion"""
    t0 = time.time(); direct = search(q, 15, book); LAST['timing'] = {'search_s': round(time.time() - t0, 2)}
    # اگر جستجوی مستقیم نتیجهٔ قوی دارد، فراخوانی گسترش (یک رفت‌وبرگشت کامل مدل) لازم نیست.
    if direct and direct[0]['score'] >= 6.0:
        lists = [direct]
    else:
        t0 = time.time(); exps = expand(q); LAST['timing']['expand_s'] = round(time.time() - t0, 2)
        lists = [direct] + [search(e, 8, book) for e in exps]
    score, item = {}, {}
    for li, hits in enumerate(lists):
        w = 1.5 if li == 0 else 1.0
        for r, h in enumerate(hits):
            key = (h['book'], h['page'], h['text'][:40])
            score[key] = score.get(key, 0) + w / (60 + r); item[key] = h
    return [item[k_] for k_ in sorted(score, key=score.get, reverse=True)[:k]]

def gemini(prompt):
    return gen(SYSTEM, prompt, 1200)

app = FastAPI(title='Ketab AI')

@app.get('/health')
def health(): return {'ok': True, 'books': len(BOOKS), 'chunks': len(CHUNKS), 'model': (_chain()[0][1] if _chain() else MODEL), 'fallback': [m for _, m, _ in _chain()[1:]], 'last': LAST['provider'], 'primary_error': LAST['err'], 'key': bool(KEY), 'timing': LAST.get('timing', {})}

@app.get('/books')
def books(): return [{'id': b['id'], 'title': b['title'], 'author': b.get('author', ''), 'source': b.get('source', ''), 'pages': len(b['pages']), 'version': b.get('_v', 0)} for b in BOOKS.values()]

@app.get('/books/{bid}/pages')
def pages(bid: str, start: int = 1, count: int = Query(10, le=50)):
    b = BOOKS.get(bid) or (_ for _ in ()).throw(HTTPException(404, 'not found'))
    return [p for p in b['pages'] if start <= p['page'] < start + count]

@app.get('/search')
def do_search(q: str, k: int = Query(10, le=30), book: str | None = None): return search(q, k, book)

class Ask(BaseModel):
    question: str
    book: str | None = None

@app.post('/ask')
def ask(a: Ask, x_device_id: str = Header('anon')):
    q = a.question.strip()[:500]
    if not q: raise HTTPException(400, 'empty')
    h = hashlib.sha256(f'{norm(q)}|{a.book}'.encode()).hexdigest()
    row = db.execute('select answer, sources from cache where h=?', (h,)).fetchone()
    if row: return {'answer': row[0], 'sources': json.loads(row[1]), 'cached': True, 'remaining': quota_left(x_device_id)}
    left = bump(x_device_id)
    hits = retrieve(q, a.book)
    if not hits: return {'answer': 'در کتاب‌ها مطلبی درباره این پرسش پیدا نشد.', 'sources': [], 'remaining': left}
    ctx = '\n\n'.join(f"[{x['title']}، صفحه {x['page']}]\n{x['text']}" for x in hits)
    t0 = time.time(); ans = gemini(f'متن‌های کتاب:\n{ctx}\n\nپرسش: {q}')
    LAST.setdefault('timing', {})['gen_s'] = round(time.time() - t0, 2)
    LAST['timing']['total_s'] = round(LAST['timing'].get('search_s', 0) + LAST['timing'].get('expand_s', 0) + LAST['timing']['gen_s'], 2)
    src = [{'book': x['book'], 'title': x['title'], 'page': x['page']} for x in hits]
    db.execute('insert or replace into cache values(?,?,?,?)', (h, ans, json.dumps(src, ensure_ascii=False), int(time.time()))); db.commit()
    return {'answer': ans, 'sources': src, 'remaining': left}

@app.get('/quota')
def quota(x_device_id: str = Header('anon')):
    left = quota_left(x_device_id)
    return {'limit': USER_DAILY or None, 'remaining': left}
