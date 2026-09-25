STATUS: PASS
Source Intents: 62 (61 فريدًا بعد دمج التكرار الموثّق أدناه)
Unique Intents: 61
Total Utterances: 5002
Utterances per Intent: 82 (ثابت لكل الـ61 intents، min=max=82)
Duplicate: 0
Normalized Duplicate: 0
Cross Intent Collision: 0
Ambiguous Candidates: 7
Rejected: 7
Dataset Validation: PASS

# تقرير مطبّع الأوامر الصوتية العراقية (NORMALIZER_REPORT)

## 0. قيد صارم مُلتزم به طوال هذه المهمة

لم يتم تعديل أو لمس أي ملف Kotlin أو Gradle أو Android أو Flutter أو أي جزء من
معمارية تطبيق shortcut_alter الحالي. هذه المهمة هي هندسة بيانات بحتة: كل ما
يلي هو ملفات JSON/JSONL/Markdown ثابتة، وسكربت Python استُخدم مرة واحدة محليًا
لتوليدها والتحقق منها إحصائيًا (لا يُشحن ضمن التطبيق ولا يُستدعى منه).

## 1. معالجة الـIntent المكرر في المصدر (OPEN_DISPLAY_SETTINGS)

الملف المصدر `ikhtisarat_arabic_iraqi_normalizer.json` يحوي intent باسم
`OPEN_DISPLAY_SETTINGS` مرتين: مرة ضمن فئة `display` (المتغيرات: افتح اعدادات
الشاشة، اعدادات الشاشة، خيارات الشاشة، ضبط الشاشة، اعدادات العرض، سطوع الشاشة)
ومرة أخرى ضمن فئة `settings` (المتغيرات: افتح العرض، اعدادات العرض، الشاشة،
اعدادات الشاشة). التقاطع الحرفي في "اعدادات الشاشة" و"اعدادات العرض" بين
الإدخالين يدل على أنه **تكرار فعلي لنفس الوظيفة** وليس اختلافًا دلاليًا. لذلك
تم **دمج** الإدخالين في intent واحد فقط `OPEN_DISPLAY_SETTINGS` تحت فئة
`display`، بتوحيد كل المتغيرات من الإدخالين معًا (بدون حذف أي صيغة). هذا الدمج
هو ما يخفّض عدد الـintents من 62 إدخالًا مصدريًا إلى 61 intent فريدًا — وهو
بالضبط الرقم المستهدف من قِبل المستخدم.

لم يُحذف أي intent آخر من المصدر؛ جميع الـ61 معرّفًا محفوظة كما وردت حرفيًا.

## 2. الأرقام النهائية

- عدد الـintents الفريدة: **61**
- إجمالي العبارات: **5002** (61 × 82 = 5002)
- عدد العبارات لكل intent: **82** لكل الـintents بلا استثناء (min=max=82)
- تكرار نصي (duplicate): **0**
- تكرار بعد التطبيع (normalized duplicate): **0**
- تصادم بين intents مختلفة بعد التطبيع (cross-intent collision): **0**
- عبارات غموض موثقة (ambiguous_candidates): **7**
- عبارات مرفوضة موثقة (rejected_utterances): **7**
- تقسيم البيانات: train=4026، validation=488، test=488 (~80/9.75/9.75%، بلا أي تكرار normalized_text عبر الملفات الثلاثة)
- أخطاء التحقق من الشيمة الصارمة المرفقة (`master_iraqi_normalizer_schema.json`) على `iraqi_normalizer_master_v2.json`: **0**
- أخطاء التحقق من شيمة utteranceRecord على كل الـ5002 سجل: **0**

## 3. قائمة الـintents الكاملة (61) مجمّعة حسب الفئة، مع عدد العبارات لكل واحد

### camera
- `OPEN_CAMERA` — 82 عبارة
- `OPEN_FRONT_CAMERA` — 82 عبارة
- `TAKE_PHOTO` — 82 عبارة
- `RECORD_VIDEO` — 82 عبارة

### apps
- `OPEN_APP` — 82 عبارة
- `OPEN_URL` — 82 عبارة
- `OPEN_BROWSER` — 82 عبارة

### volume
- `VOLUME_UP` — 82 عبارة
- `VOLUME_DOWN` — 82 عبارة
- `SET_VOLUME` — 82 عبارة
- `MUTE` — 82 عبارة
- `UNMUTE` — 82 عبارة
- `OPEN_SOUND_SETTINGS` — 82 عبارة

### media
- `PLAY_MEDIA` — 82 عبارة
- `PAUSE_MEDIA` — 82 عبارة
- `RESUME_MEDIA` — 82 عبارة
- `NEXT_MEDIA` — 82 عبارة
- `PREVIOUS_MEDIA` — 82 عبارة
- `PLAY_MEDIA_SEARCH` — 82 عبارة

