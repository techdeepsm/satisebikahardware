# Setup: secrets, Firebase config and signing

Nothing secret is ever committed: no keystore, no `google-services.json`, no API keys. The debug build works without any of them.

## Repository secrets (GitHub → Settings → Secrets and variables → Actions)

| Secret | Used by | What it is |
|---|---|---|
| `KEYSTORE_BASE64` | Android release | The upload keystore, base64-encoded (`base64 -w0 upload.jks`). |
| `KEYSTORE_PASSWORD` | Android release | Keystore password. |
| `KEY_ALIAS` | Android release | Key alias inside the keystore. |
| `KEY_PASSWORD` | Android release | Key password. |
| `GOOGLE_SERVICES_JSON` | CI and release (from phase f) | Contents of the real `google-services.json` from the Firebase console. |
| `SUPABASE_URL`, `SUPABASE_PUBLISHABLE_KEY` | CI and release | Project URL (`https://<ref>.supabase.co`) and the publishable key (`sb_publishable_…`). The publishable key is designed to ship inside apps; row level security decides what it can read. Release builds require both. |
| `SUPABASE_ACCESS_TOKEN`, `SUPABASE_DB_PASSWORD`, `SUPABASE_PROJECT_REF` | Supabase deploy | For applying migrations and deploying Edge Functions. |

If a secret is missing, debug builds still succeed with placeholders; only the release and deploy workflows stop, with a message naming what's missing.

## Building on your own machine

Put the two Supabase values in `android/local.properties` (git-ignored):

```
SUPABASE_URL=https://<ref>.supabase.co
SUPABASE_PUBLISHABLE_KEY=sb_publishable_...
```

Without them the app still builds and shows its built-in sample catalogue.

## google-services.json

Firebase is used only for push notifications (FCM, free). The real file goes in `android/app/google-services.json` on your own machine, or in the `GOOGLE_SERVICES_JSON` secret for CI. It is git-ignored. Until then the build uses a placeholder (added with push in phase f).

## Making an upload keystore

```
keytool -genkeypair -v -keystore upload.jks -alias upload -keyalg RSA -keysize 2048 -validity 10000
```

Keep `upload.jks` and its passwords somewhere safe outside the repo. With Play App Signing, Google holds the app signing key; this is only the upload key.

## Releasing

```
git tag v1.0.0
git push origin v1.0.0
```

The release workflow sets versionName from the tag (`1.0.0`) and versionCode from the run number, then attaches the signed AAB and APK to a draft GitHub release.
