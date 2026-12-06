package com.limaenaccion.core.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.limaenaccion.core.data.local.dao.ColaEnvioDao
import com.limaenaccion.core.data.local.dao.ContactoDao
import com.limaenaccion.core.data.local.dao.ReporteDao
import com.limaenaccion.core.data.local.dao.UsuarioDao
import com.limaenaccion.core.data.local.entities.ColaEnvioEntity
import com.limaenaccion.core.data.local.entities.ContactoEntity
import com.limaenaccion.core.data.local.entities.ReporteEntity
import com.limaenaccion.core.data.local.entities.UsuarioEntity
import com.limaenaccion.feature_auth.data.model.Usuario

@Database(
    entities = [
        ReporteEntity::class,
        ContactoEntity::class,
        UsuarioEntity::class,
        Usuario::class,
        ColaEnvioEntity::class
    ],
    version = 8,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {

    abstract fun reporteDao(): ReporteDao
    abstract fun contactoDao(): ContactoDao
    abstract fun usuarioDao(): UsuarioDao
    abstract fun colaEnvioDao(): ColaEnvioDao

    companion object {
        /** v7: correo opcional del contacto de auxilio (aviso SOS por email). Conserva los datos existentes. */
        val MIGRATION_6_7 = object : Migration(6, 7) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE contacto_auxilio ADD COLUMN correo TEXT NOT NULL DEFAULT ''")
            }
        }

        /** v8: tabla cola_envio para persistir reportes creados sin red y reenviarlos automáticamente. */
        val MIGRATION_7_8 = object : Migration(7, 8) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `cola_envio` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `reporteId` TEXT NOT NULL,
                        `operacion` TEXT NOT NULL,
                        `datosJson` TEXT NOT NULL,
                        `fotoLocalUri` TEXT,
                        `intentos` INTEGER NOT NULL,
                        `ultimoIntentoEn` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
            }
        }

        @Volatile
        private var INSTANCE: AppDatabase? = null

        fun getInstance(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "lima_en_accion_database"
                )
                    .addMigrations(MIGRATION_6_7, MIGRATION_7_8)
                    // Solo para versiones sin migración definida (anteriores a la 6)
                    .fallbackToDestructiveMigration()
                    .build()
                INSTANCE = instance
                instance
            }
        }
    }
}
