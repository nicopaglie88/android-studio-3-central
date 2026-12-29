import java.io.File

// Lotto 901: guardia detekt-firma su OggiLineaLogic — buildOggiLinea
// deve restare a parametro unico (OggiLineaInput) e sotto le 60 righe.
private fun check(cond: Boolean, msg: String) { if (!cond) throw AssertionError("FAIL: $msg") }

fun main() {
    val src = File("app/src/main/java/it/evoluzione/evo4/ui/home/OggiLineaLogic.kt").readText()
    check(src.contains("fun buildOggiLinea(input: OggiLineaInput)"), "firma a input unico")
    check(src.contains("data class OggiLineaInput("), "OggiLineaInput presente")
    val start = src.indexOf("fun buildOggiLinea(input: OggiLineaInput)")
    check(start >= 0, "buildOggiLinea trovata")
    val bodyLines = src.substring(start).lines().size
    check(bodyLines < 60, "buildOggiLinea sotto 60 righe (trovate $bodyLines fino a EOF)")
    println("Guardia901 OK")
}
