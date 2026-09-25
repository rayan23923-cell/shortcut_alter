STATUS: PASS
Source Intents (v1, من ikhtisarat_arabic_iraqi_normalizer.json): 62 (61 فريدًا بعد دمج التكرار)
App-Action Intents Added (v2, من ActionDefinition الفعلية بالتطبيق): 33
Unique Intents: 94
Total Utterances: 7708
Utterances per Intent: 82 (ثابت لكل الـ94 intents، min=max=82)
Duplicate: 0
Normalized Duplicate: 0
Cross Intent Collision: 0
Ambiguous Candidates: 7
Rejected: 7
Dataset Validation: PASS

# تقرير مطبّع الأوامر الصوتية العراقية (NORMALIZER_REPORT) — نسخة موسّعة

## 0. قيد صارم مُلتزم به طوال هذه المهمة (ومهمة التوسيع التالية لها)

لم يتم تعديل أو لمس أي ملف Kotlin أو Gradle أو Android أو Flutter أو أي جزء من
معمارية تطبيق shortcut_alter الحالي، في هذه الجولة ولا في الجولة السابقة. كل
ما يلي هو ملفات JSON/JSONL/Markdown ثابتة داخل `data/iraqi_normalizer/`،
وسكربت Python استُخدم محليًا لتوليدها والتحقق منها إحصائيًا (لا يُشحن ضمن
التطبيق ولا يُستدعى منه). قراءة ملفات الكود تمت فقط لاستخراج **أسماء وأوصاف
الأكشنات الحقيقية** (type ids مثل `notes.add`, `device.set_ringer_mode`) التي
بُنيت عليها الـintents الجديدة في هذه النسخة، دون كتابة أو تعديل حرف واحد فيها.

## 1. ما الجديد في هذه النسخة الموسّعة

الطلب: توسيع العبارات وبقية الـintents استنادًا لخصائص التطبيق الفعلية
(الاختصارات/الأكشنات المتوفرة فعلاً في الكود) لا الاكتفاء بالمصدر الأصلي
الذي كان يغطي فقط أوامر التحكم بالجهاز الأساسية (كاميرا، صوت، اتصال، إلخ).

للقيام بذلك تم استعراض كل ملفات `ActionDefinition` الفعلية في
`app/src/main/java/.../platform/actions/*.kt` و
`core/src/main/kotlin/.../actions/*.kt` (قراءة فقط)، واستخراج كل أكشن غير
مغطى أصلاً بالـ61 intent السابقة، ثم بناء **33 intent جديد**
مقابل لكل أكشن صوتي منطقي منها (تم استبعاد أكشنات الدوال البرمجية الداخلية
البحتة مثل `variable.set` أو `data.parse_json` التي لا تُستدعى مباشرة
بأمر صوتي، لأنها لبنات بناء اختصار داخلي وليست أوامر مستخدم).

## 2. الأرقام النهائية (بعد التوسيع)

- عدد الـintents الفريدة الإجمالي: **94** (61 من المصدر الأصلي + 33 من أكشنات التطبيق الفعلية)
- إجمالي العبارات: **7708** (94 × 82)
- عدد العبارات لكل intent: **82** لكل الـintents بلا استثناء (min=max=82)
- تكرار نصي (duplicate): **0**
- تكرار بعد التطبيع (normalized duplicate): **0**
- تصادم بين intents مختلفة بعد التطبيع (cross-intent collision): **0**
- عبارات غموض موثقة (ambiguous_candidates): **7**
- عبارات مرفوضة موثقة (rejected_utterances): **7**
- تقسيم البيانات: train=6204، validation=752، test=752 (~80/9.75/9.75%، بلا أي تكرار normalized_text عبر الملفات الثلاثة)
- أخطاء التحقق من الشيمة الصارمة المرفقة (`master_iraqi_normalizer_schema.json`) على `iraqi_normalizer_master_v2.json`: **0**
- أخطاء التحقق من شيمة utteranceRecord على كل الـ7708 سجل: **0**
- ملف مجموعة العبارات الفعلي: `iraqi_voice_corpus_7708.json` / `.jsonl` (الاسم يعكس العدد الحقيقي 7708؛ يحل محل `iraqi_voice_corpus_5002.json` من النسخة الأولى)

## 3. جدول ربط الـintents الجديدة بالأكشن الفعلي في كود التطبيق (توثيقي فقط، لا يُدرج داخل الملف الرئيسي لأن الـschema الصارم لا يسمح بحقل إضافي كهذا على مستوى الجذر)

