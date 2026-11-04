package com.example.myapplication.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        ProduitEntity::class,
        VenteEntity::class,
        VenteDetailEntity::class,
        SettingsEntity::class,
        CatalogProduitEntity::class

    ],
    version = 4,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun produitDao(): ProduitDao
    abstract fun venteDao(): VenteDao
    abstract fun settingsDao(): SettingsDao
    abstract fun catalogProduitDao(): CatalogProduitDao

    companion object {
        private val migration3To4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE ventes ADD COLUMN syncId TEXT")
                db.execSQL("ALTER TABLE ventes ADD COLUMN syncAccount TEXT")
                db.execSQL("ALTER TABLE ventes ADD COLUMN synced INTEGER NOT NULL DEFAULT 0")
            }
        }

        @Volatile
        private var INSTANCE: AppDatabase? = null

        fun getDatabase(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "caisse_database"
                )
                .fallbackToDestructiveMigration() // Use during dev
                .build()
                INSTANCE = instance
                instance
            }
        }
    }
}
