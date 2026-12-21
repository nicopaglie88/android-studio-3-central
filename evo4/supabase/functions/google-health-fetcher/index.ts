// EVO 4.0 — Fetcher Google Health lato server (SCHELETRO, passo 241).
//
// Canale 1 dell'ARCHITETTURA DATI approvata da Nicola il 2026-12-21:
// webhook Google -> questa Edge Function (Supabase) -> scarica i punti
// GREZZI dalla Google Health API v4 e li archivia tali e quali nella
// tabella public.google_health_raw. Le elaborazioni EVO (parsing e
// mapping, lato app: GoogleHealthPayloadParsing/GoogleHealthMapping)
// restano separate e ricalcolabili dai grezzi, mai dai totali Google.
//
// STATO ONESTO: scheletro NON collaudato. Non e' mai girato su Supabase,
// non ha mai chiamato la Google Health API con un token reale. Per
// accenderlo servono, in ordine:
//  1. migrazione SQL applicata (supabase/migrations/20261221_google_health_raw.sql);
//  2. segreti impostati su Supabase (mai in codice, mai in chat):
//     GOOGLE_HEALTH_CLIENT_ID, GOOGLE_HEALTH_CLIENT_SECRET,
//     GOOGLE_HEALTH_REFRESH_TOKEN (dal consenso OAuth di Nicola,
//     chiesto UNA volta quando il lotto e' pronto — intervento specifico),
//     GOOGLE_HEALTH_WEBHOOK_SECRET (verifica chiamate webhook);
//  3. deploy della funzione e registrazione del webhook lato Google.
// Finche' uno di questi manca, la funzione risponde 503 con il motivo
// dichiarato e non inventa dati.
//
// Endpoint Google Health v4 (verificati il 2026-12-21 sulla
// documentazione ufficiale, stesso piano di GoogleHealthApiPlan.kt):
//   GET https://health.googleapis.com/v4/users/me/dataTypes/{type}/dataPoints
//   con paginazione nextPageToken. Scope readonly Restricted:
//   googlehealth.activity_and_fitness / sleep /
//   health_metrics_and_measurements (modalita' test finche' Google non
//   completa la verifica Restricted-scope).

const GOOGLE_HEALTH_BASE = "https://health.googleapis.com/v4";
const TOKEN_URL = "https://oauth2.googleapis.com/token";

// Stessi 8 tipi di GoogleHealthApiPlan.DATA_TYPES (lato app).
const DATA_TYPES = [
  "steps",
  "distance",
  "floors",
  "sleep",
  "daily-resting-heart-rate",
  "weight",
  "daily-oxygen-saturation",
  "daily-heart-rate-variability",
];

interface FetcherConfig {
  clientId: string;
  clientSecret: string;
  refreshToken: string;
  webhookSecret: string;
  supabaseUrl: string;
  supabaseServiceRoleKey: string;
}

function readConfig(): { config?: FetcherConfig; missing: string[] } {
  const get = (name: string) => Deno.env.get(name) ?? "";
  const config: FetcherConfig = {
    clientId: get("GOOGLE_HEALTH_CLIENT_ID"),
    clientSecret: get("GOOGLE_HEALTH_CLIENT_SECRET"),
    refreshToken: get("GOOGLE_HEALTH_REFRESH_TOKEN"),
    webhookSecret: get("GOOGLE_HEALTH_WEBHOOK_SECRET"),
    supabaseUrl: get("SUPABASE_URL"),
    supabaseServiceRoleKey: get("SUPABASE_SERVICE_ROLE_KEY"),
  };
  const missing: string[] = [];
  if (!config.clientId) missing.push("GOOGLE_HEALTH_CLIENT_ID");
  if (!config.clientSecret) missing.push("GOOGLE_HEALTH_CLIENT_SECRET");
  if (!config.refreshToken) missing.push("GOOGLE_HEALTH_REFRESH_TOKEN");
  if (!config.webhookSecret) missing.push("GOOGLE_HEALTH_WEBHOOK_SECRET");
  if (!config.supabaseUrl) missing.push("SUPABASE_URL");
  if (!config.supabaseServiceRoleKey) missing.push("SUPABASE_SERVICE_ROLE_KEY");
  return missing.length === 0 ? { config, missing } : { missing };
}

/** Scambia il refresh token (consenso OAuth di Nicola) con un access token. */
async function exchangeRefreshToken(config: FetcherConfig): Promise<string> {
  const body = new URLSearchParams({
    client_id: config.clientId,
    client_secret: config.clientSecret,
    refresh_token: config.refreshToken,
    grant_type: "refresh_token",
  });
  const res = await fetch(TOKEN_URL, {
    method: "POST",
    headers: { "Content-Type": "application/x-www-form-urlencoded" },
    body,
  });
  if (!res.ok) {
    throw new Error(`token exchange failed: HTTP ${res.status}`);
  }
  const json = await res.json();
  if (typeof json.access_token !== "string" || json.access_token === "") {
    throw new Error("token exchange failed: access_token assente");
  }
  return json.access_token as string;
}

