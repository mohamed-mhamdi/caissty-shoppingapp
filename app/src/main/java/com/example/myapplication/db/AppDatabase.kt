package com.example.myapplication.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        ProduitEntity::class,
        VenteEntity::class,
        VenteDetailEntity::class,
        SettingsEntity::class,
        CatalogProduitEntity::class

    ],
    version = 3,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun produitDao(): ProduitDao
    abstract fun venteDao(): VenteDao
    abstract fun settingsDao(): SettingsDao
    abstract fun catalogProduitDao(): CatalogProduitDao

    companion object {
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
