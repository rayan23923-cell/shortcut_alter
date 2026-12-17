#!/usr/bin/env python3
"""Generates app/src/main/assets/store/catalog.json, the built-in shortcut store.

Every entry is built only from actions that exist in the app's action catalog, and
validate() rejects unknown action types, unknown params and unbalanced If/Repeat
blocks before anything is written. Run from the repo root:
    python3 tools/store/generate_catalog.py
"""
import json, os, re, sys
sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from emoji_icons import EMAP

ROOT = os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
OUT = os.path.join(ROOT, "app/src/main/assets/store/catalog.json")

def L(ar, en):
    return {"ar": ar, "en": en}

def S(t, **p):
    return {"t": t, "p": p}

CATS = [
    ("daily", "أدوات يومية", "Everyday tools", "0xFF5E5CE6"),
    ("time", "منبّهات ومؤقتات", "Alarms & timers", "0xFFFF9F0A"),
    ("faith", "الصلاة والأذكار", "Prayer & faith", "0xFF30B0A0"),
    ("weather", "الطقس", "Weather", "0xFF45B5FF"),
    ("travel", "الخرائط والتنقّل", "Maps & travel", "0xFF34C759"),
    ("comm", "التواصل", "Communication", "0xFFFF7AB8"),
    ("apps", "فتح التطبيقات", "Open apps", "0xFF8F7BFF"),
    ("web", "البحث والويب", "Search & web", "0xFF0A84FF"),
    ("text", "النصوص والترجمة", "Text & translate", "0xFFBF5AF2"),
    ("media", "الصور والوسائط", "Photos & media", "0xFFFF6B6B"),
    ("math", "الحساب والتحويل", "Math & conversions", "0xFFFFB547"),
    ("health", "الصحة والراحة", "Health & wellbeing", "0xFF19C3B4"),
    ("work", "الإنتاجية", "Productivity", "0xFF5AC8FA"),
    ("study", "الدراسة", "Study", "0xFFA2845E"),
    ("fun", "تسلية", "Fun", "0xFFFF375F"),
    ("dev", "أدوات المطوّرين", "Developer tools", "0xFF64D2FF"),
    ("files", "الملفات", "Files", "0xFF8E8E93"),
    ("safety", "الطوارئ والأمان", "Safety", "0xFFFF453A"),
]
CAT_COLOR = {c[0]: c[3] for c in CATS}
CAT_ICON = {"daily": "bolt", "time": "alarm", "faith": "mosque", "weather": "partly_cloudy_day", "travel": "map",
            "comm": "chat", "apps": "smartphone", "web": "search", "text": "translate", "media": "photo_camera",
            "math": "calculate", "health": "favorite", "work": "work", "study": "school", "fun": "casino",
            "dev": "code", "files": "folder", "safety": "sos"}

# A restrained, desaturated palette (no neon, no purple-to-blue gradients). Items in a
# category walk through it from a different starting point, so neighbours differ
# without the screen turning into a rainbow.
PALETTE = ["0xFF6F8FAF", "0xFF7E9F86", "0xFFB98A6E", "0xFFB7A06A", "0xFF8F7F9F", "0xFF5F9A9A", "0xFFB07C86", "0xFF8A8F98"]

# Emoji and pictographs: stripped from every shipped string so the UI uses icons only.
EMOJI_RE = re.compile("[\U0001F000-\U0001FAFF\u2600-\u27BF\u2B00-\u2BFF\uFE0F\u200D\u20E3\u23E9-\u23FA\u231A\u231B\u24C2\u2934\u2935\u3030\u303D\u3297\u3299]")

def clean(v):
    if isinstance(v, dict):
        return {k: clean(x) for k, x in v.items()}
    if isinstance(v, str):
        return re.sub(r"[ \t]{2,}", " ", EMOJI_RE.sub("", v)).strip(" ") if EMOJI_RE.search(v) else v
    return v

ITEMS = []

def add(id, cat, ar, en, dar, den, glyph, steps):
    ITEMS.append({
        "id": id, "cat": cat, "name": L(ar, en), "desc": L(dar, den),
        "glyph": glyph, "color": CAT_COLOR[cat], "steps": steps,
    })

def show(ar, en):
    return S("interaction.show_result", text=L(ar, en))

def notify(tar, ten, bar, ben):
    return S("interaction.notify", title=L(tar, ten), text=L(bar, ben))

def ask(ar, en, default=""):
    return S("interaction.ask", prompt=L(ar, en), default=default)

def setv(name, value="{{input}}"):
    return S("variable.set", name=name, value=value)

def get(d, key):
    return S("data.get_value", dictionary=d, key=key)

# Steps that leave the device's latitude/longitude in {{lat}} / {{lon}}.
LOCATE = [
    S("device.get_location"),
    S("text.split", text="{{input}}", separator=","),
    setv("coords"),
    get("{{coords}}", "0"), setv("lat"),
    get("{{coords}}", "1"), setv("lon"),
]

# ---------------------------------------------------------------- daily
add("torch_on", "daily", "تشغيل الكشّاف", "Flashlight on", "يشغّل ضوء الفلاش فورًا.", "Turns the flashlight on.", "🔦", [S("device.torch", on="On")])
add("torch_off", "daily", "إطفاء الكشّاف", "Flashlight off", "يطفئ ضوء الفلاش.", "Turns the flashlight off.", "🔦", [S("device.torch", on="Off")])
add("torch_blink", "daily", "وميض الكشّاف", "Blink flashlight", "يومض الكشّاف 5 مرات للتنبيه أو الإشارة.", "Blinks the flashlight 5 times.", "✨",
    [S("control.repeat", count="5"), S("device.torch", on="On"), S("scripting.wait", seconds="0.4"), S("device.torch", on="Off"), S("scripting.wait", seconds="0.4"), S("control.end_repeat")])
add("torch_sos", "daily", "إشارة SOS بالكشّاف", "SOS flashlight", "يرسل إشارة SOS ضوئية (٣ قصيرة، ٣ طويلة، ٣ قصيرة).", "Flashes SOS in Morse code.", "🆘",
    [S("control.repeat", count="3"), S("device.torch", on="On"), S("scripting.wait", seconds="0.25"), S("device.torch", on="Off"), S("scripting.wait", seconds="0.25"), S("control.end_repeat"),
     S("control.repeat", count="3"), S("device.torch", on="On"), S("scripting.wait", seconds="0.8"), S("device.torch", on="Off"), S("scripting.wait", seconds="0.25"), S("control.end_repeat"),
     S("control.repeat", count="3"), S("device.torch", on="On"), S("scripting.wait", seconds="0.25"), S("device.torch", on="Off"), S("scripting.wait", seconds="0.25"), S("control.end_repeat")])
for pct in [10, 25, 50, 75, 100]:
    add(f"brightness_{pct}", "daily", f"السطوع {pct}٪", f"Brightness {pct}%", f"يضبط سطوع الشاشة على {pct}٪.", f"Sets screen brightness to {pct}%.", "🔆", [S("device.set_brightness", percent=str(pct))])
for pct in [0, 25, 50, 75, 100]:
    add(f"volume_{pct}", "daily", f"مستوى الصوت {pct}٪", f"Volume {pct}%", f"يضبط مستوى صوت الوسائط على {pct}٪.", f"Sets media volume to {pct}%.", "🔊", [S("device.set_volume", percent=str(pct))])
add("volume_up", "daily", "رفع الصوت", "Volume up", "يرفع الصوت درجة واحدة.", "Raises volume one step.", "🔊", [S("device.adjust_volume", direction="Up")])
add("volume_down", "daily", "خفض الصوت", "Volume down", "يخفض الصوت درجة واحدة.", "Lowers volume one step.", "🔉", [S("device.adjust_volume", direction="Down")])
add("ringer_silent", "daily", "الوضع الصامت", "Silent mode", "يحوّل الهاتف إلى الصامت.", "Switches the phone to silent.", "🔕", [S("device.set_ringer_mode", mode="Silent")])
add("ringer_vibrate", "daily", "وضع الاهتزاز", "Vibrate mode", "يحوّل الرنين إلى الاهتزاز.", "Switches the ringer to vibrate.", "📳", [S("device.set_ringer_mode", mode="Vibrate")])
add("ringer_normal", "daily", "الرنين العادي", "Normal ringer", "يعيد الرنين إلى الوضع العادي.", "Restores the normal ringer.", "🔔", [S("device.set_ringer_mode", mode="Normal")])
add("wifi_panel", "daily", "لوحة الواي فاي", "Wi-Fi panel", "يفتح لوحة الواي فاي السريعة.", "Opens the quick Wi-Fi panel.", "📶", [S("device.wifi_panel")])
add("bt_panel", "daily", "تشغيل البلوتوث", "Bluetooth", "يطلب تشغيل البلوتوث.", "Prompts to turn Bluetooth on.", "🎧", [S("device.bluetooth_panel")])
add("battery", "daily", "نسبة البطارية", "Battery level", "يعرض نسبة شحن البطارية.", "Shows the battery percentage.", "🔋", [S("device.battery_level"), setv("b"), show("البطارية: {{b}}٪", "Battery: {{b}}%")])
add("battery_speak", "daily", "قل نسبة البطارية", "Speak battery level", "ينطق نسبة البطارية بصوت مسموع.", "Speaks the battery level aloud.", "🔋", [S("device.battery_level"), setv("b"), S("media.speak_text", text=L("نسبة البطارية {{b}} بالمئة", "Battery is at {{b}} percent"))])
add("charging_check", "daily", "هل الهاتف يشحن؟", "Is it charging?", "يخبرك إن كان الهاتف موصولًا بالشاحن.", "Tells you whether the phone is charging.", "⚡",
    [S("device.is_charging"), S("control.if", left="{{input}}", operator="equals", right="true"), show("الهاتف يشحن الآن ⚡", "Charging ⚡"), S("control.otherwise"), show("الهاتف غير موصول بالشاحن", "Not charging"), S("control.end_if")])
add("low_battery_saver", "daily", "توفير البطارية", "Battery saver", "يخفض السطوع والصوت لتوفير البطارية.", "Lowers brightness and volume to save battery.", "🪫",
    [S("device.set_brightness", percent="15"), S("device.set_volume", percent="20"), notify("توفير البطارية", "Battery saver", "تم خفض السطوع والصوت", "Brightness and volume lowered")])
add("screenshot", "daily", "لقطة شاشة", "Screenshot", "يلتقط صورة للشاشة.", "Takes a screenshot.", "📸", [S("device.take_screenshot")])
add("screenshot_share", "daily", "لقطة شاشة ومشاركة", "Screenshot & share", "يلتقط الشاشة ثم يفتح المشاركة.", "Takes a screenshot and shares it.", "📤", [S("device.take_screenshot"), S("web.share", text="{{input}}")])
add("clipboard_show", "daily", "عرض الحافظة", "Show clipboard", "يعرض النص المنسوخ حاليًا.", "Shows what's on the clipboard.", "📋", [S("device.paste"), S("interaction.show_result", text="{{input}}")])
add("clipboard_speak", "daily", "اقرأ الحافظة", "Read clipboard aloud", "ينطق النص المنسوخ بصوت مسموع.", "Speaks the clipboard text.", "🗣️", [S("device.paste"), S("media.speak_text", text="{{input}}")])
add("clipboard_share", "daily", "مشاركة الحافظة", "Share clipboard", "يشارك النص المنسوخ مع أي تطبيق.", "Shares the clipboard text.", "📤", [S("device.paste"), S("web.share", text="{{input}}")])
add("clipboard_clear", "daily", "مسح الحافظة", "Clear clipboard", "يستبدل محتوى الحافظة بنص فارغ.", "Clears the clipboard.", "🧹", [S("device.copy", text=" "), show("تم مسح الحافظة", "Clipboard cleared")])
add("what_time", "daily", "كم الساعة؟", "What time is it?", "ينطق الوقت الحالي.", "Speaks the current time.", "🕐", [S("date.current", format="HH:mm"), setv("t"), S("media.speak_text", text=L("الساعة الآن {{t}}", "It is {{t}}"))])
add("today_date", "daily", "تاريخ اليوم", "Today's date", "يعرض تاريخ اليوم واليوم من الأسبوع.", "Shows today's date and weekday.", "📅", [S("date.current", format="EEEE d MMMM yyyy"), S("interaction.show_result", text="{{input}}")])
add("vibrate_find", "daily", "اهتزاز طويل", "Long vibration", "يهتز الهاتف لثانيتين.", "Vibrates for 2 seconds.", "📳", [S("device.vibrate", milliseconds="2000")])
add("night_mode", "daily", "وضع الليل", "Night mode", "سطوع منخفض وصوت هادئ ووضع الاهتزاز.", "Dim screen, low volume, vibrate.", "🌙",
    [S("device.set_brightness", percent="5"), S("device.set_volume", percent="15"), S("device.set_ringer_mode", mode="Vibrate")])
add("morning_mode", "daily", "وضع الصباح", "Morning mode", "سطوع كامل ورنين عادي وقراءة الطقس.", "Full brightness, normal ringer.", "🌅",
    [S("device.set_brightness", percent="80"), S("device.set_ringer_mode", mode="Normal"), S("device.set_volume", percent="60"), S("date.current", format="EEEE d MMMM"), setv("d"), S("media.speak_text", text=L("صباح الخير، اليوم {{d}}", "Good morning, today is {{d}}"))])
add("cinema_mode", "daily", "وضع السينما", "Cinema mode", "صامت مع أقل سطوع.", "Silent with minimum brightness.", "🎬", [S("device.set_ringer_mode", mode="Silent"), S("device.set_brightness", percent="1")])
add("drive_mode", "daily", "وضع القيادة", "Driving mode", "صوت عالٍ وفتح الخرائط.", "Loud volume and opens Maps.", "🚗", [S("device.set_volume", percent="85"), S("device.set_ringer_mode", mode="Normal"), S("apps.open_app", name="Maps")])

# ---------------------------------------------------------------- time
for m in [1, 2, 3, 5, 7, 10, 12, 15, 20, 25, 30, 40, 45, 60, 90, 120]:
    add(f"timer_{m}", "time", f"مؤقت {m} دقيقة", f"{m}-minute timer", f"يبدأ مؤقتًا لمدة {m} دقيقة.", f"Starts a {m}-minute timer.", "⏱️", [S("device.set_timer", seconds=str(m * 60), label=L(f"مؤقت {m} دقيقة", f"{m} min timer"))])
add("timer_ask", "time", "مؤقت بعدد دقائق تختاره", "Custom timer", "يسألك عن عدد الدقائق ثم يبدأ المؤقت.", "Asks for minutes, then starts a timer.", "⏱️",
    [ask("كم دقيقة؟", "How many minutes?", "10"), setv("m"), S("math.calculate", expression="{{m}}*60"), S("device.set_timer", seconds="{{input}}", label=L("مؤقت", "Timer"))])
add("tea_timer", "time", "مؤقت الشاي", "Tea timer", "مؤقت 4 دقائق لتخدير الشاي.", "4-minute tea brewing timer.", "🍵", [S("device.set_timer", seconds="240", label=L("الشاي جاهز", "Tea is ready"))])
add("egg_soft", "time", "بيض نصف سلق", "Soft-boiled eggs", "مؤقت 6 دقائق.", "6-minute timer.", "🥚", [S("device.set_timer", seconds="360", label=L("البيض جاهز", "Eggs ready"))])
add("egg_hard", "time", "بيض مسلوق", "Hard-boiled eggs", "مؤقت 10 دقائق.", "10-minute timer.", "🥚", [S("device.set_timer", seconds="600", label=L("البيض جاهز", "Eggs ready"))])
add("rice_timer", "time", "مؤقت الرز", "Rice timer", "مؤقت 20 دقيقة لطبخ الرز.", "20-minute rice timer.", "🍚", [S("device.set_timer", seconds="1200", label=L("الرز", "Rice"))])
add("parking_timer", "time", "مؤقت موقف السيارة", "Parking meter timer", "يسأل عن مدة الوقوف ويذكّرك قبل انتهائها بخمس دقائق.", "Reminds you 5 minutes before parking expires.", "🅿️",
    [ask("مدة الوقوف بالدقائق؟", "Parking minutes?", "60"), setv("m"), S("math.calculate", expression="({{m}}-5)*60"), S("device.set_timer", seconds="{{input}}", label=L("انتهاء الموقف بعد 5 دقائق", "Parking ends in 5 min"))])
for h, mnt in [(4, 0), (4, 30), (5, 0), (5, 30), (6, 0), (6, 30), (7, 0), (7, 30), (8, 0), (8, 30), (9, 0), (10, 0)]:
    hh = f"{h}:{mnt:02d}"
    add(f"alarm_{h}_{mnt:02d}", "time", f"منبّه {hh}", f"Alarm {hh}", f"يضبط منبّهًا على الساعة {hh} صباحًا.", f"Sets an alarm for {hh} AM.", "⏰", [S("device.set_alarm", hour=str(h), minute=str(mnt), label=L("منبّه", "Alarm"), days="")])
