import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawCalendarSixteenYearTopTypeLogic
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawImportLogic

// Check host lotto 292: tipo dominante per sedicennio civile.
fun main() {
    fun record(type: String, date: String) =
        GoogleHealthRawImportLogic.Record(type = type, date = date, values = emptyMap())
    val dates = listOf("2031-12-31", "2032-01-01", "2032-01-02")
    val build = GoogleHealthRawImportLogic.Build(
        records = listOf(
            record("steps", "2031-12-31"),
            record("steps", "2031-12-31"),
            record("distance_km", "2031-12-31"),
            record("sleep", "2032-01-01"),
            record("sleep", "2032-01-01"),
            record("sleep", "2032-01-02"),
            record("weight", "2032-01-05"),
            record("weight", "2032-01-05"),
        ),
        truncated = false,
    )
    val blocks = GoogleHealthRawCalendarSixteenYearTopTypeLogic.calendarSixteenYearTopTypeBlocks(build, dates)
    check(blocks.size == 2) { "blocchi=$blocks" }
    check(blocks[0].period == "2016-2031" && blocks[0].days == 1 && blocks[0].topType == "steps" && blocks[0].topTypeRecords == 2 && blocks[0].totalRecords == 3) { "blocco0=$blocks" }
    check(blocks[1].period == "2032-2047" && blocks[1].days == 2 && blocks[1].topType == "sleep" && blocks[1].topTypeRecords == 3 && blocks[1].totalRecords == 3) { "blocco1=$blocks" }
    check(GoogleHealthRawCalendarSixteenYearTopTypeLogic.calendarSixteenYearTopTypeBlocks(GoogleHealthRawImportLogic.Build(emptyList(), false), dates).isEmpty()) { "vuoto dichiarato" }
    check(GoogleHealthRawCalendarSixteenYearTopTypeLogic.calendarSixteenYearTopTypeText(build, emptyList()) == null) { "date vuote" }
    println("GoogleHealthRawCalendarSixteenYearTopTypeCheck OK: 2016-2031 steps 2/3, 2032-2047 sleep 3/3")
}
