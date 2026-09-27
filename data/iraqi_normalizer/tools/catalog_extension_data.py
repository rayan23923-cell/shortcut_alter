"""Voice-command catalog extension for Shortcut Alter (data only).

Each I(...) is one intent in the same shape as `intent_catalog` entries in
iraqi_normalizer_master_v2.json. Patterns/templates are separated by "|".
Templates use {entity} slots; when omitted, patterns double as templates.

`android` is an implementation hint for whoever wires the intent into the
app (Intent action, Settings panel, permission) — nothing here is wired yet.

Safety levels (existing: none, confirmation_recommended):
    confirmation_required  money transfers, deleting data
    emergency_countdown    emergency calls: start after a short cancellable
                           countdown (~5 s) instead of a yes/no prompt, so a
                           real emergency isn't blocked and a misheard word
                           doesn't silently dial 911
"""

INTENTS = []


def I(id, category, name_ar, canonical, patterns, templates="", req="", opt="",
      pri=3, safety="none", android="", neg=""):
    split = lambda s: [x.strip() for x in s.split("|") if x.strip()]
    INTENTS.append({
        "id": id, "category": category, "name_ar": name_ar, "canonical": canonical,
        "patterns": split(patterns), "generation_templates": split(templates) or split(patterns),
        "entities": {"required": split(req.replace(",", "|")), "optional": split(opt.replace(",", "|"))},
        "priority": pri, "safety": safety, "android": android,
        "negative_examples": split(neg), "status": "data_only_not_wired",
    })


# Verified numbers (see EMERGENCY_NUMBERS in build_catalog_extension.py for sources).
# ============================================================ safety: emergency
# Generic "طوارئ" / "اتصل بالطوارئ" / "نجدة" stay with the app's EMERGENCY_SOS (user-configured
# number + messages); this intent is only for asking for 911 by name.
I("CALL_EMERGENCY_911", "safety", "اتصال برقم الطوارئ الموحد 911", "اتصل بتسعة واحد واحد",
  "اتصل بتسعة واحد واحد|دگ تسعة واحد واحد|اتصل بالرقم الموحد|دگ على الرقم الموحد|"
  "اتصل بالطوارئ الموحد|حولني للرقم الموحد|اتصل بتسع مية واحد وعشر",
  pri=5, safety="emergency_countdown", android="ACTION_CALL tel:911 (CALL_PHONE)",
  neg="شنو رقم الطوارئ|احفظ رقم الطوارئ|اتصل بالطوارئ")
I("CALL_POLICE", "safety", "اتصال بالشرطة 104", "اتصل بالشرطة",
  "اتصل بالشرطة|دگ على الشرطة|اتصل بالشرطة بسرعة|اتصل بمية واربعة|جيبلي الشرطة|اريد الشرطة|"
  "اتصل بالنجدة والشرطة|بلغ الشرطة|خابر الشرطة",
  pri=5, safety="emergency_countdown", android="ACTION_CALL tel:104 (or 911)")
I("CALL_AMBULANCE", "safety", "اتصال بالإسعاف 122", "اتصل بالاسعاف",
  "اتصل بالاسعاف|دگ على الاسعاف|اطلب اسعاف|جيبولي اسعاف|اريد سيارة اسعاف|اتصل بمية واثنين وعشرين|"
  "اتصل بالاسعاف بسرعة|اكو واحد يحتاج اسعاف|خابر الاسعاف",
  pri=5, safety="emergency_countdown", android="ACTION_CALL tel:122 (or 911)")
I("CALL_CIVIL_DEFENSE", "safety", "اتصال بالدفاع المدني والإطفاء 115", "اتصل بالدفاع المدني",
  "اتصل بالدفاع المدني|اتصل بالاطفائية|دگ على الاطفائية|اتصل بالمطافي|اطلب الدفاع المدني|"
  "اتصل بمية وخمسطعش|جيبولي الاطفائية|خابر الدفاع المدني",
  pri=5, safety="emergency_countdown", android="ACTION_CALL tel:115 (or 911)")
I("REPORT_FIRE", "safety", "الإبلاغ عن حريق", "اكو حريق",
  "اكو حريق|صار حريق|البيت دا يحترگ|اكو نار|اكو دخان هواية|حريق بالبيت|حريق بالسيارة|"
  "النار شابة|الحگونا اكو حريق|دا يحترگ المطبخ",
  pri=5, safety="emergency_countdown",
  android="countdown -> ACTION_CALL tel:115, then offer SHARE_LIVE_LOCATION + fire safety guide")
I("REPORT_CAR_ACCIDENT", "safety", "الإبلاغ عن حادث سير", "صار حادث",
  "صار حادث|صار حادث سيارة|اكو حادث بالطريق|صدمتني سيارة|انقلبت سيارة|اكو جرحى بحادث|"
  "صار تصادم|دهسوا واحد",
  pri=5, safety="emergency_countdown",
  android="countdown -> ACTION_CALL tel:911, share location; offer first aid guide")
I("MEDICAL_EMERGENCY", "safety", "حالة طبية طارئة", "واحد اغمى عليه",
  "واحد اغمى عليه|اغمى عليه|واحد وگع وما يتنفس|نوبة قلبية|جلطة|ما دا يتنفس|اكو نزيف قوي|"
  "واحد دا يختنگ|تشنج|سكر نازل|ضغطه نازل|ولادة مستعجلة",
  pri=5, safety="emergency_countdown",
  android="countdown -> ACTION_CALL tel:122; show matching FIRST_AID_GUIDE")
I("REPORT_DROWNING", "safety", "حالة غرق", "واحد غرگان",
  "واحد غرگان|اكو واحد دا يغرگ|جاهل غرگ|غرگ بالشط|غرگ بالمسبح|الحگوا واحد بالماي",
  pri=5, safety="emergency_countdown", android="countdown -> ACTION_CALL tel:115")
I("REPORT_ELECTRIC_SHOCK", "safety", "صعقة كهربائية", "واحد انكهرب",
  "واحد انكهرب|صعقة كهربا|مسكته الكهربا|انكهرب من الواير|ضربته الكهربا",
  pri=5, safety="emergency_countdown",
  android="guide first (do not touch, cut power), then countdown -> tel:122")
I("REPORT_GAS_LEAK", "safety", "تسرب غاز", "اكو ريحة غاز",
  "اكو ريحة غاز|الغاز دا يطلع|تسريب غاز|القنينة دا تسرب|ريحة غاز بالمطبخ",
  pri=5, safety="none",
  android="show guide immediately (no sparks, don't switch lights, ventilate, leave), offer tel:115")
I("REPORT_POISONING", "safety", "حالة تسمم", "صار تسمم",
  "صار تسمم|واحد تسمم|جاهل شرب شي|بلع دوا هواية|تسمم اكل|لدغته عگربة|عضته حية",
  pri=5, safety="emergency_countdown", android="countdown -> tel:122; show guide")
I("REPORT_LOST_CHILD", "safety", "طفل مفقود", "ابني ضايع",
  "ابني ضايع|بنتي ضايعة|جاهل ضايع|ضاع الجاهل|ما لگيت ابني|طفل مفقود",
  pri=5, safety="emergency_countdown",
  android="countdown -> tel:104/911; open recent photos to share description")
