#!/usr/bin/env python3
"""يجهّز ملفات الحزم لتُضمَّن في التطبيق (assets/laws):
  1) يضبط بيانات القانون (المعرّف، العنوان العربي، تسمية المادة/الفصل، الترتيب).
  2) تنظيف محافظ لأخطاء استخراج PDF المتكررة فقط (انظر RULES) مع تقرير بكل تغيير.
  3) يوصل الأسطر التي قطعها الاستخراج في منتصف الجملة (الترقيم والقوائم تبقى).
الأصول محفوظة كما هي في source_packs/ ولا تُعدَّل.
الاستعمال:  python3 tools/prepare_packs.py source_packs app/src/main/assets/laws tools/cleaning_report.txt"""
import json, re, sys, glob, os, collections

AR = '\u0621-\u064A'
OUT_SPEC = {  # اسم الملف الأصلي (جزء منه) -> بيانات القانون المعتمدة
    'الالالتزامات': dict(id='obligations-contracts', title='قانون الالتزامات والعقود', shortName='الالتزامات والعقود', articleLabel='الفصل', sortOrder=2, file='01-obligations-contracts.json'),
    'family-code': dict(id='family-code', title='مدونة الأسرة', shortName='مدونة الأسرة', articleLabel='المادة', sortOrder=3, file='02-family-code.json'),
    'القانون_الجنائي': dict(id='penal-code', title='القانون الجنائي', shortName='القانون الجنائي', articleLabel='الفصل', sortOrder=7, file='03-penal-code.json'),
    'التحفيظ': dict(id='land-registration-dahir', title='ظهير التحفيظ العقاري', shortName='التحفيظ العقاري', articleLabel='الفصل', sortOrder=8, file='04-land-registration-dahir.json'),
    'alainiya': dict(id='real-rights-code', title='مدونة الحقوق العينية', shortName='مدونة الحقوق العينية', articleLabel='المادة', sortOrder=9, file='05-real-rights-code.json'),
}

# كلمات منفردة تشوّهت بقلب (لا) إلى (ال) أثناء استخراج PDF. استبدال بالمطابقة التامة للكلمة فقط.
EXACT = {'ال': 'لا', 'إال': 'إلا', 'أال': 'ألا', 'خالل': 'خلال', 'خالف': 'خلاف', 'عالوة': 'علاوة', 'أعاله': 'أعلاه',
         'أوال': 'أولا', 'باطال': 'باطلا', 'مسؤوال': 'مسؤولا', 'هؤالء': 'هؤلاء', 'آالف': 'آلاف', 'استغالل': 'استغلال',
         'ثالث': 'ثلاث', 'ثالثة': 'ثلاثة', 'ثالثين': 'ثلاثين', 'ثالثون': 'ثلاثون'}
PREFIXES = ['', 'و', 'ف', 'ب', 'ك', 'وب', 'فب']
KEEP = {'ألحق', 'ألحقت', 'ألزم', 'ألزمت', 'ألقى', 'ألغى', 'ألغيت', 'إلحاق', 'إلزام', 'إلغاء', 'ألفاظ', 'ألقاب', 'ألبسة', 'ألوان', 'إلهام', 'ألمانيا'}
LIST_START = re.compile(r'^\s*(?:[0-9٠-٩]+\s*[-–.)°ـ]|\(\s*[0-9٠-٩أ-ي]{1,3}\s*\)|[أ-ي]\s*[-–.)ـ]|[-•*–]\s)')
SENT_END = (':', '؛', '.', '؟', '!', '…', ';')
TOKEN = re.compile('[' + AR + ']+')

changes = collections.Counter()

def build_hamza_map(corpus_tokens):
    """أل…/إل… التي هي في الأصل لأ…/لإ… : نقبلها فقط إذا كان جذعها شائعاً في النصوص (>=10) ولا يحوي (ال) داخلياً."""
    cnt = collections.Counter(corpus_tokens)
    m = {}
    for t in cnt:
        for pre, stem_pre, fix in (('أل', 'أ', 'لأ'), ('إل', 'إ', 'لإ')):
            if t.startswith(pre) and len(t) >= 5 and t not in KEEP:
                stem = stem_pre + t[2:]
                if cnt.get(stem, 0) >= 10 and 'ال' not in stem[1:]:
                    m[t] = fix + t[2:]
    return m

