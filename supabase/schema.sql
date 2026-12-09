-- Ambamart Supabase schema. Idempotent: safe to run again in the SQL Editor or via psql.
-- Requires: Authentication > Sign In / Providers > Email > "Confirm email" OFF
-- (the app maps usernames to internal emails "<username>@ambamart.app" that cannot receive mail).

-- ----------------------------------------------------
-- STORES (already created earlier; kept here for completeness)
-- ----------------------------------------------------
create table if not exists public.stores (
  id             text primary key,
  name           text not null,
  address        text not null,
  phone          text not null default '',
  owner_user_id  text,
  rating         double precision not null default 4.8,
  opening_hours  text not null default '07.00 - 22.00',
  latitude       double precision not null,
  longitude      double precision not null,
  created_at     timestamptz not null default now()
);
alter table public.stores enable row level security;

-- ----------------------------------------------------
-- PROFILES (one row per auth user, created by trigger)
-- ----------------------------------------------------
create table if not exists public.profiles (
  id                   uuid primary key references auth.users(id) on delete cascade,
  username             text not null,
  email                text not null,
  phone                text not null default '',
  role                 text not null default 'MEMBER' check (role in ('MEMBER', 'STORE_OWNER', 'ADMIN')),
  member_type          text not null default 'UJI_COBA' check (member_type in ('UJI_COBA', 'BIASA')),
  points               integer not null default 20 check (points >= 0),
  fake_money_balance   bigint not null default 750000 check (fake_money_balance >= 0),
  avatar_key           text not null default 'avatar_1',
  photo_path           text,
  associated_store_id  text references public.stores(id) on delete set null,
  created_at           timestamptz not null default now()
);
create unique index if not exists profiles_username_key on public.profiles (lower(username));
alter table public.profiles enable row level security;

create or replace function public.is_admin() returns boolean
language sql stable security definer set search_path = '' as $$
  select exists (select 1 from public.profiles where id = auth.uid() and role = 'ADMIN');
$$;

create or replace function public.owns_store(target_store_id text) returns boolean
language sql stable security definer set search_path = '' as $$
  select exists (select 1 from public.stores where id = target_store_id and owner_user_id = auth.uid()::text);
$$;

-- Role, points etc. never come from user metadata: only username/contact fields do.
create or replace function public.handle_new_user() returns trigger
language plpgsql security definer set search_path = '' as $$
begin
  insert into public.profiles (id, username, email, phone, avatar_key)
  values (
    new.id,
    coalesce(new.raw_user_meta_data ->> 'username', split_part(new.email, '@', 1)),
    coalesce(new.raw_user_meta_data ->> 'contact_email', new.email),
    coalesce(new.raw_user_meta_data ->> 'phone', ''),
    coalesce(new.raw_user_meta_data ->> 'avatar_key', 'avatar_1')
  );
  return new;
end;
$$;
drop trigger if exists on_auth_user_created on auth.users;
create trigger on_auth_user_created after insert on auth.users
  for each row execute function public.handle_new_user();

-- ----------------------------------------------------
-- PRODUCTS
-- ----------------------------------------------------
create table if not exists public.products (
  id              text primary key,
  store_id        text not null references public.stores(id) on delete cascade,
  name            text not null,
  category        text not null check (category in ('MAKANAN_MINUMAN', 'ELEKTRONIK', 'KEBUTUHAN_RUMAH', 'PERAWATAN_DIRI', 'LAINNYA')),
  price           bigint not null check (price >= 0),
  original_price  bigint,
  stock           integer not null default 50 check (stock >= 0),
  description     text not null default '',
  is_promo        boolean not null default false,
  dummy_emoji     text not null default '🛒',
  image_path      text,
  created_at      timestamptz not null default now()
);
alter table public.products enable row level security;