I("REPORT_SECURITY_INCIDENT", "safety", "حادث أمني (إطلاق نار / انفجار)", "اكو اطلاق نار",
  "اكو اطلاق نار|اكو رمي|صار انفجار|اكو تفجير|سمعت انفجار|اكو هجوم|اكو عبوة|دا يرمون",
  pri=5, safety="emergency_countdown",
  android="show 'take cover' guide first, then countdown -> tel:911; share location")
I("REPORT_ROBBERY", "safety", "سرقة أو تهديد", "دا يسرگوني",
  "دا يسرگوني|انسرگت|اكو حرامي بالبيت|واحد دا يلاحگني|دا يهددني|اكو واحد غريب بالبيت|سلبوني",
  pri=5, safety="emergency_countdown", android="countdown -> tel:104/911; EMERGENCY_RECORD")
I("SHARE_LIVE_LOCATION", "safety", "مشاركة الموقع المباشر", "دز موقعي",
  "دز موقعي|شارك موقعي|ارسل لوكيشني|دز اللوكيشن مالتي",
  "دز موقعي ل{contact}|شارك موقعي ويا {contact}|ارسل لوكيشني ل{contact}|دز اللوكيشن مالتي ل{contact}|"
  "خلي {contact} يشوف موقعي",
  req="contact", pri=4, safety="confirmation_recommended",
  android="FusedLocation + ACTION_SEND geo/maps link (or WhatsApp live location)")
I("SEND_IM_SAFE", "safety", "إرسال رسالة 'أنا بخير' للأهل", "دز اني بخير",
  "دز اني بخير|طمن اهلي|گول لاهلي اني بخير|دز لعائلتي اني زين|طمنهم علي|ارسل رسالة اني سالم",
  pri=4, safety="confirmation_recommended",
  android="pre-filled message to favorites/emergency contacts via ACTION_SENDTO")
I("CALL_ICE_CONTACT", "safety", "الاتصال بجهة طوارئ شخصية", "اتصل باهلي",
  "اتصل باهلي|اتصل بجهة الطوارئ مالتي|دگ على عائلتي|اتصل بالشخص اللي بالطوارئ|اتصل بولي امري",
  pri=4, safety="confirmation_recommended", android="EmergencySettingsStore number -> ACTION_CALL")
I("SOUND_SIREN", "safety", "صفارة إنذار عالية", "شغل صفارة",
  "شغل صفارة|سوي صوت عالي|شغل الانذار|شغل صفارة الطوارئ|خلي الموبايل يصيح|صوت انذار",
  pri=4, safety="none", android="max STREAM_ALARM volume + looping siren tone; stop on any key")
I("FLASHLIGHT_SOS", "safety", "إشارة استغاثة بالفلاش", "سوي اشارة بالفلاش",
  "سوي اشارة بالفلاش|فلاش اس او اس|خلي الفلاش يرمش|اشارة استغاثة بالضوه|ضوه طوارئ",
  pri=4, safety="none", android="CameraManager torch blinking SOS pattern (··· --- ···)")
I("EMERGENCY_RECORD", "safety", "تسجيل طارئ (صوت/فيديو)", "سجل اللي دا يصير",
  "سجل اللي دا يصير|سجل صوت بسرعة|صور فيديو بسرعة|سجل بالسر|وثق اللي دا يصير",
  pri=4, safety="none", android="MediaRecorder foreground service; save + offer share")
I("SHOW_MEDICAL_ID", "safety", "عرض المعلومات الطبية", "طلع معلوماتي الطبية",
  "طلع معلوماتي الطبية|شنو فصيلة دمي|اعرض الحساسية مالتي|معلومات الطوارئ الطبية|طلع بطاقتي الطبية",
  pri=4, safety="none", android="app-stored medical card (blood type, allergies, meds, ICE)")
I("FIRST_AID_GUIDE", "safety", "إرشادات الإسعاف الأولي", "شلون اسوي اسعاف اولي",
  "شلون اسوي اسعاف اولي|اسعافات اولية|شسوي بحالة طوارئ",
  "شلون اسعف {first_aid_topic}|شسوي ب{first_aid_topic}|اسعاف اولي ل{first_aid_topic}|"
  "علمني شلون اتصرف ب{first_aid_topic}|اقرالي تعليمات {first_aid_topic}",
  opt="first_aid_topic", pri=4, safety="none", android="bundled offline guides (work without internet)")
I("FIND_SAFE_PLACE", "safety", "أقرب مكان آمن", "وين اقرب مكان امن",
  "وين اقرب مكان امن|اريد ملجأ|وين اروح بالطوارئ|اقرب مكان احتمي بيه",
  pri=4, safety="none", android="Maps search; offline guide")
I("GUIDE_EARTHQUAKE", "safety", "إرشادات الزلزال", "صار زلزال شسوي",
  "صار زلزال شسوي|اكو هزة ارضية|الگاع دا تهتز|زلزال|شسوي بالزلزال",
  pri=5, safety="none", android="offline guide: drop, cover, hold; after: gas, exits")
I("GUIDE_FLOOD", "safety", "إرشادات الفيضان والسيول", "اكو سيول",
  "اكو سيول|فيضان|الشارع غرگ بالماي|المطر هواية والماي دا يدخل|غرگت المنطقة|شسوي بالفيضان",
  pri=5, safety="none", android="offline guide + FIND_SAFE_PLACE + tel:115")
I("GUIDE_SANDSTORM", "safety", "إرشادات العاصفة الترابية", "اكو عجاج",
  "اكو عجاج|عاصفة ترابية|اكو طوز|الغبار هواية|شسوي بالعجاج|ضيج نفس من الغبار",
  pri=4, safety="none", android="offline guide (stay in, masks, asthma) + dust forecast")
I("GUIDE_HEATWAVE", "safety", "إرشادات الحر الشديد وضربة الشمس", "ضربة شمس",
  "ضربة شمس|الحر كلش شديد|واحد ضربته شمس|شسوي بالحر|درجة الحرارة عالية هواية",
  pri=4, safety="none", android="offline guide (hydration, shade, cooling) + tel:122 if severe")
I("GUIDE_FIRE_ESCAPE", "safety", "إرشادات الهروب من الحريق", "شلون اطلع من الحريق",
  "شلون اطلع من الحريق|شسوي اذا اكو حريق|الدخان مالي البيت|اطلع لو اضل",
  pri=5, safety="none", android="offline guide (stay low, don't use lift) + tel:115")
I("POWER_OUTAGE_MODE", "safety", "وضع انقطاع الكهرباء", "انقطعت الكهربا",
  "انقطعت الكهربا|الوطنية طافية|ماكو كهربا|طفت الكهربا|المولدة طافية",
  pri=3, safety="none", android="suggest battery saver + dim screen + flashlight toggle")
I("OPEN_EMERGENCY_ALERTS", "safety", "تنبيهات الطوارئ الحكومية", "افتح تنبيهات الطوارئ",
  "افتح تنبيهات الطوارئ|شغل تنبيهات الطوارئ|اكو تحذيرات|التنبيهات العاجلة",
  pri=3, safety="none", android="Settings: Wireless emergency alerts (cell broadcast)")

