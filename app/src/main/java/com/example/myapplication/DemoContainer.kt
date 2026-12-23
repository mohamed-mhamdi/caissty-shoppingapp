package com.example.myapplication

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.room.withTransaction
import com.example.myapplication.db.AppDatabase
import com.example.myapplication.db.ProduitEntity
import com.example.myapplication.db.SettingsEntity
import kotlinx.coroutines.CancellationException

@Composable
internal fun DemoContainer(onQuitter: (() -> Unit)? = null) {
    val context = LocalContext.current.applicationContext
    var ready by remember { mutableStateOf(false) }
    var failure by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        try {
            val prefs = context.getSharedPreferences("classroom_demo", android.content.Context.MODE_PRIVATE)
            if (!prefs.getBoolean("seeded", false)) {
                val db = AppDatabase.getDatabase(context)
                db.withTransaction {
                    listOf(
                        ProduitEntity("6190000000012", "Lait 1 L", prix = 1.500, prixAchat = 1.200, stockActuel = 24),
                        ProduitEntity("6190000000029", "Biscuits", prix = 2.000, prixAchat = 1.350, stockActuel = 18),
                        ProduitEntity("6190000000036", "Eau 1,5 L", prix = 0.900, prixAchat = 0.650, stockActuel = 36),
                        ProduitEntity("6190000000043", "Café 250 g", prix = 6.500, prixAchat = 5.100, stockActuel = 12)
                    ).forEach { product ->
                        if (db.produitDao().getProduitByCode(product.codeBarre) == null) db.produitDao().insertProduit(product)
                    }
                    if (db.settingsDao().getSettingsInternal() == null)
                        db.settingsDao().updateSettings(SettingsEntity(stockManagement = true, advancedStats = true))
                }
                prefs.edit().putBoolean("seeded", true).apply()
            }
            ready = true
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            failure = true
        }
    }
    if (ready) AppPrincipale(demo = true, onQuitterDemo = onQuitter)
    else Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        if (failure) Text("Impossible d’ouvrir la démo. Relancez Caissty.") else CircularProgressIndicator()
    }
}
