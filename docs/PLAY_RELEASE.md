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
  "Messages / other user content" shared for "App functionality", optional.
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
- Open-Meteo's free API is for non-commercial use; if the app ever earns money, take their
  paid plan or switch provider.