# ============================================================ calls
I("ANSWER_CALL", "calls", "الرد على المكالمة", "رد على المكالمة",
  "رد|رد على المكالمة|جاوب|اگبل المكالمة|افتح الخط|رد عليه", pri=4,
  android="TelecomManager.acceptRingingCall (ANSWER_PHONE_CALLS)")
I("REJECT_CALL", "calls", "رفض المكالمة", "ارفض المكالمة",
  "ارفض المكالمة|اغلگ الخط|لا ترد|سكته|ارفضه|مو فاضي", pri=4,
  android="TelecomManager.endCall (ANSWER_PHONE_CALLS)")
I("END_CALL", "calls", "إنهاء المكالمة", "سد الخط",
  "سد الخط|اغلگ المكالمة|انهي المكالمة|سكر الخط|خلص المكالمة", pri=4, android="TelecomManager.endCall")
I("REDIAL_LAST", "calls", "إعادة الاتصال بآخر رقم", "اتصل باخر رقم",
  "اتصل باخر رقم|عيد الاتصال|رجع الاتصال|دگ اخر رقم|اتصل بآخر واحد اتصلت بيه", pri=3,
  safety="confirmation_recommended", android="CallLog last outgoing -> ACTION_CALL")
I("CALL_BACK_MISSED", "calls", "معاودة الاتصال بمكالمة فائتة", "اتصل باللي اتصل بي",
  "اتصل باللي اتصل بي|رد على المكالمة الفايتة|منو اتصل بي اتصل بيه|رجعله الاتصال", pri=3,
  safety="confirmation_recommended", android="CallLog last missed -> ACTION_CALL (READ_CALL_LOG)")
I("SHOW_CALL_LOG", "calls", "عرض سجل المكالمات", "منو اتصل بي",
  "منو اتصل بي|سجل المكالمات|المكالمات الفايتة|منو دگلي|افتح سجل الاتصالات", pri=2,
  android="CallLog.Calls content URI / dialer")
I("SPEAKERPHONE_ON", "calls", "تشغيل مكبر الصوت", "شغل السبيكر",
  "شغل السبيكر|افتح السماعة الخارجية|حطه سبيكر|سماعة خارجية|علي صوت المكالمة", pri=3,
  android="InCallService / AudioManager.setSpeakerphoneOn")
I("SPEAKERPHONE_OFF", "calls", "إيقاف مكبر الصوت", "طفي السبيكر",
  "طفي السبيكر|سد السماعة الخارجية|رجعه عادي|شيل السبيكر", pri=3, android="AudioManager")
I("MUTE_CALL_MIC", "calls", "كتم المايكروفون أثناء المكالمة", "اكتم المايك",
  "اكتم المايك|سكت المايك|لا يسمعني|سد المايكروفون|فك المايك", pri=3, android="AudioManager.setMicrophoneMute")
I("WHATSAPP_CALL", "calls", "مكالمة واتساب", "اتصل بالواتساب",
  "اتصل بالواتساب|مكالمة واتساب|دگ واتساب",
  "اتصل ب{contact} بالواتساب|دگ واتساب على {contact}|سوي مكالمة واتساب ل{contact}|اتصل واتس ب{contact}",
  req="contact", pri=3, safety="confirmation_recommended", android="WhatsApp call deep link (contact data row)")
I("VIDEO_CALL", "calls", "مكالمة فيديو", "اتصل فيديو",
  "اتصل فيديو|مكالمة فيديو|اتصال مرئي",
  "اتصل فيديو ب{contact}|سوي مكالمة فيديو ويا {contact}|دگ فيديو على {contact}|اتصال مرئي ب{contact}",
  req="contact", pri=3, safety="confirmation_recommended", android="WhatsApp/Duo video intent")
I("CHECK_BALANCE", "calls", "معرفة الرصيد", "شكد رصيدي",
  "شكد رصيدي|شوفلي الرصيد|باقي رصيد|رصيدي خلص|شكد باقي عندي رصيد", pri=2,
  android="carrier USSD via TelephonyManager.sendUssdRequest (code per SIM operator)")
I("RECHARGE_BALANCE", "calls", "تعبئة رصيد", "اشحن رصيد",
  "اشحن رصيد|عبي رصيد|اشحن كارت|اريد اعبي كارت|تعبئة رصيد", pri=2,
  safety="confirmation_recommended", android="open dialer with operator recharge code (user types card digits)")
I("CHECK_INTERNET_PACKAGE", "calls", "معرفة باقة الإنترنت", "شكد باقي نت",
  "شكد باقي نت|شكد باقي من الباقة|الباقة خلصت|شوفلي الانترنت شكد باقي", pri=2,
  android="carrier USSD / operator app")

# ============================================================ messaging
I("READ_LAST_MESSAGE", "messaging", "قراءة آخر رسالة", "اقرالي اخر رسالة",
  "اقرالي اخر رسالة|شنو اخر مسج|منو دزلي|اقرا الرسالة|شنو گالولي", pri=3,
  android="NotificationListenerService (existing notification trigger) + TTS")
I("READ_UNREAD_MESSAGES", "messaging", "قراءة الرسائل غير المقروءة", "اقرالي الرسائل الجديدة",
  "اقرالي الرسائل الجديدة|اكو رسايل جديدة|شكو رسايل|اقرالي المسجات|اقرالي رسايل الواتساب", pri=3,
  android="NotificationListenerService + TTS")
I("REPLY_LAST_MESSAGE", "messaging", "الرد على آخر رسالة", "رد عليه",
  "رد على الرسالة|جاوبه",
  "رد عليه {message_text}|گوله {message_text}|رد على اخر رسالة {message_text}|جاوبه {message_text}",
  req="message_text", pri=3, safety="confirmation_recommended",
  android="Notification RemoteInput reply action")
I("SEND_VOICE_NOTE", "messaging", "إرسال بصمة صوتية", "دز بصمة",
  "دز بصمة|سجل بصمة|ارسل رسالة صوتية",
  "دز بصمة ل{contact}|سجل بصمة ل{contact}|ارسل رسالة صوتية ل{contact}|ابعث فويس ل{contact}",
  req="contact", pri=3, safety="confirmation_recommended", android="record then ACTION_SEND audio/* to WhatsApp")
I("SEND_LAST_PHOTO", "messaging", "إرسال آخر صورة", "دز اخر صورة",
  "دز اخر صورة|ارسل الصورة|شارك اخر صورة",
  "دز اخر صورة ل{contact}|ارسل الصورة ل{contact}|شارك اخر صورة ويا {contact}|دز الصورة الاخيرة ل{contact}",
  req="contact", pri=3, safety="confirmation_recommended", android="MediaStore latest image -> ACTION_SEND")
I("MESSENGER_MESSAGE", "messaging", "رسالة ماسنجر", "دز بالماسنجر",
  "دز بالماسنجر|رسالة ماسنجر",
  "دز ل{contact} بالماسنجر {message_text}|ارسل ماسنجر ل{contact} {message_text}",
  req="contact,message_text", pri=2, safety="confirmation_recommended", android="Messenger share intent")
