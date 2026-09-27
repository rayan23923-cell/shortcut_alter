# مقارنة شاملة: iOS Shortcuts مقابل Shortcut Alter + خطة إتمام الفجوة

هذا المستند دراسة تفصيلية لكل فئات وإجراءات تطبيق **Shortcuts** في iOS، مقارنة
بما هو موجود فعلياً في **Shortcut Alter** (بعد إتمام Phase 1 إلى Phase 5)، ثم
خطة عمل مرحلية (Phase 6 وما بعدها) لسد الفجوات المتبقية — مرتبة حسب الأولوية
الواقعية (الطلب المتوقع × الجدوى التقنية على أندرويد)، وليس حسب ترتيب قائمة
iOS نفسها.

**منهجية التقييم لكل بند:**
- ✅ **موجود** — مُنفَّذ ومُختبر (راجع الحالة الفعلية للاختبار في `docs/ROADMAP.md`).
- ⚠️ **جزئي** — موجود بشكل مبسّط لا يغطي كل حالات iOS.
- ❌ **غير موجود** — لم يُبنَ بعد.
- 🚫 **غير ممكن على أندرويد** — قيد تقني حقيقي في المنصة نفسها، وليس نقصاً في
  الجهد (سيُشرح السبب في كل حالة).

---

## 1. فئة Scripting (المنطق والتحكم بالتدفق)

| ميزة iOS Shortcuts | الحالة عندنا | ملاحظة |
|---|---|---|
| If / Otherwise / End If | ✅ | `control.if`/`control.otherwise`/`control.end_if` |
| شروط متعددة بـ AND/OR داخل If واحد | ❌ | حالياً شرط واحد فقط (`left operator right`) |
| Repeat (عدد مرات) | ✅ | `control.repeat`، حد أقصى `MAX_REPEAT=10,000` |
| Repeat with Each (عبر عناصر قائمة) | ✅ | `control.repeat_each`، يوفر `{{repeat_item}}`/`{{repeat_index}}` |
| Choose from Menu (تفرّع حسب اختيار المستخدم، وليس قائمة نصية) | ❌ | لدينا `interaction.choose` (يُرجع نص/فهرس) لكن ليس "قائمة أزرار تتفرع منها خطوات مختلفة" |
| Wait / Wait to Return | ✅ | `scripting.wait` |
| Comment | ✅ | `scripting.comment` |
| Stop This Shortcut / Stop and Output | ✅ (جزئي) | `control.stop` ينهي التنفيذ، لا يوجد "Stop and Output" منفصل لكن يمكن محاكاته بـ Show Result قبل Stop |
| Run Shortcut (استدعاء اختصار من داخل آخر) | ❌ | لا يوجد نظام استدعاء متداخل بين الاختصارات بعد |
| Set/Get Variable | ✅ | `variable.set`/`variable.get`/`variable.add` |
| Exit Shortcut with error | ⚠️ | `ShortcutException` تعمل داخلياً، لا يوجد إجراء صريح لرمي خطأ مخصص من المستخدم |
| Repeat with a fixed name (Named Variable في Repeat) | ⚠️ | نستخدم أسماء ثابتة `{{repeat_item}}`/`{{repeat_index}}` بدل تسمية مخصصة لكل حلقة |
| Number / Text / Dictionary / List كأنواع قيم أساسية | ⚠️ | لدينا `Value` (Text/Number/Bool/ListValue/Image/Empty) — **لا يوجد Dictionary (JSON object)** |
| Get Dictionary Value / Set Dictionary Value | ❌ | مرتبط بغياب نوع Dictionary |
| Get Variable Type / Type Check | ❌ | لا يوجد |

**التقييم العام:** المحرك الأساسي (If/Repeat/Variables) قوي ومطابق تقريباً،
لكن الفجوة الحقيقية هي **غياب نوع بيانات Dictionary/JSON** — وهذا يمنع أي
تكامل جاد مع الويب (`web.get_contents` يُرجع نص JSON خام لا يمكن فكّه إلى
حقول بسهولة داخل الاختصار نفسه).

---

## 2. فئة Web & الشبكة

| ميزة iOS | الحالة | ملاحظة |
|---|---|---|
| Open URL | ✅ | `web.open_url` |
| Get Contents of URL (طلب HTTP كامل) | ✅ | أُضيف للتو: `web.get_contents` (GET/POST/PUT/DELETE، Headers، Body) |
| Get Dictionary from Input / Get Value for Key (تحليل JSON) | ❌ | يعتمد على نوع Dictionary المفقود أعلاه |
| URL Encode / Decode | ❌ | غير موجود كإجراء نصّي منفصل |
| Show Webpage (متصفح مدمج داخل الاختصار، بدون فتح تطبيق خارجي) | 🚫/⚠️ | ممكن تقنياً عبر `WebView` داخل نشاط، لكن يحتاج بناء شاشة كاملة — ليس قيداً في المنصة بل عمل إضافي |
| Expand URL (تفكيك روابط مختصرة) | ❌ | يمكن تنفيذه بسهولة فوق `web.get_contents` (اتّباع Redirects وقراءة الرابط النهائي) |
| Share (Share Sheet) | ✅ | `web.share` |

---

## 3. فئة Text (النصوص)

| ميزة iOS | الحالة | ملاحظة |
|---|---|---|
| Text | ✅ | `text.text` |
| Combine Text | ✅ | `text.combine` |
| Split Text | ✅ | `text.split` |
| Replace Text | ✅ | `text.replace` |
| Change Case | ✅ | `text.case` |
| Count (Characters/Words/Lines) | ⚠️ | لدينا `list.count` عام للقوائم، غير واضح إن كان يغطي عدّ الكلمات/الأحرف في نص تحديداً |
| Match Text (Regex) | ❌ | لا يوجد إجراء regex صريح |
| Get Text from Input (استخراج أرقام/روابط/عناوين بريد من نص حر) | ❌ | غير موجود |
| Base64 Encode/Decode | ❌ | غير موجود |
| Hash (MD5/SHA) | ❌ | غير موجود |
| Format Number / Format Date | ❌ | `date.current` يعطي تاريخاً لكن لا يوجد تنسيق مخصص |
| Translate Text | ✅ | `text.translate` — ML Kit على الجهاز، يكتشف لغة المصدر تلقائياً، يسأل فقط عن اللغة الهدف (نفس تجربة iOS Shortcuts) |

---

## 4. فئة Media & Camera

| ميزة iOS | الحالة | ملاحظة |
|---|---|---|
| Take Photo | ✅ | `device.take_photo` |
| Take Screenshot | 🚫 | أندرويد لا يسمح لتطبيق عادي (بدون صلاحيات نظام/جذر) بأخذ لقطة شاشة برمجياً لتطبيقات أخرى؛ ممكن فقط ضمن حدود التطبيق نفسه — قيد منصّة حقيقي |
| Scan QR/Barcode | ✅ | `media.scan_barcode` |
| Generate QR Code | ✅ | `media.generate_qr_code` |
| Extract Text from Image (OCR) | ✅ | `media.recognize_text` |
| Speak Text (TTS) | ✅ | `media.speak_text` |
| Record Audio | ❌ | غير موجود، ممكن عبر `MediaRecorder` |
| Get Last Photo / Select Photos (مكتبة الصور) | ❌ | غير موجود؛ ممكن عبر `Photo Picker API` الحديثة (Android 13+, `ACTION_PICK_IMAGES`) بدون صلاحية تخزين كاملة |
| Save to Photo Album | ❌ | ممكن عبر `MediaStore` |
| Resize/Crop/Rotate/Convert Image Format | ❌ | ممكن عبر `Bitmap`/`BitmapFactory`، لا حاجة لمكتبة خارجية |
| Make GIF / Combine Images / Overlay Image | ❌ | يحتاج جهد أكبر (معالجة صور متعددة) |
| Trim/Convert Video | ❌ | يحتاج `MediaCodec`/مكتبة خارجية — جهد كبير نسبياً |

