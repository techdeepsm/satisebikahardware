# Architecture

## Modules

| Module | What it holds |
|---|---|
| `app` | Application class, `MainActivity`, the app shell (top bar, bottom bar, NavHost). It names no feature. |
| `core:model` | Plain data classes: catalogue, store settings, feature flags, home sections, permissions. |
| `core:common` | Pure Kotlin helpers: store-hours logic, search matching, Indian phone numbers, call/WhatsApp/map links, clock, dispatchers. |
| `core:domain` | Repository interfaces and use cases (store status, active features, home layout, enquiry rules and submit, contact options). |
| `core:data` | Repository implementations over a Room cache, filled from Supabase (REST) by `SupabaseCatalogueSync`. Until the first download the repositories serve the built-in `SeedData`. Also the enquiry outbox (`OutboxEnquiryRepository`, `EnquirySendWorker`). |
| `core:ui` | Composables shared by features: product card, photo, stock tag, price, Call/WhatsApp/Enquire buttons and the launcher that opens the dialer, WhatsApp or maps. |
| `core:designsystem` | Theme, colours, Hind Siliguri / Baloo Da 2 fonts, shared components (`BrandCard`, `IconBadge`, `Tag`, `StatusPill`). |
| `core:localisation` | `LocalizedText.resolve()`, `tr(bn, en)`, Bengali digits and time formatting. |
| `core:featureapi` | The contracts every feature implements, the `FeatureRegistry`, and `Routes` (the routes one feature may open in another). |
| `core:analytics` | Event catalogue and tracker interface. |
| `core:commerce-api` | Interfaces only (cart, orders, payments, coupons, reviews, chat) so commerce can be added later without reshaping the app. |
| `core:testing` | Fakes and test rules. |
| `feature:*` | One module per feature. Gradle includes every folder under `feature/` automatically. |

Features depend on `core:*` only, never on each other or on `app`.

## Data flow

```
Supabase (Postgres + RLS) --REST--> SupabaseRestClient --> SupabaseCatalogueSync --> Room cache --> Cached*Repository --> ViewModels
```

- Screens only ever read the Room cache, so the app opens instantly and works offline.
- A refresh runs when the app starts, when it returns to the front after 5 minutes, and on pull-to-refresh. A refresh replaces the whole snapshot in one transaction.
- The cache is disposable: a schema change rebuilds it and the next refresh refills it.
- Live (realtime) updates come with the admin screens, which are what change the data.

### Enquiries (outbox)

```
Enquiry form --> SubmitEnquiryUseCase (checks) --> Room outbox --> SupabaseRestClient.insert --> public.enquiries
                                                         \--> EnquirySendWorker (WorkManager, when online)
```

- An enquiry is written to the outbox first, so it survives no signal, the app closing and a restart.
- One quick send is tried at once; if it fails, WorkManager sends it when the phone is online, with back-off.
- Each enquiry carries an id made on the phone, so a retry after a lost answer is stored once (HTTP 409 counts as sent).
- A row the server refuses for good (HTTP 400/413/422) is dropped so it can't block the queue; a wrong key, a busy server or the rate limit (HTTP 429) keeps it for later.
- The outbox database (`satisebika-outbox.db`) is never rebuilt destructively. A schema change there needs a real Room migration.
- On the server, customers can only insert into `enquiries`; they can't read any back. A trigger sets status, timestamps and refuses more than 5 enquiries per number per hour (or 30 per minute overall).

### Opening another feature

Features never depend on each other. A product page opens the form with `navigator.navigate(Routes.enquiry(productId))`. If the enquiry feature is switched off its route isn't registered and the call does nothing; the buttons are hidden anyway by `ObserveContactOptionsUseCase`.

## Feature registry

A feature module binds its pieces into Hilt sets:

- `CustomerFeature`: a route, its screens, and optionally a bottom-bar tab or a top-bar action.
- `HomeSectionRenderer`: draws one type of Home block (`category_grid`, `featured_products`, ...).
- `AdminFeature`: a tile in the admin panel, gated by a permission.

`FeatureRegistry` filters those sets by the live feature flags. The app shell and the Home screen only ever talk to the registry, so adding a feature never touches `app`.

## Feature flags

Each flag in the `feature_flags` table has `enabled` and `minAppVersion`. A feature shows only when its flag is enabled **and** the installed app's versionCode is at least `minAppVersion`, so a feature can ship in a new release while older installs keep hiding it. Flag keys live in `FeatureKeys`.

Home uses `FeatureRegistry.ALWAYS_ON` so it can never be switched off.

The Home screen is data-driven: rows in `home_sections` say which blocks appear, in what order, with what options. The owner rearranges Home from the admin panel without an app update.

## Adding a feature

1. Copy `android/feature/template` to `android/feature/<name>`.
2. Rename the package, route and flag key. Add the key to `FeatureKeys` and a row to `feature_flags` (start it disabled).
3. Implement `CustomerFeature` (and a `HomeSectionRenderer` or `AdminFeature` if needed) and bind it `@IntoSet` in a Hilt module.
4. Write a ViewModel test with the fakes in `core:testing`.
5. Turn the flag on (with a `minAppVersion` if older installs shouldn't see it).

## Language

All user-facing text is bilingual (`LocalizedText(bn, en)`). `LocalAppLanguage` switches instantly, without restarting the activity. Numbers and times show in Bengali digits when Bengali is selected.

## Design

Navy `#14213D`, orange `#F26B1D`, gold `#F8C64A`, off-white background. Content sits on white `BrandCard`s with a hairline border and 16dp corners. Wallpaper-based dynamic colour is off on purpose so the brand stays consistent.