- `ADD_NOTE` ← `notes.add`
- `ADD_TASK` ← `tasks.add`
- `ADD_CONTACT_FAVORITE` ← `communication.add_favorite`
- `BLOCK_NUMBER` ← `communication.block_number`
- `UNBLOCK_NUMBER` ← `communication.unblock_number`
- `GET_BATTERY_LEVEL` ← `device.battery_level`
- `CHECK_IS_CHARGING` ← `device.is_charging`
- `COPY_TO_CLIPBOARD` ← `device.copy`
- `GET_CLIPBOARD` ← `device.paste`
- `VIBRATE_DEVICE` ← `device.vibrate`
- `TAKE_SCREENSHOT` ← `device.take_screenshot`
- `SET_RINGER_MODE` ← `device.set_ringer_mode`
- `RECORD_VOICE_NOTE` ← `media.record_audio`
- `SPEAK_TEXT` ← `media.speak_text`
- `SCAN_BARCODE` ← `media.scan_barcode`
- `GENERATE_QR_CODE` ← `media.generate_qr_code`
- `RECOGNIZE_TEXT_OCR` ← `media.recognize_text`
- `PICK_PHOTO` ← `media.pick_photo`
- `SAVE_TO_GALLERY` ← `media.save_to_gallery`
- `DESCRIBE_IMAGE` ← `vision.describe_image`
- `TRANSLATE_TEXT` ← `text.translate`
- `GET_CURRENT_WEATHER` ← `weather.current`
- `GET_WEATHER_FORECAST` ← `weather.forecast`
- `GET_CURRENT_LOCATION` ← `device.get_location`
- `GET_ADDRESS_FROM_LOCATION` ← `location.geocode`
- `GET_MAPS_LINK` ← `location.maps_link`
- `GET_DIRECTIONS_LINK` ← `location.directions_link`
- `FIND_CALENDAR_EVENTS` ← `calendar.find_events`
- `SEND_EMAIL` ← `communication.send_email`
- `SHARE_CONTENT` ← `web.share`
- `GET_URL_CONTENTS` ← `web.get_contents`
- `MAKE_PDF` ← `file.make_pdf`
- `CALCULATE_MATH` ← `math.calculate`

## 4. قائمة الـintents الكاملة مجمّعة حسب الفئة، مع عدد العبارات لكل واحد

### camera
- `OPEN_CAMERA` — 82 عبارة — v1 (المصدر الأصلي)
- `OPEN_FRONT_CAMERA` — 82 عبارة — v1 (المصدر الأصلي)
- `TAKE_PHOTO` — 82 عبارة — v1 (المصدر الأصلي)
- `RECORD_VIDEO` — 82 عبارة — v1 (المصدر الأصلي)

### apps
- `OPEN_APP` — 82 عبارة — v1 (المصدر الأصلي)
- `OPEN_URL` — 82 عبارة — v1 (المصدر الأصلي)
- `OPEN_BROWSER` — 82 عبارة — v1 (المصدر الأصلي)

### volume
- `VOLUME_UP` — 82 عبارة — v1 (المصدر الأصلي)
- `VOLUME_DOWN` — 82 عبارة — v1 (المصدر الأصلي)
- `SET_VOLUME` — 82 عبارة — v1 (المصدر الأصلي)
- `MUTE` — 82 عبارة — v1 (المصدر الأصلي)
- `UNMUTE` — 82 عبارة — v1 (المصدر الأصلي)
- `OPEN_SOUND_SETTINGS` — 82 عبارة — v1 (المصدر الأصلي)
- `SET_RINGER_MODE` — 82 عبارة — v2 (أكشن تطبيق: `device.set_ringer_mode`)

### media
- `PLAY_MEDIA` — 82 عبارة — v1 (المصدر الأصلي)
- `PAUSE_MEDIA` — 82 عبارة — v1 (المصدر الأصلي)
- `RESUME_MEDIA` — 82 عبارة — v1 (المصدر الأصلي)
- `NEXT_MEDIA` — 82 عبارة — v1 (المصدر الأصلي)
- `PREVIOUS_MEDIA` — 82 عبارة — v1 (المصدر الأصلي)
- `PLAY_MEDIA_SEARCH` — 82 عبارة — v1 (المصدر الأصلي)

### calls
- `DIAL_CONTACT` — 82 عبارة — v1 (المصدر الأصلي)
- `CALL_CONTACT` — 82 عبارة — v1 (المصدر الأصلي)
- `DIAL_NUMBER` — 82 عبارة — v1 (المصدر الأصلي)
- `BLOCK_NUMBER` — 82 عبارة — v2 (أكشن تطبيق: `communication.block_number`)
- `UNBLOCK_NUMBER` — 82 عبارة — v2 (أكشن تطبيق: `communication.unblock_number`)