---

## 5. فئة Device (الجهاز)

| ميزة iOS | الحالة | ملاحظة |
|---|---|---|
| Vibrate | ✅ | `device.vibrate` |
| Flashlight | ✅ | `device.torch` |
| Set Volume / Get Volume | ✅ | `device.set_volume`/`device.get_volume` |
| Set Brightness | ✅ | `device.set_brightness` |
| Get Battery Level | ✅ | `device.battery_level` |
| Set Alarm / Set Timer | ✅ | `device.set_alarm`/`device.set_timer` |
| Get Clipboard / Copy to Clipboard | ✅ | `device.paste`/`device.copy` |
| Wi-Fi Panel | ✅ | `device.wifi_panel` (يفتح لوحة النظام) |
| Get Current Location | ✅ | `device.get_location` |
| Run Intent (الاستدعاء العام لتطبيقات أخرى) | ✅ | **لا يوجد مكافئ مباشر في iOS** — أضفناه كبديل أقوى لأندرويد بديلاً عن تكاملات فردية |
| Set Wallpaper | ❌ | ممكن عبر `WallpaperManager`، يحتاج صلاحية `SET_WALLPAPER` (عادية) |
| Set Do Not Disturb / Focus Mode | ❌ | أندرويد له `Do Not Disturb` عبر `NotificationManager.setInterruptionFilter` — يحتاج صلاحية خاصة (Notification Policy Access) شبيهة بـ WRITE_SETTINGS |
| Get Device Details (اسم، إصدار النظام، إلخ) | ⚠️ | `device.battery_level` فقط، لا يوجد إجراء عام "Get Device Details" |
| Airplane Mode Toggle | ⚠️ | أندرويد يمنع تطبيقات الطرف الثالث من تفعيل/تعطيل وضع الطيران برمجياً منذ Android 4.2 (قيد أمني في النظام نفسه) — `device.airplane_mode_settings` يفتح شاشة إعداداته بدلاً من ذلك (ماكو لوحة عائمة له، عكس الواي فاي/الداتا) |
| Mobile Data Toggle | ⚠️ | نفس قيد الطيران (يحتاج `MODIFY_PHONE_STATE`، صلاحية نظام) — `device.internet_panel` يفتح لوحة `Settings.Panel.ACTION_INTERNET_CONNECTIVITY` (بيانات + واي فاي معاً، API 29+) |
| Bluetooth/Wi-Fi Toggle مباشر | 🚫 (جزئي) | منذ Android 10، لا يمكن تفعيل/تعطيل Wi-Fi برمجياً مباشرة (فقط فتح اللوحة كما نفعل الآن)؛ Bluetooth toggle ممكن لكن يحتاج صلاحية `BLUETOOTH_CONNECT` وموافقة صريحة |

---

## 6. فئة Communication (اتصالات)

| ميزة iOS | الحالة | ملاحظة |
|---|---|---|
| Call | ✅ | `communication.call` |
| Send Message (SMS) | ✅ | `communication.send_sms` |
| Send Email | ✅ | `communication.send_email` |
| Get Contact's Number | ✅ | `communication.get_contact` |
| Get My Contact Card | ❌ | غير موجود |
| Start Video Call (FaceTime) | 🚫 | لا يوجد API عام موحّد على أندرويد لبدء مكالمة فيديو عبر تطبيق طرف ثالث دون معرفة حزمة تطبيق محدد (WhatsApp/Meet/إلخ) — ممكن جزئياً عبر `Run Intent` الذي أضفناه بدلاً منه |
| Send WhatsApp/Telegram Message | ❌ | ممكن عبر `Run Intent` بمعرفة الحزمة، أو إجراء مخصص لكل تطبيق |

---

## 7. فئة Calendar & Reminders (غائبة بالكامل)

| ميزة iOS | الحالة | ملاحظة |
|---|---|---|
| Add New Event | ❌ | ممكن عبر `CalendarContract.Events` (نفس نمط `ContactActions`) |
| Find/Show Events | ❌ | نفس الشيء |
| Add New Reminder | ❌ | أندرويد ليس له "تطبيق تذكيرات" موحّد بديل عن Reminders في iOS؛ الخيار العملي هو تكامل مع Google Tasks API (يحتاج OAuth) أو محاكاة عبر إشعار + AlarmManager |
| Find Reminders | ❌ | نفس القيد أعلاه |

**هذه الفئة بأكملها غير مبنية حالياً وتستحق مرحلة مستقلة.**

---

## 8. فئة Location & Maps

| ميزة iOS | الحالة | ملاحظة |
|---|---|---|
| Get Current Location | ✅ | موجود |
| Get Distance Between / Get Directions | ❌ | ممكن عبر Intent إلى تطبيق خرائط (`geo:` URI) — يمكن تنفيذه بسرعة فوق `Run Intent` أو كإجراء مخصص |
| Get Address from Input (Geocoding) | ❌ | ممكن عبر `Geocoder` القياسي في أندرويد، بدون مفتاح API خارجي |
| Get Weather | ❌ | يحتاج API خارجي بمفتاح (لا يوجد API نظام موحّد مجاني في أندرويد) |
| Get Maps Link | ❌ | نصّي بسيط، سهل التنفيذ |

---

## 9. فئة Automation (المشغّلات) — الوضع الحالي ممتاز

Phase 3 لدينا يغطي 8 مشغّلات كاملة. مقارنة بـ iOS:

| مشغّل iOS | الحالة | ملاحظة |
|---|---|---|
| Time of Day | ✅ | |
| Alarm (عند رنين المنبه) | ❌ | لا يوجد ربط مع منبهات النظام (ليس منبهنا الخاص) |
| Device is Charging/Connected/Disconnected | ✅ | |
| Wi-Fi Connects | ✅ | |
| Bluetooth Device Connects | ❌ | ممكن عبر `ACTION_ACL_CONNECTED`/`ACTION_ACL_DISCONNECTED` — بنفس نمط `WifiTriggerReceiver` تقريباً |
| NFC | ✅ | |
| Open App | 🚫 | يحتاج Accessibility Service (تدخّلي جداً، تم استبعاده صراحة سابقاً في `docs/ROADMAP.md`) |
| Airplane Mode On/Off | ❌ | يمكن الاستماع لـ `ACTION_AIRPLANE_MODE_CHANGED` (broadcast قياسي)، سهل نسبياً |
| CarPlay Connects | 🚫 | لا يوجد مكافئ مباشر؛ Android Auto له واجهة مختلفة تماماً وأكثر تقييداً |
| Do Not Disturb / Focus Changes | ⚠️ | ممكن عبر `NotificationManager.ACTION_INTERRUPTION_FILTER_CHANGED`، يحتاج صلاحية خاصة |
| Home App Trigger | 🚫 | لا يوجد "Home app" موحّد في أندرويد |
| Setting Page Trigger | 🚫 | خاص بـ iOS Control Center، لا مكافئ |
| Widget Tap | ✅ | (لا يوجد في iOS أصلاً بهذا الشكل — أندرويد أقوى هنا) |
| Quick Settings Tile | ✅ | (لا مكافئ في iOS) |
| Share Sheet Trigger | ✅ | |