add("alarm_workdays_6", "time", "منبّه أيام الدوام 6:00", "Workday alarm 6:00", "منبّه متكرر من الأحد إلى الخميس.", "Repeats Sunday to Thursday.", "💼", [S("device.set_alarm", hour="6", minute="0", label=L("الدوام", "Work"), days="الأحد,الاثنين,الثلاثاء,الأربعاء,الخميس")])
add("alarm_workdays_7", "time", "منبّه أيام الدوام 7:00", "Workday alarm 7:00", "منبّه متكرر من الأحد إلى الخميس.", "Repeats Sunday to Thursday.", "💼", [S("device.set_alarm", hour="7", minute="0", label=L("الدوام", "Work"), days="الأحد,الاثنين,الثلاثاء,الأربعاء,الخميس")])
add("alarm_weekend_9", "time", "منبّه العطلة 9:00", "Weekend alarm 9:00", "منبّه يومي الجمعة والسبت.", "Friday and Saturday.", "🛌", [S("device.set_alarm", hour="9", minute="0", label=L("صباح العطلة", "Weekend"), days="الجمعة,السبت")])
add("alarm_ask", "time", "منبّه بوقت تختاره", "Alarm at a time you pick", "يسألك عن الساعة والدقيقة.", "Asks for hour and minute.", "⏰",
    [ask("الساعة (0-23)؟", "Hour (0-23)?", "7"), setv("h"), ask("الدقيقة؟", "Minute?", "0"), setv("mi"), S("device.set_alarm", hour="{{h}}", minute="{{mi}}", label=L("منبّه", "Alarm"), days="")])
add("power_nap", "time", "قيلولة 20 دقيقة", "Power nap", "وضع الاهتزاز ومؤقت 20 دقيقة.", "Vibrate mode and a 20-minute timer.", "😴", [S("device.set_ringer_mode", mode="Vibrate"), S("device.set_timer", seconds="1200", label=L("انتهت القيلولة", "Nap over"))])
add("snooze_10", "time", "غفوة 10 دقائق", "Snooze 10 minutes", "مؤقت سريع 10 دقائق.", "Quick 10-minute timer.", "💤", [S("device.set_timer", seconds="600", label=L("غفوة", "Snooze"))])

# ---------------------------------------------------------------- faith
PRAYERS = [("Fajr", "الفجر"), ("Dhuhr", "الظهر"), ("Asr", "العصر"), ("Maghrib", "المغرب"), ("Isha", "العشاء")]
PRAYER_HERE = LOCATE + [
    S("web.get_contents", url="https://api.aladhan.com/v1/timings?latitude={{lat}}&longitude={{lon}}&method=3", method="GET", headers="", body=""),
    S("data.parse_json", json="{{input}}"), setv("r"),
]
add("prayer_times_here", "faith", "مواقيت الصلاة هنا", "Prayer times here", "يعرض مواقيت صلاة اليوم حسب موقعك.", "Today's prayer times for your location.", "🕌",
    PRAYER_HERE + sum([[get("{{r}}", f"data.timings.{k}"), setv(k)] for k, _ in PRAYERS], []) +
    [show("الفجر {{Fajr}}\nالظهر {{Dhuhr}}\nالعصر {{Asr}}\nالمغرب {{Maghrib}}\nالعشاء {{Isha}}", "Fajr {{Fajr}}\nDhuhr {{Dhuhr}}\nAsr {{Asr}}\nMaghrib {{Maghrib}}\nIsha {{Isha}}")])
for k, ar in PRAYERS:
    add(f"prayer_{k.lower()}_time", "faith", f"وقت صلاة {ar}", f"{k} time", f"يعرض وقت صلاة {ar} اليوم حسب موقعك.", f"Shows today's {k} time for your location.", "🕌",
        PRAYER_HERE + [get("{{r}}", f"data.timings.{k}"), setv("t"), show(f"{ar}: {{{{t}}}}", f"{k}: {{{{t}}}}")])
CITIES = [
    ("baghdad", "بغداد", "Baghdad", "Iraq", 33.3152, 44.3661), ("basra", "البصرة", "Basra", "Iraq", 30.5085, 47.7804),
    ("mosul", "الموصل", "Mosul", "Iraq", 36.3350, 43.1189), ("erbil", "أربيل", "Erbil", "Iraq", 36.1911, 44.0092),
    ("najaf", "النجف", "Najaf", "Iraq", 32.0259, 44.3462), ("karbala", "كربلاء", "Karbala", "Iraq", 32.6160, 44.0249),
    ("sulaymaniyah", "السليمانية", "Sulaymaniyah", "Iraq", 35.5613, 45.4306), ("kirkuk", "كركوك", "Kirkuk", "Iraq", 35.4681, 44.3922),
    ("hilla", "الحلة", "Hillah", "Iraq", 32.4637, 44.4196), ("nasiriyah", "الناصرية", "Nasiriyah", "Iraq", 31.0439, 46.2576),
    ("ramadi", "الرمادي", "Ramadi", "Iraq", 33.4206, 43.3078), ("diwaniyah", "الديوانية", "Diwaniyah", "Iraq", 31.9929, 44.9255),
    ("amarah", "العمارة", "Amarah", "Iraq", 31.8356, 47.1446), ("kut", "الكوت", "Kut", "Iraq", 32.5128, 45.8182),
    ("mecca", "مكة المكرمة", "Mecca", "Saudi Arabia", 21.3891, 39.8579), ("medina", "المدينة المنورة", "Medina", "Saudi Arabia", 24.5247, 39.5692),
    ("riyadh", "الرياض", "Riyadh", "Saudi Arabia", 24.7136, 46.6753), ("dubai", "دبي", "Dubai", "UAE", 25.2048, 55.2708),
    ("kuwait", "الكويت", "Kuwait City", "Kuwait", 29.3759, 47.9774), ("amman", "عمّان", "Amman", "Jordan", 31.9454, 35.9284),
    ("damascus", "دمشق", "Damascus", "Syria", 33.5138, 36.2765), ("beirut", "بيروت", "Beirut", "Lebanon", 33.8938, 35.5018),
    ("cairo", "القاهرة", "Cairo", "Egypt", 30.0444, 31.2357), ("istanbul", "إسطنبول", "Istanbul", "Turkey", 41.0082, 28.9784),
    ("tehran", "طهران", "Tehran", "Iran", 35.6892, 51.3890), ("doha", "الدوحة", "Doha", "Qatar", 25.2854, 51.5310),
    ("london", "لندن", "London", "UK", 51.5074, -0.1278),
]
for cid, ar, en, country, lat, lon in CITIES[:16]:
    add(f"prayer_city_{cid}", "faith", f"مواقيت الصلاة في {ar}", f"Prayer times in {en}", f"مواقيت صلاة اليوم في {ar}.", f"Today's prayer times in {en}.", "🕌",
        [S("web.get_contents", url=f"https://api.aladhan.com/v1/timings?latitude={lat}&longitude={lon}&method=3", method="GET", headers="", body=""),
         S("data.parse_json", json="{{input}}"), setv("r")] +
        sum([[get("{{r}}", f"data.timings.{k}"), setv(k)] for k, _ in PRAYERS], []) +
        [show(f"{ar}\nالفجر {{{{Fajr}}}}\nالظهر {{{{Dhuhr}}}}\nالعصر {{{{Asr}}}}\nالمغرب {{{{Maghrib}}}}\nالعشاء {{{{Isha}}}}",
              f"{en}\nFajr {{{{Fajr}}}}\nDhuhr {{{{Dhuhr}}}}\nAsr {{{{Asr}}}}\nMaghrib {{{{Maghrib}}}}\nIsha {{{{Isha}}}}")])
add("qibla", "faith", "اتجاه القبلة", "Qibla direction", "يحسب زاوية القبلة من موقعك بالنسبة للشمال.", "Qibla bearing from north for your location.", "🧭",
    LOCATE + [S("web.get_contents", url="https://api.aladhan.com/v1/qibla/{{lat}}/{{lon}}", method="GET", headers="", body=""),
              S("data.parse_json", json="{{input}}"), get("{{input}}", "data.direction"), setv("q"),
              show("اتجاه القبلة: {{q}} درجة من الشمال باتجاه عقارب الساعة", "Qibla: {{q}}° clockwise from north")])
add("qibla_map", "faith", "القبلة على الخريطة", "Qibla on the map", "يفتح خريطة نحو الكعبة المشرفة.", "Opens the map toward the Kaaba.", "🕋", [S("location.maps_link", query="21.4225,39.8262"), S("web.open_url", url="{{input}}")])
add("hijri_date", "faith", "التاريخ الهجري", "Hijri date", "يعرض التاريخ الهجري لليوم.", "Shows today's Hijri date.", "🌙",
    [S("date.current", format="dd-MM-yyyy"), setv("g"),
     S("web.get_contents", url="https://api.aladhan.com/v1/gToH/{{g}}", method="GET", headers="", body=""), S("data.parse_json", json="{{input}}"), setv("r"),
     get("{{r}}", "data.hijri.day"), setv("d"), get("{{r}}", "data.hijri.month.ar"), setv("m"), get("{{r}}", "data.hijri.year"), setv("y"),
     show("{{d}} {{m}} {{y}} هـ", "{{d}} {{m}} {{y}} AH")])
for k, ar in PRAYERS:
    pass
add("tasbeeh_33", "faith", "مسبحة 33", "Tasbeeh 33", "عدّاد تسبيح: اهتزاز خفيف كل ثانيتين لـ 33 مرة.", "33 gentle vibrations, one every 2 seconds.", "📿",
    [S("control.repeat", count="33"), S("device.vibrate", milliseconds="60"), S("scripting.wait", seconds="2"), S("control.end_repeat"), S("device.vibrate", milliseconds="600"), show("تمّت 33 ✨", "33 done ✨")])
add("tasbeeh_100", "faith", "مسبحة 100", "Tasbeeh 100", "100 اهتزازة خفيفة مع اهتزاز أطول كل 33.", "100 vibrations, longer one every 33.", "📿",
    [S("control.repeat", count="100"), S("device.vibrate", milliseconds="60"), S("scripting.wait", seconds="2"), S("control.end_repeat"), S("device.vibrate", milliseconds="800"), show("تمّت 100 ✨", "100 done ✨")])
add("adhkar_morning_alarm", "faith", "تذكير أذكار الصباح", "Morning adhkar reminder", "منبّه يومي 6:30 لأذكار الصباح.", "Daily 6:30 reminder.", "🌅", [S("device.set_alarm", hour="6", minute="30", label=L("أذكار الصباح", "Morning adhkar"), days="الأحد,الاثنين,الثلاثاء,الأربعاء,الخميس,الجمعة,السبت")])
add("adhkar_evening_alarm", "faith", "تذكير أذكار المساء", "Evening adhkar reminder", "منبّه يومي 17:00 لأذكار المساء.", "Daily 17:00 reminder.", "🌆", [S("device.set_alarm", hour="17", minute="0", label=L("أذكار المساء", "Evening adhkar"), days="الأحد,الاثنين,الثلاثاء,الأربعاء,الخميس,الجمعة,السبت")])
add("quran_daily_alarm", "faith", "ورد القرآن اليومي", "Daily Quran reminder", "منبّه يومي 21:00 لقراءة الورد.", "Daily 21:00 reminder.", "📖", [S("device.set_alarm", hour="21", minute="0", label=L("وردك اليومي", "Daily reading"), days="الأحد,الاثنين,الثلاثاء,الأربعاء,الخميس,الجمعة,السبت")])
add("jumuah_alarm", "faith", "تذكير صلاة الجمعة", "Friday prayer reminder", "منبّه كل جمعة الساعة 11:30.", "Every Friday at 11:30.", "🕌", [S("device.set_alarm", hour="11", minute="30", label=L("صلاة الجمعة", "Jumu'ah"), days="الجمعة")])
add("mosque_silent", "faith", "دخول المسجد", "At the mosque", "صامت لمدة 30 دقيقة ثم تذكير بإعادة الرنين.", "Silent, with a 30-minute reminder to undo.", "🤫",
    [S("device.set_ringer_mode", mode="Silent"), S("device.set_timer", seconds="1800", label=L("أعد الرنين", "Turn ringer back on"))])
add("mosques_near", "faith", "مساجد قريبة", "Mosques nearby", "يبحث عن أقرب المساجد على الخريطة.", "Finds mosques near you.", "🕌", [S("location.maps_link", query=L("مسجد قريب", "mosque near me")), S("web.open_url", url="{{input}}")])
add("zakat_calc", "faith", "حاسبة الزكاة", "Zakat calculator", "يحسب 2.5٪ من المبلغ الذي تدخله.", "Calculates 2.5% of an amount.", "💰", [ask("المبلغ الخاضع للزكاة؟", "Zakatable amount?"), setv("a"), S("math.calculate", expression="{{a}}*0.025"), setv("z"), show("الزكاة: {{z}}", "Zakat: {{z}}")])
add("ramadan_suhoor", "faith", "منبّه السحور", "Suhoor alarm", "منبّه 3:30 فجرًا.", "Alarm at 3:30 AM.", "🌙", [S("device.set_alarm", hour="3", minute="30", label=L("السحور", "Suhoor"), days="")])

# ---------------------------------------------------------------- weather
WEATHER_SHOW = [S("weather.current", latitude="{{lat}}", longitude="{{lon}}"), setv("w"), get("{{w}}", "temperature"), setv("tt"), get("{{w}}", "condition"), setv("cc"), get("{{w}}", "humidity"), setv("hh"), get("{{w}}", "wind_speed"), setv("ww")]
add("weather_here", "weather", "الطقس الآن", "Weather now", "درجة الحرارة والحالة لموقعك الحالي.", "Current weather where you are.", "🌤️",
    LOCATE + WEATHER_SHOW + [show("الحرارة {{tt}}°\n{{cc}}\nالرطوبة {{hh}}٪ · الرياح {{ww}} كم/س", "Temperature {{tt}}°\n{{cc}}\nHumidity {{hh}}% · Wind {{ww}} km/h")])
add("weather_speak", "weather", "قل لي الطقس", "Tell me the weather", "ينطق درجة الحرارة الحالية.", "Speaks the current temperature.", "🗣️",
    LOCATE + WEATHER_SHOW + [S("media.speak_text", text=L("درجة الحرارة {{tt}} درجة", "It's {{tt}} degrees"))])
add("umbrella", "weather", "هل أحتاج مظلة؟", "Do I need an umbrella?", "يتحقق إن كانت الحالة ممطرة.", "Checks if it's raining.", "☂️",
    LOCATE + WEATHER_SHOW + [S("control.if", left="{{cc}}", operator="contains", right="rain"), show("خذ مظلتك ☔", "Take an umbrella ☔"), S("control.otherwise"), show("لا حاجة للمظلة 😎 ({{cc}})", "No umbrella needed 😎 ({{cc}})"), S("control.end_if")])
add("hot_check", "weather", "هل الجو حار؟", "Is it hot out?", "ينبّهك إذا تجاوزت الحرارة 40°.", "Warns if above 40°.", "🔥",
    LOCATE + WEATHER_SHOW + [S("control.if", left="{{tt}}", operator="is greater than", right="40"), show("حار جدًا 🔥 {{tt}}° اشرب ماء وتجنب الشمس", "Very hot 🔥 {{tt}}° — stay hydrated"), S("control.otherwise"), show("{{tt}}° — الجو محتمل", "{{tt}}° — fine"), S("control.end_if")])
for d in [3, 7]:
    add(f"forecast_{d}", "weather", f"توقعات {d} أيام", f"{d}-day forecast", f"توقعات الطقس لـ {d} أيام قادمة.", f"Forecast for the next {d} days.", "📆",
        LOCATE + [S("weather.forecast", latitude="{{lat}}", longitude="{{lon}}", days=str(d)), setv("f"),
                  S("control.repeat_each", items="{{f}}"), get("{{repeat_item}}", "date"), setv("dd"), get("{{repeat_item}}", "max"), setv("mx"), get("{{repeat_item}}", "min"), setv("mn"), get("{{repeat_item}}", "condition"), setv("cd"),
                  S("text.text", text="{{dd}}: {{mn}}°–{{mx}}° {{cd}}"), S("control.end_repeat"), S("text.combine", items="{{input}}", separator="\n"), S("interaction.show_result", text="{{input}}")])
for cid, ar, en, country, lat, lon in CITIES:
    add(f"weather_{cid}", "weather", f"الطقس في {ar}", f"Weather in {en}", f"الطقس الحالي في {ar}.", f"Current weather in {en}.", "🌍",
        [S("weather.current", latitude=str(lat), longitude=str(lon)), setv("w"), get("{{w}}", "temperature"), setv("tt"), get("{{w}}", "condition"), setv("cc"),
         show(f"{ar}: {{{{tt}}}}° — {{{{cc}}}}", f"{en}: {{{{tt}}}}° — {{{{cc}}}}")])

