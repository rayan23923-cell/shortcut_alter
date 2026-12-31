# Privacy Policy — Wamid (وميض) / سياسة الخصوصية

_Last updated: 27 December 2026 · آخر تحديث: 27 ديسمبر 2026_

> **Contact / التواصل:** _support email to be added before publishing_ — يُضاف بريد الدعم قبل النشر.

---

## English

Wamid ("the app") lets you build and run personal automations ("shortcuts") and place glass-style widgets on your home screen. This policy explains what data the app touches and where it goes.

### 1. What stays on your device
Everything you create in the app — shortcuts, automations, widget settings, run history, saved messages, screenshots it takes, preferences — is stored **only on your device**. The developer runs no server and does not collect, sell, or share any of it. There is no analytics or advertising SDK in the app.

### 2. Permissions and why they are used
The app asks for a permission only when a shortcut you built needs it, after an in-app explanation. Each permission is used only for the action you chose:

| Permission | Used for |
|---|---|
| Microphone | Voice commands (see section 3) |
| Contacts | Finding a contact for call/message actions you add |
| Location | Location-based actions and triggers you add |
| Calendar | Reading or adding calendar events from your shortcuts |
| Camera | Scanning QR codes / text and the flashlight action |
| Phone | Placing a call from a shortcut |
| Display over other apps | Showing the floating button, Wamid Island (if you turn it on), a shortcut's result, and the preview of a screenshot the app took, on top of the current app |
| Notification access | Message triggers, the saved-messages screen, Wamid Island (shows your notifications, calls, timers and music around the camera and runs their buttons when you tap; kept in memory only and never stored), and the title of the song another app is playing (for the music widget), read on device only |
| Screen capture | The "Take screenshot" action, after the system's own consent prompt each time. Screenshots are saved to your gallery and never uploaded |
| Do Not Disturb access | Automations you set up to switch the ringer to silent or vibrate (for example at prayer times) |
| Wallpaper | Setting a wallpaper you picked |
| Notifications, Bluetooth, Wi-Fi state, NFC, alarms, system settings | The matching actions in your shortcuts |

None of this data is uploaded by the app except as described in sections 3 and 4.