**الخلاصة:** مشغّلات أندرويد الممكنة تقنياً كلها إمّا مبنية، أو مؤجَّلة بوعي
لسبب واضح. الفجوة العملية الوحيدة القابلة للتنفيذ: **Bluetooth connect**
و **Airplane mode toggle trigger** — سهلان نسبياً وبنفس نمط الكود الموجود.

---

## 10. فئة Documents & Files (غائبة بالكامل تقريباً)

| ميزة iOS | الحالة | ملاحظة |
|---|---|---|
| Get File / Save File | ❌ | ممكن عبر SAF (نفس نمط `DocumentImporter`/`BackupManager` الموجود بالفعل) |
| Create Folder | ❌ | نفس الشيء |
| Get Text from File / Get File from Folder | ❌ | نفس الشيء |
| Make PDF / Combine PDFs | ❌ | يحتاج `PdfDocument` (مدمج في أندرويد، لا حاجة لمكتبة خارجية) |
| Extract PDF Text | ❌ | يحتاج مكتبة خارجية (لا يوجد API نظام مباشر لاستخراج نص PDF) |
| Compress/Decompress (Zip) | ❌ | ممكن عبر `java.util.zip` المدمجة |

هذه الفئة تُبنى بسهولة نسبياً لأن نمط "اختر ملفاً عبر SAF" **موجود بالفعل**
من عمل Phase 4 (BackupManager/DocumentImporter) — إعادة استخدام نفس الشكل.

---

## 11. فئات غير قابلة للتطبيق أو غير ذات أولوية على أندرويد

- **Health App actions** 🚫 — لا يوجد "Health" موحّد إجباري على كل أجهزة
  أندرويد مثل iOS؛ البديل الأقرب هو **Health Connect** (من Google)، متاح
  لكنه يتطلب موافقة كل تطبيق مصدر بيانات على حدة، وتغطيته جزئية جداً مقارنة
  بمصدر بيانات موحّد كما في iOS.
- **HomeKit actions** 🚫 — لا مكافئ مباشر؛ الأقرب هو **Matter/Google Home
  API** وهو حديث نسبياً ومحدود التوفر للمطورين خارج شركاء Google.
- **Apple Music/Podcasts actions** ⚠️ — أندرويد ليس له مشغّل موسيقى موحّد
  إجباري؛ يمكن فقط التحكم بمشغّل نشط عبر `MediaSessionManager` (يتطلب صلاحية
  خاصة "Notification Listener")، وليس تشغيل أغنية محدد بالاسم كما في iOS.
- **Siri/Voice Shortcuts integration** 🚫 — نظام مختلف تماماً على أندرويد
  (App Actions / Google Assistant)، ويتطلب تسجيل شكل مختلف كلياً غير متوافق
  مع بنيتنا الحالية.

---

## الخطة المرحلية (Phase 6 وما بعدها)

مبنية على نفس منهج التوثيق المتّبع في `docs/ROADMAP.md`: كل مرحلة تُشحن
وتُختبر (`:core` محلياً، `:app` عبر CI) وتُوثَّق قبل الانتقال للتالية.

### Phase 6 — إغلاق فجوة البيانات المنظّمة (الأولوية القصوى) ✅ تم شحنها
1. **`Value.Dictionary`** ✅ — نوع جديد في `:core/engine/Value.kt` (خريطة
   `Map<String, Value>`، JSON object أساساً). `asText()` يُسلسله مجدداً إلى
   JSON عبر `JsonValue.toJson`، و`isEmpty()` يفحص عدد الحقول.
2. **`JsonValue`** ✅ (`:core/engine/JsonValue.kt`) — يحوّل بين نص JSON
   وشجرة `Value` بدون أي schema ثابت (object→Dictionary، array→ListValue،
   scalar→Text/Number/Bool، null→Empty) عبر `kotlinx.serialization.json`
   الموجودة أصلاً كـ dependency. خطأ تحليل JSON يتحوّل إلى
   `ShortcutException` واضح للمستخدم بدل استثناء parser خام.
3. **`data.parse_json`** ("Get Dictionary from JSON") ✅ — يأخذ نص JSON
   (افتراضياً `{{input}}`) ويُرجعه كـ `Dictionary`/`ListValue`؛ إن كانت
   القيمة الممرَّرة عبر رمز واحد `{{token}}` من خطوة سابقة بالفعل من نوع
   `Dictionary`/`ListValue` (يمر النوع كما هو حسب سلوك `Interpolator`
   الموجود)، يستخدمها مباشرة بدل إعادة تحليلها.
4. **`data.get_value`** ("Get Dictionary Value") ✅ — يقرأ حقلاً بمسار
   منقّط (`user.address.city`)، ويدعم الفهرسة الرقمية داخل القوائم
   (`items.0`). مفتاح مفقود أو فهرس خارج النطاق يُرجع `Value.Empty` بدل
   رمي خطأ — نفس سلوك "تسامح" `Interpolator` مع متغيّر غير معروف.
5. **`data.set_value`** ("Set Dictionary Value") ✅ — يبني `Dictionary` من
   أسطر `key=value` (نفس نمط `IntentExtras`/headers `web.get_contents`،
   لكن نسخة مستقلة في `:core` لأن الوحدة لا تعتمد على `:app`).
6. فئة جديدة `ActionCategory.DATA` ("Data") في منتقي الإجراءات، تجمع
   الثلاثة أعلاه.
7. شروط If متعددة (AND/OR) — **مؤجَّلة**؛ لم تُنفَّذ في هذه الدفعة، تبقى
   بنداً منفصلاً قابلاً لإضافته لاحقاً دون الحاجة لأي مما سبق.

**تحقّق:** `JsonValueTest`/`DataActionsTest` (اختبارات `:core` نقيّة، لا
تحتاج أندرويد) — تم تشغيلها محلياً بنجاح. `:app` لم يتأثر (لا تغييرات
منصّة/صلاحيات، الإجراءات الثلاثة نقية في `:core` فقط) — بانتظار تأكيد CI
كالمعتاد.

### Phase 7 — أدوات نصية متقدمة ✅ تم شحنها
1. **`text.match_regex`** ("Match Text") ✅ — عبر `kotlin.text.Regex`
   القياسية، بدون مكتبة خارجية؛ يُرجع كل التطابقات كقائمة. تعبير غير صالح
   يُترجم إلى `ShortcutException` واضح بدل استثناء parser خام.
2. **`text.base64_encode`/`text.base64_decode`** ✅ — عبر `java.util.Base64`
   المدمجة (متاحة من `minSdk 26` فصاعداً، وهو الحد الأدنى الحالي للتطبيق).
3. **`text.url_encode`/`text.url_decode`** ✅ — عبر `URLEncoder`/`URLDecoder`
   القياسيتين في الـ JDK.
4. **`text.extract`** ("Extract from Text") ✅ — استخراج روابط/عناوين
   بريد/أرقام هواتف من نص حر، عبر أنماط Regex "جيدة بما يكفي" وليست دقيقة
   بمعيار RFC كامل (نفس المقايضة التي يعتمدها `PhoneNumbers.sanitize`
   أصلاً في مكان آخر بالمشروع).