# ---------------------------------------------------------------- travel
NEARBY = [("restaurants", "مطاعم قريبة", "Restaurants nearby", "🍽️", "مطاعم", "restaurants"), ("cafes", "مقاهي قريبة", "Cafés nearby", "☕", "مقهى", "cafe"),
          ("pharmacy", "صيدلية قريبة", "Pharmacy nearby", "💊", "صيدلية", "pharmacy"), ("hospital", "مستشفى قريب", "Hospital nearby", "🏥", "مستشفى", "hospital"),
          ("fuel", "محطة وقود قريبة", "Gas station nearby", "⛽", "محطة وقود", "gas station"), ("atm", "صراف آلي قريب", "ATM nearby", "🏧", "صراف آلي", "ATM"),
          ("supermarket", "سوبرماركت قريب", "Supermarket nearby", "🛒", "سوبرماركت", "supermarket"), ("bakery", "مخبز قريب", "Bakery nearby", "🥖", "مخبز", "bakery"),
          ("hotel", "فنادق قريبة", "Hotels nearby", "🏨", "فندق", "hotel"), ("parking", "موقف سيارات قريب", "Parking nearby", "🅿️", "موقف سيارات", "parking"),
          ("mechanic", "تصليح سيارات قريب", "Car repair nearby", "🔧", "تصليح سيارات", "car repair"), ("police", "مركز شرطة قريب", "Police nearby", "🚓", "مركز شرطة", "police station"),
          ("clinic", "عيادة قريبة", "Clinic nearby", "🩺", "عيادة", "clinic"), ("park", "حديقة قريبة", "Park nearby", "🌳", "حديقة", "park"),
          ("gym", "نادي رياضي قريب", "Gym nearby", "🏋️", "نادي رياضي", "gym"), ("barber", "حلاق قريب", "Barber nearby", "💈", "حلاق", "barber"),
          ("bank", "مصرف قريب", "Bank nearby", "🏦", "مصرف", "bank"), ("mall", "مول قريب", "Mall nearby", "🛍️", "مول", "shopping mall"),
          ("carwash", "غسيل سيارات قريب", "Car wash nearby", "🚿", "غسيل سيارات", "car wash"), ("laundry", "مصبغة قريبة", "Laundry nearby", "👕", "مصبغة", "laundry")]
for cid, ar, en, g, qa, qe in NEARBY:
    add(f"near_{cid}", "travel", ar, en, f"يفتح الخريطة على أقرب {qa}.", f"Opens the map with nearby {qe}.", g, [S("location.maps_link", query=L(f"{qa} قريب مني", f"{qe} near me")), S("web.open_url", url="{{input}}")])
for mode, ar, en, g in [("driving", "بالسيارة", "driving", "🚗"), ("walking", "مشيًا", "walking", "🚶"), ("transit", "بالنقل العام", "transit", "🚌"), ("bicycling", "بالدراجة", "cycling", "🚲")]:
    add(f"directions_{mode}", "travel", f"الطريق {ar}", f"Directions ({en})", f"يسألك عن الوجهة ويفتح الطريق {ar}.", f"Asks for a destination and opens {en} directions.", g,
        [ask("إلى أين؟", "Where to?"), setv("dest"), S("location.directions_link", destination="{{dest}}", origin="", mode=mode), S("web.open_url", url="{{input}}")])
add("directions_home", "travel", "الطريق إلى البيت", "Directions home", "عدّل العنوان مرة واحدة ثم يقودك للبيت بلمسة.", "Edit the address once; one tap home.", "🏠",
    [S("location.directions_link", destination=L("البيت", "Home"), origin="", mode="driving"), S("web.open_url", url="{{input}}")])
add("directions_work", "travel", "الطريق إلى العمل", "Directions to work", "عدّل العنوان مرة واحدة.", "Edit the address once.", "🏢",
    [S("location.directions_link", destination=L("العمل", "Work"), origin="", mode="driving"), S("web.open_url", url="{{input}}")])
add("my_location", "travel", "أين أنا؟", "Where am I?", "يعرض عنوانك التقريبي.", "Shows your approximate address.", "📍", [S("device.get_location"), S("location.geocode", address="{{input}}"), S("interaction.show_result", text="{{input}}")])
add("share_location", "travel", "مشاركة موقعي", "Share my location", "يشارك رابط موقعك على الخريطة.", "Shares a map link to where you are.", "📍",
    [S("device.get_location"), S("location.maps_link", query="{{input}}"), setv("u"), S("web.share", text=L("موقعي الآن: {{u}}", "I'm here: {{u}}"))])
add("copy_location", "travel", "نسخ موقعي", "Copy my location", "ينسخ رابط موقعك.", "Copies a map link to your location.", "📋",
    [S("device.get_location"), S("location.maps_link", query="{{input}}"), S("device.copy", text="{{input}}"), show("تم نسخ رابط الموقع", "Location link copied")])
add("save_parking", "travel", "حفظ مكان السيارة", "Remember where I parked", "يحفظ موقعك الحالي في ملاحظة.", "Saves your current spot in a note.", "🚙",
    [S("device.get_location"), S("location.maps_link", query="{{input}}"), setv("u"), S("date.current", format="HH:mm"), setv("t"), S("notes.add", text=L("🚙 السيارة هنا ({{t}}): {{u}}", "🚙 Parked at {{t}}: {{u}}")), show("تم حفظ مكان السيارة", "Parking spot saved")])
add("eta_message", "travel", "أرسل وقت وصولي", "Send my ETA", "يسأل عن الدقائق ويشارك رسالة وصول.", "Shares an arrival message.", "⏳",
    [ask("بعد كم دقيقة تصل؟", "Arriving in how many minutes?", "15"), setv("m"), S("web.share", text=L("سأصل خلال {{m}} دقيقة تقريبًا 🚗", "I'll be there in about {{m}} minutes 🚗"))])
add("map_search", "travel", "ابحث في الخريطة", "Search the map", "يسأل عن مكان ويفتحه على الخريطة.", "Asks for a place and opens it on the map.", "🗺️", [ask("عن ماذا تبحث؟", "What are you looking for?"), S("location.maps_link", query="{{input}}"), S("web.open_url", url="{{input}}")])
add("distance_walk_home", "travel", "تمشّى للبيت", "Walk home", "طريق المشي إلى البيت.", "Walking directions home.", "🚶", [S("location.directions_link", destination=L("البيت", "Home"), origin="", mode="walking"), S("web.open_url", url="{{input}}")])

# ---------------------------------------------------------------- comm
add("call_ask", "comm", "اتصال برقم", "Call a number", "يسألك عن الرقم ثم يتصل.", "Asks for a number and calls it.", "📞", [ask("رقم الهاتف؟", "Phone number?"), S("communication.call", number="{{input}}")])
add("call_contact", "comm", "اتصل بجهة اتصال", "Call a contact", "يسأل عن الاسم ويتصل به.", "Asks for a name and calls them.", "📇", [ask("اسم جهة الاتصال؟", "Contact name?"), S("communication.get_contact", name="{{input}}"), setv("c"), get("{{c}}", "phone"), S("communication.call", number="{{input}}")])
SMS = [("omw", "أنا في الطريق", "On my way", "أنا في الطريق، أصل قريبًا 🚗", "On my way, see you soon 🚗"),
       ("late", "سأتأخر قليلًا", "Running late", "آسف، سأتأخر قليلًا ⏳", "Sorry, running a bit late ⏳"),
       ("callme", "اتصل بي", "Call me", "اتصل بي عندما تستطيع 📞", "Call me when you can 📞"),
       ("meeting", "في اجتماع", "In a meeting", "أنا في اجتماع، سأتصل بك لاحقًا", "In a meeting, I'll call you back"),
       ("arrived", "وصلت", "Arrived", "وصلت بالسلامة ✅", "Arrived safely ✅"),
       ("driving", "أقود السيارة", "Driving", "أقود الآن، سأرد عليك لاحقًا 🚗", "Driving now, will reply later 🚗"),
       ("busy", "مشغول الآن", "Busy now", "مشغول حاليًا، سأعاود الاتصال", "Busy right now, will get back to you"),
       ("thanks", "شكرًا", "Thank you", "شكرًا جزيلًا 🌹", "Thank you so much 🌹"),
       ("home", "وصلت البيت", "I'm home", "وصلت البيت 🏠", "I'm home 🏠"),
       ("eid", "تهنئة العيد", "Eid greeting", "عيدكم مبارك وكل عام وأنتم بخير 🌙", "Eid Mubarak! 🌙"),
       ("ramadan", "تهنئة رمضان", "Ramadan greeting", "رمضان كريم، تقبّل الله صيامكم 🌙", "Ramadan Kareem 🌙"),
       ("birthday", "تهنئة عيد ميلاد", "Birthday wishes", "عيد ميلاد سعيد! أتمنى لك سنة رائعة 🎂", "Happy birthday! 🎂"),
       ("goodmorning", "صباح الخير", "Good morning", "صباح الخير ☀️", "Good morning ☀️"),
       ("goodnight", "تصبح على خير", "Good night", "تصبح على خير 🌙", "Good night 🌙"),
       ("whereru", "وينك؟", "Where are you?", "وينك؟ طمّني عليك", "Where are you? Let me know you're okay")]
for cid, ar, en, bar, ben in SMS:
    add(f"sms_{cid}", "comm", f"رسالة: {ar}", f"Text: {en}", f"يرسل «{bar}» إلى رقم تختاره.", f"Sends \"{ben}\" to a number you choose.", "💬",
        [ask("إلى أي رقم؟", "To which number?"), setv("n"), S("communication.send_sms", to="{{n}}", body=L(bar, ben))])
    add(f"share_{cid}", "comm", f"مشاركة: {ar}", f"Share: {en}", f"يشارك «{bar}» عبر أي تطبيق مراسلة.", f"Shares \"{ben}\" through any messaging app.", "📤", [S("web.share", text=L(bar, ben))])
add("email_ask", "comm", "بريد سريع", "Quick email", "يسأل عن المستلم والموضوع والنص.", "Asks for recipient, subject and body.", "✉️",
    [ask("إلى؟", "To?"), setv("to"), ask("الموضوع؟", "Subject?"), setv("s"), ask("النص؟", "Message?"), setv("b"), S("communication.send_email", to="{{to}}", subject="{{s}}", body="{{b}}")])
add("email_clipboard", "comm", "أرسل الحافظة بالبريد", "Email the clipboard", "يرسل النص المنسوخ بالبريد.", "Emails the clipboard text.", "✉️",
    [S("device.paste"), setv("b"), ask("إلى؟", "To?"), setv("to"), S("communication.send_email", to="{{to}}", subject=L("ملاحظة", "Note"), body="{{b}}")])
add("email_leave", "comm", "طلب إجازة بالبريد", "Leave request email", "قالب بريد لطلب إجازة.", "Email template for a leave request.", "🏖️",
    [ask("بريد المدير؟", "Manager's email?"), setv("to"), ask("عدد الأيام؟", "How many days?", "1"), setv("d"),
     S("communication.send_email", to="{{to}}", subject=L("طلب إجازة", "Leave request"), body=L("السلام عليكم،\nأرجو الموافقة على إجازة لمدة {{d}} يوم.\nمع الشكر", "Hello,\nI'd like to request {{d}} day(s) of leave.\nThank you"))])
add("email_sick", "comm", "إبلاغ مرض بالبريد", "Sick day email", "قالب بريد للاعتذار عن الحضور.", "Email template for a sick day.", "🤒",
    [ask("بريد المدير؟", "Manager's email?"), setv("to"), S("communication.send_email", to="{{to}}", subject=L("اعتذار عن الحضور", "Sick today"), body=L("السلام عليكم،\nأعتذر عن الحضور اليوم بسبب وعكة صحية.\nمع الشكر", "Hello,\nI'm unwell today and won't be in.\nThanks"))])
add("contact_lookup", "comm", "ابحث عن جهة اتصال", "Look up a contact", "يعرض بيانات جهة اتصال.", "Shows a contact's details.", "📇", [ask("الاسم؟", "Name?"), S("communication.get_contact", name="{{input}}"), S("interaction.show_result", text="{{input}}")])
add("contact_favorite", "comm", "أضف للمفضلة", "Add to favorites", "يضيف جهة اتصال إلى المفضلة.", "Stars a contact.", "⭐", [ask("الاسم؟", "Name?"), S("communication.add_favorite", name="{{input}}")])
add("block_number", "comm", "حظر رقم", "Block a number", "يحظر رقمًا مزعجًا.", "Blocks an unwanted number.", "⛔", [ask("الرقم المراد حظره؟", "Number to block?"), S("communication.block_number", number="{{input}}")])
add("unblock_number", "comm", "إلغاء حظر رقم", "Unblock a number", "يلغي حظر رقم.", "Unblocks a number.", "✅", [ask("الرقم؟", "Number?"), S("communication.unblock_number", number="{{input}}")])

# ---------------------------------------------------------------- apps
APPS = [("whatsapp", "واتساب", "WhatsApp", "💬"), ("telegram", "تيليجرام", "Telegram", "✈️"), ("youtube", "يوتيوب", "YouTube", "▶️"), ("instagram", "إنستغرام", "Instagram", "📷"),
        ("facebook", "فيسبوك", "Facebook", "👥"), ("messenger", "ماسنجر", "Messenger", "💬"), ("x", "إكس", "X", "✖️"), ("tiktok", "تيك توك", "TikTok", "🎵"),
        ("snapchat", "سناب شات", "Snapchat", "👻"), ("gmail", "جيميل", "Gmail", "✉️"), ("maps", "الخرائط", "Maps", "🗺️"), ("chrome", "كروم", "Chrome", "🌐"),
        ("camera", "الكاميرا", "Camera", "📷"), ("calculator", "الحاسبة", "Calculator", "🧮"), ("calendar", "التقويم", "Calendar", "📅"), ("clock", "الساعة", "Clock", "⏰"),
        ("settings", "الإعدادات", "Settings", "⚙️"), ("playstore", "متجر Play", "Play Store", "🛍️"), ("photos", "الصور", "Photos", "🖼️"), ("files", "الملفات", "Files", "📁"),
        ("contacts", "جهات الاتصال", "Contacts", "📇"), ("phone", "الهاتف", "Phone", "📞"), ("messages", "الرسائل", "Messages", "💬"), ("spotify", "سبوتيفاي", "Spotify", "🎧"),
        ("netflix", "نتفليكس", "Netflix", "🎬"), ("shahid", "شاهد", "Shahid", "📺"), ("careem", "كريم", "Careem", "🚕"), ("uber", "أوبر", "Uber", "🚘"),
        ("waze", "ويز", "Waze", "🚗"), ("viber", "فايبر", "Viber", "📞"), ("drive", "درايف", "Drive", "☁️"), ("keep", "Keep", "Keep", "📝"),
        ("translate", "الترجمة", "Translate", "🌐"), ("anghami", "أنغامي", "Anghami", "🎶"), ("linkedin", "لينكدإن", "LinkedIn", "💼")]
for cid, ar, en, g in APPS:
    add(f"open_{cid}", "apps", f"افتح {ar}", f"Open {en}", f"يفتح تطبيق {ar} مباشرة.", f"Opens {en}.", g, [S("apps.open_app", name=en)])
add("open_ask", "apps", "افتح تطبيقًا بالاسم", "Open an app by name", "يسألك عن اسم التطبيق ويفتحه.", "Asks for an app name and opens it.", "📱", [ask("اسم التطبيق؟", "App name?"), S("apps.open_app", name="{{input}}")])

# ---------------------------------------------------------------- web
SEARCH = [("google", "ابحث في Google", "Search Google", "🔎", "https://www.google.com/search?q="), ("youtube", "ابحث في يوتيوب", "Search YouTube", "▶️", "https://www.youtube.com/results?search_query="),
          ("wiki_ar", "ويكيبيديا العربية", "Arabic Wikipedia", "📚", "https://ar.wikipedia.org/w/index.php?search="), ("wiki_en", "ويكيبيديا الإنجليزية", "English Wikipedia", "📚", "https://en.wikipedia.org/w/index.php?search="),
          ("images", "بحث صور", "Image search", "🖼️", "https://www.google.com/search?tbm=isch&q="), ("news", "بحث الأخبار", "News search", "📰", "https://news.google.com/search?q="),
          ("scholar", "بحث علمي", "Scholar search", "🎓", "https://scholar.google.com/scholar?q="), ("github", "ابحث في GitHub", "Search GitHub", "💻", "https://github.com/search?q="),
          ("stackoverflow", "ابحث في Stack Overflow", "Search Stack Overflow", "🧑‍💻", "https://stackoverflow.com/search?q="), ("ddg", "بحث خاص (DuckDuckGo)", "Private search (DuckDuckGo)", "🦆", "https://duckduckgo.com/?q="),
          ("translate_web", "ترجمة Google على الويب", "Google Translate web", "🌐", "https://translate.google.com/?sl=auto&tl=ar&text="), ("dictionary", "معنى كلمة", "Define a word", "📖", "https://www.google.com/search?q=define+"),
          ("recipes", "ابحث عن وصفة", "Find a recipe", "🍳", "https://www.google.com/search?q=recipe+"), ("playstore_search", "ابحث في متجر Play", "Search Play Store", "🛍️", "https://play.google.com/store/search?q="),
          ("maps_search", "ابحث في الخرائط", "Search Maps", "🗺️", "https://www.google.com/maps/search/")]
