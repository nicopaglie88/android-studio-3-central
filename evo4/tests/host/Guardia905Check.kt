import java.io.File

// Lotto 905 (E83): guardia — il marcatore manubrio esiste in SedutaScreen
// in ENTRAMBE le superfici col nome (corrente + «A SEGUIRE»), guidato da
// dumbbellMarkVisible; la regola Curl vive nella sede unica
// defaultSingleDumbbell PRIMA del requisito «manubr».
private fun check(cond: Boolean, msg: String) { if (!cond) throw AssertionError("FAIL: $msg") }

fun main() {
    val base = "app/src/main/java/it/evoluzione/evo4"
    val screen = File("$base/ui/seduta/SedutaScreen.kt").readText()
    val models = File("$base/data/model/WorkoutModels.kt").readText()
    check(screen.contains("private fun DumbbellMark()"), "marcatore DumbbellMark presente")
    check(screen.split("dumbbellMarkVisible(").size - 1 >= 2,
        "marcatore usato in entrambe le superfici (corrente + A SEGUIRE)")
    check(models.indexOf("curl") in 0 until models.indexOf("if (!n.contains(\"manubr\"))"),
        "regola Curl valutata prima del requisito manubr")
    check(models.contains("n.contains(\"curl\") && n.contains(\"panca inclinata\")"),
        "regola Curl su panca inclinata presente in sede unica")
    println("Guardia905 OK")
}