5. **`date.format`** — **لم يُنفَّذ عمداً**: `date.current` يملك بالفعل
   حقل تنسيق مخصص (`ParamSpec("format", ...)`)، فإضافة إجراء منفصل
   لإعادة تنسيق تاريخ موجود مسبقاً تتطلب أولاً نوع بيانات `Value.Date`
   مخصص لا وجود له حالياً (التواريخ اليوم مجرد نص منسَّق) — تكرار غير
   ضروري في هذه المرحلة، وليس فجوة حقيقية بما أن `date.current` يغطي
   نفس الاحتياج العملي.

**تحقّق:** `TextToolsActionsTest` (8 اختبارات: Regex يجد كل التطابقات،
تعبير غير صالح يفشل بوضوح، Base64 يُعيد النص الأصلي حتى مع Unicode، Base64
غير صالح يفشل بوضوح، URL encode/decode يُعيدان النص الأصلي مع رموز خاصة،
استخراج الروابط، استخراج عناوين البريد، لا نتائج = قائمة فارغة بلا خطأ) —
جميعها تعمل محلياً عبر مشروع `:core` التجريبي. لا تغييرات في `:app`
إطلاقاً — كل هذه الإجراءات نقية في `:core`.

### Phase 8 — الوسائط والصور (Media الأعمق) ✅ تم شحنها
1. **`media.pick_photo`** ("Choose Photo") ✅ — عبر
   `ActivityResultContracts.PickVisualMedia` (Photo Picker الحديث المدعوم
   من `androidx.activity` مباشرة، وليس `ACTION_PICK_IMAGES` الخام —
   يعمل من `minSdk 26` فصاعداً عبر backport من Google، **بدون أي صلاحية
   تخزين إطلاقاً** لأن المُنتقي عملية نظام منفصلة لا تمنح التطبيق وصولاً
   واسعاً للمعرض، فقط الصورة المُختارة نفسها).
2. **`media.save_to_gallery`** ("Save to Photos") ✅ — عبر `MediaStore`؛
   صلاحية `WRITE_EXTERNAL_STORAGE` مطلوبة فقط قبل Android 10
   (`maxSdkVersion="28"` في المانيفست) — من API 29+ يسمح Scoped Storage
   بإدراج وسائط التطبيق نفسه في `MediaStore` بدون أي صلاحية.
3. **`media.resize_image`/`crop_image`/`rotate_image`/`convert_image_format`**
   ✅ — عبر `Bitmap`/`Matrix` القياسية، بدون مكتبة خارجية. `crop_image`
   يأخذ صندوق قص كنِسَب (0-1) من الأبعاد بدل إحداثيات بكسل مطلقة (أبسط
   للاستخدام النصي بدون معرفة أبعاد الصورة مسبقاً). `convert_image_format`
   يدعم PNG/JPEG/WEBP (مع حارس `SDK_INT` لاستخدام `WEBP_LOSSY` الأحدث
   فقط عند توفره).
4. **`media.record_audio`** ("Record Audio") ✅ — عبر `MediaRecorder`
   (صلاحية `RECORD_AUDIO` جديدة في `PlatformCapabilities`)، بمدة زمنية
   ثابتة (وليس زوج "ابدأ/أوقف" منفصل) ليبقى خطوة واحدة ذاتية الاكتفاء
   كبقية إجراءات المحرك. **إعادة استخدام معمارية مباشرة**: بما أنه لا
   يوجد نوع `Value` عام للملفات الصوتية بعد (نفس قيد `file.zip`/`unzip`
   في Phase 9)، يُطلب من المستخدم اختيار مكان الحفظ عبر `FilePicker`
   الموجود بالفعل من Phase 9 بدل اختراع نوع بيانات جديد.

**تحقّق:** لا يوجد اختبار آلي ممكن لأي من هذه الإجراءات في هذه البيئة
(تحتاج كاميرا/معرض/ميكروفون حقيقيين أو رسوميات أندرويد فعلية) — نفس فئة
قيد التحقق التي يحملها إنشاء PDF في Phase 9 وعرض الـ widget في Phase 3؛
تم التحقق بقراءة الكود لا باختبار تلقائي. `:core` لم يتأثر إطلاقاً.

### Phase 9 — الملفات والمستندات (Documents) ✅ تم شحنها
1. **`FilePicker`** ✅ (`:app/platform/FilePicker.kt`) — منفذ SAF عام
   (pick/create) مستقل عن `DocumentImporter`/`BackupManager` (كل منهما
   يبقى مخصصاً لغرضه: استيراد JSON، نسخ احتياطي كامل)؛ launcher مخصص خاص
   به في `MainActivity` (`pickFileDocument`/`createFileDocument`) لتفادي
   أي تضارب لو تشغّلت طلبات متعددة.
2. **`file.pick`** ("Get File") ✅ — يفتح منتقي ملفات (`*/*`) ويُرجع محتواه
   كنص؛ يدعم النصوص فقط حالياً (لا يوجد نوع `Value` عام للملفات الثنائية
   بعد).
3. **`file.save`** ("Save File") ✅ — يكتب نصاً إلى موقع يختاره المستخدم.
4. **`file.zip`** ("Make Archive") / **`file.unzip`** ("Extract Archive")
   ✅ — عبر `java.util.zip` فقط (بدون مكتبة خارجية)؛ **أرشيف بعنصر واحد
   فقط** حالياً (نفس قيد غياب نوع "ملف عام" في `Value`) — منطق نقي
   (`ZipBuilder`) مختبَر بوحدات اختبار حقيقية دون الحاجة لأندرويد.
5. **`file.make_pdf`** ("Make PDF") ✅ — عبر `android.graphics.pdf.PdfDocument`
   المدمج (بدون مكتبة خارجية)؛ تحويل نص بسيط متعدد الصفحات. غير قابل
   للاختبار الآلي في هذه البيئة (يحتاج رسوميات أندرويد حقيقية) — نفس فئة
   قيد التحقق التي يحملها عرض الـ widget أصلاً؛ تم التحقق بقراءة الكود لا
   باختبار تلقائي.
6. لا حاجة لأي صلاحية جديدة أو تعديل في المانيفست — SAF لا يتطلب صلاحية
   تخزين تقليدية.

### Phase 10 — التقويم (Calendar) ✅ تم شحنها (جزئياً بوعي)
1. **`calendar.add_event`** ("Add New Event") ✅ — عبر `CalendarContract`
   (نفس نمط `ContactActions` بالضبط)، صلاحية `WRITE_CALENDAR`. يبحث عن
   أول تقويم قابل للكتابة على الجهاز تلقائياً (`CALENDAR_ACCESS_LEVEL >=
   CAL_ACCESS_CONTRIBUTOR`) بما أنه لا توجد شاشة اختيار تقويم.
2. **`calendar.find_events`** ("Find Events") ✅ — صلاحية `READ_CALENDAR`،
   يُرجع النتائج كـ **قائمة من Dictionary** (عنوان/بداية/نهاية/موقع) —
   استفادة مباشرة من نوع `Value.Dictionary` الذي أضفناه في Phase 6، بدل
   إرجاع نص مسطّح غير قابل للاستخدام البرمجي.
3. التواريخ نص بصيغة `"yyyy-MM-dd HH:mm"` (نفس صيغة `date.current`
   الافتراضية) بدل نوع `Value.Date` مخصص غير موجود — نفس المنطق الموثَّق
   في ملاحظة Phase 7's `date.format`.