for cid, ar, en, g, base in SEARCH:
    add(f"search_{cid}", "web", ar, en, "يسألك عمّا تبحث عنه ثم يفتح النتائج.", "Asks what to look for and opens results.", g,
        [ask("عن ماذا تبحث؟", "Search for?"), S("text.url_encode", text="{{input}}"), setv("q"), S("web.open_url", url=base + "{{q}}")])
    add(f"search_{cid}_clip", "web", f"{ar} عن المنسوخ", f"{en} for clipboard", "يبحث عن النص المنسوخ مباشرة.", "Searches the clipboard text.", g,
        [S("device.paste"), S("text.url_encode", text="{{input}}"), setv("q"), S("web.open_url", url=base + "{{q}}")])
SITES = [("wiki_random", "مقالة عشوائية", "Random article", "🎲", "https://ar.wikipedia.org/wiki/Special:Random"), ("speedtest", "اختبار سرعة الإنترنت", "Internet speed test", "🚀", "https://fast.com"),
         ("gnews", "آخر الأخبار", "Top news", "📰", "https://news.google.com/?hl=ar"), ("currency", "أسعار العملات", "Exchange rates", "💱", "https://www.google.com/search?q=USD+to+IQD"),
         ("gold", "سعر الذهب", "Gold price", "🥇", "https://www.google.com/search?q=gold+price+today"), ("football", "نتائج المباريات", "Football scores", "⚽", "https://www.google.com/search?q=football+scores+today")]
for cid, ar, en, g, url in SITES:
    add(f"site_{cid}", "web", ar, en, "يفتح الصفحة مباشرة.", "Opens the page directly.", g, [S("web.open_url", url=url)])
add("open_clip_link", "web", "افتح الرابط المنسوخ", "Open copied link", "يفتح أول رابط في الحافظة.", "Opens the first link on the clipboard.", "🔗",
    [S("device.paste"), S("text.extract", text="{{input}}", kind="URLs"), get("{{input}}", "0"), S("web.open_url", url="{{input}}")])
add("site_status", "web", "هل الموقع يعمل؟", "Is the site up?", "يتحقق من استجابة موقع.", "Checks whether a site responds.", "🩺",
    [ask("رابط الموقع؟", "Site URL?", "https://"), setv("u"), S("web.get_contents", url="{{u}}", method="GET", headers="", body=""), show("✅ الموقع يعمل", "✅ Site is up")])
add("page_text", "web", "اجلب نص صفحة", "Fetch a page's text", "يجلب محتوى صفحة ويعرضه.", "Fetches a page and shows its content.", "📄",
    [ask("الرابط؟", "URL?", "https://"), S("web.get_contents", url="{{input}}", method="GET", headers="", body=""), S("interaction.show_result", text="{{input}}")])

# ---------------------------------------------------------------- text
LANGS = [("ar", "العربية", "Arabic"), ("en", "الإنجليزية", "English"), ("fr", "الفرنسية", "French"), ("es", "الإسبانية", "Spanish"), ("de", "الألمانية", "German"),
         ("tr", "التركية", "Turkish"), ("fa", "الفارسية", "Persian"), ("ur", "الأردية", "Urdu"), ("hi", "الهندية", "Hindi"), ("ru", "الروسية", "Russian"),
         ("zh", "الصينية", "Chinese"), ("ja", "اليابانية", "Japanese"), ("ko", "الكورية", "Korean"), ("it", "الإيطالية", "Italian"), ("pt", "البرتغالية", "Portuguese"),
         ("nl", "الهولندية", "Dutch"), ("id", "الإندونيسية", "Indonesian"), ("ms", "الملايوية", "Malay"), ("sv", "السويدية", "Swedish"), ("el", "اليونانية", "Greek")]
for code, ar, en in LANGS:
    add(f"translate_clip_{code}", "text", f"ترجم المنسوخ إلى {ar}", f"Translate clipboard to {en}", f"يترجم النص المنسوخ إلى {ar} وينسخ الترجمة.", f"Translates the clipboard to {en} and copies it.", "🌐",
        [S("device.paste"), S("text.translate", text="{{input}}", to=code), S("device.copy", text="{{input}}"), S("interaction.show_result", text="{{input}}")])
for code, ar, en in LANGS[:6]:
    add(f"translate_ask_{code}", "text", f"ترجم جملة إلى {ar}", f"Translate a phrase to {en}", "يسألك عن النص ثم يترجمه.", "Asks for text, then translates it.", "🈯",
        [ask("النص؟", "Text?"), S("text.translate", text="{{input}}", to=code), S("interaction.show_result", text="{{input}}")])
add("translate_speak_en", "text", "ترجم وانطق بالإنجليزية", "Translate & speak English", "يترجم ما تكتبه للإنجليزية وينطقه.", "Translates to English and speaks it.", "🗣️",
    [ask("ماذا تريد أن تقول؟", "What do you want to say?"), S("text.translate", text="{{input}}", to="en"), S("media.speak_text", text="{{input}}")])
for mode, ar, en in [("UPPERCASE", "أحرف كبيرة", "UPPERCASE"), ("lowercase", "أحرف صغيرة", "lowercase"), ("TitleCase", "أول حرف كبير", "Title Case")]:
    add(f"case_{mode.lower()}", "text", f"المنسوخ إلى {ar}", f"Clipboard to {en}", "يحوّل حالة الأحرف الإنجليزية في الحافظة.", "Changes the clipboard's letter case.", "🔠",
        [S("device.paste"), S("text.case", text="{{input}}", mode=mode), S("device.copy", text="{{input}}"), S("interaction.show_result", text="{{input}}")])
add("word_count", "text", "عدّ الكلمات", "Word count", "يعدّ كلمات النص المنسوخ.", "Counts words on the clipboard.", "🔢", [S("device.paste"), S("text.split", text="{{input}}", separator=" "), S("list.count", items="{{input}}"), setv("n"), show("عدد الكلمات: {{n}}", "Words: {{n}}")])
add("line_count", "text", "عدّ الأسطر", "Line count", "يعدّ أسطر النص المنسوخ.", "Counts lines on the clipboard.", "🔢", [S("device.paste"), S("text.split", text="{{input}}", separator="\n"), S("list.count", items="{{input}}"), setv("n"), show("عدد الأسطر: {{n}}", "Lines: {{n}}")])
for kind, ar, en, g in [("URLs", "الروابط", "links", "🔗"), ("EmailAddresses", "الإيميلات", "emails", "📧"), ("PhoneNumbers", "أرقام الهواتف", "phone numbers", "📞")]:
    add(f"extract_{kind.lower()}", "text", f"استخرج {ar}", f"Extract {en}", f"يستخرج {ar} من النص المنسوخ.", f"Extracts {en} from the clipboard.", g,
        [S("device.paste"), S("text.extract", text="{{input}}", kind=kind), S("text.combine", items="{{input}}", separator="\n"), S("device.copy", text="{{input}}"), S("interaction.show_result", text="{{input}}")])
for t, ar, en in [("text.base64_encode", "ترميز Base64", "Base64 encode"), ("text.base64_decode", "فك Base64", "Base64 decode"), ("text.url_encode", "ترميز رابط", "URL encode"), ("text.url_decode", "فك ترميز رابط", "URL decode")]:
    add(t.split(".")[1], "text", f"{ar} للمنسوخ", f"{en} clipboard", "يحوّل النص المنسوخ وينسخ النتيجة.", "Converts the clipboard and copies the result.", "🔐",
        [S("device.paste"), S(t, text="{{input}}"), S("device.copy", text="{{input}}"), S("interaction.show_result", text="{{input}}")])
add("remove_spaces", "text", "إزالة المسافات", "Remove spaces", "يزيل كل المسافات من النص المنسوخ.", "Removes all spaces from the clipboard.", "✂️", [S("device.paste"), S("text.replace", text="{{input}}", find=" ", replace=""), S("device.copy", text="{{input}}"), S("interaction.show_result", text="{{input}}")])
add("remove_lines", "text", "دمج الأسطر", "Join lines", "يحوّل النص متعدد الأسطر إلى سطر واحد.", "Joins lines into one.", "↔️", [S("device.paste"), S("text.replace", text="{{input}}", find="\n", replace=" "), S("device.copy", text="{{input}}"), S("interaction.show_result", text="{{input}}")])
add("speak_ask", "text", "انطق نصًا", "Speak text", "يسألك عن نص وينطقه.", "Asks for text and speaks it.", "🗣️", [ask("النص؟", "Text?"), S("media.speak_text", text="{{input}}")])
add("speak_slow", "text", "انطق ببطء", "Speak slowly", "ينطق النص المنسوخ ببطء للتعلّم.", "Speaks the clipboard slowly.", "🐢", [S("device.paste"), S("media.speak_text", text="{{input}}", rate="0.6")])
add("text_to_note", "text", "احفظ المنسوخ كملاحظة", "Save clipboard as note", "يحفظ الحافظة في الملاحظات.", "Saves the clipboard to notes.", "📝", [S("device.paste"), S("notes.add", text="{{input}}"), show("تم الحفظ في الملاحظات", "Saved to notes")])
add("signature", "text", "انسخ توقيعي", "Copy my signature", "ينسخ توقيعًا جاهزًا (عدّله مرة واحدة).", "Copies a ready signature (edit once).", "✍️", [S("device.copy", text=L("مع خالص التحية،\nاسمك\nرقم هاتفك", "Best regards,\nYour name\nYour phone")), show("تم النسخ", "Copied")])
add("emoji_shrug", "text", "انسخ ¯\\_(ツ)_/¯", "Copy ¯\\_(ツ)_/¯", "ينسخ الوجه الشهير.", "Copies the shrug.", "🤷", [S("device.copy", text="¯\\_(ツ)_/¯")])
add("regex_test", "text", "اختبر تعبيرًا نمطيًا", "Test a regex", "يطبق نمطًا على النص المنسوخ.", "Runs a pattern on the clipboard.", "🧩", [S("device.paste"), setv("t"), ask("النمط؟", "Pattern?"), setv("p"), S("text.match_regex", text="{{t}}", pattern="{{p}}"), S("interaction.show_result", text="{{input}}")])

# ---------------------------------------------------------------- media
for w in [512, 1024, 1080, 2048]:
    add(f"resize_{w}", "media", f"تصغير صورة إلى {w}", f"Resize photo to {w}px", f"يغيّر عرض الصورة إلى {w} بكسل ويحفظها.", f"Resizes a photo to {w}px wide and saves it.", "🖼️",
        [S("media.pick_photo"), S("media.resize_image", image="{{input}}", width=str(w), height="0"), S("media.save_to_gallery", image="{{input}}")])
for fmt in ["PNG", "JPEG", "WEBP"]:
    add(f"convert_{fmt.lower()}", "media", f"تحويل صورة إلى {fmt}", f"Convert photo to {fmt}", f"يحوّل صيغة الصورة إلى {fmt} ويحفظها.", f"Converts a photo to {fmt}.", "🔄",
        [S("media.pick_photo"), S("media.convert_image_format", image="{{input}}", format=fmt), S("media.save_to_gallery", image="{{input}}")])
for deg in [90, 180, 270]:
    add(f"rotate_{deg}", "media", f"تدوير صورة {deg}°", f"Rotate photo {deg}°", f"يدوّر الصورة {deg} درجة ويحفظها.", f"Rotates a photo {deg}°.", "🔃",
        [S("media.pick_photo"), S("media.rotate_image", image="{{input}}", degrees=str(deg)), S("media.save_to_gallery", image="{{input}}")])
add("ocr_photo", "media", "نص من صورة", "Text from photo", "يستخرج النص من صورة وينسخه.", "Extracts text from a photo and copies it.", "🔤", [S("media.pick_photo"), S("media.recognize_text", image="{{input}}"), S("device.copy", text="{{input}}"), S("interaction.show_result", text="{{input}}")])
add("ocr_camera", "media", "صوّر واستخرج النص", "Snap & extract text", "يلتقط صورة ويستخرج النص منها.", "Takes a photo and extracts its text.", "📷", [S("device.take_photo"), S("media.recognize_text", image="{{input}}"), S("device.copy", text="{{input}}"), S("interaction.show_result", text="{{input}}")])
add("ocr_translate_ar", "media", "صوّر وترجم للعربية", "Snap & translate to Arabic", "يلتقط صورة لنص أجنبي ويترجمه.", "Photographs foreign text and translates it.", "🈂️", [S("device.take_photo"), S("media.recognize_text", image="{{input}}"), S("text.translate", text="{{input}}", to="ar"), S("interaction.show_result", text="{{input}}")])
add("ocr_translate_en", "media", "صوّر وترجم للإنجليزية", "Snap & translate to English", "يلتقط صورة لنص ويترجمه للإنجليزية.", "Photographs text and translates to English.", "🈂️", [S("device.take_photo"), S("media.recognize_text", image="{{input}}"), S("text.translate", text="{{input}}", to="en"), S("interaction.show_result", text="{{input}}")])
add("ocr_speak", "media", "اقرأ لي الورقة", "Read this page aloud", "يصوّر ورقة وينطق نصها.", "Photographs a page and reads it.", "👓", [S("device.take_photo"), S("media.recognize_text", image="{{input}}"), S("media.speak_text", text="{{input}}")])
add("scan_barcode", "media", "امسح باركود من صورة", "Scan barcode from photo", "يقرأ الباركود أو QR من صورة.", "Reads a barcode or QR from a photo.", "🏷️", [S("media.pick_photo"), S("media.scan_barcode", image="{{input}}"), S("interaction.show_result", text="{{input}}")])
add("scan_barcode_camera", "media", "صوّر وامسح QR", "Snap & scan QR", "يلتقط صورة ويقرأ رمز QR.", "Takes a photo and reads its QR.", "🔳", [S("device.take_photo"), S("media.scan_barcode", image="{{input}}"), setv("r"), S("device.copy", text="{{r}}"), S("interaction.show_result", text="{{r}}")])
add("qr_clip", "media", "QR من المنسوخ", "QR from clipboard", "ينشئ رمز QR من النص المنسوخ.", "Makes a QR code from the clipboard.", "🔳", [S("device.paste"), S("media.generate_qr_code", text="{{input}}", size="800"), S("media.save_to_gallery", image="{{input}}")])
add("qr_text", "media", "أنشئ رمز QR", "Create a QR code", "يسأل عن نص أو رابط وينشئ QR.", "Asks for text and makes a QR.", "🔳", [ask("النص أو الرابط؟", "Text or link?"), S("media.generate_qr_code", text="{{input}}", size="800"), S("media.save_to_gallery", image="{{input}}")])
add("qr_wifi", "media", "QR لشبكة الواي فاي", "Wi-Fi QR code", "ينشئ رمزًا يتصل به الضيوف بشبكتك.", "Lets guests join your Wi-Fi by scanning.", "📶",
    [ask("اسم الشبكة؟", "Network name?"), setv("s"), ask("كلمة المرور؟", "Password?"), setv("p"), S("media.generate_qr_code", text="WIFI:T:WPA;S:{{s}};P:{{p}};;", size="800"), S("media.save_to_gallery", image="{{input}}")])
add("qr_contact", "media", "QR لبطاقتي", "My contact QR", "ينشئ رمز QR باسمك ورقمك.", "QR with your name and number.", "📇",
    [ask("اسمك؟", "Your name?"), setv("n"), ask("رقمك؟", "Your number?"), setv("p"), S("media.generate_qr_code", text="MECARD:N:{{n}};TEL:{{p}};;", size="800"), S("media.save_to_gallery", image="{{input}}")])
add("qr_location", "media", "QR لموقعي", "QR of my location", "ينشئ QR يفتح موقعك الحالي.", "QR that opens your current location.", "📍", [S("device.get_location"), S("location.maps_link", query="{{input}}"), S("media.generate_qr_code", text="{{input}}", size="800"), S("media.save_to_gallery", image="{{input}}")])
for cmd, ar, en, g in [("Play", "تشغيل", "Play", "▶️"), ("Pause", "إيقاف مؤقت", "Pause", "⏸️"), ("Next", "التالي", "Next track", "⏭️"), ("Previous", "السابق", "Previous track", "⏮️")]:
    add(f"media_{cmd.lower()}", "media", f"الموسيقى: {ar}", f"Music: {en}", f"يرسل أمر {ar} للمشغّل الحالي.", f"Sends {en} to the current player.", g, [S("media.control", command=cmd)])
