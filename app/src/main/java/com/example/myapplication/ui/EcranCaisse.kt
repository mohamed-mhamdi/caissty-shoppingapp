package com.example.myapplication.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.myapplication.model.*
import com.example.myapplication.ui.theme.*
import com.example.myapplication.db.SettingsEntity

@Composable
fun EcranCaisse(
    panier: Panier,
    produits: List<Produit>,
    settings: SettingsEntity = SettingsEntity(),
    sparkleActive: Boolean = false,
    flashActive: Boolean = false,
    onBarcodeDetected: (String) -> Unit,
    onCodeManuelValide: (String) -> Unit,
    onCheckout: () -> Unit,
    cameraAutorisee: Boolean = true,
    onDemanderCamera: () -> Unit = {},
    codeInconnu: String? = null,
    onAjouterCodeInconnu: (String) -> Unit = {},
    onIgnorerCodeInconnu: () -> Unit = {}
) {
    var codeManuel by remember { mutableStateOf("") }
    var afficherSaisieManuelle by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    var isSearching by remember { mutableStateOf(false) }

    val filteredSearch = if (searchQuery.length >= 2) {
        produits.filter { it.nom.contains(searchQuery, ignoreCase = true) || it.codeBarre.contains(searchQuery) }
    } else emptyList()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        if (codeInconnu != null) {
            AlertDialog(
                onDismissRequest = onIgnorerCodeInconnu,
                title = { Text("Produit inconnu") },
                text = { Text("Le code $codeInconnu n'est pas dans vos produits. Voulez-vous l'ajouter maintenant ?") },
                confirmButton = {
                    Button(onClick = { onAjouterCodeInconnu(codeInconnu) }) { Text("Ajouter") }
                },
                dismissButton = {
                    TextButton(onClick = onIgnorerCodeInconnu) { Text("Ignorer") }
                }
            )
        }

        // Section Caméra (40% de l'écran)
        Box(
            modifier = Modifier
                .weight(0.4f)
                .fillMaxWidth()
        ) {
            if (cameraAutorisee) {
                BarcodeScannerView(
                    triggerFlash = flashActive,
                    showCloseButton = false,
                    onBarcodeDetected = onBarcodeDetected,
                    onClose = { /* Caméra permanente */ }
                )
            } else {
                Column(
                    modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surfaceVariant),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Text("📷 La caméra est nécessaire pour scanner", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(modifier = Modifier.height(8.dp))
                    Button(onClick = onDemanderCamera) { Text("Autoriser la caméra") }
                }
            }

            if (sparkleActive) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Green.copy(alpha = 0.3f)),
                    contentAlignment = Alignment.Center
                ) {
                    Text("✨ OK", color = Color.White, fontSize = 32.sp, fontWeight = FontWeight.Bold)
                }
            }
        }

        // Section Panier (60% de l'écran)
        Column(
            modifier = Modifier
                .weight(0.6f)
                .fillMaxWidth()
                .padding(16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (isSearching) {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = { Text("Chercher par nom...") },
                        modifier = Modifier.weight(1f),
                        singleLine = true,
                        trailingIcon = {
                            IconButton(onClick = { isSearching = false; searchQuery = "" }) {
                                Icon(Icons.Default.Clear, null)
                            }
                        }
                    )
                } else {
                    Text("Panier actif", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    Row {
                        IconButton(onClick = { isSearching = true }) {
                            Icon(Icons.Default.Search, null)
                        }
                        IconButton(onClick = { afficherSaisieManuelle = !afficherSaisieManuelle }) {
                            Text("⌨️")
                        }
                        IconButton(onClick = { panier.vider() }) {
                            Text("🗑️")
                        }
                    }
                }
            }

            if (isSearching && filteredSearch.isNotEmpty()) {
                Card(
                    modifier = Modifier.fillMaxWidth().heightIn(max = 200.dp),
                    elevation = CardDefaults.cardElevation(8.dp)
                ) {
                    LazyColumn {
                        items(filteredSearch) { p ->
                            ListItem(
                                headlineContent = { Text(p.nom) },
                                trailingContent = { Text("%.3f".format(p.prix)) },
                                modifier = Modifier.clickable {
                                    onBarcodeDetected(p.codeBarre)
                                    isSearching = false
                                    searchQuery = ""
                                }
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
            }

            if (afficherSaisieManuelle) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = codeManuel,
                        onValueChange = { codeManuel = it },
                        placeholder = { Text("Code manuel") },
                        modifier = Modifier.weight(1f),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Button(
                        onClick = {
                            if (codeManuel.isNotBlank()) {
                                onCodeManuelValide(codeManuel.trim())
                                codeManuel = ""
                                afficherSaisieManuelle = false
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = Moutarde)
                    ) {
                        Text("Valider", color = Color.Black)
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
            }

            Box(modifier = Modifier.weight(1f)) {
                if (panier.estVide) {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text("Scannez un produit pour commencer", color = Color.Gray)
                    }
                } else {
                    LazyColumn(modifier = Modifier.fillMaxSize()) {
                        items(panier.lignes) { ligne ->
                            LignePanierItem(
                                ligne = ligne,
                                onQuantiteChange = { panier.changerQuantite(ligne, it) },
                                onBasculerMode = { panier.basculerModeCigarette(ligne) },
                                onSupprimer = { panier.supprimerLigne(ligne) }
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            Card(
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                elevation = CardDefaults.cardElevation(2.dp)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("TOTAL", fontSize = 24.sp, fontWeight = FontWeight.ExtraBold)
                        Text("%.3f DT".format(panier.total), fontSize = 24.sp, fontWeight = FontWeight.ExtraBold, color = VertPrincipal)
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Button(
                        onClick = { if (!panier.estVide) onCheckout() },
                        modifier = Modifier.fillMaxWidth().height(56.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = Moutarde),
                        enabled = !panier.estVide
                    ) {
                        Text("💳 PAIEMENT DIRECT", color = Color.Black, fontWeight = FontWeight.Bold, fontSize = 18.sp)
                    }
                }
            }
        }
    }
}

@Composable
fun LignePanierItem(
    ligne: LignePanier,
    onQuantiteChange: (Int) -> Unit,
    onBasculerMode: () -> Unit,
    onSupprimer: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Row(
            modifier = Modifier.padding(8.dp).fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (ligne.produit.photoBitmap != null) {
                Image(bitmap = ligne.produit.photoBitmap!!.asImageBitmap(), contentDescription = null, modifier = Modifier.size(50.dp).clip(RoundedCornerShape(8.dp)), contentScale = ContentScale.Crop)
            } else {
                Box(Modifier.size(50.dp).background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(8.dp)), contentAlignment = Alignment.Center) { Text("📦") }
            }

            Spacer(modifier = Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(ligne.produit.nom, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                Text("%.3f DT".format(ligne.prixUnitaire), fontSize = 12.sp, color = Color.Gray)
                
                if (ligne.produit.categorie == CategorieProduit.CIGARETTE) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Surface(
                        onClick = onBasculerMode,
                        shape = RoundedCornerShape(8.dp),
                        color = Color(0xFFFFF8E8),
                        border = androidx.compose.foundation.BorderStroke(1.dp, Moutarde)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = if (ligne.modeVente == ModeVente.PAQUET) "📦 Paquet" else "🚬 Unité",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color.Black
                            )
                        }
                    }
                }
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = { onQuantiteChange(ligne.quantite - 1) }) { Text("−", fontSize = 20.sp) }
                Text("${ligne.quantite}", fontWeight = FontWeight.Bold)
                IconButton(onClick = { onQuantiteChange(ligne.quantite + 1) }) { Text("+", fontSize = 20.sp) }
            }

            Text("%.3f".format(ligne.sousTotal), fontWeight = FontWeight.Bold, color = VertPrincipal, modifier = Modifier.padding(horizontal = 8.dp))
            
            IconButton(onClick = onSupprimer) {
                Text("✕", color = Color.Red)
            }
        }
    }
}