4. **Reminders لا تزال مؤجَّلة عمداً** كما كان مخطَّطاً: أندرويد ليس له
   "تطبيق تذكيرات" موحّد كـ iOS، والخيار الوحيد العملي (تكامل Google
   Tasks API) يحتاج OAuth كامل — قرار منتج، وليس عملاً هندسياً بسيطاً؛
   يبقى مؤجَّلاً حتى طلب فعلي واضح.

**تحقّق:** لا يوجد اختبار آلي ممكن (يحتاج تقويم أندرويد حقيقي مع حساب)
— بقراءة الكود فقط. `:core` لم يتأثر.

### Phase 11 — الموقع والخرائط (أعمق) ✅ تم شحنها (جزئياً بوعي)
1. **`location.maps_link`** ("Get Maps Link") ✅ — بناء رابط Google Maps
   قياسي (`https://www.google.com/maps/search/?api=1&query=...`) من نص
   عنوان أو "lat,lng"؛ **منطق نقي في `:core`** (بناء نص/URL فقط، بدون أي
   API موقع أو صلاحية) — فتح الرابط فعلياً هو دور `web.open_url` الموجود
   بالفعل، هذا الإجراء يبنيه فقط.
2. **`location.directions_link`** ("Get Directions Link") ✅ — نفس
   الفكرة لرابط الاتجاهات (`.../maps/dir/?api=1&destination=...`)، مع
   دعم وجهة/مصدر/وضع تنقّل (قيادة/مشي/دراجة/عام). نقي في `:core` أيضاً.
3. **`location.geocode`** ("Get Address from Input") ✅ — عبر `Geocoder`
   القياسي (بدون مفتاح API خارجي)، **بدون أي صلاحية موقع** (تحويل نص
   عنوان إلى إحداثيات ليس قراءة لموقع الجهاز نفسه). يُرجع النتيجة كـ
   `Value.Dictionary` (`lat`/`lng`/`address`) — استفادة أخرى من Phase 6.
4. **الطقس ✅ تم شحنه أيضاً** — عبر **Open-Meteo** (`open-meteo.com`)،
   وليس أي مزوّد يتطلّب حساباً/مفتاحاً: `GitHub Issue #3` وثّق أن حساب
   مالك المستودع لا يستطيع إنشاء حساب Google Cloud (قيد دولة حقيقي)، وهو
   نفس نوع الحاجز الذي يفرضه أي مزوّد طقس تقليدي (OpenWeatherMap،
   WeatherAPI، إلخ) يشترط تسجيلاً/مفتاحاً. Open-Meteo يتجاوز هذا تماماً:
   **بدون مفتاح، بدون تسجيل، بدون حساب من أي نوع**، مجاني للاستخدام غير
   التجاري. `weather.current` ("Get Current Weather") و
   `weather.forecast` ("Get Weather Forecast") — نفس شكل جلب
   `web.get_contents` (`HttpURLConnection` عادي، بدون مكتبة جديدة)،
   يُحوّلان الاستجابة مباشرة إلى `Value.Dictionary`/`Value.ListValue` عبر
   `JsonValue` (Phase 6) — بدون أي كود تحليل يدوي لكل حقل. رموز الطقس
   (WMO) تُترجَم إلى نص وصفي عبر `WeatherCodes` النقي المختبَر بوحدات
   اختبار حقيقية.

**تحقّق:** `LocationLinkActionsTest` (4 اختبارات: رابط بحث من عنوان، رابط
بحث من إحداثيات مع ترميز صحيح للفاصلة، رابط اتجاهات بوضع القيادة
الافتراضي، رابط اتجاهات مع مصدر ووضع تنقّل مخصّصين) — جميعها تعمل محلياً.
`location.geocode`/`weather.current`/`weather.forecast` (في `:app`، تحتاج
شبكة/جهازاً حقيقياً) — بقراءة الكود فقط؛ `WeatherCodesTest` (منطق ترجمة
رموز WMO النقي) يعمل محلياً كاختبار حقيقي بلا شبكة.

### Phase 12 — مشغّلات إضافية (Automation) ✅ تم شحنها
1. **Bluetooth device connects/disconnects** ✅ — `BluetoothReceiver` على
   `ACTION_ACL_CONNECTED`/`_DISCONNECTED` (نفس شكل `ChargerReceiver`
   تماماً)، مسجَّل في المانيفست مباشرة. تحقّقتُ فعلياً (وليس افتراضاً) أن
   كلا الحدثين معفيان من قيود Android 8+ على البث الضمني — نفس الإعفاء
   الذي يحصل عليه `BOOT_COMPLETED`/شحن البطارية، بخلاف Wi-Fi. **بدون أي
   صلاحية جديدة**: `BluetoothReceiver` لا يقرأ اسم/عنوان الجهاز المتصل
   إطلاقاً (فقط "حدث اتصال/انفصال")، فلا حاجة لصلاحية `BLUETOOTH_CONNECT`
   (المطلوبة في Android 12+ فقط عند الاستعلام عن تفاصيل جهاز). **ملاحظة
   دقة:** هذا مشغّل (trigger) مختلف تماماً عن بند "Bluetooth panel/toggle"
   من `docs/ROADMAP.md`'s Phase 1 (وهو *إجراء* لفتح لوحة تفعيل البلوتوث،
   شبيه بـ `device.wifi_panel`) — ذلك البند **تم شحنه لاحقاً بشكل منفصل**
   (`device.bluetooth_panel`، عبر `BluetoothAdapter.ACTION_REQUEST_ENABLE`،
   يطلب `BLUETOOTH_CONNECT` على API 31+ فقط بعد تحقّق فعلي)، وليس جزءاً
   من هذا المشغّل.
2. **Airplane mode toggled** ✅ — `AirplaneModeReceiver`، لكن بخلاف
   Bluetooth أعلاه: تحقّقتُ أن `ACTION_AIRPLANE_MODE_CHANGED` **غير
   معفى** من قيود البث الضمني، فمسجَّل ديناميكياً في
   `ShortcutAlterApp.onCreate` (نفس نمط `WifiTriggerReceiver` بالضبط) —
   يعمل فقط أثناء بقاء العملية حيّة. يقرأ الحقل `"state"` من الـ Intent، مع
   fallback لـ `Settings.Global.AIRPLANE_MODE_ON` إن غاب (بعض توزيعات
   الأجهزة تُسقطه)، بدون أي صلاحية.
3. كلا المشغّلين بشكل "تشغيل/إيقاف" منفصلين (slot لكل اتجاه)، نفس شكل
   Charger بالضبط — أربعة عناصر جديدة في قائمة `LibraryScreen`.

**تحقّق:** لا يوجد اختبار آلي ممكن هنا (يحتاج جهازاً حقيقياً/بلوتوث فعلي)
— نفس قيد التحقق القائم على كل مشغّلات Phase 3. `:core` لم يتأثر إطلاقاً.

### Phase 13 — Run Shortcut المتداخل (استدعاء اختصار من داخل آخر) ✅ تم شحنها
1. **`scripting.run_shortcut`** ✅ — يأخذ اسم أو معرّف اختصار آخر ومُدخلاً
   اختيارياً، ويُشغّله عبر `ShortcutRunner` نفسه بشكل متداخل (recursive)،
   ويُرجع مخرجاته كنتيجة الخطوة.