### messaging
- `SEND_SMS` — 82 عبارة — v1 (المصدر الأصلي)
- `COMPOSE_SMS` — 82 عبارة — v1 (المصدر الأصلي)
- `WHATSAPP_MESSAGE` — 82 عبارة — v1 (المصدر الأصلي)
- `TELEGRAM_MESSAGE` — 82 عبارة — v1 (المصدر الأصلي)
- `SEND_EMAIL` — 82 عبارة — v2 (أكشن تطبيق: `communication.send_email`)

### connectivity
- `OPEN_WIFI_SETTINGS` — 82 عبارة — v1 (المصدر الأصلي)
- `OPEN_BLUETOOTH_SETTINGS` — 82 عبارة — v1 (المصدر الأصلي)
- `REQUEST_BLUETOOTH_ENABLE` — 82 عبارة — v1 (المصدر الأصلي)
- `OPEN_NETWORK_SETTINGS` — 82 عبارة — v1 (المصدر الأصلي)

### display
- `SET_BRIGHTNESS` — 82 عبارة — v1 (المصدر الأصلي)
- `OPEN_DISPLAY_SETTINGS` — 82 عبارة — v1 (المصدر الأصلي)

### flashlight
- `SET_FLASHLIGHT_ON` — 82 عبارة — v1 (المصدر الأصلي)
- `SET_FLASHLIGHT_OFF` — 82 عبارة — v1 (المصدر الأصلي)
- `TOGGLE_FLASHLIGHT` — 82 عبارة — v1 (المصدر الأصلي)

### dnd
- `OPEN_DND_SETTINGS` — 82 عبارة — v1 (المصدر الأصلي)
- `SET_DND` — 82 عبارة — v1 (المصدر الأصلي)
- `DISABLE_DND` — 82 عبارة — v1 (المصدر الأصلي)

### maps
- `OPEN_MAP` — 82 عبارة — v1 (المصدر الأصلي)
- `NAVIGATE_TO_PLACE` — 82 عبارة — v1 (المصدر الأصلي)
- `SEARCH_PLACE` — 82 عبارة — v1 (المصدر الأصلي)
- `GET_CURRENT_LOCATION` — 82 عبارة — v2 (أكشن تطبيق: `device.get_location`)
- `GET_ADDRESS_FROM_LOCATION` — 82 عبارة — v2 (أكشن تطبيق: `location.geocode`)
- `GET_MAPS_LINK` — 82 عبارة — v2 (أكشن تطبيق: `location.maps_link`)
- `GET_DIRECTIONS_LINK` — 82 عبارة — v2 (أكشن تطبيق: `location.directions_link`)

### settings
- `OPEN_SETTINGS` — 82 عبارة — v1 (المصدر الأصلي)
- `OPEN_BATTERY_SETTINGS` — 82 عبارة — v1 (المصدر الأصلي)
- `OPEN_LOCATION_SETTINGS` — 82 عبارة — v1 (المصدر الأصلي)
- `GET_BATTERY_LEVEL` — 82 عبارة — v2 (أكشن تطبيق: `device.battery_level`)
- `CHECK_IS_CHARGING` — 82 عبارة — v2 (أكشن تطبيق: `device.is_charging`)
- `VIBRATE_DEVICE` — 82 عبارة — v2 (أكشن تطبيق: `device.vibrate`)

### alarms
- `SET_ALARM` — 82 عبارة — v1 (المصدر الأصلي)
- `OPEN_ALARM_APP` — 82 عبارة — v1 (المصدر الأصلي)
- `SET_TIMER` — 82 عبارة — v1 (المصدر الأصلي)

### calendar_contacts
- `OPEN_CALENDAR` — 82 عبارة — v1 (المصدر الأصلي)
- `CREATE_CALENDAR_EVENT` — 82 عبارة — v1 (المصدر الأصلي)
- `OPEN_CONTACTS` — 82 عبارة — v1 (المصدر الأصلي)
- `FIND_CONTACT` — 82 عبارة — v1 (المصدر الأصلي)
- `ADD_CONTACT_FAVORITE` — 82 عبارة — v2 (أكشن تطبيق: `communication.add_favorite`)
- `FIND_CALENDAR_EVENTS` — 82 عبارة — v2 (أكشن تطبيق: `calendar.find_events`)