I("VIBER_MESSAGE", "messaging", "رسالة فايبر", "دز بالفايبر",
  "دز بالفايبر|رسالة فايبر",
  "دز ل{contact} بالفايبر {message_text}|ارسل فايبر ل{contact} {message_text}",
  req="contact,message_text", pri=2, safety="confirmation_recommended", android="Viber share intent")
I("INSTAGRAM_MESSAGE", "messaging", "رسالة انستغرام", "دز بالانستا",
  "دز بالانستا|رسالة انستا|دايركت انستا",
  "دز ل{contact} بالانستا {message_text}|ارسل دايركت ل{contact} {message_text}",
  req="contact,message_text", pri=2, safety="confirmation_recommended", android="Instagram direct share intent")
I("SCHEDULE_MESSAGE", "messaging", "جدولة رسالة", "دز رسالة بوقت",
  "جدول رسالة|دز الرسالة بعدين",
  "دز رسالة ل{contact} {time} تگول {message_text}|ذكرني ادز ل{contact} {time}|جدول رسالة ل{contact} {time}",
  req="contact,time", opt="message_text", pri=2, safety="confirmation_recommended",
  android="WorkManager/AlarmManager -> composer at time")
I("OPEN_CHAT", "messaging", "فتح محادثة", "افتح المحادثة",
  "افتح المحادثة|افتح الجات",
  "افتح محادثة {contact}|افتح جات {contact} بالواتساب|وديني لمحادثة {contact}|طلعلي رسايل {contact}",
  req="contact", pri=2, android="WhatsApp/Telegram chat deep link")

# ============================================================ email
I("OPEN_EMAIL_APP", "email", "فتح البريد", "افتح الايميل",
  "افتح الايميل|افتح الجيميل|افتح البريد|وديني للايميل|طلعلي الايميلات", pri=2,
  android="Intent.makeMainSelectorActivity(CATEGORY_APP_EMAIL)")
I("CHECK_NEW_EMAIL", "email", "فحص الإيميلات الجديدة", "اكو ايميلات جديدة",
  "اكو ايميلات جديدة|شكو ايميلات|وصلني ايميل|شوف البريد", pri=2, android="Gmail API / notification listener")
I("READ_LATEST_EMAIL", "email", "قراءة آخر إيميل", "اقرالي اخر ايميل",
  "اقرالي اخر ايميل|منو دزلي ايميل|شنو اخر ايميل|اقرا الايميل", pri=2, android="notification listener + TTS")
I("SEARCH_EMAIL", "email", "البحث في البريد", "دور بالايميل",
  "دور بالايميل|فتش بالبريد",
  "دور بالايميل على {search_query}|فتش بالبريد عن {search_query}|طلعلي ايميلات {contact}",
  opt="search_query,contact", pri=2, android="Gmail search deep link")
I("REPLY_EMAIL", "email", "الرد على إيميل", "رد على الايميل",
  "رد على الايميل", "رد على الايميل {message_text}|جاوب الايميل {message_text}",
  req="message_text", pri=2, safety="confirmation_recommended", android="ACTION_SENDTO mailto with Re:")
I("FORWARD_EMAIL", "email", "إعادة توجيه إيميل", "حول الايميل",
  "حول الايميل|فوروارد الايميل", "حول الايميل ل{contact}|دز الايميل ل{contact}|فوروارد ل{contact}",
  req="contact", pri=2, safety="confirmation_recommended", android="mail app compose (Fwd:)")
I("EMAIL_ATTACH_PHOTO", "email", "إرسال صورة بالإيميل", "دز الصورة بالايميل",
  "دز الصورة بالايميل", "دز الصورة بالايميل ل{contact}|ارسل اخر صورة ايميل ل{contact}",
  req="contact", pri=2, safety="confirmation_recommended", android="ACTION_SEND image + EXTRA_EMAIL")

# ============================================================ notes, lists, tasks, reminders
I("READ_NOTES", "productivity", "قراءة الملاحظات", "اقرالي ملاحظاتي",
  "اقرالي ملاحظاتي|شنو كاتب بالملاحظات|طلعلي الملاحظات|اخر ملاحظة", pri=2, android="app notes store + TTS")
I("SEARCH_NOTES", "productivity", "البحث في الملاحظات", "دور بالملاحظات",
  "دور بالملاحظات", "دور بالملاحظات على {search_query}|فتش ملاحظاتي عن {search_query}",
  req="search_query", pri=2, android="app notes store")
I("APPEND_TO_NOTE", "productivity", "إضافة لآخر ملاحظة", "ضيف للملاحظة",
  "ضيف للملاحظة", "ضيف للملاحظة {note_text}|زيد على الملاحظة {note_text}|كمل الملاحظة {note_text}",
  req="note_text", pri=2, android="app notes store")
I("DELETE_LAST_NOTE", "productivity", "حذف آخر ملاحظة", "امسح اخر ملاحظة",
  "امسح اخر ملاحظة|احذف الملاحظة|شيل اخر ملاحظة", pri=2, safety="confirmation_required", android="app notes store")
I("ADD_TO_SHOPPING_LIST", "productivity", "إضافة لقائمة المسواگ", "ضيف للمسواگ",
  "ضيف للمسواگ|ضيف لقائمة المشتريات",
  "ضيف {item} للمسواگ|حط {item} بقائمة المشتريات|اكتب {item} بالمسواگ|لا تنسيني {item}|نحتاج {item}",
  req="item", pri=3, android="app list store (shopping)")
I("READ_SHOPPING_LIST", "productivity", "قراءة قائمة المسواگ", "شنو بالمسواگ",
  "شنو بالمسواگ|اقرالي قائمة المشتريات|شنو نحتاج نشتري|طلعلي المسواگ", pri=3, android="app list store + TTS")
I("CLEAR_SHOPPING_LIST", "productivity", "مسح قائمة المسواگ", "امسح المسواگ",
  "امسح المسواگ|صفر قائمة المشتريات|خلصنا المسواگ", pri=2, safety="confirmation_required", android="app list store")
I("READ_TASKS", "productivity", "قراءة المهام", "شنو مهامي",
  "شنو مهامي|شنو عندي اليوم|اقرالي المهام|شنو باقي علي", pri=3, android="app tasks store + calendar")
I("COMPLETE_TASK", "productivity", "إنهاء مهمة", "خلصت المهمة",
  "خلصت المهمة", "خلصت {task_text}|اشر على {task_text} خالصة|خلص مهمة {task_text}",
  req="task_text", pri=2, android="app tasks store")
I("SET_REMINDER", "productivity", "تذكير", "ذكرني",
  "ذكرني|سويلي تذكير",
  "ذكرني {note_text} {time}|ذكرني {time} {note_text}|سويلي تذكير {note_text} {time}|نبهني {time} {note_text}",
  req="note_text", opt="time,date", pri=4, android="AlarmManager + notification (existing SHOW_NOTIFICATION)")
