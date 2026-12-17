#!/usr/bin/env python3
"""Extends assets/iraqi_normalizer_master.json so voice commands understand the main Arab
dialects (Gulf, Levantine, Egyptian, Maghrebi) and Modern Standard Arabic, and adds intents
for Wamid's own features (prayer times, Qibla, Hijri date, player, widgets, store, dhikr).

Approach: the catalog's patterns stay Iraqi; dialect words are folded onto their Iraqi
equivalents by token rules, which run on both the patterns and the spoken query, so one
pattern serves every dialect. Idempotent: re-running replaces what it added.
Run from the repo root:  python3 tools/voice/add_dialects.py
"""
import json
import os

PATH = os.path.join(os.path.dirname(__file__), "..", "..", "app", "src", "main", "assets", "iraqi_normalizer_master.json")
TAG = "dialect_"

# Whole-word boundaries that work for Arabic (\b in Java regex is ASCII-only).
UNICODE = {"أ": "ا", "إ": "ا", "آ": "ا", "ٱ": "ا", "ى": "ي", "ة": "ه", "ؤ": "و", "ئ": "ي"}


def fold(text):
    for a, b in UNICODE.items():
        text = text.replace(a, b)
    return "".join(c for c in text if not ("\u064B" <= c <= "\u0652" or c == "\u0640"))


def word(alts):
    # The catalog's unicode_map runs before token rules, so match the folded spelling.
    alts = sorted({fold(a) for a in alts}, key=len, reverse=True)
    return "(?<![^\\s])(" + "|".join(alts) + ")(?![^\\s])"

# (id, words, iraqi replacement, priority). Priorities above the existing rules (<=10)
# so dialect words are folded before the catalog's own rules see them.
FOLDS = [
    ("tashkeel", None, "", 100),
    ("please", ["لو سمحت", "لو سمحتي", "لو سمحتو", "من فضلك", "من فضلكم", "الله يخليك", "الله يخليكم", "الله يرضى عليك", "الله يعافيك", "بعد اذنك", "اذا ممكن", "اذا سمحت"], "", 45),
    ("want_run", ["اشغل", "نشغل", "تشغل", "اشعل", "نشعل", "تشعل", "يشغل"], "شغل", 41),
    ("want_open", ["نفتح", "تفتح", "يفتح", "نحل", "تحل"], "افتح", 41),
    ("want_raise", ["ترفع", "نرفع", "اعلي", "تعلي"], "ارفع", 41),
    ("want_off", ["تطفي", "نطفي", "اطفّي", "تسكر", "تقفل", "نقفل"], "طفي", 41),
    ("want_do", ["تسوي", "نسوي", "اسوي", "تعمل", "نعمل", "تدير", "ندير"], "سوي", 41),
    ("want_lower", ["توطي", "نوطي", "تنزل", "تخفض"], "وطي", 41),
    ("what", ["شو", "ايش", "إيش", "وش", "واش", "اشنو", "شنهو", "شنهي", "شنهو", "ايشو"], "شنو", 40),
    ("how", ["كيف", "ازاي", "إزاي", "كيفاش", "كيفن"], "شلون", 40),
    ("how_much", ["قديش", "قداش", "شحال", "كام", "قدّيش", "اديش"], "شكد", 40),
    ("when", ["متى", "امتى", "إمتى", "ايمتى", "إيمتى", "وقتاش", "وقتيش", "وينتا", "امتين", "متين"], "شوكت", 40),
    ("where", ["فين", "وينه", "فينه", "وينو"], "وين", 40),
    ("tomorrow", ["بكره", "بكرة", "بكرا", "غدا", "غدوه", "غدوة", "باكر"], "باجر", 40),
    ("now", ["دحين", "الحين", "ذحين", "دلحين", "دلوقتي", "دلوقت", "هلق", "هلأ", "هلاء", "توا", "دابا", "دركا", "هالحين"], "الآن", 40),
    ("give_me", ["هاتلي", "عطني", "عطيني", "اعطني", "اعطيني", "جبلي", "جيبيلي", "هاتيلي"], "جيبلي", 40),
    ("bring", ["هات"], "جيب", 40),
    ("run_me", ["شغلي", "شغليلي", "شغّلي", "شعللي", "شعلي", "شغليلنا", "شغلنا"], "شغللي", 40),
    ("run", ["شعل", "دوّر", "شغّل"], "شغل", 39),
    ("open_me", ["افتحيلي", "فتحلي", "فتحيلي", "حللي", "افتحلنا"], "افتحلي", 40),
    ("open", ["حل", "فتح", "إفتح"], "افتح", 39),
    ("do_me", ["اعملي", "اعمللي", "ديرلي", "سولي", "اعملّي", "سوّيلي"], "سويلي", 40),
    ("do", ["اعمل", "إعمل", "دير", "سو", "سوّي"], "سوي", 39),
    ("send_me", ["ابعتلي", "ابعثلي", "صيفطلي", "بعتلي", "بعتلّي"], "دزلي", 40),
    ("send", ["ابعت", "ابعث", "صيفط", "بعت", "إبعت"], "دز", 39),
    ("off", ["اطفي", "اطفى", "طفّي", "طفيلي", "اقفل", "قفل", "سكّر", "طفّيلي", "طفي"], "طفي", 38),
    ("lower", ["هبط", "خفض", "خفف", "وطّي", "قصّر", "نقّص"], "وطي", 38),
    ("raise", ["كبر", "كبّر", "علّي", "زوّد", "طلّع"], "ارفع", 38),
    ("stop", ["بطل", "بطّل", "اوقف", "وقّف", "حبس", "حبّس"], "وقف", 38),
    ("continue", ["كمّل", "تابع", "كملي", "كمّلي"], "كمل", 38),
    ("show_me", ["وريني", "ورّيني", "فرجيني", "ورجيني", "بيّنلي", "بينلي", "شوفيلي"], "شوفلي", 38),
    ("search", ["فتش", "فتّش", "قلب", "دوّر"], "دور", 37),
    ("phone", ["جوال", "الجوال", "تلفون", "التلفون", "تليفون", "التليفون", "الهاتف", "هاتف", "التيليفون"], "الموبايل", 37),
    ("prayer", ["صلاه", "الصلا", "صلا"], "الصلاه", 36),
    ("adhan", ["اذان", "آذان", "الآذان", "الاذان", "أذان", "الأذان"], "الاذان", 36),
    ("next", ["الجايه", "الجاي", "القادمه", "القادم", "الجايّه", "الياية", "اللي جايه", "الجّاية"], "الجايه", 36),
]