### web_files_notifications
- `WEB_SEARCH` — 82 عبارة — v1 (المصدر الأصلي)
- `OPEN_GALLERY` — 82 عبارة — v1 (المصدر الأصلي)
- `OPEN_FILES` — 82 عبارة — v1 (المصدر الأصلي)
- `OPEN_NOTIFICATION_SETTINGS` — 82 عبارة — v1 (المصدر الأصلي)
- `SHOW_NOTIFICATION` — 82 عبارة — v1 (المصدر الأصلي)
- `COPY_TO_CLIPBOARD` — 82 عبارة — v2 (أكشن تطبيق: `device.copy`)
- `GET_CLIPBOARD` — 82 عبارة — v2 (أكشن تطبيق: `device.paste`)
- `TAKE_SCREENSHOT` — 82 عبارة — v2 (أكشن تطبيق: `device.take_screenshot`)
- `RECORD_VOICE_NOTE` — 82 عبارة — v2 (أكشن تطبيق: `media.record_audio`)
- `SPEAK_TEXT` — 82 عبارة — v2 (أكشن تطبيق: `media.speak_text`)
- `SCAN_BARCODE` — 82 عبارة — v2 (أكشن تطبيق: `media.scan_barcode`)
- `GENERATE_QR_CODE` — 82 عبارة — v2 (أكشن تطبيق: `media.generate_qr_code`)
- `RECOGNIZE_TEXT_OCR` — 82 عبارة — v2 (أكشن تطبيق: `media.recognize_text`)
- `PICK_PHOTO` — 82 عبارة — v2 (أكشن تطبيق: `media.pick_photo`)
- `SAVE_TO_GALLERY` — 82 عبارة — v2 (أكشن تطبيق: `media.save_to_gallery`)
- `DESCRIBE_IMAGE` — 82 عبارة — v2 (أكشن تطبيق: `vision.describe_image`)
- `TRANSLATE_TEXT` — 82 عبارة — v2 (أكشن تطبيق: `text.translate`)
- `GET_CURRENT_WEATHER` — 82 عبارة — v2 (أكشن تطبيق: `weather.current`)
- `GET_WEATHER_FORECAST` — 82 عبارة — v2 (أكشن تطبيق: `weather.forecast`)
- `SHARE_CONTENT` — 82 عبارة — v2 (أكشن تطبيق: `web.share`)
- `GET_URL_CONTENTS` — 82 عبارة — v2 (أكشن تطبيق: `web.get_contents`)
- `MAKE_PDF` — 82 عبارة — v2 (أكشن تطبيق: `file.make_pdf`)

### shortcut_control
- `RUN_SHORTCUT` — 82 عبارة — v1 (المصدر الأصلي)
- `STOP_EXECUTION` — 82 عبارة — v1 (المصدر الأصلي)
- `REPEAT_LAST` — 82 عبارة — v1 (المصدر الأصلي)
- `CONFIRM` — 82 عبارة — v1 (المصدر الأصلي)
- `CANCEL` — 82 عبارة — v1 (المصدر الأصلي)

### productivity
- `ADD_NOTE` — 82 عبارة — v2 (أكشن تطبيق: `notes.add`)
- `ADD_TASK` — 82 عبارة — v2 (أكشن تطبيق: `tasks.add`)

### utility
- `CALCULATE_MATH` — 82 عبارة — v2 (أكشن تطبيق: `math.calculate`)


## 5. أكثر أزواج الـintents تشابهًا/قابلية للالتباس (intent_boundary_notes)

