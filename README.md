# সতীসেবিকা হার্ডওয়্যার স্টোর: Android app

Catalogue and enquiry app for Satisebika Hardware Store, Bikrampur, Simlapal, Bankura, West Bengal 722151.
Customers browse products and call or WhatsApp the shop; the owner and staff manage everything from a built-in admin panel.

- **Android:** Kotlin, Jetpack Compose, Material 3, Hilt, Room, Coil. minSdk 24. Bengali by default, English on a toggle.
- **Backend:** Supabase (database, auth, storage, realtime, Edge Functions). Firebase is used only for free push notifications.
- **Builds:** GitHub Actions. Every push and PR builds a debug APK you can download from the run's Artifacts.

## Layout

```
android/            Gradle project (app, core/*, feature/*, build-logic)
supabase/           SQL migrations and Edge Functions
docs/ARCHITECTURE.md  How modules, the feature registry and feature flags fit together
docs/SETUP.md         Secrets, google-services.json, signing and releasing
```

## Build locally

```
cd android
./gradlew assembleDebug
```

The debug build needs no keys or secrets.

## Release

Push a tag such as `v1.0.0`. The **Android release** workflow builds a signed AAB and APK and attaches them to a draft GitHub release. It needs the signing secrets in `docs/SETUP.md`.