def fix_token(tok, hamza):
    for p in PREFIXES:
        if p and not tok.startswith(p): continue
        core = tok[len(p):]
        if core in EXACT:
            return p + EXACT[core]
        if core in hamza:
            return p + hamza[core]
    return tok

def fix_orthography(text, hamza):
    # (التي/الذي/الذين/اللتين) المقطوعة بمسافة: «ال تي» -> «التي»
    text = re.sub(r'(?<![' + AR + r'])ال[ \t]+(تي|ذي|ذين|تين)(?![' + AR + '])', lambda m: 'ال' + m.group(1), text)
    # تراكيب مستحيلة إملائياً ناتجة عن قلب (لا): «اإل»=«الإ» «األ»=«الأ» «اآل»=«الآ» «اال»=«الا»
    for a, b in (('اإل', 'الإ'), ('األ', 'الأ'), ('اآل', 'الآ'), ('اال', 'الا')):
        n = text.count(a)
        if n: changes[a + ' -> ' + b] += n; text = text.replace(a, b)
    def rep(m):
        t = m.group(0); f = fix_token(t, hamza)
        if f != t: changes[t + ' -> ' + f] += 1
        return f
    return TOKEN.sub(rep, text)

FRAG = re.compile(r'(?<![' + AR + r'0-9.])([' + AR + r'])\.[ \t]+(?=[' + AR + '])')

def join_wrapped(text):
    text = text.replace('\r\n', '\n').replace('\r', '\n')
    n = len(FRAG.findall(text))
    if n: changes['حرف منفرد + نقطة شاردة داخل كلمة (مثل «ا. لحصة»=«الحصة»، «أ. و»=«أو») -> دمجه مع الكلمة'] += n
    text = FRAG.sub(r'\1', text)
    lines = [l.strip() for l in text.replace('\r\n', '\n').replace('\r', '\n').split('\n')]
    out = []
    for l in lines:
        if not out or not l or not out[-1]:
            out.append(l); continue
        if out[-1].endswith(SENT_END) or LIST_START.match(l):
            out.append(l)
        else:
            out[-1] = out[-1] + ' ' + l
    return re.sub(r'\n{3,}', '\n\n', '\n'.join(out)).strip()

def main(src, dst, report):
    os.makedirs(dst, exist_ok=True)
    packs = []
    for f in sorted(glob.glob(os.path.join(src, '*.json'))):
        spec = next((v for k, v in OUT_SPEC.items() if k in os.path.basename(f)), None)
        if not spec: print('تخطي (غير معروف):', f); continue
        packs.append((f, spec, json.load(open(f, encoding='utf-8-sig'))))
    corpus = [t for _, _, d in packs for a in d['articles'] for t in TOKEN.findall(a['text'])]
    hamza = build_hamza_map(corpus)
    lines = ['تقرير تنظيف الحزم', '=' * 40, 'كلمات (أل/إل) المصحَّحة تلقائياً: ' + '، '.join(sorted(hamza)), '']
    for f, spec, d in packs:
        before = changes.copy(); changes.clear()
        law = dict(d['law']); art_label = spec['articleLabel']
        law.update(id=spec['id'], title=spec['title'], shortName=spec['shortName'], articleLabel=art_label, sortOrder=spec['sortOrder'])
        law.setdefault('source', ''); law.setdefault('lastVerified', ''); law['isSample'] = False
        arts = []
        for a in d['articles']:
            t = join_wrapped(fix_orthography(a['text'], hamza))
            if not t: raise SystemExit('مادة فارغة بعد التنظيف: ' + str(a.get('n')))
            arts.append({'n': str(a['n']).strip(), 'heading': a.get('heading', ''), 'text': t})
        out = {'schema': 1, 'law': law, 'articles': arts}
        json.dump(out, open(os.path.join(dst, spec['file']), 'w', encoding='utf-8'), ensure_ascii=False, indent=1)
        lines.append(f"{spec['title']}  ({len(arts)} مادة)  <- {os.path.basename(f)}")
        for k, v in changes.most_common(): lines.append(f'   {v:5d}  {k}')
        lines.append('')
        changes.clear()
    open(report, 'w', encoding='utf-8').write('\n'.join(lines))
    print('\n'.join(lines[:3])); print('تم. التقرير:', report)

if __name__ == '__main__':
    main(*sys.argv[1:4])