for s in [15, 30, 60, 300]:
    lbl = f"{s} ثانية" if s < 60 else f"{s // 60} دقيقة"
    add(f"record_{s}", "media", f"تسجيل صوتي {lbl}", f"Record {s}s voice memo", f"يسجّل مذكرة صوتية لمدة {lbl}.", f"Records a {s}-second memo.", "🎙️", [S("media.record_audio", seconds=str(s), filename="")])
add("photo_save", "media", "التقط صورة واحفظها", "Take & save photo", "يلتقط صورة ويحفظها في المعرض.", "Takes a photo and saves it.", "📸", [S("device.take_photo"), S("media.save_to_gallery", image="{{input}}")])
add("photo_share", "media", "التقط صورة وشاركها", "Take & share photo", "يلتقط صورة ثم يشاركها.", "Takes a photo and shares it.", "📤", [S("device.take_photo"), S("web.share", text="{{input}}")])
add("describe_photo", "media", "صف هذه الصورة", "Describe this photo", "يستخدم الذكاء الاصطناعي لوصف صورة (يحتاج مفتاحك).", "Uses AI to describe a photo (needs your key).", "🤖", [S("media.pick_photo"), S("vision.describe_image", image="{{input}}", prompt=L("صف هذه الصورة بالعربية باختصار", "Describe this image briefly")), S("interaction.show_result", text="{{input}}")])
add("describe_camera", "media", "ماذا أرى؟", "What am I looking at?", "يصوّر ويصف ما أمامك وينطقه (يحتاج مفتاحك).", "Photographs and describes the scene aloud.", "👁️", [S("device.take_photo"), S("vision.describe_image", image="{{input}}", prompt=L("صف ما في الصورة بالعربية باختصار", "Describe briefly what's in this image")), S("media.speak_text", text="{{input}}")])
add("square_crop", "media", "قص الصورة", "Crop a photo", "يقص هوامش الصورة 10٪ من كل جانب.", "Crops 10% off each side.", "✂️", [S("media.pick_photo"), S("media.crop_image", image="{{input}}", left="10", top="10", right="90", bottom="90"), S("media.save_to_gallery", image="{{input}}")])
add("list_voices", "media", "الأصوات المتاحة", "Available voices", "يعرض أصوات النطق في جهازك.", "Lists text-to-speech voices.", "🗣️", [S("media.list_voices"), S("text.combine", items="{{input}}", separator="\n"), S("interaction.show_result", text="{{input}}")])

# ---------------------------------------------------------------- math
def calc(id, ar, en, dar, den, g, prompts, expr, res_ar, res_en):
    steps = []
    for i, (par, pen, dflt) in enumerate(prompts):
        steps += [ask(par, pen, dflt), setv(f"v{i}")]
    steps += [S("math.calculate", expression=expr), setv("r"), show(res_ar, res_en)]
    add(id, "math", ar, en, dar, den, g, steps)

for p in [10, 15, 20]:
    calc(f"tip_{p}", f"بخشيش {p}٪", f"Tip {p}%", f"يحسب بخشيش {p}٪ من الفاتورة.", f"Calculates a {p}% tip.", "💵", [("قيمة الفاتورة؟", "Bill amount?", "")], f"{{{{v0}}}}*{p / 100}", "البخشيش: {{r}}", "Tip: {{r}}")
calc("split_bill", "تقسيم الحساب", "Split the bill", "يقسم الفاتورة على عدد الأشخاص.", "Splits a bill between people.", "🧾", [("المبلغ؟", "Amount?", ""), ("عدد الأشخاص؟", "People?", "2")], "{{v0}}/{{v1}}", "على كل شخص: {{r}}", "Each pays: {{r}}")
calc("percent_of", "نسبة مئوية من رقم", "Percent of a number", "كم يساوي س٪ من رقم.", "What is X% of a number.", "٪", [("النسبة؟", "Percent?", ""), ("من أي رقم؟", "Of what number?", "")], "{{v0}}/100*{{v1}}", "النتيجة: {{r}}", "Result: {{r}}")
calc("percent_change", "نسبة التغيّر", "Percent change", "نسبة الزيادة أو النقصان بين رقمين.", "Percent change between two numbers.", "📈", [("القيمة القديمة؟", "Old value?", ""), ("القيمة الجديدة؟", "New value?", "")], "({{v1}}-{{v0}})/{{v0}}*100", "التغيّر: {{r}}٪", "Change: {{r}}%")
calc("discount", "سعر بعد الخصم", "Price after discount", "يحسب السعر بعد نسبة الخصم.", "Price after a discount.", "🏷️", [("السعر؟", "Price?", ""), ("الخصم ٪؟", "Discount %?", "20")], "{{v0}}*(1-{{v1}}/100)", "السعر بعد الخصم: {{r}}", "Final price: {{r}}")
calc("vat_add", "إضافة ضريبة", "Add tax", "يضيف نسبة ضريبة إلى السعر.", "Adds tax to a price.", "🧾", [("السعر؟", "Price?", ""), ("الضريبة ٪؟", "Tax %?", "15")], "{{v0}}*(1+{{v1}}/100)", "مع الضريبة: {{r}}", "With tax: {{r}}")
calc("loan_payment", "قسط القرض الشهري", "Monthly loan payment", "يحسب القسط الشهري لقرض.", "Monthly payment for a loan.", "🏦", [("مبلغ القرض؟", "Loan amount?", ""), ("الفائدة السنوية ٪؟", "Annual interest %?", "8"), ("عدد الأشهر؟", "Months?", "60")],
     "{{v0}}*({{v1}}/1200)/(1-(1+{{v1}}/1200)^(0-{{v2}}))", "القسط الشهري: {{r}}", "Monthly payment: {{r}}")
calc("installment_simple", "تقسيط بدون فائدة", "Interest-free installments", "يقسم مبلغًا على عدد الأشهر.", "Divides an amount over months.", "📆", [("المبلغ؟", "Amount?", ""), ("عدد الأشهر؟", "Months?", "12")], "{{v0}}/{{v1}}", "القسط: {{r}} شهريًا", "{{r}} per month")
calc("compound", "الفائدة المركّبة", "Compound interest", "قيمة الاستثمار بعد سنوات.", "Investment value after years.", "📊", [("المبلغ؟", "Amount?", ""), ("العائد السنوي ٪؟", "Annual return %?", "7"), ("السنوات؟", "Years?", "10")], "{{v0}}*(1+{{v1}}/100)^{{v2}}", "القيمة: {{r}}", "Value: {{r}}")
calc("savings_goal", "هدف ادخار", "Savings goal", "كم تدّخر شهريًا لتصل لهدفك.", "Monthly saving to reach a goal.", "🐷", [("الهدف؟", "Goal amount?", ""), ("خلال كم شهر؟", "In how many months?", "12")], "{{v0}}/{{v1}}", "ادّخر {{r}} شهريًا", "Save {{r}} per month")
calc("bmi", "مؤشر كتلة الجسم", "BMI", "يحسب مؤشر كتلة الجسم.", "Calculates body mass index.", "⚖️", [("الوزن (كغ)؟", "Weight (kg)?", ""), ("الطول (سم)؟", "Height (cm)?", "")], "{{v0}}/(({{v1}}/100)^2)", "مؤشر كتلة الجسم: {{r}}", "BMI: {{r}}")
calc("age_years", "احسب عمري", "How old am I?", "من سنة الميلاد.", "From your birth year.", "🎂", [("سنة الميلاد؟", "Birth year?", "")], "2026-{{v0}}", "عمرك تقريبًا {{r}} سنة", "You're about {{r}}")
calc("fuel_cost", "كلفة الوقود للرحلة", "Trip fuel cost", "يحسب كلفة الوقود لمسافة.", "Fuel cost for a trip.", "⛽", [("المسافة كم؟", "Distance (km)?", ""), ("الاستهلاك لتر/100كم؟", "L per 100 km?", "8"), ("سعر اللتر؟", "Price per liter?", "")], "{{v0}}/100*{{v1}}*{{v2}}", "الكلفة: {{r}}", "Cost: {{r}}")
calc("fuel_economy", "استهلاك السيارة", "Fuel economy", "لتر لكل 100 كم من آخر تعبئة.", "Liters per 100 km.", "🚗", [("المسافة المقطوعة؟", "Distance (km)?", ""), ("لترات التعبئة؟", "Liters filled?", "")], "{{v1}}/{{v0}}*100", "{{r}} لتر لكل 100 كم", "{{r}} L/100 km")
calc("speed_calc", "السرعة المتوسطة", "Average speed", "من المسافة والزمن.", "From distance and time.", "🏎️", [("المسافة كم؟", "Distance (km)?", ""), ("الزمن بالدقائق؟", "Time (min)?", "")], "{{v0}}/({{v1}}/60)", "{{r}} كم/س", "{{r}} km/h")
calc("square_root", "الجذر التربيعي", "Square root", "", "", "√", [("الرقم؟", "Number?", "")], "{{v0}}^0.5", "√ = {{r}}", "√ = {{r}}")
calc("power", "الأُس", "Power", "", "", "xⁿ", [("الأساس؟", "Base?", ""), ("الأس؟", "Exponent?", "2")], "{{v0}}^{{v1}}", "= {{r}}", "= {{r}}")
calc("circle_area", "مساحة دائرة", "Circle area", "من نصف القطر.", "From the radius.", "⭕", [("نصف القطر؟", "Radius?", "")], "3.14159265*{{v0}}^2", "المساحة: {{r}}", "Area: {{r}}")
calc("room_area", "مساحة غرفة", "Room area", "الطول × العرض.", "Length × width.", "📐", [("الطول م؟", "Length (m)?", ""), ("العرض م؟", "Width (m)?", "")], "{{v0}}*{{v1}}", "المساحة: {{r}} م²", "Area: {{r}} m²")
calc("tiles_needed", "عدد البلاط", "Tiles needed", "عدد البلاطات لمساحة.", "Tiles for an area.", "🧱", [("المساحة م²؟", "Area (m²)?", ""), ("ضلع البلاطة سم؟", "Tile side (cm)?", "60")], "{{v0}}/(({{v1}}/100)^2)*1.1", "تحتاج تقريبًا {{r}} بلاطة (مع 10٪ هدر)", "About {{r}} tiles (10% waste)")
calc("paint_needed", "كمية الصبغ", "Paint needed", "لترات الصبغ لمساحة جدار.", "Liters of paint for a wall.", "🎨", [("مساحة الجدران م²؟", "Wall area (m²)?", ""), ("عدد الطبقات؟", "Coats?", "2")], "{{v0}}*{{v1}}/10", "تحتاج تقريبًا {{r}} لتر", "About {{r}} liters")
calc("electricity_cost", "كلفة الكهرباء", "Electricity cost", "كلفة جهاز شهريًا.", "Monthly cost of an appliance.", "💡", [("القدرة بالواط؟", "Watts?", ""), ("ساعات يوميًا؟", "Hours per day?", ""), ("سعر الكيلوواط ساعة؟", "Price per kWh?", "")], "{{v0}}/1000*{{v1}}*30*{{v2}}", "الكلفة الشهرية: {{r}}", "Monthly cost: {{r}}")
calc("generator_amps", "أمبيرات المولّدة", "Generator amps", "كم أمبير يحتاج جهاز (220 فولت).", "Amps a device needs at 220 V.", "🔌", [("القدرة بالواط؟", "Watts?", "")], "{{v0}}/220", "يحتاج {{r}} أمبير", "Needs {{r}} A")
calc("gold_value", "قيمة الذهب", "Gold value", "قيمة الذهب حسب الوزن والسعر.", "Gold value by weight and price.", "🥇", [("الوزن بالغرام؟", "Weight (g)?", ""), ("سعر الغرام؟", "Price per gram?", "")], "{{v0}}*{{v1}}", "القيمة: {{r}}", "Value: {{r}}")
calc("mithqal_to_g", "مثقال إلى غرام", "Mithqal to grams", "مثقال الذهب = 5 غرام.", "1 mithqal = 5 g.", "🥇", [("المثاقيل؟", "Mithqals?", "")], "{{v0}}*5", "{{r}} غرام", "{{r}} g")
calc("grade_avg", "معدل ثلاث درجات", "Average of 3 grades", "", "", "🎓", [("الدرجة 1؟", "Grade 1?", ""), ("الدرجة 2؟", "Grade 2?", ""), ("الدرجة 3؟", "Grade 3?", "")], "({{v0}}+{{v1}}+{{v2}})/3", "المعدل: {{r}}", "Average: {{r}}")
calc("calc_ask", "آلة حاسبة سريعة", "Quick calculator", "اكتب أي عملية مثل 12*(3+4).", "Type any expression like 12*(3+4).", "🧮", [("العملية؟", "Expression?", "")], "{{v0}}", "= {{r}}", "= {{r}}")
calc("days_to_hours", "أيام إلى ساعات", "Days to hours", "", "", "⏳", [("الأيام؟", "Days?", "")], "{{v0}}*24", "{{r}} ساعة", "{{r}} hours")
calc("hours_to_min", "ساعات إلى دقائق", "Hours to minutes", "", "", "⏳", [("الساعات؟", "Hours?", "")], "{{v0}}*60", "{{r}} دقيقة", "{{r}} minutes")
calc("min_to_hours", "دقائق إلى ساعات", "Minutes to hours", "", "", "⏳", [("الدقائق؟", "Minutes?", "")], "{{v0}}/60", "{{r}} ساعة", "{{r}} hours")
CONV = [("km", "mi", "كيلومتر", "ميل", "Kilometers", "miles", 0.621371), ("m", "ft", "متر", "قدم", "Meters", "feet", 3.28084), ("cm", "in", "سنتيمتر", "إنش", "Centimeters", "inches", 0.393701),
        ("kg", "lb", "كيلوغرام", "باوند", "Kilograms", "pounds", 2.20462), ("g", "oz", "غرام", "أونصة", "Grams", "ounces", 0.035274), ("l", "gal", "لتر", "غالون", "Liters", "gallons", 0.264172),
        ("kmh", "mph", "كم/س", "ميل/س", "km/h", "mph", 0.621371), ("m2", "ft2", "متر مربع", "قدم مربع", "Square meters", "square feet", 10.7639), ("dunam", "m2b", "دونم", "متر مربع", "Dunams", "square meters", 2500),
        ("gb", "mb", "غيغابايت", "ميغابايت", "Gigabytes", "megabytes", 1024), ("hp", "kw", "حصان", "كيلوواط", "Horsepower", "kilowatts", 0.7457), ("ton", "kgt", "طن", "كيلوغرام", "Tons", "kilograms", 1000)]
for a, b, aar, bar, aen, ben, f in CONV:
    calc(f"conv_{a}_{b}", f"{aar} ← {bar}".replace("←", "إلى"), f"{aen} to {ben}", "", "", "📏", [(f"كم {aar}؟", f"How many {aen.lower()}?", "")], f"{{{{v0}}}}*{f}", f"{{{{r}}}} {bar}", f"{{{{r}}}} {ben}")
    calc(f"conv_{b}_{a}", f"{bar} إلى {aar}", f"{ben.capitalize()} to {aen.lower()}", "", "", "📏", [(f"كم {bar}؟", f"How many {ben}?", "")], f"{{{{v0}}}}/{f}", f"{{{{r}}}} {aar}", f"{{{{r}}}} {aen.lower()}")
calc("conv_c_f", "مئوي إلى فهرنهايت", "Celsius to Fahrenheit", "", "", "🌡️", [("درجة مئوية؟", "°C?", "")], "{{v0}}*9/5+32", "{{r}}°F", "{{r}}°F")
calc("conv_f_c", "فهرنهايت إلى مئوي", "Fahrenheit to Celsius", "", "", "🌡️", [("فهرنهايت؟", "°F?", "")], "({{v0}}-32)*5/9", "{{r}}°C", "{{r}}°C")
calc("usd_iqd", "دولار إلى دينار", "USD to IQD", "بسعر صرف تدخله.", "At a rate you enter.", "💱", [("المبلغ بالدولار؟", "USD amount?", ""), ("سعر الصرف لكل 100 دولار؟", "IQD per 100 USD?", "150000")], "{{v0}}*{{v1}}/100", "{{r}} دينار", "{{r}} IQD")
calc("iqd_usd", "دينار إلى دولار", "IQD to USD", "بسعر صرف تدخله.", "At a rate you enter.", "💱", [("المبلغ بالدينار؟", "IQD amount?", ""), ("سعر الصرف لكل 100 دولار؟", "IQD per 100 USD?", "150000")], "{{v0}}/{{v1}}*100", "{{r}} دولار", "{{r}} USD")
add("random_1_10", "math", "رقم عشوائي 1-10", "Random 1-10", "", "", "🎲", [S("math.random", min="1", max="10"), setv("r"), show("{{r}}", "{{r}}")])
add("random_1_100", "math", "رقم عشوائي 1-100", "Random 1-100", "", "", "🎲", [S("math.random", min="1", max="100"), setv("r"), show("{{r}}", "{{r}}")])
add("random_range", "math", "رقم عشوائي بين حدّين", "Random in a range", "", "", "🎲", [ask("من؟", "From?", "1"), setv("a"), ask("إلى؟", "To?", "100"), setv("b"), S("math.random", min="{{a}}", max="{{b}}"), setv("r"), show("{{r}}", "{{r}}")])

