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
        CatalogProduitEntity::class,
        Client::class,
        CreditMovement::class,
        CashClosing::class

    ],
    version = 5,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun produitDao(): ProduitDao
    abstract fun venteDao(): VenteDao
    abstract fun settingsDao(): SettingsDao
    abstract fun catalogProduitDao(): CatalogProduitDao
    abstract fun commerceDao(): CommerceDao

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

        private val migration4To5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("CREATE INDEX IF NOT EXISTS index_vente_details_venteId ON vente_details(venteId)")
                db.execSQL("CREATE TABLE IF NOT EXISTS clients (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, name TEXT NOT NULL, balance INTEGER NOT NULL)")
                db.execSQL("CREATE TABLE IF NOT EXISTS credit_movements (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, clientId INTEGER NOT NULL, amount INTEGER NOT NULL, time INTEGER NOT NULL, saleId INTEGER, day TEXT NOT NULL, FOREIGN KEY(clientId) REFERENCES clients(id) ON UPDATE NO ACTION ON DELETE NO ACTION)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_credit_movements_clientId ON credit_movements(clientId)")
                db.execSQL("CREATE TABLE IF NOT EXISTS cash_closings (day TEXT NOT NULL PRIMARY KEY, opening INTEGER NOT NULL, sales INTEGER NOT NULL, repayments INTEGER NOT NULL, counted INTEGER NOT NULL, note TEXT NOT NULL)")
            }
        }

        fun getDatabase(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "caisse_database"
                )
                .addMigrations(migration3To4, migration4To5)
                .build()
                INSTANCE = instance
                instance
            }
        }
    }
}
