#!/usr/bin/env python3
"""Build the voice-command catalog extension and its utterance corpus.

Reads tools/catalog_extension_data.py and the app's master catalog, then writes
next to the master file (data/iraqi_normalizer/):

    intent_catalog_extension.json          new intents, same schema as the master
                                           intent_catalog, plus entities, emergency
                                           numbers and extra patterns for existing intents
    iraqi_voice_corpus_extension.jsonl     generated Iraqi utterances (same fields as
                                           iraqi_voice_corpus_7708.jsonl)
    extension_{train,validation,test}.json 80/10/10 split per intent
    extension_stats.json                   counts + validation results

Nothing here is wired into the app: the master catalog the app reads
(app/src/main/assets/iraqi_normalizer_master.json) is not modified.

Usage:
    python3 data/iraqi_normalizer/tools/build_catalog_extension.py
"""
import json
import random
import re
import sys
from collections import Counter, defaultdict
from pathlib import Path

HERE = Path(__file__).resolve().parent
OUT = HERE.parent
REPO = OUT.parent.parent
sys.path.insert(0, str(HERE))
from catalog_extension_data import ENTITIES, EXISTING_ADDITIONS, INTENTS  # noqa: E402

MASTER = REPO / "app" / "src" / "main" / "assets" / "iraqi_normalizer_master.json"
EXISTING_CORPUS = OUT / "iraqi_voice_corpus_7708.jsonl"
PER_INTENT = 40
SEED = 20260926

EMERGENCY_NUMBERS = {
    "unified": {"number": "911", "name_ar": "رقم الطوارئ الموحد",
                "note": "استحدثته وزارة الداخلية بقرار مجلس الأمن الوطني رقم 1 لسنة 2024 لتوحيد أرقام الطوارئ"},
    "police": {"number": "104", "name_ar": "الشرطة / النجدة"},
    "ambulance": {"number": "122", "name_ar": "الإسعاف"},
    "civil_defense": {"number": "115", "name_ar": "الدفاع المدني والإطفاء"},
    "sources": [
        "https://pmo.iq/?article=2933",
        "https://alsabaah.iq/108341-.html",
        "https://964media.com/498719/",
        "https://allemergencynum.com/iraq/",
        "https://www.fuel-prices.eu/emergency-numbers/iraq/",
    ],
    "verified_on": "2026-09-26",
}

SAFETY_LEVELS = {
    "none": "ينفّذ مباشرة",
    "confirmation_recommended": "يُفضَّل سؤال المستخدم قبل التنفيذ (اتصال، إرسال رسالة)",
    "confirmation_required": "يجب التأكيد دائماً (تحويل فلوس، حذف بيانات)",
    "emergency_countdown": "اتصال طوارئ: عدّ تنازلي قصير قابل للإلغاء (~5 ثوانٍ) بدل سؤال نعم/لا، "
                           "حتى لا يتعطل نداء حقيقي ولا يُتصل بـ911 بسبب كلمة سُمعت خطأً",
}

POLITE = (["", "لو سمحت ", "بلا زحمة ", "يلا ", "ممكن ", "تكدر ", "عيني "],
          ["", " لو سمحت", " هسه", " بسرعة", " رحمة لوالديك"])
URGENT = (["", "بسرعة ", "دخيلك ", "الحگوني "], ["", " بسرعة", " هسه", " دخيلكم"])
SLOT = re.compile(r"\{(\w+)\}")


LAM_AL = re.compile(r"(^|\s)لال")


def join_lam(text: str) -> str:
    """ل + ال is written لل in Arabic: "منبه ل{prayer}" -> "منبه للفجر", not "لالفجر"."""
    return LAM_AL.sub(r"\1لل", text)


def entity_values(master: dict) -> dict:
    values = {k: list(v.get("values", [])) for k, v in master["entities"].items()}
    for k, v in ENTITIES.items():
        values.setdefault(k, [])
        values[k] += [x for x in v.get("values", []) + v.get("extra_values", []) if x not in values[k]]
    return values


def normalize(text: str, unicode_map: dict) -> str:
    text = "".join(unicode_map.get(c, c) for c in text)
    text = re.sub(r"[؟?!،,.]", " ", text)
    return " ".join(text.split())


