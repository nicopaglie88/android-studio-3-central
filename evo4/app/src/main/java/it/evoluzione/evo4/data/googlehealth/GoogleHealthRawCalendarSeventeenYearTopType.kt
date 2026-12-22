package it.evoluzione.evo4.data.googlehealth

// EVO 4.0 passo 293: tipo dominante per diciassettennio civile (Google Health raw, lotto 293).
object GoogleHealthRawCalendarSeventeenYearTopTypeLogic {

    data class Block(
        val period: String,
        val days: Int,
        val topType: String,
        val topTypeRecords: Int,
        val totalRecords: Int,
    )

    fun calendarSeventeenYearTopTypeText(build: GoogleHealthRawImportLogic.Build?, windowDates: List<String>): String? {
        val blocks = calendarSeventeenYearTopTypeBlocks(build, windowDates)
        if (blocks.isEmpty()) return null
        return "diciassettennio civile: " + blocks.joinToString(" · ") {
            "${it.period} ${it.topType} ${it.topTypeRecords}/${it.totalRecords} · ${it.days} giorni"
        }
    }

    fun calendarSeventeenYearTopTypeBlocks(build: GoogleHealthRawImportLogic.Build?, windowDates: List<String>): List<Block> {
        if (build == null || windowDates.isEmpty()) return emptyList()
        val inWindow = windowDates.toSet()
        val byPeriod = sortedMapOf<String, MutableList<GoogleHealthRawImportLogic.Record>>()
        val daysByPeriod = sortedMapOf<String, MutableSet<String>>()
        for (record in build.records) {
            val date = record.date ?: continue
            if (date !in inWindow) continue
            val period = seventeenYearPeriod(date) ?: continue
            byPeriod.getOrPut(period) { mutableListOf() }.add(record)
            daysByPeriod.getOrPut(period) { mutableSetOf() }.add(date)
        }
        return byPeriod.map { (period, records) ->
            val counts = records.groupingBy { it.type }.eachCount()
            val top = counts.entries.sortedWith(compareByDescending<Map.Entry<String, Int>> { it.value }.thenBy { it.key }).first()
            Block(period, daysByPeriod[period]?.size ?: 0, top.key, top.value, records.size)
        }
    }

    private fun seventeenYearPeriod(date: String): String? {
        val p = GoogleHealthRawImportLogic.parseDate(date) ?: return null
        val start = (p.year / 17) * 17
        return "$start-${start + 16}"
    }
}