### calls
- `DIAL_CONTACT` — 82 عبارة
- `CALL_CONTACT` — 82 عبارة
- `DIAL_NUMBER` — 82 عبارة

### messaging
- `SEND_SMS` — 82 عبارة
- `COMPOSE_SMS` — 82 عبارة
- `WHATSAPP_MESSAGE` — 82 عبارة
- `TELEGRAM_MESSAGE` — 82 عبارة

### connectivity
- `OPEN_WIFI_SETTINGS` — 82 عبارة
- `OPEN_BLUETOOTH_SETTINGS` — 82 عبارة
- `REQUEST_BLUETOOTH_ENABLE` — 82 عبارة
- `OPEN_NETWORK_SETTINGS` — 82 عبارة

### display
- `SET_BRIGHTNESS` — 82 عبارة
- `OPEN_DISPLAY_SETTINGS` — 82 عبارة

### flashlight
- `SET_FLASHLIGHT_ON` — 82 عبارة
- `SET_FLASHLIGHT_OFF` — 82 عبارة
- `TOGGLE_FLASHLIGHT` — 82 عبارة

### dnd
- `OPEN_DND_SETTINGS` — 82 عبارة
- `SET_DND` — 82 عبارة
- `DISABLE_DND` — 82 عبارة

### maps
- `OPEN_MAP` — 82 عبارة
- `NAVIGATE_TO_PLACE` — 82 عبارة
- `SEARCH_PLACE` — 82 عبارة

### settings
- `OPEN_SETTINGS` — 82 عبارة
- `OPEN_BATTERY_SETTINGS` — 82 عبارة
- `OPEN_LOCATION_SETTINGS` — 82 عبارة

### alarms
- `SET_ALARM` — 82 عبارة
- `OPEN_ALARM_APP` — 82 عبارة
- `SET_TIMER` — 82 عبارة

### calendar_contacts
- `OPEN_CALENDAR` — 82 عبارة
- `CREATE_CALENDAR_EVENT` — 82 عبارة
- `OPEN_CONTACTS` — 82 عبارة
- `FIND_CONTACT` — 82 عبارة

### web_files_notifications
- `WEB_SEARCH` — 82 عبارة
- `OPEN_GALLERY` — 82 عبارة
- `OPEN_FILES` — 82 عبارة
- `OPEN_NOTIFICATION_SETTINGS` — 82 عبارة
- `SHOW_NOTIFICATION` — 82 عبارة

### shortcut_control
- `RUN_SHORTCUT` — 82 عبارة
- `STOP_EXECUTION` — 82 عبارة
- `REPEAT_LAST` — 82 عبارة
- `CONFIRM` — 82 عبارة
- `CANCEL` — 82 عبارة


## 4. أكثر أزواج الـintents تشابهًا/قابلية للالتباس (intent_boundary_notes)

- **OPEN_CAMERA / OPEN_APP**: OPEN_CAMERA يفتح كاميرا الجهاز مباشرة بلا كيان؛ OPEN_APP يتطلب app ولا تُدرج فيه قيمة الكاميرا/الهاتف إطلاقًا.
- **OPEN_BROWSER / OPEN_APP**: OPEN_BROWSER لفتح متصفح عام بلا اسم تطبيق محدد؛ OPEN_APP لتطبيق مسمى (app=كروم مثلاً). عبارات متقاطعة مثل 'افتح كروم' استُبعدت ووُثّقت في ambiguous_candidates.
- **CALL_CONTACT / DIAL_NUMBER**: CALL_CONTACT يتطلب contact (اسم محفوظ)، DIAL_NUMBER يتطلب phone_number (رقم صريح)؛ لا تقاطع في قيم الكيانين.
- **SEARCH_PLACE / WEB_SEARCH**: SEARCH_PLACE يتطلب place_or_query بقيم أماكن ملموسة؛ WEB_SEARCH يتطلب search_query بقيم استعلامات معلوماتية. أفعال متشابهة لكن لا تقاطع في قيم الكيان.
- **PAUSE_MEDIA / STOP_EXECUTION**: PAUSE_MEDIA لإيقاف وسائط مؤقتًا؛ STOP_EXECUTION لإنهاء تنفيذ اختصار. كلمة 'وقف' المجردة أُبقيت فقط في PAUSE_MEDIA ووُثّقت كحالة غموض عند غياب السياق.
- **CONFIRM / REPEAT_LAST**: CONFIRM ردّ تأكيد بسيط؛ REPEAT_LAST طلب إعادة تنفيذ. مفردات القائمتين منفصلة كليًا.

