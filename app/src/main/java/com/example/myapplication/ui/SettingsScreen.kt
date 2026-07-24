package com.example.myapplication.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import com.example.myapplication.db.SettingsEntity

@Composable
fun SettingsScreen(
    settings: SettingsEntity,
    onSettingsChanged: (SettingsEntity) -> Unit,
    onExportProducts: () -> Unit,
    onExportSales: () -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        item { SettingHeader("Options de scan") }
        item {
            SettingToggle(
                title = "Son lors du scan",
                checked = settings.soundOnScan,
                onCheckedChange = { onSettingsChanged(settings.copy(soundOnScan = it)) },
                icon = Icons.Default.VolumeUp
            )
        }
        item {
            SettingToggle(
                title = "Vibrations lors du scan",
                checked = settings.vibrationOnScan,
                onCheckedChange = { onSettingsChanged(settings.copy(vibrationOnScan = it)) },
                icon = Icons.Default.Vibration
            )
        }

        item { SettingHeader("Fonctionnalités avancées") }
        item {
            SettingToggle(
                title = "Statistiques avancées",
                checked = settings.advancedStats,
                onCheckedChange = { onSettingsChanged(settings.copy(advancedStats = it)) },
                icon = Icons.Default.BarChart
            )
        }
        item {
            SettingToggle(
                title = "Gestion du stock",
                checked = settings.stockManagement,
                onCheckedChange = { onSettingsChanged(settings.copy(stockManagement = it)) },
                icon = Icons.Default.Inventory
            )
        }
        item {
            SettingToggle(
                title = "Calcul des bénéfices",
                checked = settings.profitCalculation,
                onCheckedChange = { onSettingsChanged(settings.copy(profitCalculation = it)) },
                icon = Icons.Default.MonetizationOn
            )
        }
        
        item { SettingHeader("Affichage & Saisie") }
        item {
            SettingToggle(
                title = "Demander le prix d'achat",
                checked = settings.askPurchasePrice,
                onCheckedChange = { onSettingsChanged(settings.copy(askPurchasePrice = it)) },
                icon = Icons.Default.AddShoppingCart
            )
        }
        item {
            SettingToggle(
                title = "Alertes de stock faible",
                checked = settings.lowStockAlerts,
                onCheckedChange = { onSettingsChanged(settings.copy(lowStockAlerts = it)) },
                icon = Icons.Default.NotificationsActive
            )
        }

        item { SettingHeader("Export & Rapports") }
        item {
            Button(
                onClick = onExportProducts,
                modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.secondary)
            ) {
                Icon(Icons.Default.Description, null)
                Spacer(Modifier.width(8.dp))
                Text("Exporter le catalogue (CSV)")
            }
        }
        item {
            Button(
                onClick = onExportSales,
                modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.secondary)
            ) {
                Icon(Icons.Default.History, null)
                Spacer(Modifier.width(8.dp))
                Text("Exporter les ventes (CSV)")
            }
        }
    }
}

@Composable
fun SettingHeader(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleMedium,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(vertical = 8.dp)
    )
}

@Composable
fun SettingToggle(
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    icon: ImageVector
) {
    Surface(
        onClick = { onCheckedChange(!checked) },
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(24.dp))
            Spacer(modifier = Modifier.width(16.dp))
            Text(title, modifier = Modifier.weight(1f))
            Switch(checked = checked, onCheckedChange = onCheckedChange)
        }
    }
}
