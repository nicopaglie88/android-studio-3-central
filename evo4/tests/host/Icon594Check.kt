import java.io.File

/**
 * Lotto 594 — icona launcher scelta da Nicola (master Krea): il manifest
 * punta alle icone, l'adaptive icon usa lo sfondo scuro pieno e il
 * foreground generato dal master, e le PNG legacy/foreground esistono
 * a tutte le densita' con le dimensioni attese (foreground 108dp con
 * artwork in zona sicura, legacy 48dp). Lettura dei file reali.
 */
private fun pngSize(f: File): Pair<Int, Int> {
    val b = f.readBytes()
    check(b.size > 24) { "${f.path}: PNG troppo corto" }
    fun be(off: Int) = ((b[off].toInt() and 0xFF) shl 24) or ((b[off + 1].toInt() and 0xFF) shl 16) or
        ((b[off + 2].toInt() and 0xFF) shl 8) or (b[off + 3].toInt() and 0xFF)
    return be(16) to be(20)
}

fun main() {
    val res = "app/src/main/res"
    val manifest = File("app/src/main/AndroidManifest.xml").readText()
    check(manifest.contains("android:icon=\"@mipmap/ic_launcher\"")) { "manifest senza android:icon" }
    check(manifest.contains("android:roundIcon=\"@mipmap/ic_launcher_round\"")) { "manifest senza roundIcon" }
    check(manifest.contains("android:label=\"EVO 4.0\"")) { "nome app cambiato" }

    val colors = File("$res/values/ic_launcher_colors.xml").readText()
    check(colors.contains("name=\"ic_launcher_background\">#0B0E13<")) { "sfondo adaptive non #0B0E13" }

    listOf("ic_launcher.xml", "ic_launcher_round.xml").forEach { name ->
        val xml = File("$res/mipmap-anydpi-v26/$name").readText()
        check(xml.contains("<adaptive-icon")) { "$name: non adaptive" }
        check(xml.contains("@color/ic_launcher_background")) { "$name: sfondo non collegato" }
        check(xml.contains("@mipmap/ic_launcher_foreground")) { "$name: foreground non collegato" }
    }

    val dens = mapOf("mdpi" to 1.0, "hdpi" to 1.5, "xhdpi" to 2.0, "xxhdpi" to 3.0, "xxxhdpi" to 4.0)
    dens.forEach { (name, f) ->
        val dir = File("$res/mipmap-$name")
        val fg = pngSize(File(dir, "ic_launcher_foreground.png"))
        check(fg.first == (108 * f).toInt() && fg.second == fg.first) { "$name foreground ${fg.first} != ${(108 * f).toInt()}" }
        val leg = pngSize(File(dir, "ic_launcher.png"))
        check(leg.first == (48 * f).toInt() && leg.second == leg.first) { "$name legacy ${leg.first} != ${(48 * f).toInt()}" }
        val rnd = pngSize(File(dir, "ic_launcher_round.png"))
        check(rnd == leg) { "$name round != legacy" }
    }
    println("Icon594Check OK")
}