I("SET_LOCATION_REMINDER", "productivity", "تذكير عند الوصول لمكان", "ذكرني من اوصل",
  "ذكرني من اوصل", "ذكرني من اوصل {place} {note_text}|من اوصل {place} ذكرني {note_text}",
  req="place,note_text", pri=2, android="Geofencing API (ACCESS_BACKGROUND_LOCATION)")
I("LIST_REMINDERS", "productivity", "عرض التذكيرات", "شنو تذكيراتي",
  "شنو تذكيراتي|طلعلي التذكيرات|عندي تذكيرات", pri=2, android="app reminder store")
I("CANCEL_REMINDER", "productivity", "إلغاء تذكير", "الغي التذكير",
  "الغي التذكير|شيل التذكير|ما اريد التذكير", pri=2, safety="confirmation_recommended", android="app reminder store")
I("PLAY_LAST_RECORDING", "productivity", "تشغيل آخر تسجيل", "شغل اخر تسجيل",
  "شغل اخر تسجيل|سمعني التسجيل|شغل البصمة الاخيرة", pri=2, android="MediaPlayer on last voice note")
I("STOP_RECORDING", "productivity", "إيقاف التسجيل", "وگف التسجيل",
  "وگف التسجيل|بطل تسجيل|خلص التسجيل|احفظ التسجيل", pri=3, android="MediaRecorder.stop")

# ============================================================ alarms, time, date
I("CANCEL_ALARM", "alarms", "إلغاء منبه", "الغي المنبه",
  "الغي المنبه|شيل المنبه|طفي المنبهات|ما اريد منبه باچر", pri=3, safety="confirmation_recommended",
  android="AlarmClock.ACTION_DISMISS_ALARM")
I("SNOOZE_ALARM", "alarms", "تأجيل المنبه", "اجل المنبه",
  "اجل المنبه|غفوة|خليه يرن بعد شوية|اجله خمس دقايق|بعد شوية صحيني", pri=3,
  android="AlarmClock.ACTION_SNOOZE_ALARM")
I("LIST_ALARMS", "alarms", "عرض المنبهات", "شنو المنبهات",
  "شنو المنبهات|طلعلي المنبهات|شوكت منبهي|اكو منبه باچر", pri=2, android="AlarmClock.ACTION_SHOW_ALARMS")
I("CANCEL_TIMER", "alarms", "إلغاء المؤقت", "الغي المؤقت",
  "الغي المؤقت|وگف المؤقت|شيل التايمر", pri=3, android="AlarmClock.ACTION_DISMISS_TIMER")
I("START_STOPWATCH", "alarms", "تشغيل ساعة الإيقاف", "شغل ساعة الايقاف",
  "شغل ساعة الايقاف|ابدي عداد الوقت|شغل الكرونو|احسب الوقت", pri=2, android="AlarmClock.ACTION_SHOW_TIMERS / in-app")
I("STOP_STOPWATCH", "alarms", "إيقاف ساعة الإيقاف", "وگف ساعة الايقاف",
  "وگف ساعة الايقاف|وگف العداد|شكد صار الوقت", pri=2, android="in-app stopwatch")
I("SET_PRAYER_ALARM", "alarms", "منبه صلاة", "صحيني للصلاة",
  "صحيني للصلاة|صحيني لصلاة الفجر",
  "صحيني لصلاة {prayer}|نبهني لصلاة {prayer}|منبه ل{prayer}", opt="prayer", pri=3,
  android="prayer-times calc (location) + AlarmClock.ACTION_SET_ALARM")
I("GET_CURRENT_DATE", "alarms", "التاريخ اليوم", "شكد التاريخ",
  "شكد التاريخ|شنو تاريخ اليوم|اليوم شنو|اي يوم اليوم|شكد بالشهر", pri=2, android="java.time + TTS")
I("GET_HIJRI_DATE", "alarms", "التاريخ الهجري", "شنو التاريخ الهجري",
  "شنو التاريخ الهجري|شكد بالهجري|اي شهر هجري|شوكت رمضان", pri=2, android="android.icu.util.IslamicCalendar")

# ============================================================ volume & sound
I("SET_MEDIA_VOLUME", "volume", "صوت الوسائط", "علي صوت الاغاني",
  "علي صوت الاغاني|وطي صوت الفيديو",
  "خلي صوت الاغاني {percent}|صوت الميديا {percent}|صوت الفيديوات {percent}", opt="percent", pri=2,
  android="AudioManager STREAM_MUSIC")
I("SET_RING_VOLUME", "volume", "صوت الرنين", "علي صوت الرنة",
  "علي صوت الرنة|وطي صوت الرنين|صوت الرنة واطي",
  "خلي صوت الرنة {percent}|صوت الرنين {percent}", opt="percent", pri=2, android="AudioManager STREAM_RING")
I("SET_ALARM_VOLUME", "volume", "صوت المنبه", "علي صوت المنبه",
  "علي صوت المنبه|وطي صوت المنبه", "خلي صوت المنبه {percent}", opt="percent", pri=2,
  android="AudioManager STREAM_ALARM")
I("MAX_VOLUME", "volume", "أعلى صوت", "علي الصوت للاخير",
  "علي الصوت للاخير|اعلى صوت|الصوت فول|صوت كامل|خلي الصوت على الاخير", pri=3, android="AudioManager max")

# ============================================================ phone modes & connectivity
for (idp, name, on, off, android) in [
    ("AIRPLANE_MODE", "وضع الطيران", "شغل وضع الطيران|حطه طيران|فعل وضع الطيران|وضع الطيارة",
     "طفي وضع الطيران|شيل وضع الطيران|الغ وضع الطيارة", "Settings.ACTION_AIRPLANE_MODE_SETTINGS (no direct toggle)"),
    ("BATTERY_SAVER", "توفير البطارية", "شغل توفير البطارية|وفر البطارية|خلي البطارية تصمد|وضع التوفير",
     "طفي توفير البطارية|شيل وضع التوفير", "Settings.ACTION_BATTERY_SAVER_SETTINGS"),
    ("DARK_MODE", "الوضع الليلي", "شغل الوضع الليلي|خلي الشاشة سودة|الوضع الداكن|دارك مود",
     "طفي الوضع الليلي|رجع الشاشة بيضة|شيل الدارك مود", "UiModeManager / display settings"),
    ("MOBILE_DATA", "بيانات الهاتف", "شغل النت|شغل البيانات|افتح الداتا|شغل انترنت الشريحة",
     "طفي النت|سد البيانات|طفي الداتا", "Settings.Panel.ACTION_INTERNET_CONNECTIVITY"),
    ("HOTSPOT", "نقطة الاتصال", "شغل الهوت سبوت|شارك النت|افتح نقطة اتصال|نطي نت للموبايل الثاني",
     "طفي الهوت سبوت|وگف مشاركة النت", "tethering settings (no direct toggle)"),
    ("AUTO_ROTATE", "التدوير التلقائي", "شغل تدوير الشاشة|خلي الشاشة تدور", "طفي تدوير الشاشة|ثبت الشاشة",
     "Settings.System.ACCELEROMETER_ROTATION (WRITE_SETTINGS)"),
    ("NIGHT_LIGHT", "راحة العين", "شغل راحة العين|شغل الضوء الازرق|خلي الشاشة صفرة",
     "طفي راحة العين|شيل فلتر الضوء", "display settings (night light)"),
    ("DATA_SAVER", "توفير البيانات", "شغل توفير النت|وفر النت|خفف صرف النت", "طفي توفير النت",
     "Settings.ACTION_IGNORE_BACKGROUND_DATA_RESTRICTIONS_SETTINGS"),
    ("NFC", "NFC", "شغل ان اف سي|افتح الدفع باللمس", "طفي ان اف سي", "Settings.ACTION_NFC_SETTINGS"),
]:
    I(f"{idp}_ON", "phone_modes", f"تشغيل {name}", on.split("|")[0], on, pri=3, android=android)
    I(f"{idp}_OFF", "phone_modes", f"إيقاف {name}", off.split("|")[0], off, pri=3, android=android)

