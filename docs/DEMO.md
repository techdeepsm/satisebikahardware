# Demo login (for showing the admin app to other shops)

The admin app has a demo login that can open every tool, filled with a month of sample
shop data. Nothing it does reaches the real shop or the customer app.

## How it is kept apart

- The database has a full copy of the shop's tables and functions in the `demo` schema
  (helpers in `demo_private`). It is made from the live `public` definitions by
  `supabase/migrations/20261220150000_demo_space.sql`.
- The demo login is an admin only in `demo.admins`, never in `public.admins`, so it has no
  rights at all over the real shop's data.
- When someone signs in, the app asks the real shop first. If they aren't an admin there,
  it asks the demo space; if they are an admin there, every request from then on carries
  `Accept-Profile: demo` / `Content-Profile: demo`, and photos go to the `demo-media` bucket.
- The customer app and the real owners only ever read `public`, so they never see demo data.
- Anonymous visitors have no rights in the demo schema.

## Making the demo login

1. Supabase dashboard → Authentication → Users → Add user → Create new user.
   (To change the password later, delete that user and make it again; the demo is set up afresh.)
2. Email: `u.demo@login.satisebika.invalid`, a password of your choice, and tick
   **Auto Confirm User**.
3. In the admin app, sign in with the username `demo` and that password.

Creating that user makes it Owner of the demo space and fills in the sample data.

## Resetting

In the admin app, signed in as `demo`: More → Demo login → Reset demo data. Everything in
the demo space is cleared and a fresh month of sample data is filled in (sales end at the
current time). The real shop is not touched.

## Keeping the copy in step

The copy matches `public` as it was when the migration ran. When a later migration changes a
public table or function the admin app uses, apply the same change to `demo`
(`demo_private.map_sql()` turns `public.`/`private.` into `demo.`/`demo_private.`), or the
demo login may see an error on that screen.

## Things that still use the real shop

- The admin app's colours, shop name and which tools are switched on come from the real
  shop's settings, so changing those in the demo shows in the demo's settings screens only.
- A staff join code made in the demo can't be used to make a login.
