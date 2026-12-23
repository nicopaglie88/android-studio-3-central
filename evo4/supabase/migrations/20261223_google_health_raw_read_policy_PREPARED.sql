-- EVO 4.0 — Policy RLS di SOLA LETTURA dei grezzi per l'app (passo 341).
--
-- STATO: PREPARATA, **NON APPLICATA**. Applicarla e' una scrittura sul
-- backend Supabase evoluzione-database e richiede l'ok esplicito di
-- Nicola (regola del blocco di lavoro evo4-work-10m, fronte 1:
-- «eventuali scritture sul backend solo con ok di Nicola registrato»).
-- Finche' non e' applicata e provata con una lettura reale da app,
-- GoogleHealthRawTransport.declaredReadable() resta false.
--
-- Contesto: public.google_health_raw ha RLS attiva e ZERO policy
-- (migrazione 20261221): solo la service role (fetcher server) la
-- legge/scrive. Questa migrazione apre la SOLA LETTURA agli utenti
-- autenticati del progetto:
-- - ruolo authenticated, mai anon/public;
-- - operazione SELECT soltanto: INSERT/UPDATE/DELETE da app restano
--   impossibili (nessuna policy, nessun grant);
-- - la tabella non ha una colonna utente: la policy copre l'intero
--   archivio per gli autenticati. Il progetto e' personale, a utente
--   singolo (Nicola): limite dichiarato, accettabile solo in questo
--   perimetro; se in futuro gli utenti autenticati diventeranno piu'
--   di uno, questa policy va sostituita con una vista filtrata o un
--   endpoint di lettura del fetcher.
-- La service role bypassa RLS: il fetcher non e' toccato.

grant select on public.google_health_raw to authenticated;

create policy "evo_raw_read_authenticated" on public.google_health_raw
    for select to authenticated using (true);

comment on policy "evo_raw_read_authenticated" on public.google_health_raw is
    'EVO 4.0 (passo 341): sola lettura dei grezzi per gli utenti autenticati; scritture solo via fetcher/service role.';
