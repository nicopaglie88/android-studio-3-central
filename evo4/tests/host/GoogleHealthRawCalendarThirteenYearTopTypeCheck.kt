import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawCalendarThirteenYearTopTypeLogic
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawImportLogic

// Check host lotto 291: tipo dominante per tredicennio civile.
fun main() {
    fun record(type: String, date: String) =
        GoogleHealthRawImportLogic.Record(type = type, date = date, values = emptyMap())
    val dates = listOf("2027-12-31", "2028-01-01", "2028-01-02")
    val build = GoogleHealthRawImportLogic.Build(
        records = listOf(
            record("steps", "2027-12-31"),
            record("steps", "2027-12-31"),
            record("distance_km", "2027-12-31"),
            record("sleep", "2028-01-01"),
            record("sleep", "2028-01-01"),
            record("sleep", "2028-01-02"),
            record("weight", "2028-01-05"),
            record("weight", "2028-01-05"),
        ),
        truncated = false,
    )
    val blocks = GoogleHealthRawCalendarThirteenYearTopTypeLogic.calendarThirteenYearTopTypeBlocks(build, dates)
    check(blocks.size == 2) { "blocchi=$blocks" }
    check(blocks[0].period == "2015-2027" && blocks[0].days == 1 && blocks[0].topType == "steps" && blocks[0].topTypeRecords == 2 && blocks[0].totalRecords == 3) { "blocco0=$blocks" }
    check(blocks[1].period == "2028-2040" && blocks[1].days == 2 && blocks[1].topType == "sleep" && blocks[1].topTypeRecords == 3 && blocks[1].totalRecords == 3) { "blocco1=$blocks" }
    check(GoogleHealthRawCalendarThirteenYearTopTypeLogic.calendarThirteenYearTopTypeBlocks(GoogleHealthRawImportLogic.Build(emptyList(), false), dates).isEmpty()) { "vuoto dichiarato" }
    check(GoogleHealthRawCalendarThirteenYearTopTypeLogic.calendarThirteenYearTopTypeText(build, emptyList()) == null) { "date vuote" }
    println("GoogleHealthRawCalendarThirteenYearTopTypeCheck OK: 2015-2027 steps 2/3, 2028-2040 sleep 3/3")
}