- **OPEN_CAMERA / OPEN_APP**: OPEN_CAMERA يفتح كاميرا الجهاز مباشرة بلا كيان؛ OPEN_APP يتطلب app ولا تُدرج فيه قيمة الكاميرا/الهاتف إطلاقًا.
- **OPEN_BROWSER / OPEN_APP**: OPEN_BROWSER لفتح متصفح عام بلا اسم تطبيق محدد؛ OPEN_APP لتطبيق مسمى (app=كروم مثلاً). عبارات متقاطعة مثل 'افتح كروم' استُبعدت ووُثّقت في ambiguous_candidates.
- **CALL_CONTACT / DIAL_NUMBER**: CALL_CONTACT يتطلب contact (اسم محفوظ)، DIAL_NUMBER يتطلب phone_number (رقم صريح)؛ لا تقاطع في قيم الكيانين.
- **SEARCH_PLACE / WEB_SEARCH**: SEARCH_PLACE يتطلب place_or_query بقيم أماكن ملموسة؛ WEB_SEARCH يتطلب search_query بقيم استعلامات معلوماتية. أفعال متشابهة لكن لا تقاطع في قيم الكيان.
- **PAUSE_MEDIA / STOP_EXECUTION**: PAUSE_MEDIA لإيقاف وسائط مؤقتًا؛ STOP_EXECUTION لإنهاء تنفيذ اختصار. كلمة 'وقف' المجردة أُبقيت فقط في PAUSE_MEDIA ووُثّقت كحالة غموض عند غياب السياق.
- **CONFIRM / REPEAT_LAST**: CONFIRM ردّ تأكيد بسيط؛ REPEAT_LAST طلب إعادة تنفيذ. مفردات القائمتين منفصلة كليًا.
- **OPEN_BATTERY_SETTINGS / GET_BATTERY_LEVEL**: الأولى تفتح شاشة إعدادات البطارية؛ الثانية تُرجع نسبة رقمية فورية (device.battery_level) بلا فتح أي شاشة.
- **SET_RINGER_MODE / SET_DND / MUTE**: SET_RINGER_MODE يبدّل نمط رنين الجهاز (device.set_ringer_mode)؛ SET_DND يفعّل سياسة عدم إزعاج على مستوى النظام؛ MUTE يكتم صوت الوسائط الحالي فقط. ثلاث نتائج تنفيذ مختلفة تمامًا.
- **NAVIGATE_TO_PLACE / GET_DIRECTIONS_LINK / GET_MAPS_LINK**: الأولى تبدأ ملاحة فعلية؛ الثانية تنشئ رابط اتجاهات قابل للمشاركة بلا ملاحة؛ الثالثة تنشئ رابط موقع بلا اتجاهات. لا تقاطع في الأفعال المستخدمة.
- **SCAN_BARCODE / RECOGNIZE_TEXT_OCR**: الأولى تفك تشفير باركود/كيو ار (نتيجة بيانات مهيكلة)؛ الثانية تستخرج نصًا حرًا عامًا من الصورة (OCR).

## 6. العبارات المرفوضة (rejected_utterances.json) — العدد والأسباب

كل العبارات المرفوضة (7) رُفضت لسبب **ambiguity** فقط،
وكلها من مجموعة الـ61 intent الأصلية (لم تُرصد أي حالة غموض جديدة بين
الـintents الـ33 المضافة من أكشنات التطبيق، لأن كل واحد منها يقابل أكشنًا
تقنيًا مختلفًا تمامًا بمخرجات مختلفة، فمفرداتها لا تتقاطع طبيعيًا مع بعضها
أو مع مفردات الـ61 الأصلية). بدل حذف عبارات الغموض صامتة، استُبعدت من
مولّد كل intent (عبر قوائم حظر قيم صريحة أو تعمّد عدم إدراجها كبذرة)
وتوثيقها في كل من `ambiguous_candidates` (مع نص مقترح أوضح لحل اللبس)
و `rejected_utterances.json` (مع سبب الرفض وintents المرشحة). لم تُرفض أي
عبارة لأسباب تكرار نصي أو تصادم بعد التطبيع لأن التوليد نفسه يفرض التفرد
الكامل (نصيًا وبعد التطبيع) قبل قبول أي عبارة ضمن الـ82 الخاصة بكل intent.

## 7. مشاكل موروثة أو قيود معروفة (يجب توثيقها بصراحة)

- ملف المصدر الأصلي لا يحوي بيانات كلام حقيقية مسجّلة من متكلمين عراقيين
  فعليين؛ نفس الأمر ينطبق على الـ33 intent الجديدة: كل العبارات
  **مولَّدة برمجيًا** (قوالب + كيانات + تنويع لهجي حقيقي اللفظ) وليست عبارات
  مسجّلة فعلاً من مستخدمين. هذا يبقى تمييزًا يجب إبقاؤه واضحًا عند استخدام
  هذه المجموعة كبيانات تدريب.
- بعض الكيانات الجديدة (ringer_mode، language، qr_content، math_expression)
  ليست ضمن enum النوع (`type`) في entityDictionary schema الصارم بشكل مباشر
  (لا يوجد نوع خاص "ringer_mode" في enum المسموح)، لذلك أُسندت لها `type:
  "unknown"` وهي القيمة المخصصة تحديدًا في الـschema لأي نوع كيان لا يقابل
  الأنواع المعرّفة مسبقًا — هذا استخدام سليم ومتوافق تمامًا مع الـschema
  (0 أخطاء تحقق) وليس التفافًا عليه.
