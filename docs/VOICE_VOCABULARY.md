# قاموس مصطلحات الأوامر الصوتية (كل الحزم اللغوية)

هذا مرجع بشري لنفس البيانات الموجودة بصيغة JSON بـ
[`docs/voice_vocabulary.json`](voice_vocabulary.json) — الملف المصدر
لبنية `VoiceLanguagePack` المخطَّطة بـ`docs/SMART_AI_PLAN.md` (المرحلة 6-8).
**هذا جمع بيانات فقط — لم يُكتَب أي كود بهذه المهمة**؛ حزمتا العربي/الإنجليزي
مصدرهما الكود الفعلي الموجود حالياً (مبعثر بثلاث/أربعة ملفات، كما هو
موثّق بالمرحلة 6)، وحزمتا اللهجة العراقية/الإنجليزي العامي **مسودة أولية
غير مربوطة بأي كود بعد** وتحتاج مراجعة متحدثين أصليين قبل الشحن.

**رموز الحالة**: ✅ مشحون بالكود فعلياً | 📝 مسودة (بيانات فقط، غير مُنفَّذة).

---

## العربية (فصحى) — ✅ مشحون

| النوع | المصطلحات |
|---|---|
| كلمات أمر (تُحذف قبل مطابقة اسم الاختصار) | شغل، شغّل، افتح، نفذ، نفّذ، ابدأ، ابدء، اختصار |
| عبارات بدء الاتصال | اتصل على، اتصل ب، كلم |
| أيام الأسبوع | الأحد/أحد، الإثنين/الاثنين/إثنين/اثنين، الثلاثاء/ثلاثاء، الأربعاء/أربعاء، الخميس/خميس، الجمعة/جمعة، السبت/سبت |
| أسماء اللغات (لإجراء الترجمة) | الإنجليزية/انجليزي، العربية/عربي، الفرنسية/فرنسي، الإسبانية/اسباني، الألمانية/الماني، التركية/تركي، الروسية/روسي، الصينية/صيني، اليابانية/ياباني، الكورية/كوري، الإيطالية/ايطالي، البرتغالية/برتغالي، الهندية/هندي، الأردية/اردو |

**مصدرها بالكود**: `QuickRunMatcher.COMMAND_WORDS`، `SmartCommand.CALL_PREFIXES`،
`AlarmDays.NAMES`، `LanguageCodes.NAMES`.

---

## English (standard) — ✅ Shipped

| Type | Terms |
|---|---|
| Command words (stripped before matching a shortcut name) | run, start, open, execute, launch, shortcut, the |
| Call-start phrases | call, phone |
| Day names | sunday/sun, monday/mon, tuesday/tue/tues, wednesday/wed, thursday/thu/thur/thurs, friday/fri, saturday/sat |
| Language names (for Translate Text) | english, arabic, french, spanish, german, turkish, russian, chinese, japanese, korean, italian, portuguese, hindi, urdu |

**Source in code**: `QuickRunMatcher.COMMAND_WORDS`, `SmartCommand.CALL_PREFIXES`,
`AlarmDays.NAMES`, `LanguageCodes.NAMES`.

---

## العراقية (لهجة) — 📝 مسودة، غير مربوطة بأي كود

أفعال أمر عامية شائعة كمرادفات لكلمات الأمر الفصيحة أعلاه (تَرِث أيام
الأسبوع/أسماء اللغات من حزمة "ar" — لا تُكرَّر بالمسودات):

| المصطلح | المعنى/الاستخدام |
|---|---|
| سوي، سوّي، سوّيلي، سويلي | "اعمل/نفّذ" — "سوّيلي الاختصار" |
| خل، خلي، خله | "دع/اجعل" — "خل يشتغل" |
| دز، دزلي، دزها | "أرسل/شغّل بسرعة" — "دزلي الاختصار" |
| طلعلي، طلع | "أظهر/شغّل" |
| گوم، كوم | صيغة عامية من "قم" — "گوم شغل الاختصار" |
| رده، ردها | "شغّله/نفّذه" |
| افتحلي | "افتح" بصيغة الملكية العامية |

**كلمات حشو إضافية** (تُحذف كالفصحى): لو سمحت، خويه، استاذ، اخوية.

**تنويه**: قائمة أولية غير مُختبَرة مع متحدثين حقيقيين — عدة مصطلحات هي
صيغ ضمير متصل لنفس الفعل (سوي/سوّيلي)، والأولوية الفعلية بينها تحتاج
بيانات استخدام حقيقية (تفريغ كلام فعلي) قبل الاعتماد عليها.

---

## English (informal / slang) — 📝 Draft, not wired into any code

| Term | Meaning/usage |
|---|---|
| yo | attention filler, doubles as a no-op command word |
| gimme | "give me" |
| lemme | "let me" |
| kick off | "start" |
| fire up | "start/open" |
| hit | "run/open" |
| pop | "open" |
| go ahead and | filler before the real command |
| just | filler before the real command |

**Extra filler words**: hey, please, man, dude.

**Caveat**: same as the Iraqi list — a draft, needs real usage data before
shipping.

---

## كيف تُستخدم هذي البيانات لاحقاً (بدون كود بهذي المهمة)

عند تنفيذ المرحلة 6 بـ`docs/SMART_AI_PLAN.md` (استخراج بنية
`VoiceLanguagePack`)، هذا الملف (`voice_vocabulary.json`) يصير المصدر
المباشر لتعبئة حزمتي `ArabicPack`/`EnglishPack`، وعند المرحلة 7 لتعبئة
`ar-IQ`/`en-slang` بعد مراجعتها. لا حاجة لإعادة جمع المصطلحات وقتها —
فقط تحويلها لكود Kotlin مطابق لبنية `VoiceLanguagePack` الموصوفة بخطة
العمل.
