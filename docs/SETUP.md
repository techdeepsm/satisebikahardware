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

Releases happen by themselves. Every merge to `main` that changes the apps builds both signed apps and puts them on a new GitHub release, raising the last number of the newest version (`v1.2.0` becomes `v1.2.1`). Changes to only the README, `docs/` or `supabase/` make no release.

To pick the version yourself, for example `1.3.0` for a bigger update: open the Actions tab, pick **Android release**, press **Run workflow** on `main` and type the version. Pushing a tag such as `v1.3.0` does the same. Later automatic releases count up from the newest version (`v1.3.1`).

The release workflow sets versionName from that version and versionCode from the run number, then attaches the signed AAB and APK of both apps to a GitHub release named after the version, creating its tag on the commit it built.

## Creating the first Owner account

Admins sign in with an email and password kept by Supabase Auth. The first Owner is made once, by hand:

1. In the Supabase dashboard, open the `satisebika-hardware` project, then **Authentication → Users → Add user → Create new user**. Enter the owner's email and a strong password, and tick **Auto Confirm User**.
2. In **SQL Editor**, run (with the same email):

   ```sql
   insert into public.admins (user_id, email, display_name, role_id)
   select id, email, 'Owner', 'owner' from auth.users where email = 'owner@example.com';
   ```

3. Open the separate **Satisebika Admin** app (`admin-app-release.apk` on each release) and sign in.

Recommended: in **Authentication → Sign In / Providers**, turn off **Allow new users to sign up**. Accounts that sign themselves up get no admin access anyway, but there is no reason to allow them. Staff accounts are added from the admin panel's Staff screen (phase e).

