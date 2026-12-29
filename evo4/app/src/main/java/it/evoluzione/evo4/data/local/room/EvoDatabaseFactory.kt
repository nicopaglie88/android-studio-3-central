package it.evoluzione.evo4.data.local.room

import android.content.Context
import androidx.room.Room

/**
 * Unica creazione dell'istanza Room dell'app (Room.databaseBuilder sul nome canonico
 * di [EvoRoomSchema]). Il repository riceve i DAO da questa istanza; niente altre
 * istanze del database in giro per l'app.
 */
object EvoDatabaseFactory {
    fun create(context: Context): EvoDatabase =
        Room.databaseBuilder(
            context.applicationContext,
            EvoDatabase::class.java,
            EvoRoomSchema.DATABASE_NAME,
        ).addMigrations(EvoMigrations.MIGRATION_1_2, EvoMigrations.MIGRATION_2_3, EvoMigrations.MIGRATION_3_4, EvoMigrations.MIGRATION_4_5).build()
}
