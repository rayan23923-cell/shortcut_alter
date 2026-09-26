# النموذج العراقي المضمَّن (Vosk)

`vosk-model-iraqi-synthetic.zip` هو النموذج `ar-iq-experimental` في
`VoskModelCatalog`. يُضمَّن داخل التطبيق لأنه لا يوجد رابط تنزيل عام له.

- **المصدر**: المستودع `rayan23923-cell/Vosk_iraqialiases`، الملف
  `models/vosk-model-iraqi-synthetic.zip` (الـcommit ‏`da3a0ee`، ‏sha256
  `1faf7df5d0078b31676308d00efaa044798554349f3e645eec4065e5174c7dee`). المواصفات
  ونتائج الاختبار في `models/README.md` هناك.
- **المحتوى**: نموذج صوتي nnet3 (TDNN)، ونحو 51 ألف كلمة عراقية تشمل أوامر هذا
  التطبيق كلها، وشبكة بحث تدعم قوائم الأوامر (grammar).
- **تنبيه**: دُرِّب على كلام مُصطنع (espeak-ng) فقط، ولم يُدرَّب على أصوات بشرية
  بعد، لذلك يظهر في الإعدادات على أنه تجريبي.

## تحديثه بعد إعادة التدريب

1. في `Vosk_iraqialiases`: `python3 scripts/train_vosk.py --metadata data/metadata.tsv`
   ثم اضغط `data/vosk-model-iraqi/` كملف zip، بحيث يكون داخله مجلد واحد اسمه
   `vosk-model-iraqi-synthetic` (يطابق `folderName` في الكتالوج).
2. استبدل الملف هنا بالملف الجديد.
3. غيّر `approxSizeMb` و`qualityNote` في `VoskModelCatalog.kt` إذا تغيّر الحجم أو
   الجودة.
4. إن تغيّر اسم المجلد، غيّر `id` أيضاً، حتى يُفكّ النموذج الجديد على الأجهزة بدل
   الاحتفاظ بالنسخة القديمة المفكوكة.
