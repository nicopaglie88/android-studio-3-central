import it.evoluzione.evo4.ui.sessioni.SessionServiceLogic
/** Lotto 544: guardia prerequisito FGS health — senza permesso concesso l'avvio si rinvia, mai si tenta. */
fun main() {
    check(!SessionServiceLogic.canStartHealthFgs(emptySet())) { "nessun permesso = avvio vietato" }
    check(!SessionServiceLogic.canStartHealthFgs(setOf("android.permission.FOREGROUND_SERVICE_HEALTH"))) { "solo FGS_HEALTH dichiarato non basta" }
    check(!SessionServiceLogic.canStartHealthFgs(setOf("android.permission.POST_NOTIFICATIONS"))) { "notifiche non sono il prerequisito" }
    check(SessionServiceLogic.canStartHealthFgs(setOf("android.permission.BODY_SENSORS"))) { "BODY_SENSORS basta" }
    check(SessionServiceLogic.canStartHealthFgs(setOf("android.permission.health.READ_HEART_RATE"))) { "HC READ_HEART_RATE basta" }
    check(SessionServiceLogic.canStartHealthFgs(setOf("android.permission.health.READ_STEPS", "altro"))) { "un READ_* qualsiasi basta" }
    check(SessionServiceLogic.healthFgsPrerequisitePermissions().contains("android.permission.BODY_SENSORS")) { "lista prerequisiti dichiarata" }
    check(SessionServiceLogic.fgsPrerequisiteMissingNote().contains("rinviato")) { "nota onesta di rinvio" }
    println("SessionFgsGuard544Check OK")
}
