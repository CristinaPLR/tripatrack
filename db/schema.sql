-- TripaTrack database schema (PostgreSQL / Supabase)
-- Run this file first, then db/seed.sql.

create table dishes (
  id bigint generated always as identity,
  name text not null,
  constraint dishes_name_key unique (name),
  constraint dishes_pkey primary key (id)
);

create table ingredients (
  id bigint generated always as identity,
  name text not null,
  is_classified boolean default false not null,
  serving_note text,
  source text,
  constraint ingredients_name_key unique (name),
  constraint ingredients_pkey primary key (id)
);

create table fodmap_groups (
  id bigint generated always as identity,
  name text not null,
  constraint fodmap_groups_name_key unique (name),
  constraint fodmap_groups_pkey primary key (id)
);

create table dish_ingredients (
  dish_id bigint not null,
  ingredient_id bigint not null,
  constraint dish_ingredients_pkey primary key (dish_id, ingredient_id)
);

create table ingredient_groups (
  ingredient_id bigint not null,
  group_id bigint not null,
  constraint ingredient_groups_pkey primary key (ingredient_id, group_id)
);

create table symptom_types (
  id bigint generated always as identity,
  code text not null,
  name_es text not null,
  is_red_flag boolean default false not null,
  constraint symptom_types_code_key unique (code),
  constraint symptom_types_pkey primary key (id)
);

create table users (
  id bigint generated always as identity,
  email text not null,
  password_hash text not null,
  created_at timestamp with time zone default now() not null,
  constraint users_email_key unique (email),
  constraint users_pkey primary key (id)
);

create table sessions (
  token text not null,
  user_id bigint not null,
  created_at timestamp with time zone default now() not null,
  expires_at timestamp with time zone not null,
  constraint sessions_pkey primary key (token)
);

create table meal_logs (
  id bigint generated always as identity,
  user_id bigint not null,
  dish_id bigint not null,
  eaten_at timestamp with time zone not null,
  notes text,
  constraint meal_logs_pkey primary key (id)
);

create table meal_ingredients (
  meal_id bigint not null,
  ingredient_id bigint not null,
  constraint meal_ingredients_pkey primary key (meal_id, ingredient_id)
);

create table symptom_logs (
  id bigint generated always as identity,
  user_id bigint not null,
  symptom_type_id bigint not null,
  severity smallint not null,
  started_at timestamp with time zone not null,
  notes text,
  constraint symptom_logs_pkey primary key (id),
  constraint symptom_logs_severity_check check (severity >= 1 and severity <= 5)
);

-- Foreign keys
alter table dish_ingredients add constraint dish_ingredients_dish_id_fkey foreign key (dish_id) references dishes(id) on delete cascade;
alter table dish_ingredients add constraint dish_ingredients_ingredient_id_fkey foreign key (ingredient_id) references ingredients(id);
alter table ingredient_groups add constraint ingredient_groups_group_id_fkey foreign key (group_id) references fodmap_groups(id);
alter table ingredient_groups add constraint ingredient_groups_ingredient_id_fkey foreign key (ingredient_id) references ingredients(id) on delete cascade;
alter table meal_ingredients add constraint meal_ingredients_ingredient_id_fkey foreign key (ingredient_id) references ingredients(id);
alter table meal_ingredients add constraint meal_ingredients_meal_id_fkey foreign key (meal_id) references meal_logs(id) on delete cascade;
alter table meal_logs add constraint meal_logs_dish_id_fkey foreign key (dish_id) references dishes(id);
alter table meal_logs add constraint meal_logs_user_id_fkey foreign key (user_id) references users(id) on delete cascade;
alter table sessions add constraint sessions_user_id_fkey foreign key (user_id) references users(id) on delete cascade;
alter table symptom_logs add constraint symptom_logs_symptom_type_id_fkey foreign key (symptom_type_id) references symptom_types(id);
alter table symptom_logs add constraint symptom_logs_user_id_fkey foreign key (user_id) references users(id) on delete cascade;
