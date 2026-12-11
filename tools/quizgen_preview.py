#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""نموذج مطابق لمنطق مولّد الأسئلة في التطبيق (app/.../quiz/QuizGenerator.kt) لفحص جودة الأسئلة على ملفات القوانين.
الاستعمال:  python3 tools/quizgen_preview.py app/src/main/assets/laws/04-labor-code.json [عدد الأسئلة] [seed]"""
import json, re, random, sys

AR = '\u0621-\u064A'
def norm(s):
    s = re.sub('[\u064B-\u065F\u0640\u0670]', '', s)
    s = s.replace('أ', 'ا').replace('إ', 'ا').replace('آ', 'ا').replace('ى', 'ي').replace('ة', 'ه')
    return re.sub(r'\s+', ' ', s).strip()

# ---------------- استخراج الجمل (حقائق قانونية) ----------------
LIST_START = re.compile(r'^([0-9٠-٩]{1,3}\s*[-–.)ـ]|[أ-ي]\s*[-–.)ـ]|\()')
BLOCK = ['المادة', 'الفصل', 'المواد', 'الفصول', 'السابق', 'السالف', 'أعلاه', 'أدناه', 'المذكور', 'المشار', 'الفقرة', 'البند', 'ملغى', 'ملغاة', 'الأولى', 'الثانية', 'الثالثة', 'بعده', 'بعدها']
def sentences(number, text):
    out = []
    units = re.split(r'(?<=[.؟!])\s+|\n+', text)
    for idx, u in enumerate(units):
        u = u.strip()
        u = re.sub(r'^[-•*]+\s*', '', u) if False else u
        if not u or LIST_START.match(u) or u[0] in '-•*%' or u.endswith(':') or u.endswith('،'): continue
        if re.search(r'\d{4}|رقم|\d+\s*-\s*\d+', u): continue
        if any(b in u for b in BLOCK): continue
        u = u.rstrip('.؛،; ').strip()
        if re.match(r'^و[' + AR + ']', u) and not u.startswith('وفق'): u = u[1:]
        if not (35 <= len(u) <= 210) or len(u.split()) < 5: continue
        if re.match(r'^(غير أن|إلا أن|لكن|كما|ثم|أما|ومع|فإن|فإذا|فلا|فيجب|فعلى|فقد|فلم|فيكون|فتكون|هذا|هذه|ذلك|تلك|هو |هي |أولا|ثانيا|ثالثا|رابعا|خامسا|مع ذلك|على العكس|كذلك|وكذلك|حينئذ|وإلا|بيد أن|عدا|أيضا)', u) or ' - ' in u: continue
        if u.split()[-1] in ('من','في','على','إلى','أو','و','عن','كل','أن','التي','الذي','بين','مع','لدى','عند','ذات','ذي'): continue
        out.append({'id': f'{number}#{idx}', 'art': number, 'text': u})
    return out

# ---------------- الأعداد ----------------
NUMS = {'واحد':1,'واحده':1,'اثنان':2,'اثنين':2,'اثنا':2,'اثني':2,'اثنتان':2,'اثنتين':2,'اثنتا':2,'اثنتي':2,'ثلاث':3,'ثلاثه':3,'اربع':4,'اربعه':4,'خمس':5,'خمسه':5,'ست':6,'سته':6,'سبع':7,'سبعه':7,'ثماني':8,'ثمان':8,'ثمانيه':8,'تسع':9,'تسعه':9,'عشر':10,'عشره':10,'عشرين':20,'عشرون':20,'ثلاثين':30,'ثلاثون':30,'اربعين':40,'اربعون':40,'خمسين':50,'خمسون':50,'ستين':60,'ستون':60,'سبعين':70,'سبعون':70,'ثمانين':80,'ثمانون':80,'تسعين':90,'تسعون':90,'مايه':100,'ميه':100,'مايتي':200,'مايتا':200}
UNITS = {'يوم':'d','يوما':'d','ايام':'d','شهر':'m','شهرا':'m','اشهر':'m','شهور':'m','سنه':'y','سنوات':'y','ساعه':'h','ساعات':'h','اسبوع':'w','اسابيع':'w','درهم':'c','دراهم':'c'}
CAND = {'d':[3,5,8,10,15,20,30,45,60,90],'m':[1,2,3,4,6,12],'y':[1,2,3,4,5,10,15,20],'h':[8,12,24,48,72],'w':[1,2,3,4],'c':[100,500,1000,5000,10000,20000,50000]}
TOK = re.compile(r'[' + AR + r']+|\(\d+\)|\d+')
FORMS = {'d':('يوما','أيام','يوم','يومان'),'m':('شهرا','أشهر','شهر','شهران'),'y':('سنة','سنوات','سنة','سنتان'),'h':('ساعة','ساعات','ساعة','ساعتان'),'w':('أسبوعا','أسابيع','أسبوع','أسبوعان'),'c':('درهما','دراهم','درهم','درهمان')}
def fmt(v, kind):
    acc, pl, sg, du = FORMS[kind]
    if v == 1: return sg + ' واحد' if kind != 'y' else 'سنة واحدة'
    if v == 2: return du
    if 3 <= v <= 10: return f'{v} {pl}'
    return f'{v} {acc}'
def numeric_spec(text):
    found = _numeric_all(text)
    return found[0] if len(found) == 1 else None
def _numeric_all(text):
    res = []
    toks = [(m.group(), m.start(), m.end()) for m in TOK.finditer(text)]
    for i, (t, s, e) in enumerate(toks):
        u = UNITS.get(norm(t))
        if not u or i == 0: continue
        j = i - 1
        t0, s0, e0 = toks[j]
        val = None; start = s0
        if re.fullmatch(r'\(\d+\)', t0) or re.fullmatch(r'\d+', t0):
            val = int(re.sub(r'\D', '', t0))
            k = j - 1
            while k >= 0 and k >= j - 2 and norm(toks[k][0]) in NUMS: start = toks[k][1]; k -= 1
        elif norm(t0) in NUMS:
            v = NUMS[norm(t0)]; start = s0
            if j >= 1 and norm(toks[j][0]) in ('عشر', 'عشره') and norm(toks[j-1][0]) in NUMS and 1 <= NUMS[norm(toks[j-1][0])] <= 9:
                v = 10 + NUMS[norm(toks[j-1][0])]; start = toks[j-1][1]
            val = v
        if val is None or val <= 0: continue
        if start < 10: continue
        phrase = text[start:e]
        res.append({'phrase': phrase, 'value': val, 'unit': t, 'ukind': u})
    return res

# ---------------- الجهات ----------------
ACTOR_GROUPS = [
 ['المحكمة الابتدائية','محكمة الاستئناف','محكمة النقض','المحكمة الإدارية','المحكمة التجارية'],
 ['رئيس المحكمة','الرئيس الأول','قاضي التنفيذ','قاضي التحقيق','النيابة العامة','وكيل الملك','الوكيل العام للملك','القاضي المقرر'],
 ['النقيب','مجلس الهيئة','الجمعية العامة','الموثق','العدل','كاتب الضبط','المحافظ على الأملاك العقارية'],
 ['المشغل','الأجير'],['الدائن','المدين'],['الزوج','الزوجة'],['المؤمن له','المؤمن'],
]
def actor_spec(text):
    nt = text
    hits = []
    for gi, g in enumerate(ACTOR_GROUPS):
        for a in sorted(g, key=len, reverse=True):
            for m in re.finditer(r'(?<![' + AR + '])' + re.escape(a) + r'(?![' + AR + '])', nt):
                hits.append((m.start(), m.end(), a, gi))
    # إزالة المتداخل: نحتفظ بالأطول
    hits.sort(key=lambda h: (h[0], -(h[1]-h[0])))
    res = []
    for h in hits:
        if any(not (h[1] <= r[0] or h[0] >= r[1]) for r in res): return None
        res.append(h)
    if len(res) != 1: return None
    s, e, a, gi = res[0]
    after = nt[e:e + 14]
    if re.match(r'\s+(الابتدائية|الإدارية|التجارية|الاستئنافية|الدستورية|الاجتماعية)', after) or s < 8: return None
    return {'phrase': a, 'span': (s, e), 'group': gi}

# ---------------- التعديلات (عبارات خاطئة) ----------------
DEONTIC = ['يجوز','يمكن','يحق','يجب','يتعين','يلزم','تقبل','يقبل','تسري','يسري','يترتب','يعتبر','تعتبر','يعتد','ينتج','تنتج','يؤثر','تؤثر','يستحق','تستحق','يسقط','تسقط','ينقضي','تنقضي','يبطل','تبطل','يجبر','تلزم','يلتزم','يمنع']
ANTONYM = [('قبل','بعد'),('الأقل','الأكثر'),('أقل','أكثر'),('أقصى','أدنى'),('المطلقة','النسبية')]
def w(word): return r'(?<![' + AR + '])' + re.escape(word) + r'(?![' + AR + '])'
def p_deontic(t, rnd):
    if 'إلا' in t or 'ما لم' in t or 'غير أن' in t: return None
    if len(re.findall(r'(?<![' + AR + r'])ولا(?![' + AR + r'])|(?<![' + AR + r'])لا(?![' + AR + '])', t)) > 1: return None
    opts = []
    for v in DEONTIC:
        m = re.search(r'(?<![' + AR + r'])لا ' + re.escape(v) + r'(?![' + AR + '])', t)
        if m: opts.append((m.start(), m.end(), v)); continue
        m = re.search(w(v), t)
        if m and not re.search(r'(?<![' + AR + r'])لا\s*$', t[:m.start()]) : opts.append((m.start(), m.end(), 'لا ' + v))
    if not opts: return None
    s, e, rep = rnd.choice(opts)
    return t[:s] + rep + t[e:], 'deontic'
def p_number(t, rnd, spec=None):
    sp = spec or numeric_spec(t)
    if not sp: return None
    ds = [x for x in CAND[sp['ukind']] if x != sp['value']]
    if not ds: return None
    v = rnd.choice(ds)
    return t.replace(sp['phrase'], fmt(v, sp['ukind']), 1), 'number'
def p_actor(t, rnd, spec=None):
    sp = spec or actor_spec(t)
    if not sp: return None
    g = [a for a in ACTOR_GROUPS[sp['group']] if a != sp['phrase']]
    new = rnd.choice(g)
    s, e = sp['span']
    return t[:s] + new + t[e:], 'actor'
def p_anto(t, rnd):
    opts = []
    for a, b in ANTONYM:
        for x, y in ((a, b), (b, a)):
            m = re.search(w(x), t)
            if m: opts.append((m.start(), m.end(), y))
    if not opts: return None
    s, e, y = rnd.choice(opts)
    return t[:s] + y + t[e:], 'anto'

# ---------------- المولّد ----------------
STEMS_POS = ['أي العبارات التالية صحيحة وفق {law}؟','حدّد العبارات الصحيحة مما يلي بحسب {law}:','اختر العبارات التي تتفق مع أحكام {law}:','أي العبارات الآتية تعبّر عن حكم وارد في {law}؟']
STEMS_NEG = ['أي العبارات التالية غير صحيحة وفق {law}؟','حدّد العبارات المخالفة لأحكام {law}:','أي العبارات الآتية لا تتفق مع أحكام {law}؟']
LEAD = ['أكمل العبارة الآتية وفق {law}:','اختر الإجابة التي تُتمّ النص الآتي من {law}:','وفق {law}، أكمل ما يأتي:']

class Gen:
    def __init__(self, law_title, articles):
        self.law = law_title
        self.facts = []
        for a in articles: self.facts += sentences(a['n'], a['text'])
        self.corpus = ' '.join(norm(a['text']) for a in articles)
        for f in self.facts:
            f['num'] = numeric_spec(f['text']); f['act'] = actor_spec(f['text'])
        self.numf = [f for f in self.facts if f['num']]
        self.actf = [f for f in self.facts if f['act']]
    def perturb(self, f, rnd):
        kinds = [lambda: p_deontic(f['text'], rnd), lambda: p_number(f['text'], rnd, f['num']), lambda: p_actor(f['text'], rnd, f['act']), lambda: p_anto(f['text'], rnd)]
        rnd.shuffle(kinds)
        for k in kinds:
            r = k()
            if r and norm(r[0]) not in self.corpus and r[0] != f['text']: return r
        return None
    def truth(self, rnd):
        neg = rnd.random() < 0.3
        t = rnd.choices([0,1,2,3,4], weights=[12,30,28,18,12])[0]
        picked, arts = [], set()
        pool = rnd.sample(self.facts, min(len(self.facts), 40))
        stmts = []
        for f in pool:
            if f['art'] in arts: continue
            want_true = len(stmts) < t
            if want_true: stmts.append({'text': f['text'], 'true': True, 'f': f, 'orig': None})
            else:
                p = self.perturb(f, rnd)
                if not p: continue
                stmts.append({'text': p[0], 'true': False, 'f': f, 'orig': f['text'], 'tag': p[1]})
            arts.add(f['art'])
            if len(stmts) == 4: break
        if len(stmts) < 4 or sum(s['true'] for s in stmts) != t:
            # حاول إعادة الترتيب: يجب أن يكون عدد الصحيح مطابقاً
            return None
        rnd.shuffle(stmts)
        correct = [s for s in stmts if s['true'] != neg]
        stem = rnd.choice(STEMS_NEG if neg else STEMS_POS).format(law=self.law)
        origs = [s['orig'] for s in stmts if s['orig']]
        exp = ('العبارات غير الصحيحة مُعدَّلة عن النص الأصلي، ونصه: ' + '؛ '.join('«%s»' % o for o in origs)) if origs else 'جميع العبارات واردة في النص كما هي.'
        return {'type':'truth','q': stem, 'opts': [s['text'] for s in stmts], 'correct': [i for i, s in enumerate(stmts) if s['true'] != neg], 'exp': exp, 'src': sorted({s['f']['art'] for s in stmts}, key=lambda x: [int(t) if t.isdigit() else 0 for t in re.split(r'\D+', x) if t!=''] or [0]), 'multi': True, 'facts':[s['f']['id'] for s in stmts]}
    def numeric(self, rnd):
        if not self.numf: return None
        f = rnd.choice(self.numf); sp = f['num']
        ds = [x for x in CAND[sp['ukind']] if x != sp['value']]
        ds.sort(key=lambda x: abs(x - sp['value']) + rnd.random() * sp['value'])
        none = rnd.random() < 0.25
        need = 3 if none else 2
        if len(ds) < need: return None
        opts = [fmt(x, sp['ukind']) for x in ds[:need]]
        right = fmt(sp['value'], sp['ukind'])
        if not none: opts.append(right)
        rnd.shuffle(opts)
        stem = rnd.choice(LEAD).format(law=self.law) + '\n«' + f['text'].replace(sp['phrase'], '......', 1) + '»'
        corr = [] if none else [opts.index(right)]
        return {'type':'numeric','q': stem, 'opts': opts, 'correct': corr, 'exp': 'النص: «%s»' % f['text'], 'src': [f['art']], 'multi': False, 'facts':[f['id']]}
    def actor(self, rnd):
        if not self.actf: return None
        f = rnd.choice(self.actf); sp = f['act']
        g = [a for a in ACTOR_GROUPS[sp['group']] if a != sp['phrase']]
        rnd.shuffle(g)
        none = rnd.random() < 0.2
        need = 3 if none else 2
        if len(g) < need: return None
        opts = g[:need] + ([] if none else [sp['phrase']])
        rnd.shuffle(opts)
        s, e = sp['span']
        stem = rnd.choice(LEAD).format(law=self.law) + '\n«' + f['text'][:s] + '......' + f['text'][e:] + '»'
        return {'type':'actor','q': stem, 'opts': opts, 'correct': [] if none else [opts.index(sp['phrase'])], 'exp': 'النص: «%s»' % f['text'], 'src': [f['art']], 'multi': False, 'facts':[f['id']]}
    def make(self, rnd):
        r = rnd.random()
        order = ['truth'] if r < 0.55 else (['numeric', 'actor', 'truth'] if r < 0.8 else ['actor', 'numeric', 'truth'])
        for k in order:
            q = getattr(self, k)(rnd)
            if q: return q
        return None

if __name__ == '__main__':
    path = sys.argv[1]; n = int(sys.argv[2]) if len(sys.argv) > 2 else 8; seed = int(sys.argv[3]) if len(sys.argv) > 3 else 1
    d = json.load(open(path, encoding='utf-8')); rnd = random.Random(seed)
    g = Gen(d['law']['title'], d['articles'])
    print('حقائق:', len(g.facts), '| عددية:', len(g.numf), '| جهات:', len(g.actf))
    made = 0; tries = 0
    while made < n and tries < 500:
        tries += 1; q = g.make(rnd)
        if not q: continue
        made += 1
        print(f"\n[{made}] ({q['type']}{' multi' if q['multi'] else ''}) {q['q']}")
        for i, o in enumerate(q['opts'], 1): print(f"   {i}. {o}" + ('  ✓' if (i-1) in q['correct'] else ''))
        print('   ' + ('✓ جميع الأجوبة خاطئة' if not q['correct'] else ''), '| سند:', q['src'])
