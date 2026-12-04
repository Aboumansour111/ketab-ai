import re, json, html, urllib.request
MAP={'yawm-alhossain-1':(386,'یوم الحسین، جلد اول'),'yawm-alhossain-2':(390,'یوم الحسین، جلد دوم'),'yawm-alhossain-3':(392,'یوم الحسین، جلد سوم'),
     'yawm-alhossain-4':(402,'یوم الحسین، جلد چهارم'),'yawm-alhossain-5':(405,'یوم الحسین، جلد پنجم'),
     'sharaye-1':(35,'احکام نورانی اسلام (شرایع)، جلد اول'),'sharaye-2':(37,'احکام نورانی اسلام (شرایع)، جلد دوم'),'sharaye-3':(42,'احکام نورانی اسلام (شرایع)، جلد سوم')}
PAT=re.compile(r'<div class="page[^"]*" id="page-\d+">\s*<div class="page-header">\s*<h5>(.*?)</h5>\s*<p>شماره صفحه:\s*(\d+)</p>\s*</div>(.*?)</div>\s*(?=<div class="page|</div>)',re.S)
for bid,(sid,title) in MAP.items():
    h=urllib.request.urlopen(urllib.request.Request(f'https://books.ahmadalhassan.com/readbookshow/{sid}',headers={'User-Agent':'Mozilla/5.0'}),timeout=120).read().decode()
    pages=[]
    for ch,n,body in PAT.findall(h):
        t=html.unescape(re.sub('<[^>]+>','',body)).replace('ي','ی').replace('ك','ک')
        t=re.sub(r'^\s*انتشارات انصار امام مهدی[^\n]*\n','',t.strip()) if int(n)>3 else t.strip()
        t=re.sub(r'[ \t]+',' ',t); t=re.sub(r'\n\s*\n+','\n',t).strip()
        pages.append({'page':int(n),'text':t,'chapter':html.unescape(re.sub('<[^>]+>','',ch)).replace('عنوان سر فصل:','').strip()})
    json.dump({'id':bid,'title':title,'author':'دکتر علاء سالم','source':f'https://books.ahmadalhassan.com/readbookshow/{sid}','pages':pages},open(f'server/books/{bid}.json','w'),ensure_ascii=False)
    print(bid,len(pages),sum(len(p['text']) for p in pages),pages[40]['chapter'][:40])
