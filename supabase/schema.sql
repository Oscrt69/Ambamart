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

create or replace function public.is_member() returns boolean
language sql stable security definer set search_path = '' as $$
  select exists (select 1 from public.profiles where id = auth.uid() and role = 'MEMBER');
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

-- Store owner (or admin) closes an order. A failed order refunds Fake Money and takes back its points.
create or replace function public.set_order_status(order_id text, new_status text) returns void
language plpgsql security definer set search_path = '' as $$
declare
  o public.orders;
begin
  select * into o from public.orders where id = order_id for update;
  if not found or not (public.owns_store(o.store_id) or public.is_admin()) then
    raise exception 'Pesanan tidak ditemukan.';
  end if;
  if new_status not in ('SELESAI', 'DIBATALKAN') then
    raise exception 'Status pesanan tidak valid.';
  end if;
  if o.status in ('SELESAI', 'DIBATALKAN') then
    raise exception 'Pesanan ini sudah selesai atau gagal.';
  end if;

  update public.orders set status = new_status where id = order_id;
  if new_status = 'DIBATALKAN' then
    update public.profiles
    set fake_money_balance = fake_money_balance + case when o.payment_method = 'FAKE_MONEY' then o.total_amount else 0 end,
        points = greatest(points - o.points_earned, 0)
    where id = o.user_id;
  end if;
end;
$$;

-- ----------------------------------------------------
-- STORE OWNERS: created by admin together with their store (members can no longer apply)
-- ----------------------------------------------------
drop function if exists public.approve_store_owner_application(text);
do $$
begin
  -- The old application flow is gone; drop its table only while it holds no data
  if to_regclass('public.owner_applications') is not null and not exists (select 1 from public.owner_applications) then
    drop table public.owner_applications;
  end if;
end $$;

-- Confirmed email/password login for "<username>@ambamart.app" (internal: not callable from the app)
create or replace function public.create_login_user(
  username text, password text, phone text, contact_email text, avatar_key text default 'avatar_1'
) returns uuid
language plpgsql security definer set search_path = '' as $$
declare
  new_id uuid := gen_random_uuid();
  login_email text := lower(username) || '@ambamart.app';
begin
  insert into auth.users (
    instance_id, id, aud, role, email, encrypted_password, email_confirmed_at,
    raw_app_meta_data, raw_user_meta_data, created_at, updated_at,
    confirmation_token, recovery_token, email_change_token_new, email_change
  ) values (
    '00000000-0000-0000-0000-000000000000', new_id, 'authenticated', 'authenticated',
    login_email, extensions.crypt(password, extensions.gen_salt('bf')), now(),
    '{"provider":"email","providers":["email"]}',
    jsonb_build_object('username', username, 'phone', phone, 'contact_email', contact_email, 'avatar_key', avatar_key),
    now(), now(), '', '', '', ''
  );
  insert into auth.identities (id, user_id, provider_id, identity_data, provider, last_sign_in_at, created_at, updated_at)
  values (
    gen_random_uuid(), new_id, new_id::text,
    jsonb_build_object('sub', new_id::text, 'email', login_email, 'email_verified', true),
    'email', now(), now(), now()
  );
  return new_id;
end;
$$;

create or replace function public.admin_create_store_owner(
  owner_username text, owner_password text, owner_phone text, owner_email text,
  store_name text, store_address text, store_phone text, store_hours text,
  store_lat double precision, store_lng double precision
) returns text
language plpgsql security definer set search_path = '' as $$
declare
  new_uid uuid;
  new_store_id text := 'store_' || substr(md5(random()::text), 1, 6);