# Single-token "I want / please" words of each dialect, dropped before matching (the
# catalog already drops the Iraqi ones: اريد، ممكن، خلي ...).
FILLERS = [
    "ابي", "ابغى", "ابغا", "ابغي", "نبي", "نبغى", "ودي", "بدي", "بدّي", "بدنا", "عايز", "عاوز", "عايزه", "عاوزه",
    "بغيت", "حاب", "حابب", "بليز", "رجاءا", "رجاءً", "فضلك", "فضلكم", "سمحت", "يرحم", "والديك", "عافاك", "يعطيك",
    "العافيه", "لوسمحت", "اعرف", "نعرف", "تعرف", "تقولي", "تقوللي", "قولي", "ياريت", "ريت", "حبيبي", "اخوي", "يا",
]

NEW_INTENTS = [
    ("WAMID_PRAYER_TIMES", "app", "مواقيت الصلاة", [
        "اوقات الصلاه", "مواقيت الصلاه", "وقت الصلاه", "شوكت الصلاه", "شوكت الاذان", "وقت الاذان",
        "اوقات الصلاه اليوم", "مواقيت الصلاه اليوم", "شنو اوقات الصلاه", "جيبلي اوقات الصلاه", "افتح اوقات الصلاه",
    ]),
    ("WAMID_NEXT_PRAYER", "app", "الصلاة القادمة", [
        "الصلاه الجايه", "شنو الصلاه الجايه", "شوكت الصلاه الجايه", "الاذان الجايه", "شكد باقي للاذان", "شكد باقي على الاذان",
        "شكد باقي للصلاه", "شكد باقي على الصلاه", "كم باقي للاذان", "كم باقي على الاذان", "كم باقي على الصلاه", "باقي شكد للاذان",
    ]),
    ("WAMID_QIBLA", "app", "اتجاه القبلة", [
        "القبله", "وين القبله", "اتجاه القبله", "افتح القبله", "بوصله القبله", "حدد القبله", "حددلي القبله", "جهه القبله",
        "شوفلي القبله", "اتجاه الكعبه", "وين الكعبه",
    ]),
    ("WAMID_HIJRI_DATE", "app", "التاريخ الهجري", [
        "التاريخ الهجري", "شنو التاريخ الهجري", "كم التاريخ الهجري", "اليوم كم هجري", "تاريخ اليوم هجري", "شكد التاريخ الهجري",
        "الهجري", "شهر هجري", "شنو الشهر الهجري",
    ]),
    ("WAMID_OPEN_PLAYER", "app", "المشغّل", [
        "افتح المشغل", "شغل المشغل", "افتح مشغل الصوت", "افتح مشغل الفيديو", "مشغل الوسائط", "افتح مشغل الوسائط",
        "افتح المشغل الصوتي", "شغل فيديو من الموبايل", "شغل صوت من الموبايل",
    ]),
    ("WAMID_OPEN_WIDGETS", "app", "مكتبة الودجتات", [
        "افتح الودجتات", "افتح الويدجت", "افتح الويدجتات", "افتح الودجت", "ضيف ودجت", "ضيف ويدجت", "سوي ودجت", "اضف ودجت",
        "مكتبه الودجتات", "افتح الادوات", "الودجتات", "الويدجتات",
    ]),
    ("WAMID_OPEN_STORE", "app", "متجر الاختصارات", [
        "افتح المتجر", "متجر الاختصارات", "افتح متجر الاختصارات", "المتجر", "اختصارات جاهزه", "جيبلي اختصارات",
    ]),
    ("WAMID_DHIKR", "app", "ذكر اليوم", [
        "ذكر اليوم", "جيبلي ذكر", "ذكرني بذكر", "قوللي ذكر", "اذكار", "الاذكار", "ذكر", "دعاء اليوم", "جيبلي دعاء",
    ]),
]


