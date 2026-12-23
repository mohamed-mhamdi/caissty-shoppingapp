package com.example.myapplication.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.myapplication.ui.theme.VertPrincipal
import com.example.myapplication.viewmodel.SalesViewModel
import java.text.SimpleDateFormat
import java.util.*

@Composable
fun HistoryScreen(viewModel: SalesViewModel, onClosing: () -> Unit, onStats: (() -> Unit)? = null) {
    val ventes by viewModel.allVentes.collectAsState()
    val dateFormat = SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.getDefault())

    Column(Modifier.fillMaxSize().padding(top = 8.dp)) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClosing, Modifier.weight(1f).heightIn(min = 48.dp)) { Text("Clôture de caisse") }
            if (onStats != null) OutlinedButton(onStats, Modifier.weight(1f).heightIn(min = 48.dp)) { Text("Statistiques") }
        }
        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (ventes.isEmpty()) item { Text("Aucune vente enregistrée.") }
            items(ventes, key = { it.vente.id }) { item ->
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = androidx.compose.ui.Alignment.CenterVertically
                        ) {
                            Column {
                                Text(dateFormat.format(Date(item.vente.timestamp)), fontSize = 12.sp, color = androidx.compose.ui.graphics.Color.Gray)
                                Text(
                                    when(item.vente.modePaiement) {
                                        "CREDIT" -> "Vente à crédit"
                                        "VENTE DIRECTE" -> "Espèces"
                                        "CASH" -> "💰 Espèces"
                                        "CARD" -> "💳 Carte"
                                        "MOBILE" -> "📱 Mobile"
                                        else -> "❓ Autre"
                                    }, 
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Text("%.3f DT".format(item.vente.total), fontSize = 18.sp, fontWeight = FontWeight.ExtraBold, color = VertPrincipal)
                        }
                        
                        HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp), thickness = 0.5.dp)
                        
                        item.details.forEach { detail ->
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("${detail.quantite}x ${detail.nomProduit}", fontSize = 13.sp)
                                Text("%.3f".format(detail.sousTotal), fontSize = 13.sp)
                            }
                        }
                    }
                }
            }
        }
    }
}