I("DRIVING_MODE", "phone_modes", "وضع السياقة", "وضع السياقة",
  "وضع السياقة|اني دا اسوگ|شغل وضع السيارة|اني بالسيارة|وضع القيادة", pri=3,
  android="DND + auto-reply + read-aloud notifications (RUN_SHORTCUT 'وضع السيارة')")
I("SLEEP_MODE", "phone_modes", "وضع النوم", "وضع النوم",
  "وضع النوم|رايح انام|شغل وضع النوم|تصبح على خير|خلي الموبايل ينام", pri=3,
  android="DND + dark + alarm check (RUN_SHORTCUT 'وضع النوم')")
I("GAME_MODE", "phone_modes", "وضع الألعاب", "وضع الالعاب",
  "وضع الالعاب|دا العب|شغل وضع البوبجي|لا تزعجني دا العب", pri=2, android="DND + performance profile (vendor)")
I("LOCK_SCREEN", "phone_modes", "قفل الشاشة", "اقفل الشاشة",
  "اقفل الشاشة|سد الشاشة|طفي الشاشة|قفل الموبايل", pri=3,
  android="AccessibilityService.GLOBAL_ACTION_LOCK_SCREEN (API 28+)")
I("POWER_MENU", "phone_modes", "قائمة التشغيل (إعادة تشغيل/إطفاء)", "طلعلي قائمة الاطفاء",
  "طلعلي قائمة الاطفاء|طفي الموبايل|سوي ريستارت|اعادة تشغيل", pri=2,
  android="AccessibilityService.GLOBAL_ACTION_POWER_DIALOG (apps cannot power off directly)")
I("SCREEN_RECORDING", "phone_modes", "تسجيل الشاشة", "سجل الشاشة",
  "سجل الشاشة|صور الشاشة فيديو|ابدي تسجيل الشاشة|وگف تسجيل الشاشة", pri=2,
  android="MediaProjection (user consent each time)")
I("SCREEN_TIMEOUT", "phone_modes", "مدة انطفاء الشاشة", "خلي الشاشة ما تطفي",
  "خلي الشاشة ما تطفي|الشاشة تطفي بسرعة|طول وقت الشاشة", pri=2, android="Settings.System.SCREEN_OFF_TIMEOUT")
I("BLUETOOTH_OFF", "phone_modes", "إيقاف البلوتوث", "طفي البلوتوث",
  "طفي البلوتوث|سد البلوتوث|بطل البلوتوث", pri=3,
  android="Bluetooth settings panel (apps cannot disable Bluetooth directly on Android 13+)")
I("AUTO_BRIGHTNESS", "display", "السطوع التلقائي", "خلي الاضاءة تلقائي",
  "خلي الاضاءة تلقائي|سطوع تلقائي|الاضاءة اوتوماتيك", pri=2, android="SCREEN_BRIGHTNESS_MODE_AUTOMATIC")
I("FONT_SIZE_UP", "display", "تكبير الخط", "كبر الخط",
  "كبر الخط|الكتابة زغيرة|خلي الخط كبير|كبر الكتابة", pri=2, android="Settings.System.FONT_SCALE (WRITE_SETTINGS)")

# ============================================================ device status
I("GET_STORAGE", "device_info", "المساحة المتبقية", "شكد باقي مساحة",
  "شكد باقي مساحة|الذاكرة مليانة|شكد المساحة|اكو مكان للصور", pri=2, android="StorageStatsManager")
I("GET_DATA_USAGE", "device_info", "استهلاك الإنترنت", "شكد صرفت نت",
  "شكد صرفت نت|استهلاك البيانات|منو ياكل النت|شكد استهلكت", pri=2, android="NetworkStatsManager")
I("GET_WIFI_NAME", "device_info", "الشبكة المتصلة", "على يا شبكة متصل",
  "على يا شبكة متصل|شنو اسم الوايفاي|متصل بالنت لو لا|اكو انترنت", pri=2, android="ConnectivityManager")
I("GET_SIGNAL", "device_info", "قوة الإشارة", "شلون التغطية",
  "شلون التغطية|اكو شبكة|الابراج ضعيفة|شكد الشبكة", pri=2, android="TelephonyManager.getSignalStrength")
I("CLEAN_PHONE", "device_info", "تنظيف الهاتف", "نظف الموبايل",
  "نظف الموبايل|الموبايل ثگيل|امسح الكاش|فضي مساحة", pri=2, android="open storage settings (apps cannot clear others' cache)")

# ============================================================ voice & accessibility control
for (idp, name, pats, android) in [
    ("GO_BACK", "رجوع", "ارجع|رجوع|ارجع ورا|رجعني", "GLOBAL_ACTION_BACK"),
    ("GO_HOME", "الشاشة الرئيسية", "الشاشة الرئيسية|روح للرئيسية|طلعني برا|الهوم", "GLOBAL_ACTION_HOME"),
    ("OPEN_RECENTS", "التطبيقات الأخيرة", "التطبيقات المفتوحة|طلعلي البرامج المفتوحة|اخر التطبيقات", "GLOBAL_ACTION_RECENTS"),
    ("OPEN_NOTIFICATIONS", "لوحة الإشعارات", "نزل الاشعارات|طلعلي الاشعارات|نزل الستارة", "GLOBAL_ACTION_NOTIFICATIONS"),
    ("OPEN_QUICK_SETTINGS", "الإعدادات السريعة", "افتح الاعدادات السريعة|نزل الستارة كلها", "GLOBAL_ACTION_QUICK_SETTINGS"),
    ("SCROLL_DOWN", "تمرير للأسفل", "نزل|نزل جوه|انزل|كمل لجوه", "ACTION_SCROLL_FORWARD"),
    ("SCROLL_UP", "تمرير للأعلى", "صعد|اصعد|طلع لفوگ|ارجع لفوگ", "ACTION_SCROLL_BACKWARD"),
    ("READ_SCREEN", "قراءة الشاشة", "اقرالي الشاشة|شنو مكتوب|اقرا اللي بالشاشة", "AccessibilityNodeInfo text + TTS"),
    ("READ_NOTIFICATIONS", "قراءة الإشعارات", "اقرالي الاشعارات|شنو الاشعارات|شكو اشعارات", "NotificationListenerService + TTS"),
    ("CLEAR_NOTIFICATIONS", "مسح الإشعارات", "امسح الاشعارات|شيل الاشعارات|نظف الاشعارات", "NotificationListenerService.cancelAll"),
    ("CLOSE_APP", "إغلاق التطبيق", "سد التطبيق|اغلگ البرنامج|طلع من التطبيق|سكر هذا", "GLOBAL_ACTION_BACK/HOME (no force-stop)"),
    ("SPLIT_SCREEN", "تقسيم الشاشة", "قسم الشاشة|شاشتين|تقسيم الشاشة", "GLOBAL_ACTION_TOGGLE_SPLIT_SCREEN"),
    ("ZOOM_IN", "تكبير", "كبر|زوم|قرب", "magnification / pinch gesture"),
    ("ZOOM_OUT", "تصغير", "صغر|بعد الزوم|رجع الحجم", "magnification"),
    ("VOICE_TYPING", "الكتابة بالصوت", "اكتب بصوتي|الكتابة الصوتية|اني اگول وانت اكتب", "RecognizerIntent / IME"),
]:
    I(idp, "accessibility", name, pats.split("|")[0], pats, pri=3, android=f"AccessibilityService: {android}")