2. **حارس ضد الحلقات اللانهائية** ✅ — `ExecutionContext.runNested` (منفَّذ
   في `ShortcutRunner`) يتتبّع سلسلة معرّفات الاختصارات الجارية حالياً
   (`callChain`)؛ أي محاولة استدعاء اختصار موجود بالفعل في السلسلة
   (استدعاء ذاتي مباشر، أو دائري عبر اختصار وسيط) تفشل بخطأ واضح
   (`ShortcutException`) بدل الدخول في حلقة لانهائية أو تجاوز حدود المكدس.
   بما أن السلسلة يجب أن تحوي معرّفات مميّزة (أي تكرار يُكتشف فوراً)، فإن
   أقصى عمق تداخل ممكن محدود طبيعياً بعدد الاختصارات الموجودة فعلياً —
   لا حاجة لحد أقصى منفصل للعمق.
3. **`ShortcutRunner.lookup`** ✅ — بارامتر جديد اختياري (افتراضياً
   `{ null }`) يمرّره التطبيق (`AppContainer`) ليبحث عن اختصار بالاسم أو
   بالمعرّف داخل `ShortcutRepository`؛ `:core` نفسه لا يعرف شيئاً عن
   التخزين، فقط "يُشغّل ما يُعطى له".
4. **قيد معروف، غير محلول عمداً:** لا توجد شاشة اختيار اختصار من قائمة
   (Picker) لمعامل `shortcut` — يكتب المستخدم الاسم/المعرّف نصاً يدوياً.
   تحسين تجربة الاستخدام هذا (منتقي بصري) عمل مستقل لاحق في طبقة المحرر
   (`EditorScreen`/`StepParamSheet`)، وليس ضرورياً لعمل الميزة نفسها.

**تحقّق:** `RunShortcutTest` (7 اختبارات: تشغيل بالاسم، بالمعرّف مع مُدخل
صريح، استدعاء ذاتي مباشر يفشل، حلقة غير مباشرة عبر اختصارين تفشل، استدعاء
متكرر غير دائري لنفس الاختصار مرتين ينجح، اسم غير موجود يفشل برسالة
واضحة، عدم وجود `lookup` مُهيَّأ يفشل بدل أن يتجاهَل الخطوة بصمت) — جميعها
تعمل محلياً عبر مشروع `:core` التجريبي. `:app` يحتاج فقط تمرير `lookup`
جديد في `AppContainer.kt` (تم)، بدون أي تغيير في المانيفست/الصلاحيات.

### Phase 14 — تكاملات تطبيقات محدَّدة (عند وجود طلب فعلي فقط)
لا تُبنى استباقياً — تُفتح فقط عند طلب مستخدم حقيقي لتطبيق بعينه (واتساب،
تيليجرام، إلخ)، وتُبنى غالباً فوق `device.run_intent` الموجود بالفعل بدل
إجراء منفصل لكل تطبيق.

### Phase 15 — دراسة "أوامر سيري" (فتح تطبيق، سؤال، واتساب، صوت تفاعلي) ✅/🚫 مختلطة

نتيجة دراسة الطلب بأربع نقاط، كل واحدة نتيجتها مختلفة:

- **"افتح تطبيق معيّن" ✅ شُحن الآن** — كانت فجوة حقيقية: `device.run_intent`
  لا يكفي لفتح تطبيق بالاسم (تعيين `package` فقط بدون `action` لا يؤدي لشيء
  دون `ACTION_MAIN`/`CATEGORY_LAUNCHER`). إجراء جديد `apps.open_app`
  (`AppLaunchActions`) يقبل اسم التطبيق ("واتساب") أو الحزمة الدقيقة،
  ويطابقه عبر `queryIntentActivities` بدل `QUERY_ALL_PACKAGES` (صلاحية
  حسّاسة لا داعي لها هنا) — يحتاج `<queries>` جديد بالمانفست (بدون أي
  `<uses-permission>` إضافية).
- **"إرسال رسالة واتساب/تطبيق آخر" ✅ ممكن الآن بدون كود جديد** — رابط
  `https://wa.me/<رقم>?text=<نص>` عبر `web.open_url` الموجود أصلاً يفتح
  واتساب مباشرة بالمحادثة والنص جاهزين؛ لا حاجة لإجراء مخصص.
- **"السؤال عن موضوع معيّن" ✅ ممكن الآن بدون كود جديد** — رابط بحث Google
  (`https://www.google.com/search?q=...`) عبر نفس `web.open_url`، أو
  `web.get_contents` لجلب نتيجة نصية مباشرة داخل السكربت.
- **"استدعاء بالصوت (مثل سيري) أو التعرف على نبرة الصوت" 🚫 قيد منصّة حقيقي،
  مو نقص كود** — نفس النتيجة الموثّقة مسبقاً بالقسم 11: أندرويد ليس له
  "Siri" — البديل الوحيد (Google Assistant App Actions) نظام تسجيل مختلف
  تماماً وغير متوافق مع بنية هذا التطبيق. لا يوجد حل برمجي هنا، فقط قيد
  حقيقي من جوجل.
- **"الاستفادة من الودجت الموجودة عند طلب معيّن" 🚫 قيد منصّة** — استضافة
  ويدجت تطبيقات أخرى (`WidgetHostController`) موجودة أصلاً، لكن *قراءة*
  بيانات مُهيكَلة من داخل ويدجت طرف ثالث (لمعرفة محتواه والرد عليه) غير
  مكشوفة لأي تطبيق خارجي على أندرويد — الويدجت "يُعرض" فقط، لا يُقرأ.
