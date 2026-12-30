-- Macro Wealth Radar: Supabase Schema (Postgres 17)
-- 适用于 gdc0069's Project (izfqqdjrglsqxoikoqqy)
-- 独立 wealth_* 表，与现有 ru_* 橡胶监控表完全隔离

create table if not exists public.wealth_macro_snapshots (
  id bigint generated always as identity primary key,
  snapshot_date date not null,
  created_at timestamptz not null default now(),
  regime text not null,
  regime_label text not null,
  macro_risk_score numeric(5,2) not null check (macro_risk_score between 0 and 100),
  geopolitical_risk_score numeric(5,2) not null check (geopolitical_risk_score between 0 and 100),
  fed_rate_upper numeric(5,2),
  us_10y_yield numeric(5,2),
  cn_10y_yield numeric(5,2),
  cn_lpr_1y numeric(5,2),
  ecb_deposit_rate numeric(5,2),
  boj_policy_rate numeric(5,2),
  usdcny_rate numeric(8,4),
  gold_usd_oz numeric(10,2),
  dxy_index numeric(8,2),
  vix_index numeric(8,2),
  cn_us_spread_bps numeric(8,2),
  country_metrics jsonb not null default '{}'::jsonb,
  executive_summary text not null,
  data_source text not null default 'macro-wealth-radar'
);

create index if not exists idx_wealth_macro_snapshots_date_desc
  on public.wealth_macro_snapshots (snapshot_date desc, created_at desc);

create table if not exists public.wealth_geopolitical_events (
  id bigint generated always as identity primary key,
  event_key text not null unique,
  published_at timestamptz not null default now(),
  region text not null,
  category text not null,
  severity text not null check (severity in ('HIGH', 'MEDIUM', 'LOW')),
  impact_direction text not null check (impact_direction in ('RISK_OFF', 'RISK_ON', 'MIXED', 'INFLATIONARY', 'DEFLATIONARY')),
  title text not null,
  summary text not null,
  asset_implication text not null,
  source_name text not null default 'MacroRadar',
  source_url text,
  created_at timestamptz not null default now()
);

create index if not exists idx_wealth_geo_events_published_desc
  on public.wealth_geopolitical_events (published_at desc);

create table if not exists public.wealth_allocation_plans (
  id bigint generated always as identity primary key,
  plan_date date not null,
  created_at timestamptz not null default now(),
  snapshot_id bigint references public.wealth_macro_snapshots(id) on delete set null,
  capital_cny numeric(14,2) not null default 1000000.00,
  risk_profile text not null default 'DEFENSIVE_CAPITAL_PRESERVATION',
  risk_profile_label text not null default '防守保本型（目标年化3.5%-5.5%，回撤≤3%）',
  expected_annual_return_low numeric(5,2) not null,
  expected_annual_return_high numeric(5,2) not null,
  expected_annual_return_mid numeric(5,2) not null,
  estimated_max_drawdown numeric(5,2) not null,
  liquidity_t1_ratio numeric(5,2) not null,
  sharpe_estimate numeric(5,2),
  portfolio_status text not null default 'ACTIVE',
  allocations jsonb not null,
  execution_rules jsonb not null default '[]'::jsonb,
  rationale text not null,
  is_latest boolean not null default true
);

create index if not exists idx_wealth_plans_latest
  on public.wealth_allocation_plans (is_latest, created_at desc);

create index if not exists idx_wealth_plans_snapshot
  on public.wealth_allocation_plans (snapshot_id);

create table if not exists public.wealth_rebalance_alerts (
  id bigint generated always as identity primary key,
  created_at timestamptz not null default now(),
  plan_id bigint references public.wealth_allocation_plans(id) on delete set null,
  alert_type text not null,
  severity text not null check (severity in ('CRITICAL', 'WARN', 'INFO')),
  title text not null,
  trigger_condition text not null,
  recommended_action text not null,
  status text not null default 'OPEN' check (status in ('OPEN', 'ACKNOWLEDGED', 'RESOLVED'))
);

create index if not exists idx_wealth_alerts_status_created
  on public.wealth_rebalance_alerts (status, created_at desc);

create index if not exists idx_wealth_alerts_plan
  on public.wealth_rebalance_alerts (plan_id);

alter table public.wealth_macro_snapshots enable row level security;
alter table public.wealth_geopolitical_events enable row level security;
alter table public.wealth_allocation_plans enable row level security;
alter table public.wealth_rebalance_alerts enable row level security;

grant usage on schema public to anon, authenticated;
grant select on public.wealth_macro_snapshots to anon, authenticated;
grant select on public.wealth_geopolitical_events to anon, authenticated;
grant select on public.wealth_allocation_plans to anon, authenticated;
grant select on public.wealth_rebalance_alerts to anon, authenticated;

drop policy if exists "public_read_macro_snapshots" on public.wealth_macro_snapshots;
create policy "public_read_macro_snapshots"
  on public.wealth_macro_snapshots for select
  to anon, authenticated
  using (true);

drop policy if exists "public_read_geopolitical_events" on public.wealth_geopolitical_events;
create policy "public_read_geopolitical_events"
  on public.wealth_geopolitical_events for select
  to anon, authenticated
  using (true);

drop policy if exists "public_read_allocation_plans" on public.wealth_allocation_plans;
create policy "public_read_allocation_plans"
  on public.wealth_allocation_plans for select
  to anon, authenticated
  using (true);

drop policy if exists "public_read_rebalance_alerts" on public.wealth_rebalance_alerts;
create policy "public_read_rebalance_alerts"
  on public.wealth_rebalance_alerts for select
  to anon, authenticated
  using (true);