EXTRA_PATTERNS = {
    "GET_CURRENT_WEATHER": ["شنو الطقس", "شلون الجو", "الطقس اليوم", "الجو اليوم", "شنو الجو", "حاله الطقس"],
    "GET_WEATHER_FORECAST": ["شلون الجو باجر", "الجو باجر", "الطقس باجر", "شنو الطقس باجر"],
    "GET_CURRENT_TIME": ["شكد الساعه", "الساعه شكد", "كم الساعه", "الساعه كم"],
    "GET_BATTERY_LEVEL": ["البطاريه شكد", "شكد البطاريه", "نسبه البطاريه"],
}


def main():
    with open(PATH, encoding="utf-8") as f:
        data = json.load(f)
    norm = data["normalization"]
    norm["token_rules"] = [r for r in norm["token_rules"] if not r.get("id", "").startswith(TAG)]
    for rid, words, repl, prio in FOLDS:
        if words is None:
            pattern = "[\u064B-\u0652\u0640]"
        else:
            pattern = word(words)
        norm["token_rules"].append({
            "id": TAG + rid, "pattern": pattern, "replacement": repl, "priority": prio,
            "notes": "Dialect fold (Gulf/Levantine/Egyptian/Maghrebi/MSA -> Iraqi pattern form), tools/voice/add_dialects.py",
        })
    added_fillers = norm.setdefault("dialect_fillers_added", [])
    norm["fillers"] = [f for f in norm["fillers"] if f not in added_fillers]
    new_f = [f for f in FILLERS if f not in norm["fillers"]]
    norm["fillers"] += new_f
    norm["dialect_fillers_added"] = new_f

    catalog = [i for i in data["intent_catalog"] if not i["id"].startswith("WAMID_")]
    for intent in catalog:
        added = intent.pop("dialect_patterns_added", [])
        intent["patterns"] = [p for p in intent["patterns"] if p not in added]
        extra = [p for p in EXTRA_PATTERNS.get(intent["id"], []) if p not in intent["patterns"]]
        if extra:
            intent["patterns"] += extra
            intent["dialect_patterns_added"] = extra
    for iid, cat, name, patterns in NEW_INTENTS:
        catalog.append({
            "id": iid, "category": cat, "name_ar": name, "canonical": patterns[0], "patterns": patterns,
            "entities": {"required": [], "optional": []}, "priority": 3, "safety": "none",
        })
    data["intent_catalog"] = catalog
    with open(PATH, "w", encoding="utf-8") as f:
        json.dump(data, f, ensure_ascii=False, indent=1)
        f.write("\n")
    print(len(norm["token_rules"]), "rules,", len(norm["fillers"]), "fillers,", len(catalog), "intents")


if __name__ == "__main__":
    main()
