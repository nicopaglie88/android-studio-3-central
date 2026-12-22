import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawCalendarFifteenYearTopTypeLogic
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawImportLogic

// Check host lotto 292: tipo dominante per quindicennio civile.
fun main() {
    fun record(type: String, date: String) =
        GoogleHealthRawImportLogic.Record(type = type, date = date, values = emptyMap())
    val dates = listOf("2024-12-31", "2025-01-01", "2025-01-02")
    val build = GoogleHealthRawImportLogic.Build(
        records = listOf(
            record("steps", "2024-12-31"),
            record("steps", "2024-12-31"),
            record("distance_km", "2024-12-31"),
            record("sleep", "2025-01-01"),
            record("sleep", "2025-01-01"),
            record("sleep", "2025-01-02"),
            record("weight", "2025-01-05"),
            record("weight", "2025-01-05"),
        ),
        truncated = false,
    )
    val blocks = GoogleHealthRawCalendarFifteenYearTopTypeLogic.calendarFifteenYearTopTypeBlocks(build, dates)
    check(blocks.size == 2) { "blocchi=$blocks" }
    check(blocks[0].period == "2010-2024" && blocks[0].days == 1 && blocks[0].topType == "steps" && blocks[0].topTypeRecords == 2 && blocks[0].totalRecords == 3) { "blocco0=$blocks" }
    check(blocks[1].period == "2025-2039" && blocks[1].days == 2 && blocks[1].topType == "sleep" && blocks[1].topTypeRecords == 3 && blocks[1].totalRecords == 3) { "blocco1=$blocks" }
    check(GoogleHealthRawCalendarFifteenYearTopTypeLogic.calendarFifteenYearTopTypeBlocks(GoogleHealthRawImportLogic.Build(emptyList(), false), dates).isEmpty()) { "vuoto dichiarato" }
    check(GoogleHealthRawCalendarFifteenYearTopTypeLogic.calendarFifteenYearTopTypeText(build, emptyList()) == null) { "date vuote" }
    println("GoogleHealthRawCalendarFifteenYearTopTypeCheck OK: 2010-2024 steps 2/3, 2025-2039 sleep 3/3")
}