/**
 * Scarica TUTTE le pagine di punti grezzi per un tipo dato, seguendo
 * nextPageToken fino a esaurimento. Nessun filtro lato server oltre la
 * paginazione: l'attribuzione al giorno (tempo civile) e' elaborazione
 * EVO dai grezzi, non viene delegata agli aggregati Google.
 */
async function listAllDataPoints(
  accessToken: string,
  dataType: string,
): Promise<unknown[]> {
  const points: unknown[] = [];
  let pageToken = "";
  do {
    const url = new URL(
      `${GOOGLE_HEALTH_BASE}/users/me/dataTypes/${dataType}/dataPoints`,
    );
    url.searchParams.set("pageSize", "1000");
    if (pageToken !== "") url.searchParams.set("pageToken", pageToken);
    const res = await fetch(url, {
      headers: { Authorization: `Bearer ${accessToken}` },
    });
    if (!res.ok) {
      throw new Error(`list ${dataType} failed: HTTP ${res.status}`);
    }
    const json = await res.json();
    if (Array.isArray(json.dataPoints)) points.push(...json.dataPoints);
    pageToken = typeof json.nextPageToken === "string"
      ? json.nextPageToken
      : "";
  } while (pageToken !== "");
  return points;
}

/**
 * Archivia un lotto di punti grezzi via PostgREST con la service role
 * (solo lato server). Chiave naturale (data_type, point_key): point_key
 * e' l'id del punto se Google lo fornisce, altrimenti l'hash dichiarato
 * del JSON — mai un id inventato senza dichiararlo (vedi pointKey).
 */
async function archiveRawPoints(
  config: FetcherConfig,
  dataType: string,
  points: unknown[],
  fetchedAtIso: string,
): Promise<number> {
  if (points.length === 0) return 0;
  const rows = points.map((point) => ({
    data_type: dataType,
    point_key: pointKey(point),
    payload: point,
    fetched_at: fetchedAtIso,
  }));
  const res = await fetch(
    `${config.supabaseUrl}/rest/v1/google_health_raw?on_conflict=data_type,point_key`,
    {
      method: "POST",
      headers: {
        apikey: config.supabaseServiceRoleKey,
        Authorization: `Bearer ${config.supabaseServiceRoleKey}`,
        "Content-Type": "application/json",
        Prefer: "resolution=merge-duplicates,return=minimal",
      },
      body: JSON.stringify(rows),
    },
  );
  if (!res.ok) {
    throw new Error(`archive ${dataType} failed: HTTP ${res.status}`);
  }
  return rows.length;
}

/**
 * Chiave del punto grezzo: "id:<id Google>" quando il payload dichiara
 * un id/name, altrimenti "json:<lunghezza>:<primi 64 caratteri>" —
 * chiave dichiarata debole (possibili collisioni tra punti identici
 * senza id): il payload resta comunque archiviato per intero e la
 * deduplicazione vera si fa in fase di elaborazione EVO.
 */
export function pointKey(point: unknown): string {
  if (typeof point === "object" && point !== null) {
    const record = point as Record<string, unknown>;
    for (const field of ["id", "name", "uid"]) {
      const value = record[field];
      if (typeof value === "string" && value !== "") return `id:${value}`;
    }
  }
  const serialized = JSON.stringify(point) ?? "";
  return `json:${serialized.length}:${serialized.slice(0, 64)}`;
}

/** Un giro completo: per ogni tipo, scarica e archivia i grezzi. */
async function runFetchCycle(
  config: FetcherConfig,
): Promise<Record<string, number>> {
  const accessToken = await exchangeRefreshToken(config);
  const fetchedAtIso = new Date().toISOString();
  const archived: Record<string, number> = {};
  for (const dataType of DATA_TYPES) {
    const points = await listAllDataPoints(accessToken, dataType);
    archived[dataType] = await archiveRawPoints(
      config,
      dataType,
      points,
      fetchedAtIso,
    );
  }
  return archived;
}

Deno.serve(async (req: Request): Promise<Response> => {
  const { config, missing } = readConfig();
  if (!config) {
    // Configurazione incompleta: dichiarato, nessun dato inventato.
    return Response.json(
      { ok: false, error: "config_incomplete", missing },
      { status: 503 },
    );
  }

  if (req.method === "GET") {
    // Stato dichiarato della funzione: configurata, mai "sincronizzata"
    // (la sincronizzazione vera si vede dai record in google_health_raw).
    return Response.json({ ok: true, configured: true, dataTypes: DATA_TYPES });
  }

  if (req.method === "POST") {
    // Webhook Google: il segreto condiviso va presentato nell'header
    // dedicato; senza, la chiamata e' rifiutata e nessun fetch parte.
    const presented = req.headers.get("x-evo-webhook-secret") ?? "";
    if (presented !== config.webhookSecret) {
      return Response.json({ ok: false, error: "unauthorized" }, {
        status: 401,
      });
    }
    try {
      const archived = await runFetchCycle(config);
      return Response.json({ ok: true, archived });
    } catch (err) {
      return Response.json(
        { ok: false, error: err instanceof Error ? err.message : "unknown" },
        { status: 502 },
      );
    }
  }

  return Response.json({ ok: false, error: "method_not_allowed" }, {
    status: 405,
  });
});
