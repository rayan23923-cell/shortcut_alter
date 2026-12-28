# Play release checklist / خطوات النشر على Google Play

## 1. What the release build leaves out / شنو ينشال من نسخة المتجر

The four "specialUse" foreground services are not in the Play release by default:
shake trigger, floating bubble, headset-button trigger, and sound effects for all apps.
Their manifest entries live in `app/src/specialFgs/AndroidManifest.xml`; debug builds
always include them, the release only with `-Pwamid.specialFgs=true`. `ReleaseFeatures.SPECIAL_FGS`
hides every switch that would start one. CI fails if the release manifest still declares one.

To bring one back later, ship it in its own update with its Play Console declaration, so a
rejection only holds back that feature.

الخدمات الأربع (الهزّ، الفقاعة العايمة، زر السماعة، مؤثرات الصوت لكل التطبيقات) موجودة بنسخة
الاختبار بس، ومشالة من نسخة المتجر. نرجعها وحدة وحدة بتحديثات لاحقة.

## 2. Upload key / مفتاح الرفع (مرة وحدة، على جهازك)

```
keytool -genkeypair -v -keystore wamid-upload.jks -alias upload -keyalg RSA -keysize 4096 -validity 10000
```

Keep `wamid-upload.jks` and its passwords somewhere safe and **never commit it** (the
repository is public). Then in GitHub: Settings › Secrets and variables › Actions, add:

| Secret | Value |
|---|---|
| `WAMID_UPLOAD_KEYSTORE_B64` | output of `base64 -w0 wamid-upload.jks` |
| `WAMID_UPLOAD_STORE_PASSWORD` | keystore password |
| `WAMID_UPLOAD_KEY_ALIAS` | `upload` |
| `WAMID_UPLOAD_KEY_PASSWORD` | key password |

CI then signs the release and uploads `app-release.aab` as the `wamid-release-aab` artifact.
In Play Console keep **Play App Signing** on (Google holds the app key; this is only the upload key).

Before each upload raise `versionCode` in `app/build.gradle.kts`.

## 3. Play Console forms / النماذج بالكونسول

- **Foreground services** (App content › Foreground service permissions), one short video each:
  - `mediaProjection`: the "Take screenshot" action, after the system consent prompt.
  - `microphone`: recording a voice note the user started from a shortcut.
  - `mediaPlayback`: the built-in music player.
- **Data safety**: no data collected or shared by the developer; no ads; no analytics.
  Location (approximate) is sent to Open-Meteo for the weather widget only when the user
  uses it, so declare "Location › Approximate" as *shared* for "App functionality", not stored.
  Text typed to the optional AI helper goes to the provider of the user's own key: declare
  "Messages / other user content" shared for "App functionality", optional. With a key set,
  voice/typed commands the app is unsure about also go there (with shortcut names), same row.
  Crash reports stay on the phone and leave only if the user taps Share: nothing to declare.
  "Data is encrypted in transit": Yes (all HTTPS).
- **Wamid Island's accessibility service** (`app/src/islandTop`) is in debug and beta builds only and
  can't reach the release; the Play version opens the island from its small button instead.
- **Notification access** and **Do Not Disturb access**: special settings the user turns on
  themselves after the in-app explanation (`PermissionDisclosure`). Mention both in the
  listing description and in the review notes.
- **Display over other apps**: used for the shortcut result and the screenshot preview.
- **Content rating**: questionnaire, utility app, no user-to-user content.
- **Target audience**: 18+ (not for children).
- **Ads**: No. **Privacy policy URL**: `docs/PRIVACY_POLICY.md` on `main` (needs the support email).
- **App access**: no login needed.

## 4. Personal developer account / الحساب الشخصي

New personal accounts must run a **closed test with at least 12 testers for 14 days in a row**
before they can apply for production. Upload the first AAB to a closed testing track as soon
as it is ready and invite the testers by email or a Google Group.

## 5. Still open / باقي

- `R.string.support_email` and the contact line in `docs/PRIVACY_POLICY.md` are empty.
- Feature graphic 1024×500 and 2–8 phone screenshots.
- Open-Meteo's free API is for non-commercial use: their terms count apps with ads or
  subscriptions as commercial (tips/donations are fine). The app is free with no ads, so it
  fits; the moment it gets ads, subscriptions or paid features, take their API plan
  (customer-api.open-meteo.com with a key, which then must live on a server, not in the app)
  or switch provider. Free limit: 10,000 calls a day per caller.
- AI keys: the app ships with no key; each user adds their own. Never put a developer key in
  the app or repo (public repo, and an APK can be unpacked). Built-in AI for everyone would
  need a small server holding the key.

## 6. Test builds / نسخ الاختبار

- `./gradlew :app:assembleBeta`: the same R8-shrunk code as the Play release, every feature
  on (special services included), signed with the public test key, arm64 only, compressed
  native libraries. This is the APK testers install; it updates over the old debug test APK.
- `assembleDebug` stays for development (unshrunk, ~85 MB).
- Size on Play: the bundle is split per phone, so a user downloads only their CPU's libraries
  (measured with bundletool: ~23 MB download on arm64; native libraries are most of it: ML Kit translation 15.5 MB, text recognition 11 MB
  and barcode 5 MB). Moving text recognition and barcode to the Play-services ML Kit variants
  would save ~16 MB more, at the cost of needing Google Play services.

## 7. Crash reports / تقارير التوقف

`CrashLog` keeps the last crash on the phone and offers to share it on the next launch.
On Play, Android vitals in the Console also shows crashes and ANRs.