def generate(intent: dict, values: dict, rng: random.Random) -> list:
    prefixes, suffixes = URGENT if intent["safety"] == "emergency_countdown" else POLITE
    candidates = []
    attempts = max(6, 2 * PER_INTENT // len(intent["generation_templates"]))
    for tpl in intent["generation_templates"]:
        for _ in range(attempts):
            ents = {s: rng.choice(values[s]) for s in SLOT.findall(tpl)}
            base = join_lam(SLOT.sub(lambda m: ents[m.group(1)], tpl))
            p, s = rng.choice(prefixes), rng.choice(suffixes)
            tags = ["iraqi", "direct" if not (p or s) else "polite"]
            if intent["safety"] == "emergency_countdown":
                tags.append("emergency")
            candidates.append((f"{p}{base}{s}".strip(), ents, tags))
    for pat in intent["patterns"]:
        if not SLOT.search(pat):
            candidates.insert(0, (pat, {}, ["iraqi", "pattern"]))
    seen, out = set(), []
    for text, ents, tags in candidates:
        if text not in seen:
            seen.add(text)
            out.append((text, ents, tags))
    patterns_first = [c for c in out if "pattern" in c[2]]
    rest = [c for c in out if "pattern" not in c[2]]
    rng.shuffle(rest)
    return (patterns_first + rest)[:PER_INTENT]


CATEGORY_AR = {
    "safety": "الطوارئ والكوارث", "calls": "المكالمات والرصيد", "messaging": "الرسائل",
    "email": "البريد الإلكتروني", "productivity": "الملاحظات والقوائم والمهام والتذكيرات",
    "alarms": "المنبهات والوقت والتاريخ", "volume": "الصوت", "phone_modes": "أوضاع الهاتف",
    "display": "الشاشة", "device_info": "حالة الجهاز", "accessibility": "التحكم بالصوت وإمكانية الوصول",
    "apps": "تطبيقات محددة", "finance": "المال والصرف", "religion": "الصلاة والقرآن",
    "info": "الأخبار والطقس", "media": "الوسائط", "maps": "الخرائط والسيارة", "camera": "الكاميرا والصور",
}
SAFETY_AR = {"none": "مباشر", "confirmation_recommended": "تأكيد مُستحسن",
             "confirmation_required": "تأكيد إلزامي", "emergency_countdown": "عدّ تنازلي للطوارئ"}


def write_docs(stats: dict) -> None:
    """Command tables for docs/VOICE_COMMANDS_CATALOG.md, generated so they never drift from the data."""
    doc = REPO / "docs" / "VOICE_COMMANDS_CATALOG.md"
    head = doc.read_text(encoding="utf-8").split("<!-- GENERATED BELOW -->")[0] if doc.exists() else ""
    lines = ["<!-- GENERATED BELOW -->",
             f"\n## الأوامر ({stats['new_intents']} أمراً جديداً، {stats['utterances']} جملة)\n",
             "مولَّد تلقائياً من `data/iraqi_normalizer/tools/catalog_extension_data.py` — لا تعدّله يدوياً.\n"]
    by_cat = defaultdict(list)
    for i in INTENTS:
        by_cat[i["category"]].append(i)
    for cat in CATEGORY_AR:
        if cat not in by_cat:
            continue
        lines += [f"\n### {CATEGORY_AR[cat]} ({len(by_cat[cat])})\n",
                  "| المعرّف | الأمر | أمثلة عراقية | التنفيذ |", "|---|---|---|---|"]
        for i in by_cat[cat]:
            examples = "، ".join(i["patterns"][:3])
            lines.append(f"| `{i['id']}` | {i['name_ar']} | {examples} | {SAFETY_AR[i['safety']]} |")
    lines += ["\n### عبارات إضافية لأوامر موجودة بالتطبيق\n", "| الأمر الموجود | عبارات جديدة |", "|---|---|"]
    for k, v in EXISTING_ADDITIONS.items():
        lines.append(f"| `{k}` | {'، '.join(v)} |")
    doc.write_text(head + "\n".join(lines) + "\n", encoding="utf-8")


def main() -> None:
    master = json.loads(MASTER.read_text(encoding="utf-8"))
    existing_ids = {i["id"] for i in master["intent_catalog"]}
    unicode_map = master["normalization"]["unicode_map"]
    values = entity_values(master)
    problems = []

    ids = Counter(i["id"] for i in INTENTS)
    problems += [f"duplicate intent id {k}" for k, n in ids.items() if n > 1]
    problems += [f"{i['id']} already exists in the master catalog" for i in INTENTS if i["id"] in existing_ids]
    problems += [f"additions for unknown intent {k}" for k in EXISTING_ADDITIONS if k not in existing_ids]
    for i in INTENTS:
        declared = set(i["entities"]["required"] + i["entities"]["optional"])
        for tpl in i["generation_templates"]:
            for slot in SLOT.findall(tpl):
                if slot not in values or not values[slot]:
                    problems.append(f"{i['id']}: no values for entity {{{slot}}}")
                if slot not in declared:
                    problems.append(f"{i['id']}: template uses undeclared entity {{{slot}}}")
    if problems:
        sys.exit("catalog problems:\n  " + "\n  ".join(problems))

    existing_text = {}
    for line in EXISTING_CORPUS.read_text(encoding="utf-8").splitlines():
        rec = json.loads(line)
        existing_text[normalize(rec["text"], unicode_map)] = rec["intent"]

    rng = random.Random(SEED)
    records, collisions, owner = [], [], {}
    for intent in INTENTS:
        for text, ents, tags in generate(intent, values, rng):
            key = normalize(text, unicode_map)
            clash = existing_text.get(key) or owner.get(key)
            if clash and clash != intent["id"]:
                collisions.append({"text": text, "intent": intent["id"], "already_used_by": clash})
                continue
            owner[key] = intent["id"]
            records.append({"id": f"ext_{len(records) + 1:06d}", "text": text, "normalized_text": key,
                            "intent": intent["id"], "entities": ents, "dialect": "iraqi",
                            "generation_tags": sorted(set(tags))})

    by_intent = defaultdict(list)
    for r in records:
        by_intent[r["intent"]].append(r)
    splits = {"train": [], "validation": [], "test": []}
    for recs in by_intent.values():
        recs = recs[:]
        rng.shuffle(recs)
        n_val = n_test = max(1, len(recs) // 10)
        splits["test"] += recs[:n_test]
        splits["validation"] += recs[n_test:n_test + n_val]
        splits["train"] += recs[n_test + n_val:]

    catalog = {
        "schema_version": "3.0.0-extension",
        "name": "iraqi_arabic_voice_command_catalog_extension",
        "language": "ar", "dialect": "iraqi",
        "purpose": "توسعة لأوامر Shortcut Alter الصوتية: طوارئ وكوارث، مكالمات، رسائل، بريد، ملاحظات، "
                   "أوضاع الهاتف، التحكم الصوتي، تطبيقات عراقية شائعة. بيانات فقط، غير مربوطة بكود التطبيق.",
        "base_catalog": "app/src/main/assets/iraqi_normalizer_master.json",
        "emergency_numbers": EMERGENCY_NUMBERS,
        "safety_levels": SAFETY_LEVELS,
        "entities": ENTITIES,
        "existing_intent_additions": EXISTING_ADDITIONS,
        "intent_catalog": INTENTS,
    }
    (OUT / "intent_catalog_extension.json").write_text(
        json.dumps(catalog, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")
    (OUT / "iraqi_voice_corpus_extension.jsonl").write_text(
        "".join(json.dumps(r, ensure_ascii=False) + "\n" for r in records), encoding="utf-8")
    for name, recs in splits.items():
        (OUT / f"extension_{name}.json").write_text(
            json.dumps(recs, ensure_ascii=False, indent=1) + "\n", encoding="utf-8")

    stats = {
        "new_intents": len(INTENTS),
        "intents_by_category": dict(Counter(i["category"] for i in INTENTS)),
        "intents_by_safety": dict(Counter(i["safety"] for i in INTENTS)),
        "utterances": len(records),
        "split_sizes": {k: len(v) for k, v in splits.items()},
        "min_per_intent": min(len(v) for v in by_intent.values()),
        "max_per_intent": max(len(v) for v in by_intent.values()),
        "extra_patterns_for_existing_intents": sum(len(v) for v in EXISTING_ADDITIONS.values()),
        "dropped_cross_intent_collisions": collisions,
        "validation_status": "PASS",
    }
    (OUT / "extension_stats.json").write_text(json.dumps(stats, ensure_ascii=False, indent=2) + "\n",
                                              encoding="utf-8")
    write_docs(stats)
    print(json.dumps({k: v for k, v in stats.items() if k != "dropped_cross_intent_collisions"},
                     ensure_ascii=False, indent=2))
    print(f"dropped collisions: {len(collisions)}")
    for c in collisions[:15]:
        print(f"  {c['text']}  [{c['intent']} vs {c['already_used_by']}]")


if __name__ == "__main__":
    main()
