import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawCalendarEighteenYearTopTypeLogic
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawImportLogic

// Check host lotto 293: tipo dominante per diciottennio civile.
fun main() {
    fun record(type: String, date: String) =
        GoogleHealthRawImportLogic.Record(type = type, date = date, values = emptyMap())
    val dates = listOf("2033-12-31", "2034-01-01", "2034-01-02")
    val build = GoogleHealthRawImportLogic.Build(
        records = listOf(
            record("steps", "2033-12-31"),
            record("steps", "2033-12-31"),
            record("distance_km", "2033-12-31"),
            record("sleep", "2034-01-01"),
            record("sleep", "2034-01-01"),
            record("sleep", "2034-01-02"),
            record("weight", "2034-01-05"),
            record("weight", "2034-01-05"),
        ),
        truncated = false,
    )
    val blocks = GoogleHealthRawCalendarEighteenYearTopTypeLogic.calendarEighteenYearTopTypeBlocks(build, dates)
    check(blocks.size == 2) { "blocchi=$blocks" }
    check(blocks[0].period == "2016-2033" && blocks[0].days == 1 && blocks[0].topType == "steps" && blocks[0].topTypeRecords == 2 && blocks[0].totalRecords == 3) { "blocco0=$blocks" }
    check(blocks[1].period == "2034-2051" && blocks[1].days == 2 && blocks[1].topType == "sleep" && blocks[1].topTypeRecords == 3 && blocks[1].totalRecords == 3) { "blocco1=$blocks" }
    check(GoogleHealthRawCalendarEighteenYearTopTypeLogic.calendarEighteenYearTopTypeBlocks(GoogleHealthRawImportLogic.Build(emptyList(), false), dates).isEmpty()) { "vuoto dichiarato" }
    check(GoogleHealthRawCalendarEighteenYearTopTypeLogic.calendarEighteenYearTopTypeText(build, emptyList()) == null) { "date vuote" }
    println("GoogleHealthRawCalendarEighteenYearTopTypeCheck OK: 2016-2033 steps 2/3, 2034-2051 sleep 3/3")
}