I("TYPE_TEXT", "accessibility", "كتابة نص في الحقل", "اكتب",
  "اكتب", "اكتب {message_text}|اكتبلي {message_text}|طبع {message_text}", req="message_text", pri=3,
  android="AccessibilityNodeInfo ACTION_SET_TEXT")
I("TAP_BUTTON", "accessibility", "الضغط على زر", "دوس على",
  "دوس|اضغط", "دوس على {label}|اضغط {label}|اختار {label}|دوس زر {label}", req="label", pri=3,
  android="find node by text -> ACTION_CLICK")

# ============================================================ apps (specific deep links)
I("YOUTUBE_SEARCH", "apps", "بحث في يوتيوب", "دورلي بيوتيوب",
  "دورلي بيوتيوب", "دورلي بيوتيوب على {media_query}|شغل {media_query} باليوتيوب|فتش باليوتيوب {media_query}",
  req="media_query", pri=3, android="vnd.youtube search intent")
I("BOOK_RIDE", "apps", "طلب تكسي (كريم / بلي)", "اطلبلي تكسي",
  "اطلبلي تكسي|اطلبلي كريم|اطلبلي بلي|اريد سيارة توصلني",
  "اطلبلي تكسي ل{place}|اطلبلي كريم ل{place}|اطلبلي بلي ل{place}|وصلني ل{place} بتكسي",
  opt="place", pri=3, safety="confirmation_recommended", android="Careem / Baly app deep link")
I("ORDER_FOOD", "apps", "طلب أكل (طلبات / توترز / لزو)", "اطلبلي اكل",
  "اطلبلي اكل|افتح طلبات|افتح توترز|افتح لزو|جوعان اطلبلي|اريد اطلب اكل", pri=2,
  safety="confirmation_recommended", android="Talabat / Toters / Lezzoo app")
I("SEND_MONEY_WALLET", "finance", "تحويل فلوس بالمحفظة", "حول فلوس",
  "حول فلوس|دز فلوس|ارسل رصيد",
  "حول {amount} ل{contact}|دز {amount} ل{contact} بزين كاش|ارسل {amount} ل{contact}",
  req="amount,contact", pri=2, safety="confirmation_required",
  android="open wallet app (ZainCash / AsiaHawala / FastPay / Qi) only; never auto-confirm")
I("CHECK_WALLET_BALANCE", "finance", "رصيد المحفظة", "شكد عندي بالمحفظة",
  "شكد عندي بالمحفظة|رصيد زين كاش|شكد بالكارت|شكد براتبي", pri=2, android="open wallet app")
I("GET_EXCHANGE_RATE", "finance", "سعر الصرف", "شكد الدولار",
  "شكد الدولار|سعر الدولار اليوم|شكد صرف الدولار|الدولار نزل لو صعد|بورصة الدولار", pri=3,
  android="exchange-rate API / web search")
I("CONVERT_CURRENCY", "finance", "تحويل عملة", "حول الدولار للدينار",
  "حول الدولار للدينار|شكد يطلع بالدينار",
  "حول {amount} للدينار|شكد {amount} بالدينار|{amount} شكد تسوى بالدولار", req="amount", pri=3,
  android="exchange-rate API + CALCULATE_MATH")
I("PLAY_QURAN", "religion", "تشغيل القرآن", "شغل القران",
  "شغل القران|شغل سورة", "شغل سورة {surah}|اقرالي سورة {surah}|شغل القران سورة {surah}", opt="surah", pri=3,
  android="Quran app / audio stream")
I("GET_PRAYER_TIMES", "religion", "مواقيت الصلاة", "شوكت الاذان",
  "شوكت الاذان|اوقات الصلاة|شوكت صلاة المغرب|باقي شكد على الاذان",
  "شوكت صلاة {prayer}|شكد باقي على {prayer}", opt="prayer", pri=3,
  android="prayer-times calc from location (offline)")
I("QIBLA_DIRECTION", "religion", "اتجاه القبلة", "وين القبلة",
  "وين القبلة|اتجاه القبلة|طلعلي القبلة|بوصلة القبلة", pri=3, android="SensorManager compass + Mecca bearing")
I("READ_NEWS", "info", "قراءة الأخبار", "اقرالي الاخبار",
  "اقرالي الاخبار|شنو الاخبار اليوم|اخبار العراق|اكو اخبار عاجلة|اخر الاخبار", pri=2, android="RSS/news API + TTS")
I("PLAY_RADIO", "media", "تشغيل الراديو", "شغل الراديو",
  "شغل الراديو|شغل اذاعة|اسمع راديو", pri=2, android="internet radio stream")
I("GET_AIR_QUALITY", "info", "جودة الهواء والغبار", "اكو عجاج باچر",
  "اكو عجاج باچر|شلون الهوا|الغبار اليوم|جودة الهوا", pri=2, android="weather/AQI API")
I("TRAFFIC_STATUS", "maps", "حالة الزحام", "شلون الزحمة",
  "شلون الزحمة|اكو زحمة بالطريق|الطريق مزدحم|شكد اوصل", "شلون الزحمة ل{place}|شكد اوصل ل{place}",
  opt="place", pri=3, android="Maps traffic layer / directions ETA")
I("SAVE_PARKING", "maps", "حفظ مكان السيارة", "احفظ مكان السيارة",
  "احفظ مكان السيارة|وين وگفت السيارة|تذكر وين صفيت|صفيت هنا", pri=2, android="store current location")
I("FIND_PARKED_CAR", "maps", "العثور على السيارة", "وين السيارة",
  "وين السيارة|وديني للسيارة|وين صفيت|نسيت وين السيارة", pri=2, android="navigate to saved location")
I("SHARE_ETA", "maps", "مشاركة وقت الوصول", "گول لهم شوكت اوصل",
  "دز وقت وصولي", "گول ل{contact} شوكت اوصل|دز وقت وصولي ل{contact}|خبر {contact} اني بالطريق",
  req="contact", pri=2, safety="confirmation_recommended", android="Maps ETA + ACTION_SENDTO")

