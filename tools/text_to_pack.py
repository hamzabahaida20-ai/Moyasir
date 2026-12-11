#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""
يحوّل نصاً قانونياً عادياً (.txt) إلى «حزمة قانون» JSON يستوردها التطبيق.

الاستعمال:
  python3 text_to_pack.py family-code.txt --id family-code --title "مدونة الأسرة" --label "المادة" \
      --source "الجريدة الرسمية عدد ..." --last-verified 2026-12-01 --out family-code.json

  python3 text_to_pack.py --check family-code.json     # فحص حزمة جاهزة (فجوات الترقيم، تكرار، مواد قصيرة)

نصيحة: انسخ النص من النسخة الرسمية (الأمانة العامة للحكومة sgg.gov.ma أو البوابة الوطنية للمعلومة القانونية
/ بوابة وزارة العدل justice.gov.ma). إن كان الملف PDF فحوّله أولاً بـ:  pdftotext -layout file.pdf file.txt
ثم راجع تقرير الفحص الذي يطبعه السكربت؛ لا يستورد التطبيق شيئاً دون تحققك أنت من المطابقة للنص الرسمي.
"""
import argparse
import json
import re
import sys

AR_DIGITS = str.maketrans("٠١٢٣٤٥٦٧٨٩۰۱۲۳۴۵۶۷۸۹", "01234567890123456789")
ORDINAL_WORDS = {"الأولى": "1", "الاولى": "1", "الأول": "1", "الاول": "1"}
SUFFIXES = ("مكرر", "مكررة", "ثانيا", "ثانياً", "ثالثا", "ثالثاً", "رابعا", "رابعاً", "خامسا", "خامساً",
            "سادسا", "سادساً", "سابعا", "سابعاً", "ثامنا", "ثامناً", "تاسعا", "تاسعاً", "عاشرا", "عاشراً")

# مستويات العناوين (الأصغر = الأعلى)
HEADING_LEVELS = {"الكتاب": 1, "الجزء": 1, "القسم": 2, "الباب": 3, "الفرع": 4, "الفصل": 4, "المبحث": 5, "الفقرة": 6, "التصدير": 1, "الديباجة": 1}


def build_article_re(label):
    num = r"(?:[0-9٠-٩۰-۹]+|الأولى|الاولى|الأول|الاول)"
    suf = r"(?:\s*(?:" + "|".join(SUFFIXES) + r"))?"
    dash = r"(?:\s*[-–]\s*[0-9٠-٩۰-۹]+)?"
    return re.compile(r"^\s*(?:" + re.escape(label) + r")\s+(" + num + suf + dash + r")\s*[:：\-–.)]?\s*(.*)$")


def build_heading_re(label):
    words = [w for w in HEADING_LEVELS if w != label]
    return re.compile(r"^\s*(" + "|".join(words) + r")(?:\s+[^\s].*)?$")


def norm_number(raw):
    raw = raw.strip()
    for k, v in ORDINAL_WORDS.items():
        if raw == k:
            return v
    return re.sub(r"\s+", " ", raw)


def parse(text, label, drop_re):
    art_re = build_article_re(label)
    head_re = build_heading_re(label)
    articles = []
    cur = None
    stack = {}
    pending_title = False
    for line in text.splitlines():
        s = line.strip()
        if not s:
            continue
        if re.fullmatch(r"[0-9٠-٩\s\-–]+", s):  # أرقام صفحات
            continue
        if drop_re and drop_re.search(s):
            continue
        m = art_re.match(s)
        if m:
            if cur:
                articles.append(cur)
            cur = {"n": norm_number(m.group(1)), "heading": " › ".join(stack[k] for k in sorted(stack)), "lines": []}
            if m.group(2).strip():
                cur["lines"].append(m.group(2).strip())
            pending_title = False
            continue
        h = head_re.match(s)
        if h and len(s) < 90:
            level = HEADING_LEVELS[h.group(1)]
            for k in [k for k in stack if k >= level]:
                del stack[k]
            stack[level] = s
            pending_title = True
            if cur:
                articles.append(cur)
                cur = None
            continue
        if pending_title and len(s) < 70 and not s.endswith((".", ":", "؛")) and level_key(stack):
            k = level_key(stack)
            stack[k] = stack[k] + " — " + s
            pending_title = False
            continue
        pending_title = False
        if cur is not None:
            cur["lines"].append(s)
    if cur:
        articles.append(cur)
    out = []
    for a in articles:
        body = re.sub(r"\s+", " ", " ".join(a["lines"])).strip()
        if body:
            out.append({"n": a["n"], "heading": a["heading"], "text": body})
    return out


def level_key(stack):
    return max(stack) if stack else None


def check(articles):
    problems = []
    seen = {}
    last_num = None
    for i, a in enumerate(articles):
        key = a["n"].translate(AR_DIGITS)
        if key in seen:
            problems.append(f"رقم مكرر: {a['n']} (الموضع {seen[key] + 1} والموضع {i + 1})")
        seen[key] = i
        m = re.match(r"^(\d+)$", key)
        if m:
            n = int(m.group(1))
            if last_num is not None and n != last_num + 1:
                problems.append(f"قفزة في الترقيم: بعد {last_num} جاء {n} (الموضع {i + 1})")
            last_num = n
        if len(a["text"].split()) < 4:
            problems.append(f"نص قصير جداً في {a['n']}: «{a['text'][:40]}» (قد يكون ملغى أو خطأ في الاستخراج)")
    return problems


def main():
    ap = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    ap.add_argument("input", nargs="?")
    ap.add_argument("--check", help="فحص حزمة JSON جاهزة")
    ap.add_argument("--id")
    ap.add_argument("--title")
    ap.add_argument("--short")
    ap.add_argument("--label", default="المادة", help="المادة أو الفصل")
    ap.add_argument("--official-number", default="")
    ap.add_argument("--issue-date", default="")
    ap.add_argument("--publication-date", default="")
    ap.add_argument("--effective-date", default="")
    ap.add_argument("--amendments", default="")
    ap.add_argument("--source", default="")
    ap.add_argument("--source-url", default="")
    ap.add_argument("--last-verified", default="")
    ap.add_argument("--version", default="")
    ap.add_argument("--drop-regex", default="", help="سطور تُحذف (ترويسات الصفحات مثلاً)")
    ap.add_argument("--out")
    a = ap.parse_args()

    if a.check:
        pack = json.load(open(a.check, encoding="utf-8"))
        problems = check(pack["articles"])
        print(f"عدد المواد: {len(pack['articles'])}")
        print("\n".join(problems) if problems else "لا مشاكل ظاهرة في الترقيم.")
        return 1 if problems else 0

    if not (a.input and a.id and a.title and a.out):
        ap.error("المطلوب: input و --id و --title و --out")
    text = open(a.input, encoding="utf-8").read()
    drop = re.compile(a.drop_regex) if a.drop_regex else None
    articles = parse(text, a.label, drop)
    if not articles:
        print("لم يُعثر على أي مادة. تحقق من --label ومن شكل النص.", file=sys.stderr)
        return 2
    pack = {
        "schema": 1,
        "law": {
            "id": a.id, "title": a.title, "shortName": a.short or a.title, "articleLabel": a.label,
            "officialNumber": a.official_number, "issueDate": a.issue_date, "publicationDate": a.publication_date,
            "effectiveDate": a.effective_date, "amendments": a.amendments, "source": a.source,
            "sourceUrl": a.source_url, "lastVerified": a.last_verified, "version": a.version, "isSample": False,
        },
        "articles": articles,
    }
    with open(a.out, "w", encoding="utf-8") as f:
        json.dump(pack, f, ensure_ascii=False, indent=1)
    problems = check(articles)
    print(f"تم إنشاء {a.out}: {len(articles)} مادة.")
    if problems:
        print("\nتنبيهات للمراجعة اليدوية (قارنها بالنص الرسمي):")
        print("\n".join(" - " + p for p in problems[:60]))
        if len(problems) > 60:
            print(f" ... و{len(problems) - 60} تنبيهاً آخر")
    return 0


if __name__ == "__main__":
    sys.exit(main())