# ---------------------------------------------------------------- health
add("water_reminders", "health", "تذكيرات شرب الماء", "Water reminders", "يضبط 6 منبّهات يومية لشرب الماء.", "Sets 6 daily water alarms.", "💧",
    [S("device.set_alarm", hour=str(h), minute="0", label=L("اشرب كوب ماء 💧", "Drink water 💧"), days="الأحد,الاثنين,الثلاثاء,الأربعاء,الخميس,الجمعة,السبت") for h in [9, 11, 13, 15, 17, 19]])
add("breathing_478", "health", "تنفّس 4-7-8", "4-7-8 breathing", "يرشدك صوتيًا في 4 دورات تنفّس للاسترخاء.", "Guides 4 relaxing breath cycles aloud.", "🌬️",
    [S("control.repeat", count="4"), S("media.speak_text", text=L("شهيق", "Breathe in")), S("scripting.wait", seconds="4"), S("media.speak_text", text=L("احبس", "Hold")), S("scripting.wait", seconds="7"), S("media.speak_text", text=L("زفير", "Breathe out")), S("scripting.wait", seconds="8"), S("control.end_repeat"), S("media.speak_text", text=L("أحسنت", "Well done"))])
add("box_breathing", "health", "تنفّس المربع", "Box breathing", "4 ثوانٍ شهيق، حبس، زفير، حبس.", "4-4-4-4 breathing, 5 rounds.", "⬜",
    [S("control.repeat", count="5"), S("media.speak_text", text=L("شهيق", "In")), S("scripting.wait", seconds="4"), S("media.speak_text", text=L("احبس", "Hold")), S("scripting.wait", seconds="4"), S("media.speak_text", text=L("زفير", "Out")), S("scripting.wait", seconds="4"), S("media.speak_text", text=L("احبس", "Hold")), S("scripting.wait", seconds="4"), S("control.end_repeat")])
add("eye_202020", "health", "راحة العين 20-20-20", "20-20-20 eye break", "كل 20 دقيقة انظر بعيدًا 20 ثانية.", "Every 20 min, look away for 20 s.", "👀", [S("device.set_timer", seconds="1200", label=L("انظر بعيدًا 20 ثانية 👀", "Look away for 20 s 👀"))])
add("stretch_timer", "health", "تذكير التمدد", "Stretch reminder", "مؤقت ساعة للنهوض والتمدد.", "Hourly reminder to stand and stretch.", "🧘", [S("device.set_timer", seconds="3600", label=L("قم وتمدد 🧘", "Stand and stretch 🧘"))])
add("plank_60", "health", "تمرين بلانك دقيقة", "1-minute plank", "عدّ تنازلي صوتي للبلانك.", "Spoken countdown for a plank.", "🏋️", [S("media.speak_text", text=L("ابدأ", "Start")), S("scripting.wait", seconds="30"), S("media.speak_text", text=L("نصف الوقت", "Halfway")), S("scripting.wait", seconds="30"), S("media.speak_text", text=L("انتهى، أحسنت", "Done, great job")), S("device.vibrate", milliseconds="500")])
add("hiit_20", "health", "تمرين متقطع 8 جولات", "HIIT 8 rounds", "20 ثانية تمرين و10 راحة × 8.", "20 s work, 10 s rest × 8.", "🔥",
    [S("control.repeat", count="8"), S("media.speak_text", text=L("ابدأ", "Go")), S("scripting.wait", seconds="20"), S("device.vibrate", milliseconds="300"), S("media.speak_text", text=L("راحة", "Rest")), S("scripting.wait", seconds="10"), S("control.end_repeat"), S("media.speak_text", text=L("انتهى التمرين", "Workout complete"))])
add("walk_30", "health", "مشي 30 دقيقة", "30-minute walk", "مؤقت ونصف الطريق للعودة.", "Turns back at 15 min.", "🚶", [S("media.speak_text", text=L("بداية المشي", "Walk started")), S("device.set_timer", seconds="900", label=L("ارجع الآن", "Turn back now"))])
add("meds_morning", "health", "تذكير دواء الصباح", "Morning medicine", "منبّه يومي 8:00.", "Daily 8:00 alarm.", "💊", [S("device.set_alarm", hour="8", minute="0", label=L("دواء الصباح 💊", "Morning meds 💊"), days="الأحد,الاثنين,الثلاثاء,الأربعاء,الخميس,الجمعة,السبت")])
add("meds_night", "health", "تذكير دواء المساء", "Evening medicine", "منبّه يومي 21:00.", "Daily 21:00 alarm.", "💊", [S("device.set_alarm", hour="21", minute="0", label=L("دواء المساء 💊", "Evening meds 💊"), days="الأحد,الاثنين,الثلاثاء,الأربعاء,الخميس,الجمعة,السبت")])
add("meds_8h", "health", "دواء كل 8 ساعات", "Medicine every 8 hours", "مؤقت 8 ساعات للجرعة القادمة.", "8-hour timer for the next dose.", "⏲️", [S("device.set_timer", seconds="28800", label=L("الجرعة التالية", "Next dose"))])
add("sleep_calc", "health", "متى أنام؟", "When should I sleep?", "يقترح وقت النوم لتستيقظ بين دورات النوم.", "Suggests bedtimes by 90-min cycles.", "🛏️",
    [ask("متى تريد الاستيقاظ؟ (ساعة 0-23)", "Wake-up hour (0-23)?", "6"), setv("w"), S("math.calculate", expression="({{w}}+24-7.5-0.25)%24"), setv("a"), S("math.calculate", expression="({{w}}+24-6-0.25)%24"), setv("b"),
     show("نم الساعة {{a}} (5 دورات) أو {{b}} (4 دورات)", "Sleep at {{a}} (5 cycles) or {{b}} (4 cycles)")])
add("bedtime", "health", "وقت النوم", "Bedtime", "وضع الاهتزاز وسطوع منخفض ومنبّه الصباح.", "Vibrate, dim screen, morning alarm.", "🌙",
    [S("device.set_ringer_mode", mode="Vibrate"), S("device.set_brightness", percent="3"), S("device.set_alarm", hour="6", minute="30", label=L("صباح الخير", "Good morning"), days=""), notify("تصبح على خير", "Good night", "منبّه الصباح 6:30", "Alarm set for 6:30")])
add("water_intake", "health", "كم ماء أحتاج؟", "How much water?", "حسب وزنك (35 مل لكل كغ).", "35 ml per kg of body weight.", "💧", [ask("وزنك كغ؟", "Weight (kg)?"), setv("w"), S("math.calculate", expression="{{w}}*0.035"), setv("r"), show("تحتاج حوالي {{r}} لتر يوميًا", "About {{r}} L per day")])
add("calories_walk", "health", "سعرات المشي", "Walking calories", "تقدير السعرات المحروقة.", "Estimated calories burned.", "🔥", [ask("وزنك كغ؟", "Weight (kg)?"), setv("w"), ask("دقائق المشي؟", "Minutes walked?", "30"), setv("m"), S("math.calculate", expression="3.5*{{w}}*3.5/200*{{m}}"), setv("r"), show("حوالي {{r}} سعرة", "About {{r}} kcal")])
add("heart_zone", "health", "نطاق نبض التمرين", "Training heart zone", "70-85٪ من أقصى نبض.", "70–85% of max heart rate.", "❤️", [ask("عمرك؟", "Age?"), setv("a"), S("math.calculate", expression="(220-{{a}})*0.7"), setv("l"), S("math.calculate", expression="(220-{{a}})*0.85"), setv("h"), show("نطاقك: {{l}} – {{h}} نبضة/دقيقة", "Zone: {{l}}–{{h}} bpm")])
add("gratitude", "health", "دفتر الامتنان", "Gratitude journal", "يسأل عن شيء تمتن له ويحفظه.", "Saves one thing you're grateful for.", "🙏", [ask("ما الشيء الذي تمتن له اليوم؟", "What are you grateful for today?"), setv("g"), S("date.current", format="yyyy-MM-dd"), setv("d"), S("notes.add", text="🙏 {{d}}: {{g}}")])
add("mood_log", "health", "سجّل مزاجي", "Log my mood", "يختار مزاجك ويحفظه مع التاريخ.", "Pick a mood, saved with the date.", "🙂", [S("interaction.choose", items=L("😄 ممتاز\n🙂 جيد\n😐 عادي\n😔 متعب\n😣 سيئ", "😄 Great\n🙂 Good\n😐 Okay\n😔 Tired\n😣 Bad"), prompt=L("كيف مزاجك؟", "How do you feel?")), setv("m"), S("date.current", format="yyyy-MM-dd HH:mm"), setv("d"), S("notes.add", text="{{d}} — {{m}}")])
add("posture", "health", "تذكير الجلسة الصحيحة", "Posture reminder", "مؤقت 30 دقيقة لتعديل الجلسة.", "30-minute posture check.", "🪑", [S("device.set_timer", seconds="1800", label=L("عدّل جلستك 🪑", "Fix your posture 🪑"))])

# ---------------------------------------------------------------- work
add("quick_note", "work", "ملاحظة سريعة", "Quick note", "يسأل عن نص ويحفظه كملاحظة.", "Saves a quick note.", "📝", [ask("الملاحظة؟", "Note?"), S("notes.add", text="{{input}}"), show("تم الحفظ", "Saved")])
add("quick_task", "work", "مهمة سريعة", "Quick task", "يضيف مهمة جديدة.", "Adds a new task.", "✅", [ask("المهمة؟", "Task?"), S("tasks.add", text="{{input}}"), show("تمت الإضافة", "Added")])
add("task_clip", "work", "المنسوخ كمهمة", "Clipboard to task", "يحوّل النص المنسوخ إلى مهمة.", "Turns the clipboard into a task.", "✅", [S("device.paste"), S("tasks.add", text="{{input}}")])
add("shopping_item", "work", "أضف لقائمة التسوق", "Add to shopping list", "يضيف غرضًا كمهمة تسوق.", "Adds an item as a shopping task.", "🛒", [ask("ماذا تشتري؟", "What to buy?"), S("tasks.add", text="🛒 {{input}}")])
add("shopping_multi", "work", "قائمة تسوق كاملة", "Full shopping list", "اكتب الأغراض مفصولة بفاصلة.", "Comma-separated items, one task each.", "🛒",
    [ask("الأغراض (افصل بفاصلة)؟", "Items (comma-separated)?"), S("text.split", text="{{input}}", separator=","), S("control.repeat_each", items="{{input}}"), S("tasks.add", text="🛒 {{repeat_item}}"), S("control.end_repeat"), show("أُضيفت القائمة", "List added")])
add("journal", "work", "مذكرات اليوم", "Daily journal", "يحفظ مذكرة بتاريخ اليوم.", "Saves a dated journal entry.", "📔", [S("date.current", format="EEEE yyyy-MM-dd"), setv("d"), ask("كيف كان يومك؟", "How was your day?"), setv("j"), S("notes.add", text="📔 {{d}}\n{{j}}")])
add("work_start", "work", "سجّل بداية الدوام", "Log work start", "يحفظ وقت بدء العمل.", "Logs when you start work.", "🟢", [S("date.current", format="yyyy-MM-dd HH:mm"), setv("t"), S("notes.add", text=L("🟢 بداية الدوام {{t}}", "🟢 Started work {{t}}")), show("سُجّل {{t}}", "Logged {{t}}")])
add("work_end", "work", "سجّل نهاية الدوام", "Log work end", "يحفظ وقت انتهاء العمل.", "Logs when you finish work.", "🔴", [S("date.current", format="yyyy-MM-dd HH:mm"), setv("t"), S("notes.add", text=L("🔴 نهاية الدوام {{t}}", "🔴 Finished work {{t}}")), show("سُجّل {{t}}", "Logged {{t}}")])
add("focus_on", "work", "بدء التركيز", "Start focus", "صامت ومؤقت 50 دقيقة.", "Silent and a 50-minute timer.", "🎯", [S("device.set_ringer_mode", mode="Silent"), S("device.set_timer", seconds="3000", label=L("انتهى وقت التركيز", "Focus done"))])
add("focus_off", "work", "إنهاء التركيز", "End focus", "يعيد الرنين العادي.", "Restores the ringer.", "🔔", [S("device.set_ringer_mode", mode="Normal"), show("عاد الرنين", "Ringer back on")])
add("pomodoro_25", "work", "بومودورو 25", "Pomodoro 25", "25 دقيقة عمل.", "25 minutes of work.", "🍅", [S("device.set_ringer_mode", mode="Vibrate"), S("device.set_timer", seconds="1500", label=L("خذ استراحة 5 دقائق", "Take a 5-min break"))])
add("pomodoro_break", "work", "استراحة 5 دقائق", "5-minute break", "", "", "☕", [S("device.set_timer", seconds="300", label=L("عد للعمل", "Back to work"))])
add("pomodoro_long", "work", "استراحة طويلة", "Long break", "15 دقيقة بعد 4 جلسات.", "15 minutes after 4 sessions.", "🛋️", [S("device.set_timer", seconds="900", label=L("عد للعمل", "Back to work"))])
add("meeting_event", "work", "أضف اجتماعًا", "Add a meeting", "يسأل عن العنوان والوقت ويضيفه للتقويم.", "Adds a meeting to your calendar.", "📅",
    [ask("عنوان الاجتماع؟", "Meeting title?"), setv("t"), ask("البداية (yyyy-MM-dd HH:mm)؟", "Start (yyyy-MM-dd HH:mm)?"), setv("s"), ask("النهاية (yyyy-MM-dd HH:mm)؟", "End (yyyy-MM-dd HH:mm)?"), setv("e"),
     S("calendar.add_event", title="{{t}}", start="{{s}}", end="{{e}}", location="", notes="")])
add("today_events", "work", "مواعيد اليوم", "Today's events", "يعرض أحداث التقويم اليوم.", "Shows today's calendar events.", "🗓️",
    [S("date.current", format="yyyy-MM-dd"), setv("d"), S("calendar.find_events", start="{{d}} 00:00", end="{{d}} 23:59"), S("interaction.show_result", text="{{input}}")])
add("date_copy_iso", "work", "انسخ التاريخ", "Copy date", "ينسخ تاريخ اليوم yyyy-MM-dd.", "Copies today's date.", "📋", [S("date.current", format="yyyy-MM-dd"), S("device.copy", text="{{input}}")])
add("date_copy_full", "work", "انسخ التاريخ والوقت", "Copy date & time", "", "", "📋", [S("date.current", format="yyyy-MM-dd HH:mm"), S("device.copy", text="{{input}}")])
add("date_copy_long", "work", "انسخ التاريخ مكتوبًا", "Copy long date", "مثل: الخميس 17 ديسمبر 2026.", "e.g. Thursday 17 December 2026.", "📋", [S("date.current", format="EEEE d MMMM yyyy"), S("device.copy", text="{{input}}")])
add("week_number", "work", "رقم الأسبوع", "Week number", "", "", "📆", [S("date.current", format="w"), setv("w"), show("الأسبوع رقم {{w}}", "Week {{w}}")])
add("day_of_year", "work", "اليوم من السنة", "Day of year", "", "", "📆", [S("date.current", format="D"), setv("d"), show("اليوم رقم {{d}} من السنة", "Day {{d}} of the year")])
add("idea_capture", "work", "التقط فكرة", "Capture an idea", "يحفظ فكرة بسرعة مع الوقت.", "Saves an idea with a timestamp.", "💡", [ask("الفكرة؟", "Idea?"), setv("i"), S("date.current", format="yyyy-MM-dd HH:mm"), setv("t"), S("notes.add", text="💡 {{t}}: {{i}}")])
add("call_later", "work", "ذكّرني بالاتصال", "Remind me to call", "يسأل عن الاسم والدقائق.", "Asks who and when.", "📞", [ask("بمن تتصل؟", "Call whom?"), setv("n"), ask("بعد كم دقيقة؟", "In how many minutes?", "30"), setv("m"), S("math.calculate", expression="{{m}}*60"), S("device.set_timer", seconds="{{input}}", label=L("اتصل بـ {{n}}", "Call {{n}}"))])
add("deadline_note", "work", "موعد تسليم", "Deadline", "يضيف موعد تسليم للتقويم.", "Adds a deadline to your calendar.", "⏰", [ask("ما المهمة؟", "What's due?"), setv("t"), ask("الموعد (yyyy-MM-dd HH:mm)؟", "When (yyyy-MM-dd HH:mm)?"), setv("s"), S("calendar.add_event", title=L("📌 تسليم: {{t}}", "📌 Due: {{t}}"), start="{{s}}", end="{{s}}", location="", notes="")])
add("standup", "work", "ملاحظات الاجتماع اليومي", "Daily stand-up notes", "ماذا أنجزت، ماذا ستفعل، ما العوائق.", "Done / doing / blockers.", "🧍",
    [ask("ماذا أنجزت أمس؟", "Done yesterday?"), setv("a"), ask("ماذا ستفعل اليوم؟", "Doing today?"), setv("b"), ask("أي عوائق؟", "Blockers?"), setv("c"), S("text.text", text=L("أمس: {{a}}\nاليوم: {{b}}\nعوائق: {{c}}", "Yesterday: {{a}}\nToday: {{b}}\nBlockers: {{c}}")), S("device.copy", text="{{input}}"), S("interaction.show_result", text="{{input}}")])