# ============================================================ camera & media extras
I("TIMER_PHOTO", "camera", "تصوير بمؤقت", "صورني بعد شوية",
  "صورني بعد شوية|صورة بعد عشر ثواني|شغل مؤقت الكاميرا|صورة جماعية بمؤقت", pri=2,
  android="camera intent + timer (vendor extra) / CameraX in-app")
I("SHARE_LAST_VIDEO", "camera", "إرسال آخر فيديو", "دز اخر فيديو",
  "دز اخر فيديو", "دز اخر فيديو ل{contact}|شارك الفيديو ويا {contact}", req="contact", pri=2,
  safety="confirmation_recommended", android="MediaStore latest video -> ACTION_SEND")
I("DELETE_LAST_PHOTO", "camera", "حذف آخر صورة", "امسح اخر صورة",
  "امسح اخر صورة|احذف الصورة|شيل الصورة الاخيرة", pri=2, safety="confirmation_required",
  android="MediaStore.createDeleteRequest (system confirmation)")
I("SHUFFLE_MEDIA", "media", "تشغيل عشوائي", "شغل عشوائي",
  "شغل عشوائي|خلط الاغاني|شفل", pri=2, android="MediaController transport controls")
I("REPEAT_MEDIA", "media", "تكرار", "عيد الاغنية",
  "عيد الاغنية|خليها تتكرر|كرر الاغنية", pri=2, android="MediaController repeat mode")
I("SLEEP_TIMER_MEDIA", "media", "إيقاف الوسائط بعد مدة", "طفي الاغاني بعد شوية",
  "طفي الاغاني بعد شوية", "طفي الاغاني بعد {duration}|وگف الموسيقى بعد {duration}|نيمني بالاغاني {duration}",
  opt="duration", pri=2, android="timer -> MediaController pause")

# ============================================================ app-level additions to EXISTING intents
# Extra Iraqi patterns for intents already in the app's master catalog. Kept
# separate so the master file stays untouched until someone reviews them.
EXISTING_ADDITIONS = {
    "EMERGENCY_SOS": ["دخيلكم", "الحگوني", "انقذوني", "اني بخطر", "ساعدوني بسرعة", "دخيل الله",
                      "النجدة", "يا ناس الحگوني", "اني بورطة", "ابي مساعدة هسه"],
    "OPEN_APP": ["شغل البرنامج", "افتحلي البرنامج", "طلعلي التطبيق", "دخلني للتطبيق"],
    "SET_RINGER_MODE": ["خليه صامت", "سكت الموبايل", "طفي الرنة", "رجع الرنة", "خليه هزاز",
                        "حطه على الهزاز", "بس هزة بدون صوت"],
    "ADD_NOTE": ["سجل عندك", "دون هاي", "اكتبها بالملاحظات", "احفظ هاي الفكرة"],
    "SEND_EMAIL": ["دز ايميل", "ابعث بريد", "اكتب ايميل"],
    "TAKE_SCREENSHOT": ["صور الشاشة", "سكرين شوت", "خذ لقطة للشاشة"],
    # "nearest X" is the app's SEARCH_PLACE with place_or_query, so no separate intents.
    "SEARCH_PLACE": ["وين اقرب مستشفى", "دورلي على مستشفى قريب", "اقرب مركز صحي", "صيدلية خافرة",
                     "دورلي صيدلية فاتحة", "وين اقرب مركز شرطة", "وين المخفر", "وين اقرب بانزينخانة",
                     "اقرب كازية", "البانزين خلص وين اقرب محطة"],
    "CANCEL": ["بطل تسمع", "لا تسمع", "خلاص بطل", "طفي المايك"],
    "OPEN_WIFI_SETTINGS": ["شغل الواي فاي", "طفي الواي فاي", "سد الوايفاي", "شغل الوايرلس", "طفي الوايرلس"],
    "OPEN_LOCATION_SETTINGS": ["شغل الموقع", "طفي الموقع", "افتح اللوكيشن", "سد اللوكيشن"],
    "SET_BRIGHTNESS": ["علي الاضاءة", "نزل الاضاءة", "الشاشة ظلمة", "الشاشة كلش ضوية", "ضوي الشاشة", "وطي الاضاءة"],
}

# ============================================================ new/extended entity values
ENTITIES = {
    "emergency_service": {"type": "emergency_service",
                          "values": ["الطوارئ", "الشرطة", "الاسعاف", "الدفاع المدني", "الاطفائية", "النجدة"],
                          "number_map": {"الطوارئ": "911", "الشرطة": "104", "النجدة": "104", "الاسعاف": "122",
                                         "الدفاع المدني": "115", "الاطفائية": "115"}},
    "first_aid_topic": {"type": "first_aid_topic",
                        "values": ["الحروق", "النزيف", "الاختناق", "الكسور", "ضربة الشمس", "لدغة العقرب",
                                   "الغرق", "الصعقة الكهربائية", "الاغماء", "التسمم", "الجلطة", "النوبة القلبية"]},
    "item": {"type": "shopping_item",
             "values": ["طماطة", "خبز", "صمون", "حليب", "بيض", "تمن", "دجاج", "شكر", "چاي", "لبن", "خيار", "بطاطة", "غاز"]},
    "amount": {"type": "money",
               "values": ["خمسين الف", "مية الف", "عشرة الاف", "خمسة وعشرين الف", "مية دولار", "ربع مليون"]},
    "surah": {"type": "surah", "values": ["الفاتحة", "البقرة", "الكهف", "يس", "الرحمن", "الواقعة", "الملك"]},
    "prayer": {"type": "prayer", "values": ["الفجر", "الظهر", "العصر", "المغرب", "العشاء"]},
    "label": {"type": "ui_label", "values": ["ارسال", "موافق", "التالي", "رجوع", "حفظ", "الغاء", "تم"]},
    "app": {"type": "app", "extra_values": [
        "ماسنجر", "سناب شات", "اكس", "فايبر", "ايمو", "سگنل", "زوم", "جيميل", "اوتلوك", "ويز",
        "كريم", "بلي", "طلبات", "توترز", "لزو", "زين كاش", "اسيا حوالة", "فاست باي", "كي كارد",
        "نتفلكس", "شاهد", "انغامي", "ساوند كلاود", "ببجي", "فري فاير", "القران", "مواقيت الصلاة",
        "الحاسبة", "الكاميرا", "المعرض", "الملفات", "الاعدادات", "المتجر", "الساعة", "التقويم",
        "الملاحظات", "المسجل", "الراديو", "ترجمة كوكل", "كوكل لنس"],
        "extra_aliases": {"سناب شات": ["سناب"], "اكس": ["تويتر"], "المتجر": ["بلي ستور", "جوجل بلي"],
                          "كريم": ["careem"], "بلي": ["baly"], "زين كاش": ["زين كاش"]}},
    "contact": {"type": "contact", "extra_values": ["اهلي", "عائلتي", "رفيجي", "جارنا", "الدكتور"]},
}
