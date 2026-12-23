package com.example.myapplication.repository

import androidx.room.withTransaction
import com.example.myapplication.db.*
import java.math.RoundingMode
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

object Money {
    fun parse(input: String): Long? = input.trim().replace(',', '.')
        .takeIf { it.matches(Regex("[0-9]{1,9}([.][0-9]{1,3})?")) }
        ?.toBigDecimalOrNull()?.movePointRight(3)?.longValueExact()

    fun fromDinars(value: Double): Long =
        value.toBigDecimal().movePointRight(3).setScale(0, RoundingMode.HALF_UP).longValueExact()

    fun label(value: Long): String =
        java.math.BigDecimal.valueOf(value, 3).toPlainString().replace('.', ',') + " DT"
}

data class CashDay(val key: String, val start: Long, val end: Long) {
    companion object {
        fun at(time: Long = System.currentTimeMillis()): CashDay {
            val date = Calendar.getInstance().apply { timeInMillis = time }
            val key = SimpleDateFormat("yyyy-MM-dd", Locale.ROOT).format(date.time)
            date.set(Calendar.HOUR_OF_DAY, 0)
            date.set(Calendar.MINUTE, 0)
            date.set(Calendar.SECOND, 0)
            date.set(Calendar.MILLISECOND, 0)
            val start = date.timeInMillis
            date.add(Calendar.DAY_OF_YEAR, 1)
            return CashDay(key, start, date.timeInMillis)
        }
    }
}

class CommerceError(message: String) : IllegalStateException(message)

class CommerceRepository(private val db: AppDatabase) {
    private val commerce = db.commerceDao()
    private val sales = db.venteDao()
    private val products = db.produitDao()
    val clients = commerce.clients()
    fun movements(id: Long) = commerce.movements(id)
    fun cashSales(day: CashDay) = sales.observeCashSales(day.start, day.end)
    fun repayments(day: CashDay) = commerce.repayments(day.key)
    fun closing(day: CashDay) = commerce.closing(day.key)

    suspend fun createClient(name: String): Long {
        val cleaned = name.trim()
        if (cleaned.isEmpty() || cleaned.length > 70) throw CommerceError("Saisissez un nom de 1 à 70 caractères.")
        return commerce.addClient(Client(name = cleaned))
    }

    suspend fun saveSale(
        sale: VenteEntity,
        details: List<VenteDetailEntity>,
        stockEnabled: Boolean,
        clientId: Long?
    ): Long = db.withTransaction {
        val day = CashDay.at(sale.timestamp)
        requireOpen(day)
        if (details.isEmpty()) throw CommerceError("Le panier est vide.")
        if ((sale.modePaiement == "CREDIT") != (clientId != null)) throw CommerceError("Choisissez un client.")
        val id = sales.insertVente(sale)
        sales.insertVenteDetails(details.map { it.copy(venteId = id) })
        if (stockEnabled) {
            details.groupBy { it.codeBarre }.forEach { (code, lines) ->
                val product = products.getProduitByCode(code) ?: throw CommerceError("Un produit a été supprimé du catalogue.")
                val remaining = product.stockActuel - lines.sumOf { it.quantite }
                if (remaining < 0) throw CommerceError("Stock insuffisant : ${product.nom}.")
                products.insertProduit(product.copy(stockActuel = remaining))
            }
        }
        if (clientId != null) addCredit(clientId, Money.fromDinars(sale.total), sale.timestamp, day, id)
        id
    }

    suspend fun repay(clientId: Long, amount: Long) = db.withTransaction {
        val time = System.currentTimeMillis()
        val day = CashDay.at(time)
        requireOpen(day)
        val client = commerce.client(clientId) ?: throw CommerceError("Client introuvable.")
        if (amount <= 0 || amount > client.balance) throw CommerceError("Le montant doit être compris entre 0,001 DT et le solde.")
        addCredit(clientId, -amount, time, day, null)
    }

    suspend fun close(day: CashDay, opening: Long, counted: Long, note: String) = db.withTransaction {
        if (CashDay.at().key != day.key) throw CommerceError("La journée a changé. Rouvrez cet écran.")
        requireOpen(day)
        if (opening < 0 || counted < 0) throw CommerceError("Vérifiez les montants saisis.")
        val closing = CashClosing(day.key, opening, sales.cashSales(day.start, day.end),
            commerce.currentRepayments(day.key), counted, note.trim())
        if (closing.difference != 0L && closing.note.isBlank()) throw CommerceError("Indiquez le motif de l’écart.")
        commerce.addClosing(closing)
    }

    private suspend fun requireOpen(day: CashDay) {
        if (commerce.currentClosing(day.key) != null) throw CommerceError("La caisse est déjà clôturée pour cette journée.")
    }

    private suspend fun addCredit(id: Long, amount: Long, time: Long, day: CashDay, saleId: Long?) {
        if (commerce.client(id) == null) throw CommerceError("Client introuvable.")
        commerce.changeBalance(id, amount)
        commerce.addMovement(CreditMovement(clientId = id, amount = amount, time = time, saleId = saleId, day = day.key))
    }
}
