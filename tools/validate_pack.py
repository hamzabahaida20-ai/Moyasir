#!/usr/bin/env python3
"""يتحقق من ملفات حزم القوانين بنفس قواعد التطبيق قبل وضعها في app/src/main/assets/laws/
الاستعمال:  python3 tools/validate_pack.py ملف1.json ملف2.json ..."""
import json, re, sys

def check(path):
    errs = []
    try:
        d = json.load(open(path, encoding='utf-8'))
    except Exception as e:
        return [f'JSON غير صالح: {e}'], None
    if d.get('schema') != 1: errs.append('schema يجب أن يساوي 1')
    law = d.get('law') or {}
    if not re.fullmatch(r'[a-z0-9_-]{2,40}', str(law.get('id', ''))): errs.append('law.id: أحرف لاتينية صغيرة وأرقام وشرطات (2-40)')
    if not str(law.get('title', '')).strip(): errs.append('law.title مفقود')
    arts = d.get('articles') or []
    if not arts: errs.append('articles فارغ أو مفقود')
    for i, a in enumerate(arts, 1):
        if not str(a.get('n', '')).strip() or not str(a.get('text', '')).strip():
            errs.append(f'مادة غير مكتملة في الموضع {i}')
            if len(errs) > 10: break
    for k in ('source', 'lastVerified'):
        if not str(law.get(k, '')).strip(): errs.append(f'تنبيه: law.{k} فارغ (يُنصح بتعبئته)')
    return errs, (law.get('id'), law.get('title'), len(arts))

bad = 0
for p in sys.argv[1:]:
    errs, info = check(p)
    hard = [e for e in errs if not e.startswith('تنبيه')]
    print(('✗' if hard else '✓'), p, info or '')
    for e in errs: print('   -', e)
    bad += bool(hard)
sys.exit(1 if bad else 0)