add("expense_log", "work", "سجّل مصروف", "Log an expense", "يحفظ المبلغ والسبب في ملاحظة.", "Saves amount and reason in a note.", "💸", [ask("المبلغ؟", "Amount?"), setv("a"), ask("على ماذا؟", "For what?"), setv("w"), S("date.current", format="yyyy-MM-dd"), setv("d"), S("notes.add", text="💸 {{d}} — {{a}} — {{w}}")])

# ---------------------------------------------------------------- study
add("study_45", "study", "جلسة مذاكرة 45 دقيقة", "45-min study session", "صامت ومؤقت 45 دقيقة.", "Silent and a 45-minute timer.", "📚", [S("device.set_ringer_mode", mode="Silent"), S("device.set_timer", seconds="2700", label=L("استراحة 10 دقائق", "10-min break"))])
add("study_90", "study", "جلسة مذاكرة 90 دقيقة", "90-min deep study", "", "", "📚", [S("device.set_ringer_mode", mode="Silent"), S("device.set_timer", seconds="5400", label=L("استراحة 15 دقيقة", "15-min break"))])
add("exam_alarm", "study", "منبّه يوم الامتحان", "Exam day alarm", "منبّه 5:30 مع تذكير.", "5:30 alarm.", "📝", [S("device.set_alarm", hour="5", minute="30", label=L("يوم الامتحان، بالتوفيق!", "Exam day, good luck!"), days="")])
add("vocab_en", "study", "كلمة إنجليزية جديدة", "Learn an English word", "يترجم كلمة وينطقها ويحفظها.", "Translates, speaks and saves a word.", "🔤",
    [ask("الكلمة بالعربية؟", "Word in Arabic?"), setv("w"), S("text.translate", text="{{w}}", to="en"), setv("t"), S("media.speak_text", text="{{t}}", rate="0.8"), S("notes.add", text="🔤 {{w}} = {{t}}"), show("{{w}} = {{t}}", "{{w}} = {{t}}")])
add("vocab_ar", "study", "معنى كلمة إنجليزية", "Meaning of an English word", "يترجم كلمة إنجليزية للعربية.", "Translates an English word to Arabic.", "📖", [ask("الكلمة؟", "Word?"), setv("w"), S("text.translate", text="{{w}}", to="ar"), setv("t"), show("{{w}} = {{t}}", "{{w}} = {{t}}")])
add("pronounce", "study", "كيف تُنطق؟", "How to pronounce", "ينطق الكلمة الإنجليزية ببطء.", "Speaks an English word slowly.", "🗣️", [ask("الكلمة؟", "Word?"), S("media.speak_text", text="{{input}}", rate="0.6")])
add("spell_word", "study", "تهجئة كلمة", "Spell a word", "يفصل حروف الكلمة وينطقها.", "Spells a word letter by letter.", "🔡", [ask("الكلمة؟", "Word?"), S("text.split", text="{{input}}", separator=""), S("text.combine", items="{{input}}", separator=", "), S("media.speak_text", text="{{input}}", rate="0.7")])
add("times_table", "study", "تدريب جدول الضرب", "Times-table practice", "سؤال ضرب عشوائي مع التصحيح.", "A random multiplication quiz.", "✖️",
    [S("math.random", min="2", max="12"), setv("a"), S("math.random", min="2", max="12"), setv("b"), S("math.calculate", expression="{{a}}*{{b}}"), setv("c"),
     ask("كم {{a}} × {{b}}؟", "What is {{a}} × {{b}}?"), setv("u"), S("control.if", left="{{u}}", operator="equals", right="{{c}}"), show("صحيح ✅", "Correct ✅"), S("control.otherwise"), show("خطأ ❌ الجواب {{c}}", "Wrong ❌ it's {{c}}"), S("control.end_if")])
add("add_practice", "study", "تدريب الجمع", "Addition practice", "سؤال جمع عشوائي.", "A random addition quiz.", "➕",
    [S("math.random", min="10", max="99"), setv("a"), S("math.random", min="10", max="99"), setv("b"), S("math.calculate", expression="{{a}}+{{b}}"), setv("c"),
     ask("كم {{a}} + {{b}}؟", "What is {{a}} + {{b}}?"), setv("u"), S("control.if", left="{{u}}", operator="equals", right="{{c}}"), show("صحيح ✅", "Correct ✅"), S("control.otherwise"), show("خطأ ❌ الجواب {{c}}", "Wrong ❌ it's {{c}}"), S("control.end_if")])
add("sub_practice", "study", "تدريب الطرح", "Subtraction practice", "", "", "➖",
    [S("math.random", min="50", max="99"), setv("a"), S("math.random", min="1", max="49"), setv("b"), S("math.calculate", expression="{{a}}-{{b}}"), setv("c"),
     ask("كم {{a}} − {{b}}؟", "What is {{a}} − {{b}}?"), setv("u"), S("control.if", left="{{u}}", operator="equals", right="{{c}}"), show("صحيح ✅", "Correct ✅"), S("control.otherwise"), show("خطأ ❌ الجواب {{c}}", "Wrong ❌ it's {{c}}"), S("control.end_if")])
add("wiki_summary", "study", "ملخص من ويكيبيديا", "Wikipedia summary", "يجلب ملخص موضوع بالعربية.", "Fetches a topic summary.", "📚",
    [ask("الموضوع؟", "Topic?"), S("text.url_encode", text="{{input}}"), setv("q"), S("web.get_contents", url=L("https://ar.wikipedia.org/api/rest_v1/page/summary/{{q}}", "https://en.wikipedia.org/api/rest_v1/page/summary/{{q}}"), method="GET", headers="", body=""),
     S("data.parse_json", json="{{input}}"), get("{{input}}", "extract"), S("interaction.show_result", text="{{input}}")])
add("study_log", "study", "سجّل ما ذاكرته", "Log study session", "يحفظ المادة والمدة.", "Saves subject and duration.", "🗒️", [ask("المادة؟", "Subject?"), setv("s"), ask("كم دقيقة؟", "Minutes?"), setv("m"), S("date.current", format="yyyy-MM-dd"), setv("d"), S("notes.add", text="📚 {{d}} — {{s}} — {{m}} min")])
add("gpa_pct", "study", "النسبة من الدرجة", "Score percentage", "درجتك من الدرجة الكاملة.", "Your score as a percentage.", "🎓", [ask("درجتك؟", "Your score?"), setv("a"), ask("الدرجة الكاملة؟", "Out of?", "100"), setv("b"), S("math.calculate", expression="{{a}}/{{b}}*100"), setv("r"), show("{{r}}٪", "{{r}}%")])
add("read_aloud_clip_en", "study", "اقرأ الإنجليزي المنسوخ", "Read copied English", "ينطق النص الإنجليزي المنسوخ بسرعة مريحة.", "Reads copied English at a comfortable pace.", "🎧", [S("device.paste"), S("media.speak_text", text="{{input}}", rate="0.85")])
add("quran_juz_plan", "study", "خطة ختمة", "Khatmah plan", "كم صفحة يوميًا لختم القرآن (604 صفحة).", "Pages per day to finish (604 pages).", "📖", [ask("خلال كم يوم؟", "In how many days?", "30"), setv("d"), S("math.calculate", expression="604/{{d}}"), setv("r"), show("اقرأ {{r}} صفحة يوميًا", "Read {{r}} pages a day")])

# ---------------------------------------------------------------- fun
add("dice", "fun", "ارمِ النرد", "Roll a die", "", "", "🎲", [S("math.random", min="1", max="6"), setv("r"), show("🎲 {{r}}", "🎲 {{r}}")])
add("two_dice", "fun", "ارمِ نردين", "Roll two dice", "", "", "🎲", [S("math.random", min="1", max="6"), setv("a"), S("math.random", min="1", max="6"), setv("b"), S("math.calculate", expression="{{a}}+{{b}}"), setv("s"), show("🎲 {{a}} + {{b}} = {{s}}", "🎲 {{a}} + {{b}} = {{s}}")])
add("coin", "fun", "طرة لو كتبة", "Flip a coin", "", "", "🪙", [S("math.random", min="1", max="2"), S("control.if", left="{{input}}", operator="equals", right="1"), show("طرة 🪙", "Heads 🪙"), S("control.otherwise"), show("كتبة 🪙", "Tails 🪙"), S("control.end_if")])
add("pick_random", "fun", "اختر عشوائيًا من قائمة", "Pick from a list", "اكتب خيارات مفصولة بفاصلة.", "Comma-separated options.", "🎯",
    [ask("الخيارات (افصل بفاصلة)؟", "Options (comma-separated)?"), S("text.split", text="{{input}}", separator=","), setv("l"), S("list.count", items="{{l}}"), setv("n"), S("math.calculate", expression="{{n}}-1"), setv("mx"), S("math.random", min="0", max="{{mx}}"), setv("i"), get("{{l}}", "{{i}}"), setv("p"), show("🎯 {{p}}", "🎯 {{p}}")])
add("what_to_eat", "fun", "شنو ناكل اليوم؟", "What should we eat?", "يقترح أكلة عشوائية.", "Suggests a random meal.", "🍽️",
    [S("text.text", text=L("دولمة,برياني,كباب,تشريب,قوزي,مسكوف,باجة,فلافل,شاورما,بيتزا,برگر,مقلوبة,كبة,تمن ومرق", "Biryani,Kebab,Pizza,Burger,Falafel,Shawarma,Pasta,Sushi,Salad,Grilled fish,Tacos,Curry")),
     S("text.split", text="{{input}}", separator=","), setv("l"), S("list.count", items="{{l}}"), setv("n"), S("math.calculate", expression="{{n}}-1"), setv("mx"), S("math.random", min="0", max="{{mx}}"), setv("i"), get("{{l}}", "{{i}}"), setv("p"), show("🍽️ {{p}}", "🍽️ {{p}}")])
add("magic_ball", "fun", "الكرة السحرية", "Magic answer ball", "اسأل سؤال نعم/لا.", "Ask a yes/no question.", "🔮",
    [ask("اسأل سؤالك", "Ask your question"), S("text.text", text=L("أكيد,لا أظن,ربما,اسأل لاحقًا,بالتأكيد نعم,مستحيل,الأمل كبير,لا تعتمد على ذلك", "Yes,No,Maybe,Ask later,Definitely,No way,Looks good,Don't count on it")),
     S("text.split", text="{{input}}", separator=","), setv("l"), S("math.random", min="0", max="7"), setv("i"), get("{{l}}", "{{i}}"), setv("p"), show("🔮 {{p}}", "🔮 {{p}}")])
add("rps", "fun", "حجرة ورقة مقص", "Rock paper scissors", "العب ضد الهاتف.", "Play against the phone.", "✊",
    [S("interaction.choose", items=L("حجرة\nورقة\nمقص", "Rock\nPaper\nScissors"), prompt=L("اختر", "Choose")), setv("u"), S("text.text", text=L("حجرة,ورقة,مقص", "Rock,Paper,Scissors")), S("text.split", text="{{input}}", separator=","), setv("l"),
     S("math.random", min="0", max="2"), setv("i"), get("{{l}}", "{{i}}"), setv("c"), show("أنت: {{u}}\nالهاتف: {{c}}", "You: {{u}}\nPhone: {{c}}")])
add("guess_number", "fun", "خمّن الرقم", "Guess the number", "خمّن رقمًا من 1 إلى 10.", "Guess a number from 1 to 10.", "❓",
    [S("math.random", min="1", max="10"), setv("n"), ask("خمّن رقمًا من 1 إلى 10", "Guess 1–10"), setv("g"), S("control.if", left="{{g}}", operator="equals", right="{{n}}"), show("أحسنت! 🎉", "You got it! 🎉"), S("control.otherwise"), show("لا، كان {{n}}", "Nope, it was {{n}}"), S("control.end_if")])
add("random_team", "fun", "قسّم إلى فريقين", "Split into two teams", "يخلط الأسماء ويقسمها.", "Shuffles names into two teams.", "⚽",
    [ask("الأسماء (افصل بفاصلة)؟", "Names (comma-separated)?"), S("text.split", text="{{input}}", separator=","), S("control.repeat_each", items="{{input}}"), S("math.random", min="1", max="2"), S("text.text", text=L("{{repeat_item}} ← الفريق {{input}}", "{{repeat_item}} → Team {{input}}")), S("control.end_repeat"), S("text.combine", items="{{input}}", separator="\n"), S("interaction.show_result", text="{{input}}")])
add("countdown_10", "fun", "عدّ تنازلي صوتي", "Spoken countdown", "يعدّ من 10 إلى 1.", "Counts down from 10.", "🔟",
    [S("control.repeat", count="10"), S("math.calculate", expression="11-{{repeat_index}}"), S("media.speak_text", text="{{input}}"), S("scripting.wait", seconds="1"), S("control.end_repeat"), S("media.speak_text", text=L("انطلق!", "Go!"))])
add("compliment", "fun", "مجاملة لطيفة", "A kind word", "رسالة لطيفة عشوائية.", "A random kind message.", "💐",
    [S("text.text", text=L("أنت رائع اليوم,ابتسامتك تفرق,شغلك ممتاز,أنت أقوى مما تظن,يومك راح يكون حلو", "You're doing great,Your smile matters,Great work today,You're stronger than you think,Today will be good")),
     S("text.split", text="{{input}}", separator=","), setv("l"), S("math.random", min="0", max="4"), setv("i"), get("{{l}}", "{{i}}"), setv("p"), show("💐 {{p}}", "💐 {{p}}")])
add("lucky_color", "fun", "لون اليوم", "Color of the day", "", "", "🎨",
    [S("text.text", text=L("أحمر,أزرق,أخضر,أصفر,بنفسجي,برتقالي,وردي,فيروزي", "Red,Blue,Green,Yellow,Purple,Orange,Pink,Turquoise")), S("text.split", text="{{input}}", separator=","), setv("l"), S("math.random", min="0", max="7"), setv("i"), get("{{l}}", "{{i}}"), setv("p"), show("🎨 {{p}}", "🎨 {{p}}")])
add("party_mode", "fun", "وضع الحفلة", "Party mode", "صوت عالٍ وكشّاف يومض.", "Loud volume and flashing light.", "🎉",
    [S("device.set_volume", percent="100"), S("media.control", command="Play"), S("control.repeat", count="10"), S("device.torch", on="On"), S("scripting.wait", seconds="0.3"), S("device.torch", on="Off"), S("scripting.wait", seconds="0.3"), S("control.end_repeat")])
add("echo", "fun", "ردّد ورائي", "Echo me", "يكرر ما تكتبه بصوت مضحك.", "Repeats you in a funny voice.", "🦜", [ask("قل شيئًا", "Say something"), S("media.speak_text", text="{{input}}", pitch="1.8", rate="1.2")])
add("deep_voice", "fun", "صوت عميق", "Deep voice", "", "", "🎙️", [ask("قل شيئًا", "Say something"), S("media.speak_text", text="{{input}}", pitch="0.5", rate="0.9")])

