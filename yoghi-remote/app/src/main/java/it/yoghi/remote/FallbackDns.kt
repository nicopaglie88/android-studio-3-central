package it.yoghi.remote

import okhttp3.Dns
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.net.InetAddress
import java.net.URLEncoder
import java.net.UnknownHostException
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

/**
 * Remote 3.50 (SPEC-350 punto A): DNS di riserva per i canali
 * OkHttp (WebSocket del canale diretto e scarico degli APK).
 *
 * Caso: DNS lato app caduto in serie (finestra vc46, 2027-01-02;
 * fragilita' nota dell'S25) — canale e scarichi fermi finche' il
 * DNS di sistema non torna, anche con la rete sana.
 *
 * Comportamento: prima si prova SEMPRE [Dns.SYSTEM] — la via
 * ordinaria non cambia di una virgola. Solo se il sistema lancia
 * [UnknownHostException] si risolve via DNS-over-HTTPS in
 * formato dns-json (Cloudflare): il client DoH raggiunge
 * l'endpoint per IP letterali noti del resolver (1.1.1.1 /
 * 1.0.0.1), quindi non dipende dal DNS guasto che sta
 * aggirando. I risultati di riserva sono in cache per hostname
 * (TTL 10 minuti, in memoria, condivisa nel processo). Al PRIMO
 * uso della riserva per un hostname parte l'evento «DNS di
 * sistema fallito per <host>: risolto via riserva» verso il
 * sink passato al costruttore (una volta per hostname per
 * processo). Se anche la riserva fallisce si rilancia
 * l'eccezione originale: mai peggio di oggi.
 *
 * NON applicato a RelayClient/HttpURLConnection (dichiarato in
 * SPEC-350): i suoi poll ritentano da soli a ogni ciclo ed e'
 * la via di riserva, non la principale.
 */
class FallbackDns(private val eventSink: ((String) -> Unit)? = null) : Dns {

    override fun lookup(hostname: String): List<InetAddress> {
        val original: UnknownHostException = try {
            return Dns.SYSTEM.lookup(hostname)
        } catch (e: UnknownHostException) {
            e
        }
        // Il DNS di sistema ha fallito: si prova la riserva.
        val now = System.currentTimeMillis()
        val hit = cache[hostname]
        if (hit != null && now - hit.atMs <= CACHE_TTL_MS) {
            announce(hostname)
            return hit.addresses
        }
        val resolved = try {
            dohLookup(hostname)
        } catch (t: Throwable) {
            null
        }
        if (resolved.isNullOrEmpty()) throw original
        cache[hostname] = Cached(resolved, now)
        announce(hostname)
        return resolved
    }

    private fun announce(hostname: String) {
        if (announced.add(hostname)) {
            try {
                eventSink?.invoke(
                    "DNS di sistema fallito per $hostname: risolto via riserva"
                )
            } catch (t: Throwable) {
                // il sink non deve mai far cadere la risoluzione
            }
        }
    }

    private fun dohLookup(hostname: String): List<InetAddress> {
        val a = dohQuery(hostname, "A", 1)
        if (a.isNotEmpty()) return a
        return dohQuery(hostname, "AAAA", 28)
    }

    private fun dohQuery(hostname: String, type: String, wantType: Int): List<InetAddress> {
        val url = "https://cloudflare-dns.com/dns-query?name=" +
            URLEncoder.encode(hostname, "UTF-8") + "&type=" + type
        val req = Request.Builder()
            .url(url)
            .header("Accept", "application/dns-json")
            .build()
        dohClient.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) return emptyList()
            val body = resp.body?.string() ?: return emptyList()
            val answers = JSONObject(body).optJSONArray("Answer") ?: return emptyList()
            val out = mutableListOf<InetAddress>()
            for (i in 0 until answers.length()) {
                val a = answers.optJSONObject(i) ?: continue
                // Le eventuali risposte CNAME (tipo 5) si saltano:
                // gli indirizzi veri arrivano come record A/AAAA
                // nella stessa risposta.
                if (a.optInt("type") != wantType) continue
                val data = a.optString("data")
                if (data.isNotEmpty()) {
                    try {
                        out.add(InetAddress.getByName(data))
                    } catch (t: Throwable) {
                        // indirizzo non leggibile: si salta
                    }
                }
            }
            return out
        }
    }

    private data class Cached(val addresses: List<InetAddress>, val atMs: Long)

    companion object {
        private const val CACHE_TTL_MS = 600_000L

        // Cache e annunci sono di PROCESSO (Remote 3.50): le
        // istanze sono due (canale diretto e scarico) ma la
        // riserva e' una sola — un hostname risolto dallo
        // scarico vale anche per il canale, e l'evento scatta
        // una volta per hostname in tutto il processo.
        private val cache = ConcurrentHashMap<String, Cached>()
        private val announced = ConcurrentHashMap.newKeySet<String>()

        // Client DoH condiviso: il nome dell'endpoint si
        // risolve via IP letterali del resolver, mai dal DNS
        // di sistema — e' il guasto che si sta aggirando.
        // L'endpoint contattato e' solo cloudflare-dns.com.
        private val dohClient: OkHttpClient by lazy {
            val bootstrap = object : Dns {
                override fun lookup(hostname: String): List<InetAddress> =
                    if (hostname == "cloudflare-dns.com") {
                        listOf(
                            InetAddress.getByName("1.1.1.1"),
                            InetAddress.getByName("1.0.0.1")
                        )
                    } else {
                        Dns.SYSTEM.lookup(hostname)
                    }
            }
            OkHttpClient.Builder()
                .dns(bootstrap)
                .connectTimeout(5, TimeUnit.SECONDS)
                .readTimeout(5, TimeUnit.SECONDS)
                .build()
        }
    }
}
