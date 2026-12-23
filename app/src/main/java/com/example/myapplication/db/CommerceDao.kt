package com.example.myapplication.db

import androidx.room.*
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "clients")
data class Client(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val balance: Long = 0
)

@Entity(tableName = "credit_movements", indices = [Index("clientId")],
    foreignKeys = [ForeignKey(entity = Client::class, parentColumns = ["id"], childColumns = ["clientId"])])
data class CreditMovement(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val clientId: Long,
    val amount: Long,
    val time: Long,
    val saleId: Long? = null,
    val day: String
)

@Entity(tableName = "cash_closings")
data class CashClosing(
    @PrimaryKey val day: String,
    val opening: Long,
    val sales: Long,
    val repayments: Long,
    val counted: Long,
    val note: String
) {
    val expected get() = opening + sales + repayments
    val difference get() = counted - expected
}

@Dao
interface CommerceDao {
    @Query("SELECT * FROM clients ORDER BY name COLLATE NOCASE, id")
    fun clients(): Flow<List<Client>>

    @Query("SELECT * FROM credit_movements WHERE clientId = :clientId ORDER BY id DESC")
    fun movements(clientId: Long): Flow<List<CreditMovement>>

    @Insert
    suspend fun addClient(client: Client): Long

    @Query("SELECT * FROM clients WHERE id = :id")
    suspend fun client(id: Long): Client?

    @Query("UPDATE clients SET balance = balance + :change WHERE id = :id")
    suspend fun changeBalance(id: Long, change: Long)

    @Insert
    suspend fun addMovement(movement: CreditMovement)

    @Query("SELECT COALESCE(-SUM(amount), 0) FROM credit_movements WHERE amount < 0 AND day = :day")
    fun repayments(day: String): Flow<Long>

    @Query("SELECT COALESCE(-SUM(amount), 0) FROM credit_movements WHERE amount < 0 AND day = :day")
    suspend fun currentRepayments(day: String): Long

    @Query("SELECT * FROM cash_closings WHERE day = :day")
    fun closing(day: String): Flow<CashClosing?>

    @Query("SELECT * FROM cash_closings WHERE day = :day")
    suspend fun currentClosing(day: String): CashClosing?

    @Insert
    suspend fun addClosing(closing: CashClosing)
}