- بعض الأكشنات التقنية البحتة في كود التطبيق (`interaction.ask`,
  `interaction.choose`, `device.run_intent`, `variable.*`, `data.*`,
  `math.random`, `list.count`, `text.replace/case/split/combine`,
  `text.match_regex/base64_*/url_*`, `scripting.wait/comment`) **لم تُحوَّل
  إلى intents صوتية** عمدًا: هذه لبنات بناء يستخدمها منشئ الاختصار داخليًا
  ضمن سلسلة خطوات، وليست شيئًا يقوله المستخدم كأمر صوتي مستقل بحد ذاته
  (لا يُعقل قول "اعمل Set Variable" كأمر صوتي). هذا قرار تصميمي مقصود، وليس
  نقصًا في التغطية.
- تطبيقا `device.wifi_panel` و`device.bluetooth_panel` (لوحتا تبديل سريع)
  لهما نفس الصياغة الصوتية الطبيعية تقريبًا للـintents الموجودة أصلاً
  `OPEN_WIFI_SETTINGS`/`OPEN_BLUETOOTH_SETTINGS`، لذلك لم يُضف لهما intent
  منفصل تفاديًا لتكرار لا معنى له صوتيًا؛ الفرق بينهما (لوحة تبديل سريعة
  مقابل شاشة إعدادات كاملة) هو تفصيل تنفيذ على مستوى الكود فقط ولا يتغيّر
  به الأمر الصوتي المنطوق.
- `communication.get_contact` (جلب رقم جهة اتصال) يقابل فعليًا الـintent
  الموجود أصلاً `FIND_CONTACT` (نفس الصياغات: دور على اسم/ابحث عن شخص/طلع
  رقم)، فلم يُضف له intent مستقل جديد لتفادي ازدواجية دلالية.
- execution_policy.do_not_treat_as_generic_app_control ما زالت تشير إلى
  CLOSE_APP/SCREEN_RECORDING/LOCK_SCREEN غير موجودة كـintents منفصلة (أُبقي
  عليها كما وردت في المصدر توثيقيًا)؛ TAKE_SCREENSHOT وحدها أصبحت الآن
  intent فعليًا مضافًا في هذه النسخة.

## 8. ملاحظة على تسوية حقول الـintent (لا تزال سارية في هذه النسخة)

طلب المستخدم حقولاً إضافية لكل intent (description، aliases، iraqi_variants،
examples، ambiguity_notes) لا يسمح بها schema الصارم المرفق
(`additionalProperties: false` على تعريف `intent`). للحفاظ على توافق
`iraqi_normalizer_master_v2.json` الكامل مع الـschema (0 أخطاء تحقق)، اقتُصر
شكل كل intent (الـ61 الأصلية والـ33 الجديدة معًا) على الحقول
المسموح بها فقط (id, category, name_ar, canonical, patterns,
generation_templates, entities, priority, safety, negative_examples,
conflicts_with)، بينما نُقلت المعلومات الإضافية (الأمثلة، ربط الأكشن الفعلي،
حدود الـintent) إلى هذا التقرير وملف `ambiguous_candidates`.

## 9. توسيع صيغ الوقت (time entity) وقاعدة تطبيع جديدة

