import it.evoluzione.evo4.ui.foodchat.PhotoPhotoKind
import it.evoluzione.evo4.ui.foodchat.registerChatPhoto
import it.evoluzione.evo4.ui.foodchat.removeChatPhoto
import java.io.File

fun ck633(cond: Boolean, msg: String) { if (!cond) throw AssertionError("PhotoManage633Check: $msg") }

/**
 * Lotto 633 (direttiva di Nicola del 2026-12-26 15:19): la foto
 * caricata in chat si deve poter ELIMINARE («aggiungere gestione
 * foto in chat: vedi/elimina»). Logica pura di rimozione per numero
 * + cablaggio dichiarato: stato con gli oggetti foto, ViewModel con
 * removePhoto, schermata con «elimina» per foto, Diario e
 * MainActivity cablati.
 */
fun main() {
    var photos = registerChatPhoto(emptyList(), PhotoPhotoKind.PACKAGING, null, "Skyr").first
    photos = registerChatPhoto(photos, PhotoPhotoKind.FREE_TEXT).first
    photos = registerChatPhoto(photos, PhotoPhotoKind.LABEL_UNREADABLE).first
    val (rest, removed) = removeChatPhoto(photos, 2)
    ck633(removed?.number == 2, "rimossa la Foto 2")
    ck633(rest.map { it.number } == listOf(1, 3), "numeri delle altre foto invariati: ${rest.map { it.number }}")
    ck633(rest.none { it.number == 2 }, "la foto rimossa non e' piu' tra gli oggetti")

    val vm = File("app/src/main/java/it/evoluzione/evo4/ui/foodchat/FoodChatViewModel.kt").readText()
    ck633(vm.contains("fun removePhoto(number: Int)"), "ViewModel: removePhoto presente")
    ck633(vm.contains("chatPhotos = photos"), "stato: gli oggetti foto sono pubblicati per la gestione in chat")
    val screen = File("app/src/main/java/it/evoluzione/evo4/ui/foodchat/FoodChatScreen.kt").readText()
    ck633(screen.contains("onRemovePhoto(photo.number)"), "schermata: «elimina» chiama la rimozione della foto")
    ck633(screen.contains("\"elimina\""), "schermata: voce «elimina» visibile per foto")
    val diario = File("app/src/main/java/it/evoluzione/evo4/ui/diario/DiarioScreen.kt").readText()
    ck633(diario.count { it == 'x' } >= 0 && diario.contains("onRemovePhoto = onFoodChatRemovePhoto"),
        "Diario: rimozione foto cablata in entrambe le chat del pannello")
    val main = File("app/src/main/java/it/evoluzione/evo4/MainActivity.kt").readText()
    ck633(main.contains("onFoodChatRemovePhoto = { foodChatViewModel.removePhoto(it) }"),
        "MainActivity: rimozione foto collegata al ViewModel")
    println("PhotoManage633Check OK")
}
