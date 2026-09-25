# خطة التدويل (i18n) — عربي/إنجليزي

**الطلب**: "اجعل التطبيق متعدد اللغات i18n" — بنطاق مؤكَّد من المستخدم:
عربي + إنجليزي فقط، و**"كل شيء دفعة واحدة"** — يشمل صراحةً أكثر من 90
عنصر `ActionDefinition` بـ`Actions.kt` عبر `:core` و`:app`، وليس فقط
واجهة الشاشات.

## القيد المعماري

`:core` وحدة Kotlin/JVM خالصة (`core/build.gradle.kts` بدون أي إضافة
Android) — لا وصول لموارد `strings.xml` هناك إطلاقاً. لذلك `title`/
`description` بـ`ActionDefinition` نفسها تبقى نصوصاً إنجليزية ثابتة
(المصدر الرسمي/الاحتياطي الذي تعتمد عليه اختبارات `:core` الحالية دون أي
تغيير)، وتُبنى طبقة تغليف بجانب `:app` فقط تُترجم عند العرض.

## البنية المُنفَّذة

- `app/src/main/res/values/strings.xml` — الإنجليزية (نفس نص
  `ActionDefinition` حرفياً لكل عنوان/وصف/فئة).
- `app/src/main/res/values-ar/strings.xml` — ترجمة عربية كاملة لكل مفتاح.
- `app/src/main/java/com/shortcutalter/app/i18n/ActionCatalogLocalization.kt` —
  خريطة `type` (مثل `"text.replace"`) → زوج معرّفي `@StringRes`
  (عنوان/وصف)، بالإضافة لخريطة مشابهة لـ`ActionCategory`. دوال امتداد
  `ActionDefinition.localizedTitle(context)` / `.localizedDescription(context)`
  و`ActionCategory.localizedTitle(context)` تُرجع النص المترجم، مع رجوع
  آمن للنص الإنجليزي الخام لو `type` غير موجود بالخريطة (لن يحدث هذا إلا
  لو أُضيف إجراء جديد دون تحديث الخريطة — لن يتعطّل شيء، فقط يظهر
  بالإنجليزية).

## الحالة

| البند | الحالة |
|---|---|
| بنية `strings.xml`/`values-ar` لكل الإجراءات (~92 نوعاً: عنوان+وصف) | ✅ |
| بنية `strings.xml`/`values-ar` لأسماء الفئات (`ActionCategory`، 10) | ✅ |
| `ActionCatalogLocalization.kt` (خرائط + دوال امتداد) | ✅ |
| كل الشاشات المستهلكة لـ`.title`/`.description`: `ActionPickerScreen`،
  `EditorScreen`، `StepParamSheet`، `ShortcutDetailScreen` | ✅ |
| نصوص واجهة الشاشات الرئيسية: Home، Library، More، Settings، Onboarding،
  ShortcutDetail، Editor، StepParamSheet (غير تسميات المعاملات)،
  VoiceRunActivity، Messages، Widgets، TypeRunActivity/QuickRunReceiver
  (نص إشعار التشغيل السريع، وُحِّد بدالة مشتركة واحدة بدل نسختين) | ✅ |
| تسميات المعاملات (`ParamSpec.label`) والخيارات (`choices`) لكل الـ92
  إجراءً | ❌ لم تبدأ — حجم إضافي كبير (كل معامل/خيار بكل إجراء) |
| شاشات/خدمات أقل ظهوراً لم تُترجَم بعد: `IconPickerDialog`، `RunHost`/
  `ResultBanner`، اسم قناة الإشعارات بـ`NotificationActions`، أنشطة
  الودجت المضيفة (`WidgetConfigActivity`/`TilePickerActivity`/
  `RunShortcutActivity`)، `FloatingButtonService`، `QuickRunNotification`
  (عناوين/أزرار الإشعار الثابت)، `VoiceNoteRecordingService` | ❌ لم تبدأ |
| تبديل لغة فعلي بالتطبيق (مستقل عن لغة نظام الجهاز) | ❌ لم يُطلب صراحة —
  الافتراض الحالي: يتبع لغة نظام Android (`values-ar` تُطبَّق تلقائياً
  لو لغة الجهاز عربية) |

## قرار نطاق تُرجم لاحقاً (غير محسوم بعد)

تسميات المعاملات (`ParamSpec.label`) وقيم `choices` (مثل "PNG"/"JPEG"/
"WEBP" أو أيام الأسبوع بـ`device.set_alarm`) نطاق إضافي ضخم (كل واحد من
الـ92 إجراءً له عدة معاملات، كل معامل له تسمية، وبعضها له عدة خيارات) —
يُنفَّذ بمرحلة لاحقة منفصلة بنفس النمط (خريطة `type+key` → `@StringRes`)
إن طُلب صراحة، حفاظاً على حجم كل تغيير قابلاً للمراجعة.
