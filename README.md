# সতীসেবিকা হার্ডওয়্যার স্টোর: Android apps

Two Android apps for Satisebika Hardware Store, Bikrampur, Simlapal, Bankura, West Bengal 722151.
Both are Bengali by default, with English on a toggle.

## Download

The newest signed APKs are always on the [latest release](../../releases/latest).

| App | For | Download | Package |
| --- | --- | --- | --- |
| **Satisebika Hardware** | Customers | [app-release.apk](../../releases/latest/download/app-release.apk) | `com.satisebika.hardware` |
| **Satisebika Admin** | Owner and staff | [admin-app-release.apk](../../releases/latest/download/admin-app-release.apk) | `com.satisebika.hardware.admin` |

Each release also has the matching `.aab` files for the Play Store. A new release installs over the old one, because every release is signed with the same key.

### Satisebika Hardware (shop app)

- Home with banners, notices, open or closed status and featured products
- Categories and search across the catalogue, with stock shown on every product
- Enquiry list: add products and quantities, then send the list to the shop
- One tap to call or WhatsApp the shop, and a shop page with hours, map and contact

### Satisebika Admin (admin app)

- Sign in with your own login; Owner and Staff roles decide what each person can do
- Dashboard: new and waiting enquiries, this week's enquiries, low stock and quick actions
- Enquiries inbox with status, notes, quick WhatsApp replies, call back and CSV export
- Products with photos, categories, stock, banners, notices, store hours, staff and the activity log

## How it's built

- **Android:** Kotlin, Jetpack Compose, Material 3, Hilt, Room, Coil. minSdk 24.
- **Backend:** Supabase (database, auth, storage, realtime). Push notifications are planned for later.
- **Builds:** GitHub Actions. Every push and PR builds debug APKs you can download from the run's Artifacts.

```
android/app/          Shop app
android/admin-app/    Admin app
android/core, feature Shared modules and screens
supabase/             SQL migrations and Edge Functions
docs/ARCHITECTURE.md  How modules, the feature registry and feature flags fit together
docs/SETUP.md         Secrets, signing and releasing
```

## Build locally

```
cd android
./gradlew assembleDebug
```

The debug build needs no keys or secrets.

## Release

Every merge to `main` that changes the apps makes a new signed release by itself, with the last number of the version raised by one (`v1.2.0` becomes `v1.2.1`). To pick a version yourself, like `1.3.0`, open the **Actions** tab, pick **Android release**, press **Run workflow** on `main` and type it. Releases need the signing secrets listed in `docs/SETUP.md`.