- **"تغذية راجعة تفاعلية (تم التنفيذ / لا يوجد انترنت)" ✅ تحسين مُنفَّذ** —
  `weather.*`/`web.get_contents` كانا يظهران رسالة خطأ تقنية عامة عند فشل
  الشبكة؛ الآن `UnknownHostException` (فشل تحليل DNS، أوضح إشارة على "لا
  يوجد انترنت") يُترجم لرسالة "No internet connection" مباشرة، و
  `SocketTimeoutException` لرسالة "لم يستجب بالوقت المحدد" منفصلة — بدل
  رسالة IOException الخام. التغذية الراجعة "تم التنفيذ" كانت موجودة أصلاً
  عبر `ResultBanner`/`RunResultDialog` (الجلسة الحالية).

### مشغّل جديد: عند وصول إشعار (قراءة محتوى رسالة، حتى والجهاز مقفول) ✅ تم شحنه

سؤال تابع لدراسة Phase 15: "لو الهاتف مقفول، هل يمكن قراءة محتوى رسالة
وصلت؟" — الجواب نعم عبر `NotificationListenerService`، وهذا مشغّل جديد
كامل بُني عليه:

- **`NotificationTriggerService`** — خدمة نظام تُستدعى تلقائياً عند وصول
  أي إشعار بالجهاز (بعد موافقة المستخدم اليدوية على صلاحية خاصة "الوصول
  إلى الإشعارات" من الإعدادات — تماماً بنفس شكل `WRITE_SETTINGS`: صلاحية
  خاصة بدون نافذة نظام، وبدون `<uses-permission>`). **يعمل حتى والشاشة
  مقفولة** — النظام يوصل الإشعارات للخدمة المصرَّح لها بغض النظر عن حالة
  القفل؛ هذا أول مشغّل بالتطبيق يعمل فعلياً أثناء القفل (بعكس مشغّل
  الاهتزاز مثلاً اللي يعمل لكن الاختصار نفسه ما يُشغَّل إلا بعد فتح
  القفل بمشغّلات ثانية كـ Quick Run).
- **`NotificationTriggerStore`** — اختصار واحد مع فلترين اختياريين: اسم
  حزمة التطبيق (مثلاً `com.whatsapp`) ونص يجب أن يحتويه عنوان/محتوى
  الإشعار — بدونهما يعمل المشغّل على *كل* إشعار بالجهاز، فمُشجَّع تحديد
  واحد منهما على الأقل.
- **مدخلات الاختصار**: `Value.Dictionary` بثلاثة حقول (`package`،
  `title`، `text`) — يُقرأ داخل الاختصار عبر إجراء "Get Dictionary Value"
  الموجود أصلاً (Phase 6)، نفس فكرة إخراج الطقس.
- **الواجهة**: عنصر قائمة جديد "Run on Notification" بكل اختصار، يفتح
  حواراً (نفس شكل حوار Wi-Fi) فيه الفلترين، وتحذير + زر "فتح الإعدادات"
  إذا الصلاحية غير ممنوحة بعد.
- لا يحتاج إعادة تشغيل يدوية عند إعادة تشغيل العملية (بعكس مشغّل
  الاهتزاز) — أندرويد يعيد ربط `NotificationListenerService` بنفسه بمجرد
  منح الصلاحية، نفس سلوك BroadcastReceiver المسجَّل بالمانفست.
- **تنويه تحقّق قياسي**: السلوك الفعلي (خصوصاً أثناء القفل، وتكرار
  الإشعار المُحدَّث لنفس المحادثة) لم يُختبر على جهاز حقيقي من هذه
  البيئة.

### الزر العائم: ضغط مستمر = تشغيل صوتي مباشر ✅ تم شحنه

قبل هذا التحسين، الوصول لأمر "قل" كان يحتاج خطوتين: نقرة لفتح الفقاعة
(تظهر زري "كتابة"/"صوت")، ثم نقرة ثانية على زر الصوت. الآن:

- **`FloatingButtonService`**: الضغط المستمر (long press، بنفس مهلة
  `ViewConfiguration.getLongPressTimeout()` القياسية لأندرويد) على الفقاعة
  نفسها يفتح `VoiceRunActivity` مباشرة — بدون الحاجة للنقر أولاً ثم
  اختيار زر الصوت. النقرة العادية (بدون سحب ولا انتظار) ما زالت تفتح/تطوي
  زري "كتابة"/"صوت" كالسابق، والسحب ما زال يحرّك الفقاعة — تمييز الثلاثة
  عبر `Handler.postDelayed`/`removeCallbacks` بمهلة النظام نفسها، بدون
  أي تعارض بينها.
- **`QuickRunMatcher.stripCommandWords`**: الأمر الصوتي الطبيعي مثل
  "شغل اختصار الطقس" أو "run the weather shortcut" يصل كجملة كاملة من
  `VoiceRunActivity`، وليس اسم الاختصار وحده. قبل أي مطابقة، تُحذف كلمات
  الأمر الشائعة (عربي: شغل/شغّل/افتح/نفذ/نفّذ/ابدأ، إنجليزي:
  run/start/open/execute/launch/shortcut/the) كتوكِن كامل (مقارنة كلمة
  بكلمة بعد التقسيم على المسافات، وليس `\b` regex — حدود الكلمة `\b` في
  جافا مبنية على `\w` اللي لا يشمل الحروف العربية افتراضياً، فما كانت
  لتعمل على نص عربي أصلاً)، فتبقى فقط "الطقس"/"weather shortcut" لتُطابَق
  بنفس المراحل الثلاث الموجودة (مطابقة تامة، ثم substring، ثم fuzzy).
- **تنويه تحقّق قياسي**: مهلة الضغط المستمر ودقّة التعرّف على الكلام
  الفعلية لم تُختبر على جهاز حقيقي من هذه البيئة.

### أربع إضافات: مربعات إدخال بدل {{input}}، تبويب Messages متعدد القواعد، لقطة شاشة، وأوامر ذكية مباشرة ✅ تم شحنها

- **`StepParamSheet`: {{input}} صار مربع إدخال حقيقي** — أي معامل بقيمته
  الرمز الخام `{{input}}` (يعني "خُذ نتيجة الخطوة السابقة") كان يظهر
  حرفياً كنص `{{input}}` بحقل الإدخال، غير مفهوم لمن لا يعرف صيغة الرمز.
  الآن يظهر الحقل فارغاً بنص توضيحي "Uses the previous step's result"
  مع أيقونة ✕ للتبديل لكتابة قيمة حرفية، وأيقونة ↩ بالاتجاه المعاكس
  (لأي معامل يدعم التمرير أصلاً) للرجوع لاستخدام نتيجة الخطوة السابقة.
- **تبويب "Messages" جديد بديل عن قائمة واحدة لكل اختصار** — `NotificationRule`
  (نموذج جديد بـ `:core`) يستبدل `NotificationTriggerStore` القديم أحادي
  الفتحة: الآن قائمة كاملة من القواعد (`NotificationRuleRepository`،
  نفس نمط ملف JSON + `StateFlow` المستخدم بـ `TimeTriggerRepository`)،
  كل قاعدة بفلترها الخاص (تطبيق + كلمة مفتاحية) واختصارها الخاص —
  مثلاً قاعدة واتساب، وقاعدة SMS منفصلة، وقاعدة انستغرام لرمز تحقق، كلها
  تعمل في آن واحد. `NotificationTriggerService` يمرّ الآن على كل القواعد
  ويُشغّل كل قاعدة مطابقة بشكل مستقل (إشعار واحد قد يُطابق أكثر من قاعدة).
  الشاشة الجديدة (أيقونة 🔔 بالشريط العلوي) تُدار من مكان واحد: إضافة/تعديل/حذف
  مباشرة، بدل قائمة منسدلة داخل كل اختصار.
- **إجراء "Take Screenshot" جديد** — `device.take_screenshot` عبر
  `AccessibilityService.takeScreenshot()` (أندرويد 11+/API 30، الطريقة
  الوحيدة لتطبيق خارجي لالتقاط الشاشة كاملة بدون حوار موافقة تفاعلي لكل
  التقاطة، بعكس `MediaProjection`). نفس نمط "صلاحية خاصة بدون حوار نظام"
  المستخدم لـ`WRITE_SETTINGS`/الوصول للإشعارات: المستخدم يفعّلها يدوياً
  من Settings > Accessibility (زر "Open Settings" جديد بشاشة الإعدادات)،
  وبعدها تعمل بصمت. النتيجة تُحفظ بذاكرة التخزين المؤقت وتُرجَع كـ
  `Value.Image`، بنفس مسار `PhotoActions.saveToCache` المستخدم لبقية
  إجراءات الصور.
- **أوامر ذكية مباشرة بدون اختصار محفوظ**: `SmartCommand` (جديد) يُحاوَل
  فقط بعد فشل `QuickRunMatcher` بإيجاد اختصار محفوظ مطابق (فاختصار حقيقي
  باسم مشابه يفوز دائماً) —
  - **حساب**: "اجمعلي 1+1"، "اضربلي 2*3"، "اقسملي 10/2"، "اطرحلي 5-2" —
    يُستخرَج أي جزء رقمي فيه عامل حسابي (+ - * / x × ÷ ^) بغض النظر عن
    الفعل المحيط به، ويُحسَب عبر `MathEvaluator` الموجود أصلاً، والنتيجة
    تظهر كإشعار (نفس مسار "Show Result").
  - **اتصال بجهة اتصال**: "اتصل بأحمد"، "اتصل على أحمد"، "كلم أحمد"،
    "call Ahmed" — يبحث عن رقم جهة الاتصال (`communication.get_contact`)
    ثم يتصل مباشرة (`communication.call`)، ببناء اختصار مؤقت غير محفوظ
    من خطوتين يُشغَّل عبر نفس محرك `ShortcutRunner` (صلاحيات/أخطاء/تنفيذ
    كلها مجانية من إعادة استخدام الإجراءات الموجودة، بدون تكرار منطق).
    لا يعمل والجهاز مقفول (نفس قاعدة الأمان الموجودة لبقية أوامر
    Quick Run الصوتية/المكتوبة).
- **تنويه تحقّق قياسي**: سلوك `AccessibilityService.takeScreenshot()`
  الفعلي، وحساسية استخراج التعبير الحسابي/اسم جهة الاتصال من كلام حقيقي
  (وليس نص مكتوب بالاختبارات)، لم تُختبر على جهاز حقيقي من هذه البيئة.

### عبارة صوتية مخصصة منفصلة عن اسم الاختصار ✅ تم شحنها

فجوة كانت موثّقة بالمقارنة مع "Custom Siri Phrase" بسيري — بسيري تقدر
تسمّي عبارة استدعاء مختلفة تماماً عن اسم الاختصار الحقيقي. الآن عندنا
بالضبط نفس الفكرة:

- **`Shortcut.voicePhrase: String?`** (حقل جديد بـ`:core`، اختياري،
  `null` افتراضياً — توافق تام مع تصدير/استيراد الاختصارات القديمة، نفس
  أسلوب حقل `folder`).
- **`QuickRunMatcher`**: كل اختصار الآن له "أسماء بديلة" (aliases) — اسمه
  الحقيقي دائماً، بالإضافة للعبارة الصوتية إن وُجدت. المطابقة (تام →
  substring → fuzzy) تجرّب كل الأسماء البديلة، ثم تُرجِع الاختصار المالك
  لأي واحد طابق — اختصار طابق عبر اسمه *و* عبارته بنفس الاستعلام يُحسَب
  مرشّحاً واحداً غير غامض، وليس اثنين.
- **الاسم الحقيقي يبقى يعمل دائماً** حتى بعد تعيين عبارة صوتية — تماماً
  مثل سيري، العبارة إضافة وليست استبدالاً.
- **الواجهة**: عنصر قائمة جديد "Voice Phrase" بكل اختصار (نفس مكان
  "Move to Folder"/"Schedule")، يفتح حواراً بسيطاً لتعيين/حذف العبارة.

---

## ملخص الأولويات

| الأولوية | لماذا |
|---|---|
| ~~**Phase 6 (Dictionary/JSON)**~~ ✅ تم | فتح الاستفادة الحقيقية من `web.get_contents`، وأي API خارجي لاحق |
| ~~**Phase 13 (Run Shortcut متداخل)**~~ ✅ تم | فجوة أساسية في فئة Scripting نفسها، ليست ميزة تطبيق خارجي |
| ~~**Phase 9 (الملفات)**~~ ✅ تم | إعادة استخدام مباشرة لنمط SAF الموجود، تكلفة منخفضة/عائد عالٍ |
| ~~**Phase 12 (Bluetooth/Airplane triggers)**~~ ✅ تم | نفس نمط الكود المتكرر تماماً من Phase 3، تكلفة منخفضة جداً |
| ~~Phase 7 (أدوات نصية)~~ ✅ تم | قيمة حقيقية، كلفة منخفضة (منطق نقي في `:core`) |
| ~~Phase 8 (وسائط/صور)~~ ✅ تم | قيمة حقيقية، اكتمل عبر APIs مدمجة بدون مكتبات خارجية |
| ~~Phase 10 (Calendar)~~ ✅ تم (جزئياً — Reminders مؤجَّلة) | نفس نمط `ContactActions`، وأول استفادة عملية من Dictionary (Phase 6) |
| ~~Phase 11 (خرائط/موقع)~~ ✅ تم (جزئياً — الطقس مؤجَّل) | بناء روابط نقي في `:core` + `Geocoder` قياسي، بدون أي صلاحية جديدة تقريباً |
| ~~Phase 1 (Bluetooth panel/toggle)~~ ✅ تم | آخر بند مؤجَّل من Phase 1 الأصلي — `device.bluetooth_panel`، بعد تحقّق فعلي من متطلبات الصلاحية |
| Phase 14 | عند الطلب فقط، ليست عملاً استباقياً |
| Phase 15 (دراسة أوامر سيري) | مختلطة: `apps.open_app` + رسائل "لا يوجد انترنت" ✅ تم، الاستدعاء الصوتي وقراءة الودجت 🚫 قيد منصّة حقيقي |

**المجلدات (Phase 2) شُحنت أيضاً**: `Shortcut.folder` (نص مسطّح، بدون
تعشيش — نفس شكل مجلدات iOS Shortcuts نفسها) مع تجميع/طي في
`LibraryScreen` وحوار "نقل إلى مجلد". "الوسوم" لم تكن فجوة حقيقية أصلاً —
iOS Shortcuts نفسه لا يملك سوى مجلدات، لا وسوماً منفصلة؛ "folders/tags"
كانت عبارة توثيق واحدة لا ميزتين.

**لفتة السحب (Phase 2) شُحنت أيضاً** — `DragHandle` لكل صف قابل لإعادة
الترتيب، يترجم مسافة السحب إلى نفس نداءات `StepReorder.moveUp`/`moveDown`
التي تستخدمها الأزرار ↑/↓ بالفعل (لا منطق جديد لإعادة الترتيب، فقط طبقة
ترجمة من اللفتة إلى نفس الاستدعاءات). **تنويه دقة مهم**: هذا البند الوحيد
في كامل الجلسة الذي **لم يُتحقّق من "شعوره" فعلياً على جهاز حقيقي** — عتبة
السحب قيمة تقريبية ثابتة وليست ارتفاع كل صف الفعلي المُقاس، فقد يبدو غير
دقيق تماماً لصفوف الكتل (If/Repeat) الأطول من صف نصي بسيط. اختبره على جهاز
حقيقي وعدّل `rowHeightPx` (أو حوّله لارتفاع مُقاس فعلياً عبر
`onGloballyPositioned`) قبل الاعتماد عليه بثقة كاملة.

**بهذا، كل بند في الخطة اكتمل ما عدا Phase 14 (عن قصد، عند الطلب فقط) وبندين
معلّقين فعلياً على قيد خارجي واحد**: Reminders (Phase 10) ومزامنة Drive
التلقائية (Phase 4) — كلاهما يحتاج حساب Google Cloud + OAuth، وهو الأمر
الذي تبيّن أنه غير متاح لمالك هذا المستودع تحديداً بسبب قيد دولة حقيقي من
جوجل نفسها (موثَّق في GitHub Issues #2 و#4 مع الحلول البديلة الواقعية).
الطقس (Phase 11) كان يحمل نفس نوع القيد، لكنه **حُلّ عبر اختيار Open-Meteo**
تحديداً — مزوّد لا يحتاج مفتاحاً أو تسجيلاً من أي نوع، فتجاوز المشكلة
كاملة. كل ما هو 🚫 في الجداول أعلاه (لقطة
الشاشة، وضع الطيران/البلوتوث كتبديل مباشر بدون فتح لوحة، Open App trigger،
CarPlay، Home app trigger، Siri) هو **قيد حقيقي في نظام أندرويد نفسه**، ولا
يُحلّ بمزيد من العمل الهندسي — تم توثيق كل حالة بسببها التقني الدقيق أعلاه
بدل تركها بلا تفسير.