begin
  if not public.is_admin() then
    raise exception 'Hanya admin yang dapat menambah owner.';
  end if;
  if owner_username is null or owner_username !~ '^[A-Za-z0-9_.]{3,30}$' then
    raise exception 'Username 3-30 karakter, hanya huruf, angka, titik, dan garis bawah.';
  end if;
  if length(coalesce(owner_password, '')) < 6 then
    raise exception 'Password minimal 6 karakter.';
  end if;
  if coalesce(trim(store_name), '') = '' or coalesce(trim(store_address), '') = '' then
    raise exception 'Nama dan alamat toko wajib diisi.';
  end if;
  if store_lat is null or store_lng is null or store_lat not between -90 and 90 or store_lng not between -180 and 180 then
    raise exception 'Titik lokasi toko tidak valid.';
  end if;
  if exists (select 1 from public.profiles p where lower(p.username) = lower(owner_username))
     or exists (select 1 from auth.users u where u.email = lower(owner_username) || '@ambamart.app') then
    raise exception 'Username sudah terdaftar. Gunakan username lain.';
  end if;

  new_uid := public.create_login_user(
    owner_username, owner_password, coalesce(trim(owner_phone), ''),
    coalesce(nullif(trim(owner_email), ''), lower(owner_username) || '@ambamart.com')
  );
  insert into public.stores (id, name, address, phone, owner_user_id, rating, opening_hours, latitude, longitude)
  values (
    new_store_id, trim(store_name), trim(store_address), coalesce(trim(store_phone), ''), new_uid::text, 5.0,
    coalesce(nullif(trim(store_hours), ''), '07.00 - 22.00'), store_lat, store_lng
  );
  update public.profiles
  set role = 'STORE_OWNER', member_type = 'BIASA', points = 0, fake_money_balance = 0, associated_store_id = new_store_id
  where id = new_uid;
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
revoke all on public.stores, public.profiles, public.products, public.orders,
  public.tier_configs, public.tokopay_config, public.tokopay_secrets from anon, authenticated;

grant select on public.stores, public.products, public.tier_configs, public.tokopay_config to anon, authenticated;
grant select on public.profiles, public.orders, public.tokopay_secrets to authenticated;
grant update (email, phone, member_type, points, fake_money_balance, avatar_key, photo_path) on public.profiles to authenticated;
grant insert, update, delete on public.products to authenticated;
-- Order status only changes through set_order_status()
grant insert on public.orders to authenticated;
grant insert, update on public.tier_configs, public.tokopay_config, public.tokopay_secrets to authenticated;

-- Supabase lets every role execute new functions: keep the internal ones closed, open the RPCs to signed-in users only
revoke execute on function public.create_login_user(text, text, text, text, text) from public, anon, authenticated;
revoke execute on function public.admin_create_store_owner(text, text, text, text, text, text, text, text, double precision, double precision) from public, anon;
revoke execute on function public.set_order_status(text, text) from public, anon;
grant execute on function public.admin_create_store_owner(text, text, text, text, text, text, text, text, double precision, double precision) to authenticated;
grant execute on function public.set_order_status(text, text) to authenticated;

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
-- Only buyers (members) shop; a new order always starts active
create policy "member creates own active orders" on public.orders for insert to authenticated
  with check (user_id = auth.uid() and public.is_member() and status in ('SIAP_DIAMBIL', 'DALAM_PENGANTARAN'));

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
-- STORAGE: public "images" (products, avatars). Files go under "<auth uid>/..."
-- ----------------------------------------------------
insert into storage.buckets (id, name, public) values ('images', 'images', true)
on conflict (id) do nothing;
-- The app uploads JPEGs of at most 800 px; refuse anything else so the bucket cannot be used as free file hosting
update storage.buckets set file_size_limit = 2097152, allowed_mime_types = array['image/jpeg', 'image/png', 'image/webp']
where id = 'images';

drop policy if exists "ambamart images read" on storage.objects;
drop policy if exists "ambamart images read own folder" on storage.objects;
drop policy if exists "ambamart images write own folder" on storage.objects;
drop policy if exists "ambamart images update own folder" on storage.objects;
drop policy if exists "ambamart images delete own folder" on storage.objects;
drop policy if exists "ambamart ktp read own or admin" on storage.objects;
drop policy if exists "ambamart ktp write own folder" on storage.objects;
drop policy if exists "ambamart ktp update own folder" on storage.objects;

-- Files are served by their public URL; listing is limited to one's own folder (needed for upload upserts)
create policy "ambamart images read own folder" on storage.objects for select to authenticated
  using (bucket_id = 'images' and (storage.foldername(name))[1] = auth.uid()::text);
create policy "ambamart images write own folder" on storage.objects for insert to authenticated
  with check (bucket_id = 'images' and (storage.foldername(name))[1] = auth.uid()::text);
create policy "ambamart images update own folder" on storage.objects for update to authenticated
  using (bucket_id = 'images' and (storage.foldername(name))[1] = auth.uid()::text);
create policy "ambamart images delete own folder" on storage.objects for delete to authenticated
  using (bucket_id = 'images' and (storage.foldername(name))[1] = auth.uid()::text);
-- The old "ktp" bucket (KTP photos of applications) has no policies anymore, so the app can no longer reach it

