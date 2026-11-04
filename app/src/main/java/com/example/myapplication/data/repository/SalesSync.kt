package com.example.myapplication.data.repository

import android.content.Context
import android.provider.Settings
import com.example.myapplication.data.local.TokenManager
import com.example.myapplication.data.remote.ApiService
import com.example.myapplication.data.remote.model.RemoteLine
import com.example.myapplication.data.remote.model.RemoteSale
import com.example.myapplication.data.remote.model.SalesBatch
import com.example.myapplication.db.AppDatabase
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.IOException
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import javax.inject.Inject

class SalesSync @Inject constructor(
    @ApplicationContext private val context: Context,
    private val api: ApiService,
    private val tokens: TokenManager
) {
    suspend fun uploadPending() {
        val account = tokens.getSyncAccount() ?: return
        val token = tokens.getToken() ?: return
        val deviceId = Settings.Secure.getString(context.contentResolver, Settings.Secure.ANDROID_ID)
            ?: return
        val dao = AppDatabase.getDatabase(context).venteDao()
        val format = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'", Locale.ROOT)
            .apply { timeZone = TimeZone.getTimeZone("UTC") }
        while (tokens.getSyncAccount() == account && tokens.getToken() == token) {
            val sales = dao.pendingSales(account).map { record ->
                RemoteSale(
                    id = requireNotNull(record.vente.syncId),
                    soldAt = format.format(Date(record.vente.timestamp)),
                    paymentMethod = record.vente.modePaiement,
                    lines = record.details.map {
                        RemoteLine(it.codeBarre, it.nomProduit, it.quantite, it.prixVenteUnitaire)
                    }
                )
            }
            if (sales.isEmpty()) return
            val response = try {
                api.syncSales(account.substringBeforeLast('|') + "/api/sync/sales",
                    "Bearer $token", SalesBatch(deviceId, sales))
            } catch (_: IOException) {
                return
            }
            val accepted = response.body()?.acceptedIds.orEmpty().toSet()
            val confirmed = sales.map { it.id }.filter { it in accepted }
            if (confirmed.isEmpty()) return
            dao.acknowledgeSales(account, confirmed)
        }
    }
}