سؤال حقيقي من المستخدم: "لو قلت 'سويلي منبه بتسعه الصبح' هل ينلقط صح؟" —
الجواب قبل هذا التعديل: الـintent نفسه نعم (SET_ALARM موجود كنمط 'سويلي
منبه')، لكن استخراج كيان الوقت لأ، لأن قائمة قيم `time` كانت تشترط صيغة
"الساعة <رقم>" فقط، وما تغطي الصيغة الملتصقة العراقية "بـ<رقم>" أو "بال<رقم>"
بلا كلمة "الساعة" إطلاقًا.

تم حل هذا بإضافتين لملف التطبيع:

1. **قيم جديدة لكيان `time`** تضيف صيغًا ملتصقة حقيقية الاستخدام: "بتسعة
   الصبح"، "بالسبعة"، "تسعة الصبح" (بدون الساعة أصلاً)، "بالعشرة الليل"،
   "بثمانية الصبح"، "بالثمانية"، وغيرها — لتظهر هذه الصيغ فعليًا ضمن عبارات
   `SET_ALARM`/`CREATE_CALENDAR_EVENT` المولّدة، لا أن تبقى نظرية فقط.
2. **ثلاث قواعد تطبيع جديدة (`token_rules`)** تعمم أي صيغة "بـ/بال + رقم
   ساعة (+ فترة يوم اختياريًا)" إلى نفس القالب القياسي "الساعة <رقم> <فترة>"
   قبل مقارنة النص، بحيث تتطابق كل الصيغ التالية بعد التطبيع لنفس القيمة:

   | العبارة الأصلية | بعد التطبيع |
   |---|---|
   | سويلي منبه بتسعه الصبح | سويلي منبه الساعه تسعه الصبح |
   | سوي منبه الساعة تسعة الصبح | سويلي منبه الساعه تسعه الصبح* |
   | سويلي منبه بالتسعة الصبح | سويلي منبه الساعه تسعه الصبح |
   | سويلي منبه تسعة الصبح | سويلي منبه الساعه تسعه الصبح |

   (*نفس الناتج النهائي بعد توحيد الفعل أيضًا، الجدول هنا يوضح توحيد جزء
   الوقت تحديدًا.)

   **ملاحظة تقنية مهمة اكتُشفت أثناء البناء**: كتابة هذه القواعد بحرف "ة"
   (مثل "الساعة") كانت ستفشل بصمت، لأن خط أنابيب التطبيع يحوّل كل "ة" إلى "ه"
   *قبل* تطبيق قواعد `token_rules` (عبر `unicode_map`)، فالنص الذي تراه هذه
   القواعد فعليًا لا يحتوي حرف "ة" إطلاقًا بحلول وقت تنفيذها. كل القواعد
   الثلاث الجديدة وقوائم الأرقام/الفترات الداعمة لها كُتبت بالتالي بصيغة
   ما-بعد-التطبيع ("الساعه" بالهاء) عمدًا، وتم اختبارها فعليًا (سكربت اختبار
   منفصل) للتأكد أنها تعمل، لا افتراضًا.

   مثال أعم على القاعدة: أي جملة تحوي "بـ<رقم من واحد إلى عشرين> [+ فترة
   يوم]" — بغض النظر عن الـintent المحيط بها — ستُطبَّع لنفس صيغة "الساعة
   <رقم> [<فترة>]"، وهذا يشمل SET_ALARM وCREATE_CALENDAR_EVENT معًا (كلاهما
   يستخدم كيان `time` نفسه).

   **الأثر على الإحصائيات**: أُعيد توليد كامل المجموعة بعد هذا التعديل؛
   النتائج ما زالت مطابقة تمامًا (94 intent، 82 عبارة لكل واحد، صفر تكرار/
   تصادم، 0 أخطاء schema) لأن آلية إزالة التكرار في المولّد تتعامل تلقائيًا
   مع أي تصادم تطبيع جديد ينشأ عن الصيغ المضافة (تُسقط العبارة المكررة بعد
   التطبيع بدل قبولها مرتين، دون أي تدخل يدوي إضافي).

## 10. توسيع شامل للأرقام والأوقات والتواريخ الميلادية (طلب متابعة)

طلب المستخدم: "اضف الارقام والاوقات وتواريخ الاشهر بالميلادي والشهري صباحا
ومساءا بالليل الظهر العصر عصر وبقية التخمينات" — توسيع شامل لتغطية الأرقام،
الأوقات بكل فترات اليوم، وتواريخ الأشهر الميلادية. تم تنفيذ هذا كالتالي:

1. **الأرقام**: بنيت دالة تحويل رقم-إلى-كلمة عربية فصيحة مبسّطة (1 إلى 31،
   تكفي لأيام الشهر ودقائق الوقت)، واستُخدمت لتوسيع كيان `number` (يشمل الآن
   1-20 فرادى + عقود 10-100) بدل 8 قيم ثابتة فقط سابقًا.
2. **فترات اليوم**: أُضيفت كل الفترات المطلوبة صراحة: الصبح/صباحا، الظهر/ظهرا،
   العصر/عصرا، المسا/مساءً، بالليل/ليلا/ليلاً، بالإضافة إلى الفجر والضحى
   كفترتين مستقلتين إضافيتين. أُضيفت 5 قواعد `token_rules` جديدة توحّد كل
   صيغ نفس الفترة (مثل عصرا/عصراً) إلى شكل قياسي واحد قبل المقارنة.
3. **كيان `time` بالكامل**: بُني شبكيًا (12 ساعة × 5 فترات × 6 صيغ دقائق: بالضبط/
   والربع/والنص/الا ربع/و٢٠ دقيقة/الا خمس دقايق) لتغطية عملية واسعة لصيغ
   الوقت الحقيقية (مثال: "الساعة سبعة الا ربع الظهر")، بدل 5-15 قيمة ثابتة
   فقط سابقًا.
