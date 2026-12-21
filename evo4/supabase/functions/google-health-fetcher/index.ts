// EVO 4.0 — Fetcher Google Health lato server (passo 241, corretto passo 242).
//
// Canale 1 dell'ARCHITETTURA DATI approvata da Nicola il 2026-12-21:
// webhook Google -> questa Edge Function (Supabase) -> scarica i punti
// GREZZI dalla Google Health API v4 e li archivia tali e quali nella
// tabella public.google_health_raw. Le elaborazioni EVO (parsing e
// mapping, lato app: GoogleHealthPayloadParsing/GoogleHealthMapping)
// restano separate e ricalcolabili dai grezzi, mai dai totali Google.
//
// CORREZIONE passo 242 (prova sul campo della sonda 3 vie, sera
// 2026-12-21, + documentazione ufficiale Google verificata il
// 2026-12-21 su developers.google.com/health/aggregate-data):
// i tipi "floors" e "total-calories" NON supportano il metodo list
// («List is not supported… supported: rollup, dailyRollup»): si
// scaricano SOLO via POST dataPoints:dailyRollUp (finestre civili di
// 1 giorno, range chiuso-aperto [start, end), paginazione nel body).
// Limiti di range per richiesta: 90 giorni per floors, 14 giorni per
// total-calories. Eccezione dichiarata all'architettura «solo grezzi»:
// per questi due tipi Google non espone punti grezzi via list, quindi
// si archiviano i DailyRollupDataPoint tali e quali (payload integrale,
// data_type distinto), marcati come rollup nell'elaborazione futura.
// "total-calories" resta inoltre NON MAPPATO lato app (nessun codice
// backend EVO verificato, vedi GoogleHealthMapping passo 236): viene
// solo archiviato grezzo, mai trasformato in un dato EVO.
//
// STATO ONESTO (passo 246): funzione DEPLOYATA su Supabase il
// 2026-12-21 (progetto evoluzione-database, slug google-health-fetcher,
// versione 1, ACTIVE, verify_jwt=false perche' il webhook Google non
// porta JWT Supabase: la protezione e' l'header segreto della funzione).
// Non ha ancora mai chiamato la Google Health API con un token reale:
// i segreti non sono impostati, quindi risponde 503 config_incomplete
// con l'elenco dei mancanti e non inventa dati. La migrazione
// google_health_raw E' stata applicata e verificata sul progetto
// evoluzione-database il 2026-12-21 (passo 242, via Management API).
// Per accendere il fetcher restano:
//  1. segreti impostati su Supabase (mai in codice, mai in chat):
//     GOOGLE_HEALTH_CLIENT_ID, GOOGLE_HEALTH_CLIENT_SECRET,
//     GOOGLE_HEALTH_REFRESH_TOKEN (dal consenso OAuth di Nicola,
//     chiesto UNA volta quando il lotto e' pronto — intervento specifico),
//     GOOGLE_HEALTH_WEBHOOK_SECRET (verifica chiamate webhook);
//  2. registrazione del webhook lato Google (dopo i segreti).
// Finche' uno di questi manca, la funzione risponde 503 con il motivo
// dichiarato e non inventa dati.
//
// Endpoint Google Health v4 (verificati il 2026-12-21 sulla
// documentazione ufficiale, stesso piano di GoogleHealthApiPlan.kt):
//   GET  .../v4/users/me/dataTypes/{type}/dataPoints (list, nextPageToken)
//   POST .../v4/users/me/dataTypes/{type}/dataPoints:dailyRollUp
// Scope readonly Restricted: googlehealth.activity_and_fitness / sleep /
// health_metrics_and_measurements (modalita' test finche' Google non
// completa la verifica Restricted-scope).

const GOOGLE_HEALTH_BASE = "https://health.googleapis.com/v4";
const TOKEN_URL = "https://oauth2.googleapis.com/token";