-- ----------------------------------------------------
-- ORDERS (items stored as jsonb, created_at as epoch millis like Order.createdAt)
-- ----------------------------------------------------
create table if not exists public.orders (
  id                 text primary key,
  user_id            uuid not null default auth.uid() references public.profiles(id) on delete cascade,
  username           text not null,
  store_id           text not null references public.stores(id),
  store_name         text not null,
  items              jsonb not null,
  subtotal           bigint not null,
  discount_total     bigint not null,
  delivery_fee       bigint not null,
  total_amount       bigint not null,
  points_earned      integer not null,
  fulfillment_type   text not null check (fulfillment_type in ('AMBIL_DI_TOKO', 'ANTER_KE_RUMAH')),
  delivery_address   text,
  pickup_qr_content  text,
  payment_method     text not null check (payment_method in ('QRIS_TOKOPAY', 'FAKE_MONEY', 'SKIP_PAYMENT')),
  status             text not null check (status in ('MENUNGGU_PEMBAYARAN', 'DIPROSES', 'SIAP_DIAMBIL', 'DALAM_PENGANTARAN', 'SELESAI', 'DIBATALKAN')),
  created_at         bigint not null
);
alter table public.orders enable row level security;

-- ----------------------------------------------------
-- STORE OWNER APPLICATIONS (KTP photo lives in the private "ktp" bucket)
-- ----------------------------------------------------
create table if not exists public.owner_applications (
  id                text primary key,
  user_id           uuid not null default auth.uid() references public.profiles(id) on delete cascade,
  username          text not null,
  full_name         text not null,
  nik               text not null,
  store_name        text not null,
  store_address     text not null,
  store_phone       text not null,
  latitude          double precision not null,
  longitude         double precision not null,
  ktp_path          text,
  submission_date   text not null,
  status            text not null default 'PENDING' check (status in ('PENDING', 'APPROVED', 'REJECTED')),
  rejection_reason  text
);
alter table public.owner_applications enable row level security;

create or replace function public.approve_store_owner_application(application_id text) returns text
language plpgsql security definer set search_path = '' as $$
declare
  app public.owner_applications;
  new_store_id text;
begin
  if not public.is_admin() then
    raise exception 'Hanya admin yang dapat menyetujui pengajuan toko.';
  end if;
  select * into app from public.owner_applications where id = application_id and status = 'PENDING' for update;
  if not found then
    raise exception 'Pengajuan tidak ditemukan atau sudah diproses.';
  end if;

  new_store_id := 'store_' || substr(md5(random()::text), 1, 6);
  insert into public.stores (id, name, address, phone, owner_user_id, rating, latitude, longitude)
  values (new_store_id, app.store_name, app.store_address, app.store_phone, app.user_id::text, 5.0, app.latitude, app.longitude);
  update public.owner_applications set status = 'APPROVED' where id = application_id;
  update public.profiles set role = 'STORE_OWNER', associated_store_id = new_store_id where id = app.user_id;
  return new_store_id;
end;
$$;

-- ----------------------------------------------------
-- ADMIN CONFIG: tier discounts, Tokopay (public part + admin-only secrets)
-- ----------------------------------------------------
create table if not exists public.tier_configs (
  tier                            text primary key check (tier in ('BRONZE', 'SILVER', 'GOLD', 'DIAMOND')),
  food_beverage_discount_percent  double precision not null default 0,
  electronics_discount_percent    double precision not null default 0,
  household_discount_percent      double precision not null default 0,
  personal_care_discount_percent  double precision not null default 0,
  other_discount_percent          double precision not null default 0,
  benefit_description             text not null default ''
);
alter table public.tier_configs enable row level security;

create table if not exists public.tokopay_config (
  id                      integer primary key default 1 check (id = 1),
  merchant_id             text not null,
  is_sandbox              boolean not null default true,
  qr_code_payload_prefix  text not null
);
alter table public.tokopay_config enable row level security;

