-- EVO 4.0 — Archivio grezzi Google Health (passo 241, SCHELETRO).
--
-- Tabella di atterraggio del fetcher server (Edge Function
-- google-health-fetcher): un record per punto grezzo scaricato dalla
-- Google Health API v4, payload JSONB tale e quale. Le elaborazioni
-- EVO (parsing/mapping lato app) leggono da qui e restano ricalcolabili;
-- nessun totale aggregato Google viene mai scritto come dato EVO.
--
-- APPLICATA E VERIFICATA il 2026-12-21 (passo 242) sul progetto
-- evoluzione-database (ref vpbifqqenekvhgbdeaow) via Management API:
-- tabella presente con le 6 colonne previste, UNIQUE (data_type,
-- point_key), RLS attiva, 0 policy, 0 righe. Il fetcher resta non
-- deployato: finche' deploy e segreti mancano non archivia nulla e lo
-- dichiara, non finge una sincronizzazione.

create table if not exists public.google_health_raw (
    id bigint generated always as identity primary key,
    data_type text not null,
    point_key text not null,
    -- Payload grezzo integrale, mai modificato dopo l'inserimento
    -- (un re-download dello stesso punto aggiorna solo fetched_at).
    payload jsonb not null,
    fetched_at timestamptz not null default now(),
    created_at timestamptz not null default now(),
    unique (data_type, point_key)
);

comment on table public.google_health_raw is
    'Punti grezzi Google Health API v4 archiviati dal fetcher server EVO 4.0; elaborazioni EVO separate e ricalcolabili.';

-- RLS attiva senza policy pubbliche: solo la service role (Edge
-- Function lato server) legge/scrive; i client anon/authenticated non
-- vedono i grezzi. Le letture elaborate per l'app passeranno dalle
-- tabelle EVO esistenti, non da questa.
alter table public.google_health_raw enable row level security;