## 5. العبارات المرفوضة (rejected_utterances.json) — العدد والأسباب

كل العبارات المرفوضة (7) رُفضت لسبب **ambiguity** فقط:
كانت ستتقاطع دلاليًا بين أكثر من intent واحد (مثل "افتح كروم" بين OPEN_APP و
OPEN_BROWSER، أو "وقف" المجردة بين PAUSE_MEDIA و STOP_EXECUTION). بدل حذفها
صامتة، تم استبعادها من مولّد كل intent (عبر قوائم حظر قيم صريحة أو تعمّد عدم
إدراجها كبذرة) وتوثيقها في كل من `ambiguous_candidates` (مع نص مقترح أوضح
لحل اللبس) و `rejected_utterances.json` (مع سبب الرفض وintents المرشحة).
لم تُرفض أي عبارة لأسباب تكرار نصي أو تصادم بعد التطبيع لأن التوليد نفسه
يفرض التفرد الكامل (نصيًا وبعد التطبيع) قبل قبول أي عبارة ضمن الـ82 الخاصة
بكل intent.

## 6. مشاكل موروثة من المصدر لم تُحل بالكامل (يجب توثيقها بصراحة)

- ملف المصدر لا يحوي بيانات كلام حقيقية مسجّلة من متكلمين عراقيين فعليين؛
  خطة الجودة الخاصة به (`quality_plan.recommended_corpus`) توصي بجمع
  300–1000 عبارة عراقية حقيقية مجهولة الهوية لكل intent مهم لاحقًا. مجموعة
  الـ5002 عبارة هنا **مولَّدة برمجيًا** (قوالب + كيانات + تنويع لهجي حقيقي
  اللفظ) وليست عبارات مسجّلة فعلاً من مستخدمين؛ هذا تمييز يجب أن يبقى واضحًا
  عند استخدام هذه المجموعة كبيانات تدريب — إعادة تسجيل عيّنة حقيقية والمقارنة
  بها يبقى بندًا مفتوحًا غير منفَّذ في هذه المهمة.
- بعض الكيانات (مثل place / place_or_query / search_query) تعتمد على قوائم
  قيم عيّنة محدودة (10 قيم أو أقل لكل كيان) بدل قاموس قيم واسع؛ هذا كافٍ
  لإثبات صحة البنية والتصنيف لكن ليس تغطية شاملة لكل الأسماء/الأماكن
  العراقية الممكنة.
- execution_policy.do_not_treat_as_generic_app_control تشير إلى intents
  (CLOSE_APP, TAKE_SCREENSHOT, SCREEN_RECORDING, LOCK_SCREEN) غير موجودة في
  intent_catalog الحالي (61 عنصرًا) — تم الإبقاء عليها في execution_policy
  كما وردت في المصدر تمامًا (توثيقًا لملاحظة مصدرية) رغم أنها لا تقابل أي
  intent مُولَّد في هذه النسخة؛ إضافتها الفعلية كـintents منفصلة تبقى خارج
  نطاق هذه المهمة (5000-10000 عبارة لـ61 intent هي الهدف المطلوب صراحة).

## 7. ملاحظة على تسوية حقول الـintent

طلب المستخدم في قسم 4 من التعليمات حقولاً إضافية لكل intent (description،
aliases، iraqi_variants، examples، ambiguity_notes) لا يسمح بها schema
الصارم المرفق (`additionalProperties: false` على تعريف `intent`). للحفاظ على
توافق `iraqi_normalizer_master_v2.json` الكامل مع الـschema (0 أخطاء تحقق)،
اقتُصر شكل كل intent هناك على الحقول المسموح بها فقط (id, category, name_ar,
canonical, patterns, generation_templates, entities, priority, safety,
negative_examples, conflicts_with)، بينما نُقلت المعلومات الإضافية (الأمثلة،
ملاحظات الغموض، حدود الـintent) إلى هذا التقرير (`NORMALIZER_REPORT.md`)
وملف `ambiguous_candidates` بدل حشرها في ملف يفشل التحقق منه.

## 8. الخلاصة

جميع الشروط المطلوبة تحقّقت فعليًا وتم التحقق منها برمجيًا (لا افتراض): 61 intent فريد، 5002 عبارة بواقع 82 لكل intent بالضبط، صفر تكرار نصي، صفر تكرار بعد التطبيع، صفر تصادم عبر الـintents، تحقق كامل ناجح من الشيمة الصارمة المرفقة على كل من الملف الرئيسي وكل سجلات العبارات، وتقسيم train/validation/test بلا أي تسرّب بيانات. الحالة النهائية: **PASS**.