### 3. Voice recognition
Voice commands use **Google's speech recognition service on your device** (the Android system recognizer). Your voice is processed by Google according to [Google's Privacy Policy](https://policies.google.com/privacy). The app receives only the recognized text and does not send audio anywhere. On phones that offer it, Google's on-device speech model (ML Kit) may be used instead; it runs entirely on the phone. You can also download an offline Arabic speech model (TinyASR) in the voice settings: it is fetched once from Hugging Face or GitHub, which see only your IP address, and then recognizes your voice entirely on the phone.

If you turn on the wake word (calling the assistant by name), the app records you saying the name a few times. Those short recordings, and what the app learns from them, stay in the app's private storage on your device and are never sent anywhere. Listening for the name runs entirely on your device, with a visible notification while it is on. Use "Forget my voice" in the wake word settings or uninstall the app to delete them.

The app keeps a list of your last 500 voice and typed commands (the recognized text and what the app understood) on your device, so you can share it with the developer to improve understanding. It is shared only when you tap "Share my commands" and choose where to send it, and you can switch it off (which deletes it) in Settings > Voice & assistant.

### 4. Optional AI features
If you choose to enable the AI assistant and enter **your own API key** (Anthropic Claude or Google Gemini), the text you type or say to the assistant is sent directly from your device to that provider to generate a shortcut. With a key added, a voice or typed command that the app is unsure about (or every command, if you turn on that option) is also sent to that provider, together with the names of the app's commands and of your saved shortcuts, to work out what you meant. You can turn this off in the assistant settings. The key is stored encrypted on your device. Those requests are governed by the provider's policy ([Anthropic](https://www.anthropic.com/legal/privacy), [Google](https://policies.google.com/privacy)). AI features are off until you add a key. The Gemini page can also copy a description of the app's features, the names of your saved shortcuts and your request to the clipboard, for you to paste into the Gemini app yourself; nothing is sent unless you paste it. AI-generated shortcuts are shown for your review before saving, and you can report harmful or wrong output from inside the app.

### 5. Other network use
Actions you build that fetch a web page or open a link connect only to the address you entered. Some ready-made shortcuts from the in-app store send your approximate coordinates to a public service to get a result, only when you run them: weather (Open-Meteo) and prayer times / Qibla (AlAdhan). The weather widget and weather screen do the same: about every 30 minutes while a weather widget is on your home screen, they send the chosen city's coordinates, or your approximate location rounded to about 1 km if you chose "my location", to Open-Meteo to get the forecast. Nothing else is attached to those requests. The Wallpapers tab downloads images from Wikipedia / Wikimedia (picture of the day) and from the app's public image collection on GitHub (served through jsDelivr); these requests carry no personal data, and those services see only your IP address as with any web request. Photos you pick from your gallery for a wallpaper stay on your device. On-device ML Kit features (barcode, text recognition, translation, language detection) may download their models from Google once.

### 6. Backups
Backup files you export are saved where you choose. The app does not upload them.

If the app crashes, a short report (app version, Android version, phone model and the technical error, no content of yours) is kept on the phone. The next time you open the app it asks whether you want to share it; it is sent only if you choose to, through the app you pick.

### 7. Children
The app is not directed at children under 13.

### 8. Deleting your data
Uninstalling the app, or clearing its storage in Android settings, deletes all of its data. Remove an API key from Settings at any time.

### 9. Changes
Updates to this policy will be published at this same address.

---

## العربية

يتيح لك تطبيق وميض (Wamid) («التطبيق») إنشاء أتمتة شخصية («اختصارات») وتشغيلها، ووضع ودجتات زجاجية على الشاشة الرئيسية. توضّح هذه السياسة البيانات التي يتعامل معها التطبيق وأين تذهب.

### ١. ما يبقى على جهازك
كل ما تنشئه في التطبيق من اختصارات وأتمتة وإعدادات ودجتات وسجل تشغيل ورسائل محفوظة ولقطات شاشة يلتقطها التطبيق وتفضيلات يُخزَّن **على جهازك فقط**. المطوّر لا يشغّل أي خادم، ولا يجمع أي شيء من هذه البيانات أو يبيعه أو يشاركه. لا يحتوي التطبيق على أي أداة تحليلات أو إعلانات.

### ٢. الأذونات وسبب استخدامها
لا يطلب التطبيق أي إذن إلا عندما يحتاجه اختصار أنشأته أنت، وبعد شرح داخل التطبيق. يُستخدم كل إذن للإجراء الذي اخترته فقط:

| الإذن | الاستخدام |
|---|---|
| الميكروفون | الأوامر الصوتية (انظر البند ٣) |
| جهات الاتصال | إيجاد جهة الاتصال لإجراءات الاتصال والرسائل التي تضيفها |
| الموقع | الإجراءات والمشغّلات المعتمدة على الموقع التي تضيفها |
| التقويم | قراءة أحداث التقويم أو إضافتها من اختصاراتك |
| الكاميرا | مسح رموز QR والنصوص، وإجراء الكشّاف |
| الهاتف | إجراء مكالمة من اختصار |
| الظهور فوق التطبيقات | عرض الزر العائم وجزيرة وميض (إذا فعّلتها) ونتيجة الاختصار، ومعاينة لقطة الشاشة التي التقطها التطبيق، فوق التطبيق الحالي |
| الوصول للإشعارات | مشغّلات الرسائل وشاشة الرسائل المحفوظة، وجزيرة وميض (تعرض إشعاراتك ومكالماتك والمؤقّتات والموسيقى حول الكاميرا وتنفّذ أزرارها عند ضغطك؛ تبقى في الذاكرة المؤقتة ولا تُخزَّن)، واسم الأغنية التي يشغّلها تطبيق آخر (لودجت الموسيقى)، وتُقرأ على الجهاز فقط |
| تصوير الشاشة | إجراء «لقطة شاشة»، بعد موافقة النظام في كل مرة. تُحفظ اللقطات في معرضك ولا تُرفع أبدًا |
| الوصول إلى «عدم الإزعاج» | الأتمتة التي تضبطها لتحويل الرنين إلى صامت أو اهتزاز (مثلًا وقت الصلاة) |
| الخلفية | تعيين خلفية اخترتها |
| الإشعارات والبلوتوث وحالة الواي فاي و NFC والمنبّهات وإعدادات النظام | الإجراءات المقابلة في اختصاراتك |

لا يرفع التطبيق أيًا من هذه البيانات إلا كما هو موضّح في البندين ٣ و ٤.

### ٣. التعرّف على الصوت
تستخدم الأوامر الصوتية **خدمة التعرّف على الكلام من Google على جهازك** (أداة التعرّف الخاصة بنظام أندرويد). تعالج Google صوتك وفق [سياسة خصوصية Google](https://policies.google.com/privacy). يستلم التطبيق النص المتعرَّف عليه فقط، ولا يرسل الصوت إلى أي مكان. على الأجهزة التي تدعمه، قد يُستخدم نموذج الكلام من Google العامل على الجهاز نفسه (ML Kit) بدلاً من ذلك، ويعمل بالكامل على الهاتف. ويمكنك أيضاً تنزيل نموذج كلام عربي يعمل بلا إنترنت (TinyASR) من إعدادات الصوت: يُنزَّل مرة واحدة من Hugging Face أو GitHub، ولا ترى هذه المواقع إلا عنوان IP الخاص بك، ثم يتعرّف على صوتك بالكامل داخل الهاتف.

إذا فعّلت كلمة التنبيه (مناداة المساعد باسمه)، يسجّل التطبيق صوتك وأنت تقول الاسم بضع مرات. تبقى هذه التسجيلات القصيرة وما يتعلّمه التطبيق منها في التخزين الخاص بالتطبيق على جهازك، ولا تُرسَل إلى أي مكان. الاستماع للاسم يعمل كلّه على جهازك، مع إشعار ظاهر طوال تشغيله. لحذفها استخدم «امسح صوتي المتعلَّم» في إعدادات كلمة التنبيه، أو احذف التطبيق.

يحتفظ التطبيق على جهازك بقائمة آخر 500 أمر صوتي أو مكتوب (النص المتعرَّف عليه وما فهمه التطبيق)، لتتمكن من مشاركتها مع المطوّر لتحسين الفهم. لا تُشارك إلا عندما تضغط «شارك أوامري» وتختار وجهة الإرسال، ويمكنك إيقافها (وهذا يحذفها) من الإعدادات > الصوت والمساعد.

### ٤. ميزات الذكاء الاصطناعي الاختيارية
إذا فعّلت المساعد الذكي وأدخلت **مفتاح API الخاص بك** (Anthropic Claude أو Google Gemini)، يُرسَل النص الذي تكتبه أو تقوله للمساعد مباشرة من جهازك إلى ذلك المزوّد لإنشاء اختصار. وعند إضافة مفتاح، الأمر الصوتي أو المكتوب الذي لا يكون التطبيق متأكداً منه (أو كل الأوامر إذا فعّلت ذلك الخيار) يُرسل أيضاً إلى ذلك المزوّد مع أسماء أوامر التطبيق وأسماء اختصاراتك المحفوظة، لمعرفة المقصود. يمكنك إيقاف ذلك من إعدادات المساعد. يُخزَّن المفتاح مشفّرًا على جهازك. تخضع هذه الطلبات لسياسة المزوّد ([Anthropic](https://www.anthropic.com/legal/privacy)، [Google](https://policies.google.com/privacy)). تبقى ميزات الذكاء الاصطناعي معطّلة حتى تضيف مفتاحًا. ويمكن لصفحة جيمني أيضاً نسخ وصف لميزات التطبيق وأسماء اختصاراتك المحفوظة وطلبك إلى الحافظة لتلصقها بنفسك في تطبيق جيمني؛ ولا يُرسل شيء ما لم تلصقه. تُعرض الاختصارات المولَّدة بالذكاء الاصطناعي عليك للمراجعة قبل الحفظ، ويمكنك الإبلاغ عن أي نتيجة ضارة أو خاطئة من داخل التطبيق.

### ٥. استخدامات الشبكة الأخرى
الإجراءات التي تنشئها لجلب صفحة ويب أو فتح رابط تتصل بالعنوان الذي أدخلته فقط. بعض الاختصارات الجاهزة من متجر التطبيق ترسل إحداثياتك التقريبية إلى خدمة عامة للحصول على النتيجة، وذلك فقط عند تشغيلها: الطقس (Open-Meteo) ومواقيت الصلاة والقبلة (AlAdhan). ويفعل ودجت الطقس وشاشة الطقس الشيء نفسه: كل ٣٠ دقيقة تقريباً ما دام ودجت الطقس على الشاشة الرئيسية، يُرسل إحداثيات المدينة المختارة، أو موقعك التقريبي مقرّباً لحوالي ١ كم إذا اخترت "موقعي"، إلى Open-Meteo للحصول على التوقعات. لا يُرفق أي شيء آخر بهذه الطلبات. ينزّل تبويب الخلفيات صورًا من ويكيبيديا / ويكيميديا (صورة اليوم) ومن مجموعة الصور العامة الخاصة بالتطبيق على GitHub (عبر jsDelivr)؛ لا تحمل هذه الطلبات أي بيانات شخصية، ولا ترى هذه الخدمات إلا عنوان IP الخاص بك كأي طلب ويب. الصور التي تختارها من معرضك كخلفية تبقى على جهازك. قد تنزّل ميزات ML Kit العاملة على الجهاز (الباركود، التعرّف على النص، الترجمة، كشف اللغة) نماذجها من Google مرة واحدة.

### ٦. النسخ الاحتياطي
ملفات النسخ الاحتياطي التي تصدّرها تُحفظ في المكان الذي تختاره، ولا يرفعها التطبيق.

إذا توقف التطبيق فجأة، يُحفظ تقرير قصير على الهاتف (نسخة التطبيق، نسخة أندرويد، نوع الجهاز والخطأ التقني، بدون أي محتوى يخصّك). عند فتح التطبيق المرة القادمة يسألك إن كنت تريد مشاركته، ولا يُرسل إلا إذا اخترت ذلك وعبر التطبيق الذي تختاره.

### ٧. الأطفال
التطبيق غير موجّه للأطفال دون 13 عامًا.

### ٨. حذف بياناتك
إلغاء تثبيت التطبيق، أو مسح بياناته من إعدادات أندرويد، يحذف جميع بياناته. ويمكنك حذف مفتاح API من الإعدادات في أي وقت.

### ٩. التغييرات
تُنشر أي تحديثات لهذه السياسة على العنوان نفسه.
