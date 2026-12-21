-- EVO 4.0 — Archivio grezzi Google Health (passo 241, SCHELETRO).
--
-- Tabella di atterraggio del fetcher server (Edge Function
-- google-health-fetcher): un record per punto grezzo scaricato dalla
-- Google Health API v4, payload JSONB tale e quale. Le elaborazioni
-- EVO (parsing/mapping lato app) leggono da qui e restano ricalcolabili;
-- nessun totale aggregato Google viene mai scritto come dato EVO.
--
-- NON ANCORA APPLICATA: questa migrazione e' uno scheletro da applicare
-- e verificare sul progetto evoluzione-database (ref vpbifqqenekvhgbdeaow)
-- in un lotto dedicato, insieme al deploy della funzione. Finche' non e'
-- applicata, il fetcher non puo' archiviare nulla e lo dichiara (HTTP
-- 502 dall'archiviazione), non finge una sincronizzazione.

create table if not exists public.google_health_raw (
    id bigint generated always as identity primary key,
    data_type text not null,
    point_key text not null,
    payload jsonb not null,
    fetched_at timestamptz not null default now(),
    created_at timestamptz not null default now(),
    unique (data_type, point_key)
);

comment on table public.google_health_raw is
    'Punti grezzi Google Health API v4 archiviati dal fetcher server EVO 4.0; elaborazioni EVO separate e ricalcolabili.';

alter table public.google_health_raw enable row level security;
