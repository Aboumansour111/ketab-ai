import re, json, html, urllib.request, os
from concurrent.futures import ThreadPoolExecutor
d=json.loads(urllib.request.urlopen(urllib.request.Request('https://books.ahmadalhassan.com/readbooksdatatable?draw=1&start=0&length=500&book_lang=1',headers={'X-Requested-With':'XMLHttpRequest','User-Agent':'Mozilla/5.0'})).read()))
bs=[b for b in d['data'] if 'احمدالحسن' in re.sub('<[^>]+>','',b['author']).replace(' ','')]
KEEP={35:'sharaye-1',37:'sharaye-2',42:'sharaye-3'}
PAT=re.compile(r'<div class="page[^"]*" id="page-\d+">\s*<div class="page-header">\s*<h5>(.*?)</h5>\s*<p>شماره صفحه:\s*(\d+)</p>\s*</div>(.*?)</div>\s*(?=<div class="page|</div>)',re.S)
def clean(s): return html.unescape(re.sub('<[^>]+>','',s)).strip()
def get(b):
    sid=b['id']; bid=KEEP.get(sid,f'ah-{sid}'); title=re.sub(r'\s+',' ',clean(b['title']))
    for _ in range(3):
        try:
            h=urllib.request.urlopen(urllib.request.Request(f'https://books.ahmadalhassan.com/readbookshow/{sid}',headers={'User-Agent':'Mozilla/5.0'}),timeout=180).read().decode(); break
        except Exception as e: err=e
    else: return f'FAIL {sid} {err}'
    pages=[]
    for ch,n,body in PAT.findall(h):
        t=clean(body).replace('ي','ی').replace('ك','ک').replace('¬','\u200c')
        if int(n)>3: t=re.sub(r'^\s*انتشارات انصار امام مهدی[^\n]*\n','',t)
        t=re.sub(r'[ \t]+',' ',t); t=re.sub(r'\n\s*\n+','\n',t).strip()
        pages.append({'page':int(n),'text':t,'chapter':clean(ch).replace('عنوان سر فصل:','').strip()})
    json.dump({'id':bid,'title':title,'author':'امام احمدالحسن ع','source':f'https://books.ahmadalhassan.com/readbookshow/{sid}','pages':pages},open(f'server/books/{bid}.json','w'),ensure_ascii=False)
    return f'{bid} {len(pages)}/{b["page_count"]} {title[:40]}'
with ThreadPoolExecutor(4) as ex:
    for r in ex.map(get,bs): print(r,flush=True)