# ---------------------------------------------------------------- dev
add("my_ip", "dev", "عنوان IP العام", "My public IP", "", "", "🌐", [S("web.get_contents", url="https://api.ipify.org", method="GET", headers="", body=""), setv("ip"), S("device.copy", text="{{ip}}"), show("IP: {{ip}} (نُسخ)", "IP: {{ip}} (copied)")])
add("http_get", "dev", "طلب GET", "HTTP GET", "", "", "📡", [ask("الرابط؟", "URL?", "https://"), S("web.get_contents", url="{{input}}", method="GET", headers="", body=""), S("interaction.show_result", text="{{input}}")])
add("http_post_json", "dev", "طلب POST بـ JSON", "HTTP POST JSON", "", "", "📡", [ask("الرابط؟", "URL?", "https://"), setv("u"), ask("JSON؟", "JSON body?", "{}"), setv("b"), S("web.get_contents", url="{{u}}", method="POST", headers="Content-Type: application/json", body="{{b}}"), S("interaction.show_result", text="{{input}}")])
add("json_key", "dev", "اقرأ مفتاح JSON", "Read a JSON key", "من JSON منسوخ ومسار مثل a.b.0.", "From copied JSON and a path like a.b.0.", "🧾", [S("device.paste"), S("data.parse_json", json="{{input}}"), setv("j"), ask("المسار؟", "Path?"), setv("p"), get("{{j}}", "{{p}}"), S("interaction.show_result", text="{{input}}")])
add("timestamp", "dev", "طابع زمني ISO", "ISO timestamp", "ينسخ الوقت بصيغة ISO-8601.", "Copies an ISO-8601 timestamp.", "🕒", [S("date.current", format="yyyy-MM-dd'T'HH:mm:ssXXX"), S("device.copy", text="{{input}}"), S("interaction.show_result", text="{{input}}")])
add("github_status", "dev", "حالة GitHub", "GitHub status", "", "", "🐙", [S("web.get_contents", url="https://www.githubstatus.com/api/v2/status.json", method="GET", headers="", body=""), S("data.parse_json", json="{{input}}"), get("{{input}}", "status.description"), S("interaction.show_result", text="{{input}}")])
add("random_password", "dev", "كلمة مرور عشوائية", "Random password", "ينشئ كلمة مرور عشوائية وينسخها.", "Generates and copies a random password.", "🔑",
    [S("math.random", min="100000000", max="999999999"), setv("a"), S("math.random", min="100000000", max="999999999"), setv("b"), S("text.base64_encode", text="{{a}}#{{b}}!"), S("text.replace", text="{{input}}", find="=", replace=""), S("device.copy", text="{{input}}"), show("نُسخت كلمة المرور", "Password copied")])
add("char_count", "dev", "عدد الأحرف", "Character count", "", "", "🔢", [S("device.paste"), S("text.split", text="{{input}}", separator=""), S("list.count", items="{{input}}"), setv("n"), show("{{n}} حرف", "{{n}} characters")])
add("run_intent_settings", "dev", "إعدادات المطوّر", "Developer options", "يفتح خيارات المطوّر.", "Opens developer options.", "🛠️", [S("device.run_intent", action="android.settings.APPLICATION_DEVELOPMENT_SETTINGS", package_name="", component="", data_uri="", mime_type="", extras="")])
add("intent_battery_opt", "dev", "تحسين البطارية للتطبيقات", "Battery optimization", "", "", "🔋", [S("device.run_intent", action="android.settings.IGNORE_BATTERY_OPTIMIZATION_SETTINGS", package_name="", component="", data_uri="", mime_type="", extras="")])
add("intent_storage", "dev", "إعدادات التخزين", "Storage settings", "", "", "💾", [S("device.run_intent", action="android.settings.INTERNAL_STORAGE_SETTINGS", package_name="", component="", data_uri="", mime_type="", extras="")])
add("intent_data_usage", "dev", "استهلاك البيانات", "Data usage", "", "", "📊", [S("device.run_intent", action="android.settings.DATA_USAGE_SETTINGS", package_name="", component="", data_uri="", mime_type="", extras="")])
add("intent_hotspot", "dev", "نقطة الاتصال", "Hotspot settings", "", "", "📡", [S("device.run_intent", action="android.settings.WIRELESS_SETTINGS", package_name="", component="", data_uri="", mime_type="", extras="")])
add("intent_display", "dev", "إعدادات الشاشة", "Display settings", "", "", "🖥️", [S("device.run_intent", action="android.settings.DISPLAY_SETTINGS", package_name="", component="", data_uri="", mime_type="", extras="")])
add("intent_sound", "dev", "إعدادات الصوت", "Sound settings", "", "", "🔈", [S("device.run_intent", action="android.settings.SOUND_SETTINGS", package_name="", component="", data_uri="", mime_type="", extras="")])
add("intent_location", "dev", "إعدادات الموقع", "Location settings", "", "", "📍", [S("device.run_intent", action="android.settings.LOCATION_SOURCE_SETTINGS", package_name="", component="", data_uri="", mime_type="", extras="")])
add("intent_apps", "dev", "كل التطبيقات", "All apps", "", "", "📱", [S("device.run_intent", action="android.settings.MANAGE_ALL_APPLICATIONS_SETTINGS", package_name="", component="", data_uri="", mime_type="", extras="")])
add("intent_date", "dev", "إعدادات التاريخ والوقت", "Date & time settings", "", "", "🕰️", [S("device.run_intent", action="android.settings.DATE_SETTINGS", package_name="", component="", data_uri="", mime_type="", extras="")])
add("intent_language", "dev", "إعدادات اللغة", "Language settings", "", "", "🌐", [S("device.run_intent", action="android.settings.LOCALE_SETTINGS", package_name="", component="", data_uri="", mime_type="", extras="")])
add("intent_nfc", "dev", "إعدادات NFC", "NFC settings", "", "", "📳", [S("device.run_intent", action="android.settings.NFC_SETTINGS", package_name="", component="", data_uri="", mime_type="", extras="")])
add("intent_airplane", "dev", "وضع الطيران", "Airplane mode settings", "", "", "✈️", [S("device.run_intent", action="android.settings.AIRPLANE_MODE_SETTINGS", package_name="", component="", data_uri="", mime_type="", extras="")])
add("intent_accessibility", "dev", "إعدادات إمكانية الوصول", "Accessibility settings", "", "", "♿", [S("device.run_intent", action="android.settings.ACCESSIBILITY_SETTINGS", package_name="", component="", data_uri="", mime_type="", extras="")])
add("intent_security", "dev", "إعدادات الأمان", "Security settings", "", "", "🔒", [S("device.run_intent", action="android.settings.SECURITY_SETTINGS", package_name="", component="", data_uri="", mime_type="", extras="")])
add("intent_vpn", "dev", "إعدادات VPN", "VPN settings", "", "", "🛡️", [S("device.run_intent", action="android.settings.VPN_SETTINGS", package_name="", component="", data_uri="", mime_type="", extras="")])

# ---------------------------------------------------------------- files
add("clip_pdf", "files", "المنسوخ إلى PDF", "Clipboard to PDF", "ينشئ ملف PDF من النص المنسوخ.", "Makes a PDF from the clipboard.", "📄", [S("device.paste"), S("file.make_pdf", text="{{input}}", filename="")])
add("note_pdf", "files", "نص إلى PDF", "Text to PDF", "يسأل عن نص وينشئ PDF.", "Asks for text and makes a PDF.", "📄", [ask("النص؟", "Text?"), S("file.make_pdf", text="{{input}}", filename="")])
add("clip_txt", "files", "المنسوخ إلى ملف نصي", "Clipboard to text file", "", "", "📃", [S("device.paste"), S("file.save", text="{{input}}", filename="note.txt")])
add("clip_zip", "files", "ضغط المنسوخ ZIP", "Zip the clipboard", "", "", "🗜️", [S("device.paste"), S("file.zip", text="{{input}}", entry_name="note.txt", filename="note.zip")])
add("unzip", "files", "فك ضغط ملف", "Unzip a file", "", "", "📦", [S("file.unzip"), S("interaction.show_result", text="{{input}}")])
add("open_file", "files", "اعرض ملفًا", "Show a file", "يختار ملفًا ويعرض محتواه.", "Picks a file and shows its contents.", "📂", [S("file.pick"), S("interaction.show_result", text="{{input}}")])
add("file_share", "files", "شارك ملفًا", "Share a file", "", "", "📤", [S("file.pick"), S("web.share", text="{{input}}")])
add("file_translate", "files", "ترجم ملفًا نصيًا", "Translate a text file", "يترجم ملف نصي للعربية.", "Translates a text file to Arabic.", "🌐", [S("file.pick"), S("text.translate", text="{{input}}", to="ar"), S("interaction.show_result", text="{{input}}")])
add("photo_pdf_text", "files", "صورة مستند إلى PDF", "Scan document to PDF", "يصوّر مستندًا ويحوّل نصه إلى PDF.", "Photographs a document and makes a PDF of its text.", "🧾", [S("device.take_photo"), S("media.recognize_text", image="{{input}}"), S("file.make_pdf", text="{{input}}", filename="")])
add("backup_notes_hint", "files", "صدّر مذكرة اليوم", "Export today's journal", "يحفظ نصًا بتاريخ اليوم كملف.", "Saves dated text as a file.", "💾", [S("date.current", format="yyyy-MM-dd"), setv("d"), ask("النص؟", "Text?"), S("file.save", text="{{input}}", filename="journal-{{d}}.txt")])

# ---------------------------------------------------------------- safety
add("sos_sms", "safety", "رسالة استغاثة بموقعي", "SOS with my location", "يرسل موقعك لرقم تختاره (يطلب تأكيدك).", "Texts your location to a number (asks to confirm).", "🆘",
    [S("device.get_location"), S("location.maps_link", query="{{input}}"), setv("u"), ask("رقم الشخص؟", "Number?"), setv("n"), S("communication.send_sms", to="{{n}}", body=L("أحتاج مساعدة! موقعي: {{u}}", "I need help! My location: {{u}}"))])
for num, ar, en, g in [("104", "الشرطة 104", "Police 104 (Iraq)", "🚓"), ("122", "الإسعاف 122", "Ambulance 122 (Iraq)", "🚑"), ("115", "الدفاع المدني 115", "Civil defense 115 (Iraq)", "🚒"), ("112", "الطوارئ 112", "Emergency 112", "🆘"), ("911", "الطوارئ 911", "Emergency 911", "🆘")]:
    add(f"call_{num}", "safety", f"اتصل بـ{ar}", f"Call {en}", "يتصل بالرقم بعد تأكيدك.", "Calls after you confirm.", g, [S("communication.call", number=num)])
add("loud_alarm", "safety", "إنذار صوتي عالٍ", "Loud alert", "أعلى صوت مع نداء متكرر.", "Max volume with repeated call-out.", "📢",
    [S("device.set_volume", percent="100"), S("control.repeat", count="5"), S("media.speak_text", text=L("انتبه! أحتاج مساعدة!", "Help! I need help!")), S("device.vibrate", milliseconds="800"), S("control.end_repeat")])
add("find_phone", "safety", "أين هاتفي؟", "Where's my phone?", "صوت عالٍ ووميض لتجد الهاتف.", "Loud sound and flashing to find the phone.", "🔎",
    [S("device.set_volume", percent="100"), S("device.set_ringer_mode", mode="Normal"), S("control.repeat", count="6"), S("media.speak_text", text=L("أنا هنا", "I'm here")), S("device.torch", on="On"), S("scripting.wait", seconds="0.5"), S("device.torch", on="Off"), S("control.end_repeat")])
add("safe_walk", "safety", "مشي آمن", "Safe walk", "يشارك موقعك ويضبط مؤقت تفقّد.", "Shares location and sets a check-in timer.", "🚶‍♀️",
    [S("device.get_location"), S("location.maps_link", query="{{input}}"), setv("u"), S("web.share", text=L("أنا أمشي الآن، هذا موقعي: {{u}}", "Walking now, here's my location: {{u}}")), S("device.set_timer", seconds="1200", label=L("طمّن أهلك أنك وصلت", "Check in that you arrived"))])
add("medical_info", "safety", "معلوماتي الطبية", "My medical info", "يعرض فصيلة الدم والحساسية (عدّلها مرة واحدة).", "Shows blood type and allergies (edit once).", "🩸", [show("فصيلة الدم: ؟\nالحساسية: لا يوجد\nرقم الطوارئ: ؟", "Blood type: ?\nAllergies: none\nEmergency contact: ?")])
add("first_aid_cpr", "safety", "إيقاع الإنعاش القلبي", "CPR rhythm", "إيقاع 110 ضغطة/دقيقة بالاهتزاز لمدة 30 ضغطة.", "Vibration beat at 110/min for 30 compressions.", "❤️‍🩹",
    [S("media.speak_text", text=L("اتصل بالإسعاف. ابدأ الضغط", "Call emergency services. Start compressions")), S("control.repeat", count="30"), S("device.vibrate", milliseconds="80"), S("scripting.wait", seconds="0.55"), S("control.end_repeat"), S("media.speak_text", text=L("نفَسين ثم كرر", "Two breaths, then repeat"))])
add("fake_call", "safety", "مكالمة وهمية للخروج", "Fake call escape", "بعد دقيقة يرن تنبيه لتجد عذرًا للمغادرة.", "A timer rings in a minute to give you an excuse.", "📲", [S("device.set_timer", seconds="60", label=L("مكالمة واردة", "Incoming call"))])


# ---------------------------------------------------------------- validation
def known_actions():
    import glob
    files = glob.glob(os.path.join(ROOT, "app/src/main/java/com/shortcutalter/app/platform/actions/*.kt")) + \
        glob.glob(os.path.join(ROOT, "core/src/main/kotlin/com/shortcutalter/core/**/*.kt"), recursive=True)
    acts = {}
    for f in files:
        s = open(f, encoding="utf-8").read()
        for m in re.finditer(r'ActionDefinition\(\s*(?:type\s*=\s*)?"([a-z_.0-9]+)"', s):
            nxt = s.find("ActionDefinition(", m.end())
            chunk = s[m.end(): nxt if nxt != -1 else m.end() + 2500][:2500]
            cut = chunk.find(") {")
            if cut != -1:
                chunk = chunk[:cut]
            acts[m.group(1)] = set(re.findall(r'ParamSpec\(\s*"([^"]+)"', chunk))
    acts.update({"control.if": {"left", "operator", "right"}, "control.otherwise": set(), "control.end_if": set(),
                 "control.repeat": {"count"}, "control.repeat_each": {"items"}, "control.end_repeat": set(), "control.stop": set()})
    return acts

def validate():
    acts = known_actions()
    ids, errs = set(), []
    for it in ITEMS:
        if it["id"] in ids:
            errs.append(f"duplicate id {it['id']}")
        ids.add(it["id"])
        stack = []
        for st in it["steps"]:
            t = st["t"]
            if t not in acts:
                errs.append(f"{it['id']}: unknown action {t}")
                continue
            for k in st["p"]:
                if k not in acts[t]:
                    errs.append(f"{it['id']}: {t} has no param {k}")
            if t == "control.if": stack.append("if")
            elif t in ("control.repeat", "control.repeat_each"): stack.append("rep")
            elif t == "control.otherwise":
                if not stack or stack[-1] != "if": errs.append(f"{it['id']}: stray otherwise")
            elif t == "control.end_if":
                if not stack or stack.pop() != "if": errs.append(f"{it['id']}: bad end_if")
            elif t == "control.end_repeat":
                if not stack or stack.pop() != "rep": errs.append(f"{it['id']}: bad end_repeat")
        if stack:
            errs.append(f"{it['id']}: unclosed block")
        if not it["steps"]:
            errs.append(f"{it['id']}: no steps")
    return errs

if __name__ == "__main__":
    errs = validate()
    if errs:
        print("\n".join(errs)); sys.exit(1)
    # Fill empty descriptions with a generic line so every card has one.
    for it in ITEMS:
        if not it["desc"]["ar"]:
            it["desc"] = L("اختصار جاهز، أضفه وعدّله كما تريد.", "Ready-made shortcut; add it and tweak as you like.")
    seen = {}
    for it in ITEMS:
        icon = EMAP.get(it["glyph"])
        if icon is None:
            print("no icon for", it["id"], it["glyph"]); sys.exit(1)
        it["glyph"] = "ic:" + icon
        n = seen.get(it["cat"], 0); seen[it["cat"]] = n + 1
        it["color"] = PALETTE[(list(CAT_ICON).index(it["cat"]) + n) % len(PALETTE)]
        it["name"] = clean(it["name"]); it["desc"] = clean(it["desc"])
        for st in it["steps"]:
            st["p"] = {k: clean(v) for k, v in st["p"].items()}
    counts = {}
    for it in ITEMS:
        counts[it["cat"]] = counts.get(it["cat"], 0) + 1
    data = {"version": 1, "categories": [{"id": c[0], "name": L(c[1], c[2]), "color": c[3], "icon": "ic:" + CAT_ICON[c[0]]} for c in CATS], "items": ITEMS}
    os.makedirs(os.path.dirname(OUT), exist_ok=True)
    with open(OUT, "w", encoding="utf-8") as f:
        json.dump(data, f, ensure_ascii=False, separators=(",", ":"))
    print(len(ITEMS), "shortcuts", counts)