create table if not exists public.tokopay_secrets (
  id          integer primary key default 1 check (id = 1),
  api_key     text not null,
  secret_key  text not null
);
alter table public.tokopay_secrets enable row level security;

-- ----------------------------------------------------
-- PRIVILEGES (Supabase grants everything to anon/authenticated by default: start from zero)
-- ----------------------------------------------------
revoke all on public.stores, public.profiles, public.products, public.orders, public.owner_applications,
  public.tier_configs, public.tokopay_config, public.tokopay_secrets from anon, authenticated;

grant select on public.stores, public.products, public.tier_configs, public.tokopay_config to anon, authenticated;
grant select on public.profiles, public.orders, public.owner_applications, public.tokopay_secrets to authenticated;
grant update (email, phone, member_type, points, fake_money_balance, avatar_key, photo_path) on public.profiles to authenticated;
grant insert, update, delete on public.products to authenticated;
grant insert on public.orders to authenticated;
grant update (status) on public.orders to authenticated;
grant insert, delete on public.owner_applications to authenticated;
grant update (status, rejection_reason) on public.owner_applications to authenticated;
grant insert, update on public.tier_configs, public.tokopay_config, public.tokopay_secrets to authenticated;

revoke execute on function public.approve_store_owner_application(text) from public, anon;
grant execute on function public.approve_store_owner_application(text) to authenticated;

-- ----------------------------------------------------
-- ROW LEVEL SECURITY POLICIES
-- ----------------------------------------------------
do $$
declare p record;
begin
  -- Drop our policies so this file can be re-run after edits
  for p in select policyname, tablename from pg_policies where schemaname = 'public' loop
    execute format('drop policy %I on public.%I', p.policyname, p.tablename);
  end loop;
end $$;

create policy "stores readable by everyone" on public.stores for select to anon, authenticated using (true);

create policy "own profile or admin" on public.profiles for select to authenticated
  using (id = auth.uid() or public.is_admin());
create policy "update own profile" on public.profiles for update to authenticated
  using (id = auth.uid()) with check (id = auth.uid());

create policy "products readable by everyone" on public.products for select to anon, authenticated using (true);
create policy "owner or admin inserts products" on public.products for insert to authenticated
  with check (public.owns_store(store_id) or public.is_admin());
create policy "owner or admin updates products" on public.products for update to authenticated
  using (public.owns_store(store_id) or public.is_admin())
  with check (public.owns_store(store_id) or public.is_admin());
create policy "owner or admin deletes products" on public.products for delete to authenticated
  using (public.owns_store(store_id) or public.is_admin());

create policy "buyer, store owner or admin reads orders" on public.orders for select to authenticated
  using (user_id = auth.uid() or public.owns_store(store_id) or public.is_admin());
create policy "buyer creates own orders" on public.orders for insert to authenticated
  with check (user_id = auth.uid());
create policy "buyer, store owner or admin updates order status" on public.orders for update to authenticated
  using (user_id = auth.uid() or public.owns_store(store_id) or public.is_admin());

create policy "own application or admin" on public.owner_applications for select to authenticated
  using (user_id = auth.uid() or public.is_admin());
create policy "submit own pending application" on public.owner_applications for insert to authenticated
  with check (user_id = auth.uid() and status = 'PENDING');
create policy "replace own application" on public.owner_applications for delete to authenticated
  using (user_id = auth.uid());
create policy "admin reviews applications" on public.owner_applications for update to authenticated
  using (public.is_admin()) with check (public.is_admin());

create policy "tiers readable by everyone" on public.tier_configs for select to anon, authenticated using (true);
create policy "admin inserts tiers" on public.tier_configs for insert to authenticated with check (public.is_admin());
create policy "admin updates tiers" on public.tier_configs for update to authenticated using (public.is_admin());

create policy "tokopay readable by everyone" on public.tokopay_config for select to anon, authenticated using (true);
create policy "admin inserts tokopay" on public.tokopay_config for insert to authenticated with check (public.is_admin());
create policy "admin updates tokopay" on public.tokopay_config for update to authenticated using (public.is_admin());

