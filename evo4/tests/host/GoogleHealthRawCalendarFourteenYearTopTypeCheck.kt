import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawCalendarFourteenYearTopTypeLogic
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawImportLogic

// Check host lotto 291: tipo dominante per quattordicennio civile.
fun main() {
    fun record(type: String, date: String) =
        GoogleHealthRawImportLogic.Record(type = type, date = date, values = emptyMap())
    val dates = listOf("2029-12-31", "2030-01-01", "2030-01-02")
    val build = GoogleHealthRawImportLogic.Build(
        records = listOf(
            record("steps", "2029-12-31"),
            record("steps", "2029-12-31"),
            record("distance_km", "2029-12-31"),
            record("sleep", "2030-01-01"),
            record("sleep", "2030-01-01"),
            record("sleep", "2030-01-02"),
            record("weight", "2030-01-05"),
            record("weight", "2030-01-05"),
        ),
        truncated = false,
    )
    val blocks = GoogleHealthRawCalendarFourteenYearTopTypeLogic.calendarFourteenYearTopTypeBlocks(build, dates)
    check(blocks.size == 2) { "blocchi=$blocks" }
    check(blocks[0].period == "2016-2029" && blocks[0].days == 1 && blocks[0].topType == "steps" && blocks[0].topTypeRecords == 2 && blocks[0].totalRecords == 3) { "blocco0=$blocks" }
    check(blocks[1].period == "2030-2043" && blocks[1].days == 2 && blocks[1].topType == "sleep" && blocks[1].topTypeRecords == 3 && blocks[1].totalRecords == 3) { "blocco1=$blocks" }
    check(GoogleHealthRawCalendarFourteenYearTopTypeLogic.calendarFourteenYearTopTypeBlocks(GoogleHealthRawImportLogic.Build(emptyList(), false), dates).isEmpty()) { "vuoto dichiarato" }
    check(GoogleHealthRawCalendarFourteenYearTopTypeLogic.calendarFourteenYearTopTypeText(build, emptyList()) == null) { "date vuote" }
    println("GoogleHealthRawCalendarFourteenYearTopTypeCheck OK: 2016-2029 steps 2/3, 2030-2043 sleep 3/3")
}