// Tipi scaricabili con il metodo list (7 degli 8 del piano passo 236;
// "floors" e' rollup-only, vedi sotto).
const LIST_DATA_TYPES = [
  "steps",
  "distance",
  "sleep",
  "daily-resting-heart-rate",
  "weight",
  "daily-oxygen-saturation",
  "daily-heart-rate-variability",
];

// Tipi ROLLUP-ONLY: list non supportato da Google. maxRangeDays e' il
// limite di range per singola richiesta dailyRollUp dichiarato da
// Google; lookbackDays e' quanto storico chiede ogni giro di fetch.
const ROLLUP_ONLY_TYPES: Record<string, { maxRangeDays: number }> = {
  "floors": { maxRangeDays: 90 },
  "total-calories": { maxRangeDays: 14 },
};
const ROLLUP_LOOKBACK_DAYS = 90;

// Tipi archiviati ma dichiarati NON mappati lato app (nessun codice
// backend EVO verificato): solo archivio grezzo, nessuna elaborazione.
const NOT_MAPPED_TYPES = ["total-calories"];

const ALL_DATA_TYPES = [...LIST_DATA_TYPES, ...Object.keys(ROLLUP_ONLY_TYPES)];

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
 * Scarica TUTTE le pagine di punti grezzi per un tipo list, seguendo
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

interface CivilDate {
  year: number;
  month: number;
  day: number;
}

/**
 * Data civile odierna nel fuso dell'utente (Europe/Rome): le finestre
 * dailyRollUp sono in tempo civile dell'utente, mai in UTC grezzo.
 */
export function civilTodayInRome(now: Date = new Date()): CivilDate {
  const parts = new Intl.DateTimeFormat("en-CA", {
    timeZone: "Europe/Rome",
    year: "numeric",
    month: "numeric",
    day: "numeric",
  }).formatToParts(now);
  const get = (type: string) =>
    Number(parts.find((p) => p.type === type)?.value ?? "0");
  return { year: get("year"), month: get("month"), day: get("day") };
}

/** Somma giorni di calendario a una data civile (aritmetica su UTC-date). */
export function addCivilDays(date: CivilDate, days: number): CivilDate {
  const d = new Date(Date.UTC(date.year, date.month - 1, date.day + days));
  return {
    year: d.getUTCFullYear(),
    month: d.getUTCMonth() + 1,
    day: d.getUTCDate(),
  };
}

function civilMidnight(date: CivilDate): unknown {
  return {
    date: { year: date.year, month: date.month, day: date.day },
    time: { hours: 0, minutes: 0, seconds: 0, nanos: 0 },
  };
}

/**
 * Scarica i DailyRollupDataPoint di un tipo ROLLUP-ONLY per gli ultimi
 * [lookbackDays] giorni civili, a pezzi di al massimo maxRangeDays per
 * richiesta (limite Google), seguendo nextPageToken nel body fino a
 * esaurimento di ogni pezzo. I punti sono aggregati GIORNALIERI Google
 * (unica forma che Google espone per questi tipi): si archiviano tali
 * e quali, dichiarati rollup, mai presentati come punti grezzi.
 */