create policy "admin reads tokopay secrets" on public.tokopay_secrets for select to authenticated using (public.is_admin());
create policy "admin inserts tokopay secrets" on public.tokopay_secrets for insert to authenticated with check (public.is_admin());
create policy "admin updates tokopay secrets" on public.tokopay_secrets for update to authenticated using (public.is_admin());

-- ----------------------------------------------------
-- STORAGE: public "images" (products, avatars), private "ktp". Files go under "<auth uid>/..."
-- ----------------------------------------------------
insert into storage.buckets (id, name, public) values ('images', 'images', true), ('ktp', 'ktp', false)
on conflict (id) do nothing;

drop policy if exists "ambamart images read" on storage.objects;
drop policy if exists "ambamart images write own folder" on storage.objects;
drop policy if exists "ambamart images update own folder" on storage.objects;
drop policy if exists "ambamart images delete own folder" on storage.objects;
drop policy if exists "ambamart ktp read own or admin" on storage.objects;
drop policy if exists "ambamart ktp write own folder" on storage.objects;
drop policy if exists "ambamart ktp update own folder" on storage.objects;

create policy "ambamart images read" on storage.objects for select to anon, authenticated
  using (bucket_id = 'images');
create policy "ambamart images write own folder" on storage.objects for insert to authenticated
  with check (bucket_id = 'images' and (storage.foldername(name))[1] = auth.uid()::text);
create policy "ambamart images update own folder" on storage.objects for update to authenticated
  using (bucket_id = 'images' and (storage.foldername(name))[1] = auth.uid()::text);
create policy "ambamart images delete own folder" on storage.objects for delete to authenticated
  using (bucket_id = 'images' and (storage.foldername(name))[1] = auth.uid()::text);

create policy "ambamart ktp read own or admin" on storage.objects for select to authenticated
  using (bucket_id = 'ktp' and ((storage.foldername(name))[1] = auth.uid()::text or public.is_admin()));
create policy "ambamart ktp write own folder" on storage.objects for insert to authenticated
  with check (bucket_id = 'ktp' and (storage.foldername(name))[1] = auth.uid()::text);
create policy "ambamart ktp update own folder" on storage.objects for update to authenticated
  using (bucket_id = 'ktp' and (storage.foldername(name))[1] = auth.uid()::text);

-- ----------------------------------------------------
-- SEED DATA
-- ----------------------------------------------------
-- Placed ~60 m from real Indomaret stores around ITS Surabaya (OpenStreetMap); keep in sync with defaultStores in AmbamartRepository.kt
insert into public.stores (id, name, address, phone, rating, opening_hours, latitude, longitude) values
  ('store_sudirman',   'Ambamart Rusdi',  'Dekat Indomaret Jl. Raya Mulyosari, Kalisari, Mulyorejo, Surabaya',  '031-5990101', 4.9, '24 Jam',        -7.2675699, 112.7968152),
  ('store_diponegoro', 'Ambamart Nasir',  'Dekat Indomaret Jl. Kaliwaron, Mojo, Gubeng, Surabaya',             '031-5990102', 4.8, '07.00 - 22.00', -7.2635066, 112.7724564),
  ('store_merdeka',    'Ambamart Rizman', 'Dekat Indomaret Jl. Karang Menjangan, Airlangga, Gubeng, Surabaya', '031-5990103', 4.7, '06.00 - 23.00', -7.2739317, 112.7625105)
on conflict (id) do nothing;

