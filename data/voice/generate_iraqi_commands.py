"""Regenerates iraqi_commands.json from the live catalog + mapper.

Run from the repo root: python3 data/voice/generate_iraqi_commands.py

This dictionary is a read-only export for tooling/analysis (e.g. picking
ASR boost words, spotting unmapped intents) — the app itself never reads
it. Whenever iraqi_normalizer_master.json or IraqiIntentActionMapper.kt's
`when` block changes, re-run this rather than hand-editing the output.
"""
import json
import re
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent.parent

catalog = json.load(open(ROOT / "app/src/main/assets/iraqi_normalizer_master.json", encoding="utf-8"))["intent_catalog"]
mapper_src = open(ROOT / "app/src/main/java/com/shortcutalter/app/nlu/IraqiIntentActionMapper.kt", encoding="utf-8").read()

SENSITIVE_ACTIONS = {"device.set_ringer_mode", "communication.call", "communication.block_number"}

branch_start_re = re.compile(r'^\s*("[A-Z_]+"(?:,\s*"[A-Z_]+")*)\s*->', re.MULTILINE)
else_re = re.compile(r'^\s*else\s*->', re.MULTILINE)
step_re = re.compile(r'step\(\s*"([a-z_]+\.[a-z_]+)"')
weather_re = re.compile(r'weatherSteps\("([a-z_.]+)"\)')

starts = list(branch_start_re.finditer(mapper_src))
else_m = else_re.search(mapper_src)
mapping = {}
for i, m in enumerate(starts):
    body_start = m.end()
    body_end = starts[i + 1].start() if i + 1 < len(starts) else (else_m.start() if else_m else len(mapper_src))
    body = mapper_src[body_start:body_end]
    ids = re.findall(r'"([A-Z_]+)"', m.group(1))
    actions = step_re.findall(body)
    w = weather_re.search(body)
    if w:
        actions = ["device.get_location", w.group(1)]
    if actions:
        for iid in ids:
            mapping[iid] = actions

# EMERGENCY_SOS bypasses IraqiIntentActionMapper entirely (see EmergencySosExecutor),
# so the regex pass above can never find its actions — hardcoded here instead.
mapping["EMERGENCY_SOS"] = ["communication.call", "communication.send_message"]

out = []
for intent in catalog:
    iid = intent["id"]
    actions = mapping.get(iid)
    dangerous = iid == "EMERGENCY_SOS" or any(a in SENSITIVE_ACTIONS for a in (actions or []))
    entry = {
        "intent": iid,
        "canonical_name": intent.get("name_ar", ""),
        "category": intent.get("category", ""),
        "action": actions if actions else None,
        "wired": actions is not None,
        "examples": intent.get("patterns", []),
        "common_asr_errors": [],
        "entities": intent.get("entities", {"required": [], "optional": []}),
        "dangerous": dangerous,
        "requires_confirmation": dangerous,
        "priority": intent.get("priority", 1),
        "safety": intent.get("safety", "none"),
    }
    out.append(entry)

result = {
    "$schema_note": "Generated from app/src/main/assets/iraqi_normalizer_master.json + IraqiIntentActionMapper.kt — edit the source catalog/mapper and regenerate, don't hand-edit action/wired fields here.",
    "generated_from": {
        "catalog": "app/src/main/assets/iraqi_normalizer_master.json",
        "mapper": "app/src/main/java/com/shortcutalter/app/nlu/IraqiIntentActionMapper.kt",
    },
    "commands": out,
}

wired = sum(1 for e in out if e["wired"])
print(f"total intents: {len(out)}, wired to an action: {wired}, unmapped: {len(out)-wired}", file=sys.stderr)

with open(ROOT / "data/voice/iraqi_commands.json", "w", encoding="utf-8") as f:
    json.dump(result, f, ensure_ascii=False, indent=2)
    f.write("\n")
