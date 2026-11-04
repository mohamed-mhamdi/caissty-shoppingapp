package com.example.myapplication.presentation.auth

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.location.LocationManagerCompat
import androidx.core.os.CancellationSignal
import com.example.myapplication.data.remote.model.*
import kotlin.coroutines.resume
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull

@Composable
fun ShopPicker(shops: List<ShopRemote>, selected: String?, onSelect: (String) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    Box {
        OutlinedButton(onClick = { expanded = true }, enabled = shops.isNotEmpty()) {
            Text(shops.find { it.id == selected }?.name ?: "Choisir un magasin")
        }
        DropdownMenu(expanded, onDismissRequest = { expanded = false }) {
            shops.forEach { shop ->
                DropdownMenuItem(text = { Text(shop.name) }, onClick = {
                    expanded = false
                    onSelect(shop.id)
                })
            }
        }
    }
}

@Composable
fun ProfileDialog(viewModel: AuthViewModel, onDismiss: () -> Unit) {
    var profile by remember { mutableStateOf<ProfileResponse?>(null) }
    var shopId by remember { mutableStateOf<String?>(null) }
    var trends by remember { mutableStateOf<NearbyTrends?>(null) }
    var adding by remember { mutableStateOf(false) }
    var name by remember { mutableStateOf("") }
    var region by remember { mutableStateOf("") }
    var message by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val owner = profile?.user?.role == "owner"

    fun saveFromGps() {
        val target = if (adding) null else shopId ?: return
        val newName = if (adding) name.trim() else null
        val newRegion = if (adding) region.trim() else null
        busy = true
        message = "Recherche de la position GPS…"
        scope.launch {
            try {
                val location = withTimeoutOrNull(20_000) { currentGpsLocation(context) }
                    ?: error("Position GPS indisponible. Activez la localisation et réessayez près du magasin.")
                val savedId = viewModel.saveShop(target, ShopRequest(location.latitude, location.longitude, newName, newRegion))
                val updated = viewModel.profile()
                profile = updated
                val selected = savedId
                shopId = selected ?: updated.shops.firstOrNull()?.id
                if (shopId == target && target != null) trends = viewModel.trends(target)
                adding = false
                name = ""
                region = ""
                message = "Position enregistrée."
            } catch (exception: IllegalStateException) {
                message = exception.message
            } finally {
                busy = false
            }
        }
    }

    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { result ->
        if (result[Manifest.permission.ACCESS_FINE_LOCATION] == true) saveFromGps()
        else message = "Autorisez la position précise pour enregistrer le GPS du magasin."
    }

    fun requestGps() {
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED) {
            saveFromGps()
        } else {
            permission.launch(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION))
        }
    }

    LaunchedEffect(Unit) {
        try {
            val details = viewModel.profile()
            profile = details
            shopId = details.user.shopId ?: details.shops.firstOrNull()?.id
        } catch (exception: IllegalStateException) {
            message = exception.message
        }
    }

    LaunchedEffect(shopId) {
        trends = null
        val selected = shopId ?: return@LaunchedEffect
        try {
            trends = viewModel.trends(selected)
        } catch (exception: IllegalStateException) {
            message = exception.message
        }
    }

    AlertDialog(
        onDismissRequest = { if (!busy) onDismiss() },
        title = { Text("Profil") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                val details = profile
                if (details != null) {
                    Text(details.user.displayName, style = MaterialTheme.typography.titleMedium)
                    Text(details.user.email)
                    Text(roleLabel(details.user.role) + " · " + details.user.organizationName)
                    HorizontalDivider()
                    Text(if (owner) "Magasins et équipes" else "Mon magasin et mes collègues",
                        style = MaterialTheme.typography.titleMedium)
                    if (!busy) ShopPicker(details.shops, shopId) { shopId = it }
                    details.shops.find { it.id == shopId }?.let { shop ->
                        Text(shop.region + if (shop.located == 1) " · GPS enregistré" else " · GPS à renseigner")
                    }
                    val team = details.team.filter { it.role == "owner" || it.shopId == shopId }
                    if (team.isEmpty()) Text("Aucun autre membre dans ce magasin.")
                    team.forEach { Text(it.displayName + " · " + roleLabel(it.role)) }
                    if (owner) {
                        if (!adding && shopId != null) {
                            TextButton(enabled = !busy, onClick = { requestGps() }) { Text("Enregistrer le GPS de ce magasin") }
                        }
                        if (adding) {
                            OutlinedTextField(name, { name = it }, label = { Text("Nom du magasin") }, enabled = !busy, singleLine = true)
                            OutlinedTextField(region, { region = it }, label = { Text("Région") }, enabled = !busy, singleLine = true)
                            Button(enabled = !busy && name.isNotBlank() && region.isNotBlank(), onClick = { requestGps() }) {
                                Text("Ajouter avec ma position GPS")
                            }
                            TextButton(enabled = !busy, onClick = { adding = false }) { Text("Annuler l’ajout") }
                        } else {
                            OutlinedButton(enabled = !busy, onClick = { adding = true }) { Text("Ajouter un magasin") }
                        }
                    }
                    HorizontalDivider()
                    Text("Produits populaires autour du magasin", style = MaterialTheme.typography.titleMedium)
                    val nearby = trends
                    when {
                        nearby == null -> Text("Chargement des tendances…")
                        !nearby.located -> Text("Les tendances seront disponibles après enregistrement du GPS.")
                        else -> {
                            Text("Dernière semaine complète · Rayon de ${nearby.radiusKm} km")
                            if (nearby.products.isEmpty()) Text("Il faut des ventes dans au moins trois commerces indépendants pour afficher un produit.")
                            nearby.products.forEach { Text("${it.rank}. ${it.productName}") }
                        }
                    }
                } else if (message == null) {
                    CircularProgressIndicator()
                }
                message?.let { Text(it) }
            }
        },
        confirmButton = { TextButton(enabled = !busy, onClick = onDismiss) { Text("Fermer") } }
    )
}

private fun roleLabel(role: String): String = when (role) {
    "owner" -> "Propriétaire"
    "manager" -> "Responsable"
    else -> "Caissier"
}

@SuppressLint("MissingPermission")
private suspend fun currentGpsLocation(context: Context): Location? {
    val manager = context.getSystemService(LocationManager::class.java)
    if (!manager.isProviderEnabled(LocationManager.GPS_PROVIDER)) return null
    return suspendCancellableCoroutine { continuation ->
        val signal = CancellationSignal()
        continuation.invokeOnCancellation { signal.cancel() }
        try {
            LocationManagerCompat.getCurrentLocation(manager, LocationManager.GPS_PROVIDER, signal,
                ContextCompat.getMainExecutor(context)) { location -> continuation.resume(location) }
        } catch (_: SecurityException) {
            continuation.resume(null)
        }
    }
}