-- ----------------------------------------------------
-- SEED DATA
-- ----------------------------------------------------
-- Placed ~60 m from real Indomaret stores around ITS Surabaya (OpenStreetMap); keep in sync with defaultStores in AmbamartRepository.kt
insert into public.stores (id, name, address, phone, rating, opening_hours, latitude, longitude) values
  ('store_sudirman',   'Ambamart Rusdi',  'Dekat Indomaret Jl. Raya Mulyosari, Kalisari, Mulyorejo, Surabaya',  '031-5990101', 4.9, '24 Jam',        -7.2675699, 112.7968152),
  ('store_diponegoro', 'Ambamart Nasir',  'Dekat Indomaret Jl. Kaliwaron, Mojo, Gubeng, Surabaya',             '031-5990102', 4.8, '07.00 - 22.00', -7.2635066, 112.7724564),
  ('store_merdeka',    'Ambamart Rizman', 'Dekat Indomaret Jl. Karang Menjangan, Airlangga, Gubeng, Surabaya', '031-5990103', 4.7, '06.00 - 23.00', -7.2739317, 112.7625105)
on conflict (id) do nothing;

-- Keep in sync with defaultProducts in AmbamartRepository.kt (offline fallback)
insert into public.products (id, store_id, name, category, price, original_price, stock, description, is_promo, dummy_emoji) values
  ('prod_01', 'store_sudirman',   'Air Mineral Kemasan 600ml',        'MAKANAN_MINUMAN', 4500,    5000,    120, 'Air mineral pegunungan segar berkualitas tinggi.',                    true,  '💧'),
  ('prod_02', 'store_sudirman',   'Frozen Nugget Ayam 500g',          'MAKANAN_MINUMAN', 35000,   42000,   45,  'Nugget ayam renyah dan gurih, praktis untuk digoreng.',               false, '🍗'),
  ('prod_03', 'store_diponegoro', 'Susu Kental Manis Putih 370g',     'MAKANAN_MINUMAN', 15500,   17000,   80,  'Susu kental manis lezat untuk campuran minuman dan kue.',             true,  '🥛'),
  ('prod_04', 'store_merdeka',    'Smartphone Kentang RAM 4GB',       'ELEKTRONIK',      1250000, 1499000, 15,  'Smartphone ekonomis untuk kebutuhan harian dan sosmed.',              false, '📱'),
  ('prod_05', 'store_sudirman',   'Laptop Basing Core i3 Gen 11',     'ELEKTRONIK',      4899000, 5500000, 8,   'Laptop andal untuk kuliah, kerja kantoran, dan multimedia ringan.', true,  '💻'),
  ('prod_06', 'store_sudirman',   'Roti Tawar Gandum 400g',           'MAKANAN_MINUMAN', 16500,   null,    30,  'Roti tawar gandum lembut untuk sarapan sehat.',                       false, '🍞'),
  ('prod_07', 'store_sudirman',   'Kopi Susu Gula Aren 250ml',        'MAKANAN_MINUMAN', 9900,    12000,   60,  'Kopi susu siap minum dengan manis gula aren.',                        true,  '☕'),
  ('prod_08', 'store_sudirman',   'Kabel Data USB Type-C 1m',         'ELEKTRONIK',      29000,   null,    40,  'Kabel data dan pengisian cepat untuk perangkat USB Type-C.',          false, '🔌'),
  ('prod_09', 'store_sudirman',   'Sabun Cuci Piring Jeruk 780ml',    'KEBUTUHAN_RUMAH', 14500,   16000,   50,  'Ampuh mengangkat lemak dengan wangi jeruk segar.',                    true,  '🧽'),
  ('prod_10', 'store_sudirman',   'Shampo Anti Ketombe 170ml',        'PERAWATAN_DIRI',  23500,   null,    35,  'Membersihkan ketombe dan menyegarkan kulit kepala.',                  false, '🧴'),
  ('prod_11', 'store_sudirman',   'Pulpen Gel Hitam (Isi 3)',         'LAINNYA',         12000,   null,    80,  'Pulpen gel tinta hitam yang lancar untuk menulis.',                   false, '🖊️'),
  ('prod_12', 'store_diponegoro', 'Mi Instan Goreng (Isi 5)',         'MAKANAN_MINUMAN', 15000,   16500,   100, 'Mi goreng instan favorit, praktis untuk stok di rumah.',              true,  '🍜'),
  ('prod_13', 'store_diponegoro', 'Teh Melati Kotak 200ml',           'MAKANAN_MINUMAN', 4000,    null,    90,  'Teh melati manis dalam kemasan kotak.',                               false, '🧃'),
  ('prod_14', 'store_diponegoro', 'Power Bank 10.000 mAh',            'ELEKTRONIK',      149000,  179000,  20,  'Power bank ringkas dengan dua port USB.',                             true,  '🔋'),
  ('prod_15', 'store_diponegoro', 'Deterjen Bubuk 800g',              'KEBUTUHAN_RUMAH', 21000,   null,    40,  'Deterjen bubuk untuk pakaian bersih dan wangi.',                      false, '🧺'),
  ('prod_16', 'store_diponegoro', 'Tisu Wajah 250 Lembar',            'KEBUTUHAN_RUMAH', 12500,   14000,   70,  'Tisu wajah lembut dua lapis.',                                        true,  '🧻'),
  ('prod_17', 'store_diponegoro', 'Pasta Gigi Herbal 190g',           'PERAWATAN_DIRI',  13000,   null,    55,  'Pasta gigi herbal untuk napas segar.',                                false, '🦷'),
  ('prod_18', 'store_diponegoro', 'Buku Tulis 38 Lembar (Isi 10)',    'LAINNYA',         32000,   null,    25,  'Buku tulis bergaris untuk sekolah dan kuliah.',                       false, '📒'),
  ('prod_19', 'store_merdeka',    'Beras Premium 5kg',                'MAKANAN_MINUMAN', 74000,   79000,   30,  'Beras putih pulen kualitas premium.',                                 true,  '🍚'),
  ('prod_20', 'store_merdeka',    'Minyak Goreng 2L',                 'MAKANAN_MINUMAN', 36500,   null,    40,  'Minyak goreng sawit jernih kemasan pouch.',                           false, '🍳'),
  ('prod_21', 'store_merdeka',    'Earphone Bluetooth TWS',           'ELEKTRONIK',      99000,   129000,  25,  'Earphone nirkabel dengan casing pengisi daya.',                       true,  '🎧'),
  ('prod_22', 'store_merdeka',    'Pembersih Lantai Lavender 800ml',  'KEBUTUHAN_RUMAH', 17500,   null,    35,  'Membersihkan lantai dan meninggalkan wangi lavender.',                false, '🧹'),
  ('prod_23', 'store_merdeka',    'Sabun Mandi Cair 450ml',           'PERAWATAN_DIRI',  24900,   27500,   45,  'Sabun mandi cair dengan pelembap.',                                   true,  '🛁'),
  ('prod_24', 'store_merdeka',    'Hand Sanitizer 100ml',             'PERAWATAN_DIRI',  11000,   null,    60,  'Pembersih tangan tanpa bilas, membunuh kuman.',                       false, '🧼'),
  ('prod_25', 'store_merdeka',    'Payung Lipat Polos',               'LAINNYA',         45000,   null,    15,  'Payung lipat ringkas untuk musim hujan.',                             false, '☂️')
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