async function dailyRollUpDataPoints(
  accessToken: string,
  dataType: string,
  lookbackDays: number = ROLLUP_LOOKBACK_DAYS,
): Promise<unknown[]> {
  const maxRangeDays = ROLLUP_ONLY_TYPES[dataType]?.maxRangeDays ?? 90;
  const today = civilTodayInRome();
  const points: unknown[] = [];
  // Range chiuso-aperto [start, end): end = domani civile (incluso oggi).
  let chunkEnd = addCivilDays(today, 1);
  let remaining = lookbackDays;
  while (remaining > 0) {
    const span = Math.min(maxRangeDays, remaining);
    const chunkStart = addCivilDays(chunkEnd, -span);
    let pageToken = "";
    do {
      const body: Record<string, unknown> = {
        range: {
          start: civilMidnight(chunkStart),
          end: civilMidnight(chunkEnd),
        },
        windowSizeDays: 1,
        pageSize: span,
      };
      if (pageToken !== "") body.pageToken = pageToken;
      const res = await fetch(
        `${GOOGLE_HEALTH_BASE}/users/me/dataTypes/${dataType}/dataPoints:dailyRollUp`,
        {
          method: "POST",
          headers: {
            Authorization: `Bearer ${accessToken}`,
            "Content-Type": "application/json",
          },
          body: JSON.stringify(body),
        },
      );
      if (!res.ok) {
        throw new Error(`dailyRollUp ${dataType} failed: HTTP ${res.status}`);
      }
      const json = await res.json();
      if (Array.isArray(json.rollupDataPoints)) {
        points.push(...json.rollupDataPoints);
      }
      pageToken = typeof json.nextPageToken === "string"
        ? json.nextPageToken
        : "";
    } while (pageToken !== "");
    chunkEnd = chunkStart;
    remaining -= span;
  }
  return points;
}

/**
 * Archivia un lotto di punti via PostgREST con la service role (solo
 * lato server). Chiave naturale (data_type, point_key): point_key e'
 * l'id del punto se Google lo fornisce, altrimenti la chiave dichiarata
 * in pointKey — mai un id inventato senza dichiararlo.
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
 * Chiave del punto archiviato:
 * - "id:<id Google>" quando il payload dichiara un id/name/uid;
 * - "rollup:<data civile ISO>" per i DailyRollupDataPoint, che portano
 *   civilStartTime.date (chiave naturale del giorno aggregato);
 * - altrimenti "json:<lunghezza>:<primi 64 caratteri>" — chiave
 *   dichiarata debole (possibili collisioni tra punti identici senza
 *   id): il payload resta comunque archiviato per intero e la
 *   deduplicazione vera si fa in fase di elaborazione EVO.
 */
export function pointKey(point: unknown): string {
  if (typeof point === "object" && point !== null) {
    const record = point as Record<string, unknown>;
    for (const field of ["id", "name", "uid"]) {
      const value = record[field];
      if (typeof value === "string" && value !== "") return `id:${value}`;
    }
    const civil = record["civilStartTime"] as
      | Record<string, unknown>
      | undefined;
    const date = civil?.["date"] as Record<string, unknown> | undefined;
    if (
      typeof date?.["year"] === "number" &&
      typeof date?.["month"] === "number" &&
      typeof date?.["day"] === "number"
    ) {
      const mm = String(date["month"]).padStart(2, "0");
      const dd = String(date["day"]).padStart(2, "0");
      return `rollup:${date["year"]}-${mm}-${dd}`;
    }
  }
  const serialized = JSON.stringify(point) ?? "";
  return `json:${serialized.length}:${serialized.slice(0, 64)}`;
}

/** Un giro completo: tipi list via list, tipi rollup-only via dailyRollUp. */
async function runFetchCycle(
  config: FetcherConfig,
): Promise<Record<string, number>> {
  const accessToken = await exchangeRefreshToken(config);
  const fetchedAtIso = new Date().toISOString();
  const archived: Record<string, number> = {};
  for (const dataType of LIST_DATA_TYPES) {
    const points = await listAllDataPoints(accessToken, dataType);
    archived[dataType] = await archiveRawPoints(
      config,
      dataType,
      points,
      fetchedAtIso,
    );
  }
  for (const dataType of Object.keys(ROLLUP_ONLY_TYPES)) {
    const points = await dailyRollUpDataPoints(accessToken, dataType);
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
    return Response.json({
      ok: true,
      configured: true,
      dataTypes: ALL_DATA_TYPES,
      listTypes: LIST_DATA_TYPES,
      rollupOnlyTypes: Object.keys(ROLLUP_ONLY_TYPES),
      notMappedTypes: NOT_MAPPED_TYPES,
    });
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
