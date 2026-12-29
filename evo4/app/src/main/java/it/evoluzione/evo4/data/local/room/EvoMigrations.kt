package it.evoluzione.evo4.data.local.room

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

/**
 * Migrazioni Room EVO 4.0 (lotto 845, E78 — prima migrazione del
 * progetto: il DB sul telefono di Nicola e' v1 e senza migrazione
 * registrata Room non puo' aprirlo a schema cambiato).
 *
 * 1 → 2: colonne presunte della seduta (risultato E78 salvato alla
 * chiusura). Solo ADD COLUMN nullable: nessun dato esistente toccato,
 * nessuna tabella ricreata.
 *
 * 2 → 3 (lotto 889, scheda n. 9): flag singolo-manubrio su esercizi di
 * scheda e di seduta. Solo ADD COLUMN con DEFAULT 0 (= flag spento,
 * comportamento precedente): nessun dato esistente cambia significato.
 */
object EvoMigrations {
    val MIGRATION_1_2: Migration = object : Migration(1, 2) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL(
                "ALTER TABLE ${EvoRoomSchema.TABLE_SESSIONS} ADD COLUMN presunteKcal REAL",
            )
            db.execSQL(
                "ALTER TABLE ${EvoRoomSchema.TABLE_SESSIONS} ADD COLUMN presunteTesto TEXT",
            )
        }
    }

    /**
     * 4 → 5 (lotto 918, E102): tabella tombstone pasti. Solo CREATE
     * TABLE nuova: nessun dato esistente toccato.
     */
    val MIGRATION_4_5: Migration = object : Migration(4, 5) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL(
                "CREATE TABLE IF NOT EXISTS ${EvoRoomSchema.TABLE_DELETED_MEALS} " +
                    "(backendId TEXT NOT NULL PRIMARY KEY, externalRequestId TEXT, deletedAt TEXT NOT NULL)",
            )
        }
    }

    val MIGRATION_3_4: Migration = object : Migration(3, 4) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL(
                "ALTER TABLE ${EvoRoomSchema.TABLE_MEALS} ADD COLUMN createdAt TEXT",
            )
        }
    }

    val MIGRATION_2_3: Migration = object : Migration(2, 3) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL(
                "ALTER TABLE ${EvoRoomSchema.TABLE_PLAN_EXERCISES} ADD COLUMN singleDumbbell INTEGER NOT NULL DEFAULT 0",
            )
            db.execSQL(
                "ALTER TABLE ${EvoRoomSchema.TABLE_SESSION_EXERCISES} ADD COLUMN singleDumbbell INTEGER NOT NULL DEFAULT 0",
            )
        }
    }
}