insert into public.products (id, store_id, name, category, price, original_price, stock, description, is_promo, dummy_emoji) values
  ('prod_01', 'store_sudirman',   'Air Mineral Kemasan 600ml',    'MAKANAN_MINUMAN', 4500,    5000,    120, 'Air mineral pegunungan segar berkualitas tinggi.',                    true,  '💧'),
  ('prod_02', 'store_sudirman',   'Frozen Nugget Ayam 500g',      'MAKANAN_MINUMAN', 35000,   42000,   45,  'Nugget ayam renyah dan gurih, praktis untuk digoreng.',               false, '🍗'),
  ('prod_03', 'store_diponegoro', 'Susu Kental Manis Putih 370g', 'MAKANAN_MINUMAN', 15500,   17000,   80,  'Susu kental manis lezat untuk campuran minuman dan kue.',             true,  '🥛'),
  ('prod_04', 'store_merdeka',    'Smartphone Kentang RAM 4GB',   'ELEKTRONIK',      1250000, 1499000, 15,  'Smartphone ekonomis untuk kebutuhan harian dan sosmed.',              false, '📱'),
  ('prod_05', 'store_sudirman',   'Laptop Basing Core i3 Gen 11', 'ELEKTRONIK',      4899000, 5500000, 8,   'Laptop andal untuk kuliah, kerja kantoran, dan multimedia ringan.', true,  '💻')
on conflict (id) do nothing;

insert into public.tier_configs values
  ('BRONZE',  5,  0,  0,  0,  0,  'Diskon 5% Produk Makanan & Minuman'),
  ('SILVER',  8,  0,  0,  0,  0,  'Diskon 8% Produk Makanan & Minuman'),
  ('GOLD',    10, 10, 0,  0,  0,  'Diskon 10% Produk Makanan & Minuman + Elektronik'),
  ('DIAMOND', 10, 10, 10, 10, 10, 'Diskon 10% Semua Produk')
on conflict (tier) do nothing;

insert into public.tokopay_config values (1, 'AMBA-TOKOPAY-2026', true, '00020101021226580016ID.CO.TOKOPAY.WWW')
on conflict (id) do nothing;
insert into public.tokopay_secrets values (1, 'tokopay_live_api_8849bf10ac', 'tokopay_sec_41029193beacde')
on conflict (id) do nothing;

-- Demo accounts (password "123", shorter than Supabase's signup minimum, so created directly here)
do $$
declare
  acc record;
  new_id uuid;
begin
  for acc in select * from (values
    ('admin',        '081299990001', 'admin@ambamart.com', 'avatar_1'),
    ('member_trial', '081299990003', 'trial@ambamart.com', 'avatar_3')
  ) as t(username, phone, contact_email, avatar_key) loop
    if not exists (select 1 from auth.users where email = acc.username || '@ambamart.app') then
      new_id := gen_random_uuid();
      insert into auth.users (
        instance_id, id, aud, role, email, encrypted_password, email_confirmed_at,
        raw_app_meta_data, raw_user_meta_data, created_at, updated_at,
        confirmation_token, recovery_token, email_change_token_new, email_change
      ) values (
        '00000000-0000-0000-0000-000000000000', new_id, 'authenticated', 'authenticated',
        acc.username || '@ambamart.app', extensions.crypt('123', extensions.gen_salt('bf')), now(),
        '{"provider":"email","providers":["email"]}',
        jsonb_build_object('username', acc.username, 'phone', acc.phone, 'contact_email', acc.contact_email, 'avatar_key', acc.avatar_key),
        now(), now(), '', '', '', ''
      );
      insert into auth.identities (id, user_id, provider_id, identity_data, provider, last_sign_in_at, created_at, updated_at)
      values (
        gen_random_uuid(), new_id, new_id::text,
        jsonb_build_object('sub', new_id::text, 'email', acc.username || '@ambamart.app', 'email_verified', true),
        'email', now(), now(), now()
      );
    end if;
  end loop;

  update public.profiles set role = 'ADMIN', member_type = 'BIASA', points = 0, fake_money_balance = 10000000
  where username = 'admin';
  update public.profiles set member_type = 'UJI_COBA', points = 150, fake_money_balance = 1000000
  where username = 'member_trial';
end $$;