-- Demo accounts, one per role (password "123", shorter than Supabase's signup minimum, so created directly here).
-- Keep in sync with the quick-login buttons in AuthDialog.kt
do $$
declare
  acc record;
begin
  for acc in select * from (values
    ('admin',        '081299990001', 'admin@ambamart.com',  'avatar_1', 'ADMIN',       null,               'BIASA',    0,   0),
    ('owner_rusdi',  '081299990011', 'rusdi@ambamart.com',  'avatar_1', 'STORE_OWNER', 'store_sudirman',   'BIASA',    0,   0),
    ('owner_nasir',  '081299990012', 'nasir@ambamart.com',  'avatar_3', 'STORE_OWNER', 'store_diponegoro', 'BIASA',    0,   0),
    ('owner_rizman', '081299990013', 'rizman@ambamart.com', 'avatar_1', 'STORE_OWNER', 'store_merdeka',    'BIASA',    0,   0),
    ('member_trial', '081299990003', 'trial@ambamart.com',  'avatar_3', 'MEMBER',      null,               'UJI_COBA', 150, 1000000),
    ('member_biasa', '081299990004', 'biasa@ambamart.com',  'avatar_2', 'MEMBER',      null,               'BIASA',    40,  0)
  ) as t(username, phone, contact_email, avatar_key, role, store_id, member_type, points, fake_money) loop
    if not exists (select 1 from auth.users where email = acc.username || '@ambamart.app') then
      perform public.create_login_user(acc.username, '123', acc.phone, acc.contact_email, acc.avatar_key);
    end if;
    update public.profiles
    set role = acc.role, associated_store_id = acc.store_id, member_type = acc.member_type,
        points = acc.points, fake_money_balance = acc.fake_money
    where username = acc.username;
    if acc.store_id is not null then
      update public.stores set owner_user_id = (select id::text from public.profiles where username = acc.username)
      where id = acc.store_id;
    end if;
  end loop;
end $$;
