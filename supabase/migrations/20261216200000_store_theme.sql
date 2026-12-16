-- Colour preset chosen by the owner in Store settings. Presets keep text contrast safe;
-- the app maps each id to a full light and dark colour scheme.
alter table public.store_settings
  add column theme text not null default 'classic'
  check (theme in ('classic', 'forest', 'maroon', 'ocean'));
