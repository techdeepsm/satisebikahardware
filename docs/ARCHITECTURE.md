# Architecture

## Modules

| Module | What it holds |
|---|---|
| `app` | The shop app customers use: Application class, `MainActivity`, the app shell (top bar, bottom bar, NavHost). It includes every `feature:*` module except the admin ones, and names no feature. |
| `admin-app` | The separate Satisebika Admin app (`com.satisebika.hardware.admin`): opens on admin sign-in and includes only the `feature:admin*` modules. Same version, signing key and Supabase settings as `app`. |
| `core:model` | Plain data classes: catalogue, store settings, feature flags, home sections, permissions. |
| `core:common` | Pure Kotlin helpers: store-hours logic, search matching, Indian phone numbers, call/WhatsApp/map links, clock, dispatchers. |
| `core:domain` | Repository interfaces and use cases (store status, active features, home layout, enquiry rules and submit, contact options). |
| `core:data` | Repository implementations over a Room cache, filled from Supabase (REST) by `SupabaseCatalogueSync`. Until the first download the repositories serve the built-in `SeedData`. Also the enquiry outbox (`OutboxEnquiryRepository`, `EnquirySendWorker`). |
| `core:auth` | Admin sign-in with Supabase Auth (`SupabaseAdminAuthRepository`): password sign-in, token renewal, the `admin_whoami` check, and the sign-in kept on the phone encrypted with an Android Keystore key. |
| `core:admindata` | What the admin screens read and change on Supabase, as the signed-in admin: `AdminRestClient` (REST with the admin's token; every reply mapped to `AdminResult`), the enquiries inbox, the dashboard numbers, products and categories (`SupabaseAdminCatalogueRepository`) and photo upload (`AndroidAdminMediaRepository`: shrinks a picked photo to 1280 px and about 200 KB, then stores it in the public `media` bucket). The server's row level security decides what each role may do. |
| `core:ui` | Composables shared by features: product card, photo, stock tag, price, Call/WhatsApp/Enquire buttons and the launcher that opens the dialer, WhatsApp or maps. |
| `core:designsystem` | Theme, colours, Hind Siliguri / Baloo Da 2 fonts, shared components (`BrandCard`, `IconBadge`, `Tag`, `StatusPill`). |
| `core:localisation` | `LocalizedText.resolve()`, `tr(bn, en)`, Bengali digits and time formatting. |
| `core:featureapi` | The contracts every feature implements, the `FeatureRegistry`, and `Routes` (the routes one feature may open in another). |
| `core:analytics` | Event catalogue and tracker interface. |
| `core:commerce-api` | Interfaces only (cart, orders, payments, coupons, reviews, chat) so commerce can be added later without reshaping the app. |
| `core:testing` | Fakes and test rules. |
| `feature:*` | One module per feature. Gradle includes every folder under `feature/` automatically: folders whose name starts with `admin` go into `admin-app`, the rest into `app`, except `feature:template`, an example to copy that is compiled and checked but in neither app. |

Features depend on `core:*` only, never on each other or on `app`.

## Data flow

```
Supabase (Postgres + RLS) --REST--> SupabaseRestClient --> SupabaseCatalogueSync --> Room cache --> Cached*Repository --> ViewModels
```

- Screens only ever read the Room cache, so the app opens instantly and works offline.
- A refresh runs when the app starts, when it returns to the front after 5 minutes, and on pull-to-refresh. A refresh replaces the whole snapshot in one transaction.
- The cache is disposable: a schema change rebuilds it and the next refresh refills it.
- Live updates: every change to a content table bumps `content_version` (one row, sent over Supabase Realtime). While the app is in front, `RealtimeContentChanges` listens on a websocket and `KeepContentFresh` refreshes when the number differs from the snapshot's. So an admin's edit reaches other phones within a few seconds. If the socket drops it reconnects with backoff, and it is closed when the app goes to the background.

### Admin changes

```
Admin screen --> ViewModel --> Admin*Repository (core:admindata) --REST + admin token--> Postgres (RLS, triggers) --> content_version --> every phone refreshes
```

- Admin modules so far: `feature:admin-enquiries` (inbox), `feature:admin-products` (Products tile: list, add, edit, duplicate, archive, photos; Stock tile: change many products' stock at once) `feature:admin-categories` (add, rename, reorder, hide, picture), `feature:admin-banners` (picture, headline, link to a product or category, start and end dates, order) and `feature:admin-notices` (short notices with a colour style and dates).
- `feature:admin-settings` holds two tiles: Store settings (closed today, shop details, logo, weekly hours with split shifts, holidays, starting language, colour preset) and the Owner-only Features screen (switch customer features on or off; features that aren't built yet are not listed). The colour preset (`store_settings.theme`) is applied by `SatisebikaTheme`; the starting language applies until a person picks their own.
- `feature:admin-staff` holds three tiles: Staff (add by email with a role, change role or name, switch off, remove, cancel a waiting invite), Roles (name in both languages and permissions; built-in roles can't be deleted and a role in use can't be deleted) and Activity log (who changed what, with the changed fields).
- Push messages are not built yet. The `push` flag, the `push.send` permission and the module layout leave room to add them later without changing other modules.
- Banners and notices reach customers through two home-screen sections in `feature:home` (`BannerCarouselRenderer`, `NoticeStripRenderer`). Dates are whole days in Indian time (`ContentRules`): a banner set to end on the 20th shows until midnight after the 20th, and the home screen checks the schedule again every minute.
- Products are archived, never deleted, so old enquiries still name them. A save never changes a product's archived state: that has its own button and needs `products.archive`. A database trigger lets someone with only `stock.edit` change stock and nothing else.
- Photos are uploaded as soon as they're picked, so saving a product only sends their addresses.
- Admin screens talk to Supabase directly, not through the Room cache, because what they show must be what the server holds now.
- Every call returns `AdminResult`: `Ok`, or `Failed` with `OFFLINE`, `SIGNED_OUT`, `NOT_ALLOWED` (the server's rules said no; its message comes along), `BAD_FILE` (a photo that couldn't be read) or `SERVER`. Nothing is saved on the phone for later, so a failed change is shown at once.
- The server checks every change: row level security by permission, triggers that limit which columns a role may change (staff with only `stock.edit` can change stock and nothing else), and `audit_log`, which records who changed what.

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

## Admin sign-in and permissions

```
Satisebika Admin app --> admin route --> Supabase Auth (email + password)
                                               --> rpc/admin_whoami --> role permissions --> admin home tiles
```

- Signing in proves who someone is; it gives nothing by itself. A person is an admin only while an active row in `public.admins` points at their account. Their role (`public.roles`) lists permission strings such as `enquiries.view` or `staff.manage`.
- The app checks permissions, never role names: the admin home shows each `AdminFeature` whose `requiredPermission` the role has (and whose flag is on), and every admin screen is wrapped in `AdminGuard.RequirePermission`.
- The server enforces the same permissions with row level security (`private.has_permission(...)`), so a stale or tampered app can show a button but can't change anything it isn't allowed to.
- Owner (every permission, can't be deleted) and Staff (dashboard, products, stock, enquiries) ship as defaults; both are editable. A database rule keeps at least one active admin with `staff.manage`, so the shop can't lock itself out.
- The sign-in is kept on the phone encrypted with a key in the Android Keystore. It is checked with the server each time admin opens, so a removed or deactivated admin is signed out. Tokens renew a minute before they expire.
- The admin route can't be switched off by a flag, so a wrong flag never locks the owner out.

### Adding staff

```
New staff member: admin sign-in screen --> "New staff? Make your login" --> Supabase Auth sign-up --> confirm email
Owner:            Staff screen --> rpc/add_staff(email, name, role)
                    --> confirmed login exists: row in public.admins at once ("added")
                    --> no confirmed login yet: row in public.staff_invites ("waiting")
Database:         auth.users email confirmed --> private.claim_staff_invite() --> admins row, invite deleted
```

- Nobody makes an account for someone else. Each person makes their own login in the app, and the owner adds their email with a role. The two can happen in either order.
- Access starts only once the email is confirmed and a matching invite or admin row exists. A sign-up alone gives nothing.
- The Staff screen stops you changing your own role or switching yourself off, and warns before a change that would leave nobody able to manage staff. The database rule above refuses such a change anyway.
- Roles are edited on the Roles screen. Permissions not listed there yet (`push.send`, `home.edit`) are kept as they are when a role is saved.
- The Activity log reads `audit_log` newest first, 50 entries at a time, and needs `audit.view`.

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
   - For an admin module, name the folder `admin-<name>` so it goes into the admin app (other folders go into the shop app; `template` itself goes into neither), keep only `TemplateAdminFeature`: give it a route under `admin/`, the permission it needs, and wrap every screen in `guard.RequirePermission(...)`. Add a row level security policy using `private.has_permission('<permission>')` for the tables it writes. A brand-new permission string also goes in `Permissions` and into the roles that should have it.
4. Write a ViewModel test with the fakes in `core:testing`.
5. Turn the flag on (with a `minAppVersion` if older installs shouldn't see it).

## Language

All user-facing text is bilingual (`LocalizedText(bn, en)`). `LocalAppLanguage` switches instantly, without restarting the activity. Numbers and times show in Bengali digits when Bengali is selected.

## Design

Navy `#14213D`, orange `#F26B1D`, gold `#F8C64A`, off-white background. Content sits on white `BrandCard`s with a hairline border and 16dp corners. Wallpaper-based dynamic colour is off on purpose so the brand stays consistent.
