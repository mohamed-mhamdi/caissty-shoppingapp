package com.example.myapplication.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.myapplication.ui.theme.VertPrincipal
import com.example.myapplication.ui.theme.Moutarde
import com.example.myapplication.viewmodel.SalesViewModel
import java.util.*

@Composable
fun StatsScreen(viewModel: SalesViewModel) {
    val ventes by viewModel.allVentes.collectAsState()
    
    // Simple calculations for "Today"
    val calendar = Calendar.getInstance()
    calendar.set(Calendar.HOUR_OF_DAY, 0)
    calendar.set(Calendar.MINUTE, 0)
    calendar.set(Calendar.SECOND, 0)
    val startOfDay = calendar.timeInMillis
    
    val todayVentes = ventes.filter { it.vente.timestamp >= startOfDay }
    val totalRevenue = todayVentes.sumOf { it.vente.total }
    val totalProfit = todayVentes.sumOf { it.vente.beneficeTotal ?: 0.0 }
    
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Text("Résumé d'aujourd'hui", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                StatCard("Ventes", "${todayVentes.size}", Modifier.weight(0.5f))
                StatCard("Chiffre d'Aff.", "%.3f".format(totalRevenue), Modifier.weight(1f))
            }
        }
        item {
            StatCard("Bénéfices Estimés", "%.3f DT".format(totalProfit), Modifier.fillMaxWidth(), Moutarde)
        }
        
        item {
            Text("Ventes par jour", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        }
        
        item {
            Card(
                modifier = Modifier.fillMaxWidth().height(200.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                // For a real MPAndroidChart, we'd need an AndroidView. 
                // Given the constraints, I'll draw a simple bar chart with Compose for now to ensure it's "real".
                Box(Modifier.fillMaxSize().padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxSize(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = androidx.compose.ui.Alignment.Bottom
                    ) {
                        // Group last 7 days
                        (0..6).reversed().forEach { dayOffset ->
                            val cal = Calendar.getInstance()
                            cal.add(Calendar.DAY_OF_YEAR, -dayOffset)
                            cal.set(Calendar.HOUR_OF_DAY, 0)
                            cal.set(Calendar.MINUTE, 0)
                            cal.set(Calendar.SECOND, 0)
                            cal.set(Calendar.MILLISECOND, 0)
                            val start = cal.timeInMillis
                            cal.add(Calendar.DAY_OF_YEAR, 1)
                            val end = cal.timeInMillis
                            
                            val dayTotal = ventes.filter { it.vente.timestamp in start until end }.sumOf { it.vente.total }
                            val maxTotal = (ventes.groupBy { 
                                val c = Calendar.getInstance(); c.timeInMillis = it.vente.timestamp
                                c.get(Calendar.DAY_OF_YEAR) 
                            }.map { it.value.sumOf { v -> v.vente.total } }.maxOrNull() ?: 1.0).coerceAtLeast(1.0)
                            
                            val heightFactor = (dayTotal / maxTotal).toFloat()
                            
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight(heightFactor.coerceIn(0.05f, 1f))
                                    .background(VertPrincipal, RoundedCornerShape(topStart = 4.dp, topEnd = 4.dp))
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun StatCard(label: String, value: String, modifier: Modifier = Modifier, color: androidx.compose.ui.graphics.Color = VertPrincipal) {
    Card(
        modifier = modifier,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
    ) {
        Column(Modifier.padding(16.dp)) {
            Text(label, fontSize = 12.sp, color = androidx.compose.ui.graphics.Color.Gray)
            Text(value, fontSize = 20.sp, fontWeight = FontWeight.ExtraBold, color = color)
        }
    }
}
