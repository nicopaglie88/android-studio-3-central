package it.yoghi.remote

import android.app.KeyguardManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import android.os.PowerManager

/**
 * Lettura dello stato fisico del telefono per i comandi Remote 3.0
 * (status2, wake, unlock_attempt) e per la politica di carica.
 * Solo letture di sistema: nessun dato personale, nessun PIN.
 */
object DeviceStatus {

    /** Schermata di blocco attiva (PIN/segno/password o semplice swipe). */
    fun isKeyguardLocked(ctx: Context): Boolean =
        try {
            ctx.getSystemService(KeyguardManager::class.java).isKeyguardLocked
        } catch (t: Throwable) {
            false
        }

    /** Il blocco e' protetto da PIN/segno/password o biometria. */
    fun isKeyguardSecure(ctx: Context): Boolean =
        try {
            ctx.getSystemService(KeyguardManager::class.java).isDeviceSecure
        } catch (t: Throwable) {
            false
        }

    /** Schermo acceso e interattivo. */
    fun isScreenOn(ctx: Context): Boolean =
        try {
            ctx.getSystemService(PowerManager::class.java).isInteractive
        } catch (t: Throwable) {
            false
        }

    private fun batteryIntent(ctx: Context): Intent? =
        ctx.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))

    /** Telefono collegato a una fonte di alimentazione (USB/AC/wireless). */
    fun isCharging(ctx: Context): Boolean {
        val intent = batteryIntent(ctx) ?: return false
        val status = intent.getIntExtra(BatteryManager.EXTRA_STATUS, -1)
        if (status == BatteryManager.BATTERY_STATUS_CHARGING ||
            status == BatteryManager.BATTERY_STATUS_FULL
        ) return true
        return intent.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) != 0
    }

    /** Percentuale batteria 0-100, o -1 se non leggibile. */
    fun batteryPercent(ctx: Context): Int {
        val intent = batteryIntent(ctx) ?: return -1
        val level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
        val scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, -1)
        return if (level >= 0 && scale > 0) level * 100 / scale else -1
    }
}