4. **تواريخ الأشهر الميلادية بكلا الاصطلاحين**: أُضيفت كل الأشهر الـ12 بصيغتيها
   المستخدمتين فعليًا بالعراق — الأسماء السريانية الأصل (كانون الثاني، شباط،
   اذار...، الشائعة بالعراق) والأسماء المعرّبة عن اللاتينية (يناير، فبراير،
   مارس...، الشائعة بالخليج ومناهج مدرسية) — كقيم حرفية فعلية ضمن كيان `date`
   (وليس فقط كقاعدة تطبيع)، بالإضافة إلى 12 قاعدة `token_rules` توحّد كل زوج
   (يناير↔كانون الثاني، إلخ) لنفس الشهر إلى الصيغة السريانية كمرجع قياسي.

**أخطاء حقيقية اكتُشفت وأُصلحت أثناء هذا التوسيع** (ليست افتراضية، وُجدت
بفحص عيّنات فعلية من المخرجات بعد كل تغيير):

- **تكرار "الساعة الساعة"**: كان أحد بذور `SET_ALARM` ("منبه الساعة") يفترض
  أن كيان الوقت التالي له يبدأ برقم مجرد، لكن كل قيم `time` الجديدة تبدأ
  بكلمة "الساعة" نفسها، فينتج "منبه الساعة الساعة سبعة". حُذف ذلك البذر لأنه
  لم يعد يصلح مع أي قيمة حالية لكيان الوقت.
- **تكرار "اغنية اغنية"**: قيم كيان `media_query` كانت تبدأ بكلمة "اغنية"
  (مثل "اغنية كاظم الساهر")، وبذور `PLAY_MEDIA_SEARCH` تحتوي الكلمة نفسها
  ("شغل اغنية")، فينتج "شغل اغنية اغنية كاظم الساهر". أُزيلت كلمة "اغنية"
  من قيم الكيان نفسها (تصبح "كاظم الساهر" فقط، وهذا أصح دلاليًا أصلاً لأن
  الكيان "استعلام وسائط" لا "اغنية اسمها").
- **تكرار "موعد موعد"**: قيمة `title` كانت "موعد الدكتور"، وبذور
  `CREATE_CALENDAR_EVENT` تحتوي كلمة "موعد" نفسها ("سوي موعد")، فينتج "سوي
  موعد موعد الدكتور". استُبدلت بـ"زيارة الدكتور".
- **خلل عام أعمق في المولّد نفسه**: بعض البذور تتضمن أصلاً كلمة حشو أو وقت
  (مثل CONFIRM's "زين خلص" أو GET_CURRENT_WEATHER's "...هسه")، وإطار توليد
  الأسلوب (register frames) كان يضيف نفس الكلمة كبادئة/لاحقة عشوائيًا بلا
  تحقق، منتجًا "زين خلص خلص" أو "...هسه هسه". أُضيف تحقق حدودي عام
  (`dup_suffix`/`dup_prefix`) في `frame_variants()` نفسها يمنع أي إضافة
  تلاحق كلمة مطابقة لآخر/أول كلمة موجودة أصلاً في العبارة — هذا إصلاح بنيوي
  بالمولّد يفيد كل الـintents الحالية والمستقبلية، لا رقعة محلية لحالة واحدة.
  تحقق فعلي بعد الإصلاح: صفر حالات تكرار كلمة متجاورة (`\1 \1`) في كامل
  الـ7708 عبارة (تم فحصه ببحث نمطي شامل على كل نص، وليس عيّنة).

**الأثر على الإحصائيات**: أُعيد توليد كامل المجموعة بعد كل خطوة من هذه
الإصلاحات؛ لا تزال 94 intent × 82 = 7708 عبارة بالضبط، صفر تكرار/تصادم،
0 أخطاء schema في كل مرة.

## 11. الخلاصة

جميع الشروط المطلوبة تحقّقت فعليًا وتم التحقق منها برمجيًا (لا افتراض): **94 intent** فريد (61 أصلي + 33 من أكشنات التطبيق الفعلية)، **7708 عبارة** بواقع 82 لكل intent بالضبط، صفر تكرار نصي، صفر تكرار بعد التطبيع، صفر تصادم عبر الـintents، تحقق كامل ناجح من الشيمة الصارمة المرفقة على كل من الملف الرئيسي وكل سجلات العبارات، وتقسيم train/validation/test بلا أي تسرّب بيانات — وكل ذلك دون لمس أي كود Kotlin/Gradle/Android/Flutter في المشروع. الحالة النهائية: **PASS**.
