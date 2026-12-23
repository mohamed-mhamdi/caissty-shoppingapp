package com.example.myapplication.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.QrCodeScanner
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.myapplication.model.CategorieProduit
import com.example.myapplication.model.Produit
import kotlinx.coroutines.delay

@Composable
fun ProduitListScreen(
    produits: List<Produit>,
    onAdd: () -> Unit,
    onEdit: (Produit) -> Unit,
    onDelete: (Produit) -> Unit
) {
    var searchQuery by remember { mutableStateOf("") }
    var productToDelete by remember { mutableStateOf<Produit?>(null) }
    var showScanner by remember { mutableStateOf(false) }
    var scanFlashActive by remember { mutableStateOf(false) } // flash vert de confirmation

    val filteredProduits = if (searchQuery.isEmpty()) {
        produits
    } else {
        produits.filter {
            it.nom.contains(searchQuery, ignoreCase = true) ||
                    it.codeBarre.contains(searchQuery)
        }
    }

    // Un code est considéré "scanné" (plutôt que tapé) s'il correspond exactement
    // à un code-barres existant ou s'il ne matche aucun nom (recherche numérique pure).
    val rechercheParCode = searchQuery.isNotEmpty() && searchQuery.all { it.isDigit() }
    val aucunResultatParCode = rechercheParCode && filteredProduits.isEmpty()

    Box(modifier = Modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize()) {
            Button(onAdd, Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp).heightIn(min = 52.dp)) {
                Text("Ajouter un produit")
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    modifier = Modifier.weight(1f),
                    placeholder = { Text("Rechercher un produit ou scanner...") },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                    trailingIcon = {
                        if (searchQuery.isNotEmpty()) {
                            IconButton(onClick = { searchQuery = "" }) {
                                Icon(Icons.Default.Clear, contentDescription = "Effacer")
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp)
                )

                Spacer(modifier = Modifier.width(8.dp))

                IconButton(
                    onClick = { showScanner = true },
                    modifier = Modifier
                        .size(56.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(MaterialTheme.colorScheme.primaryContainer)
                ) {
                    Icon(
                        Icons.Default.QrCodeScanner,
                        contentDescription = "Scanner un code-barres",
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
            }

            if (aucunResultatParCode) {
                // Message clair quand le code scanné/tapé ne correspond à rien
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("❌", fontSize = 32.sp)
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            "Aucun produit avec ce code",
                            fontWeight = FontWeight.Bold,
                            color = Color.Gray
                        )
                        Text(
                            searchQuery,
                            fontSize = 12.sp,
                            color = Color.Gray
                        )
                    }
                }
            }

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp)
            ) {
                items(filteredProduits.reversed()) { p ->
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (p.photoBitmap != null) {
                                Image(
                                    bitmap = p.photoBitmap!!.asImageBitmap(),
                                    contentDescription = null,
                                    modifier = Modifier
                                        .size(50.dp)
                                        .clip(RoundedCornerShape(8.dp)),
                                    contentScale = ContentScale.Crop
                                )
                            } else {
                                Box(
                                    modifier = Modifier
                                        .size(50.dp)
                                        .background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(8.dp)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text("📦")
                                }
                            }

                            Spacer(modifier = Modifier.width(12.dp))

                            Column(modifier = Modifier.weight(1f)) {
                                Text(p.nom, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                                Text("Code: ${p.codeBarre}", fontSize = 12.sp, color = Color.Gray)
                                Text(
                                    if (p.categorie == CategorieProduit.CIGARETTE)
                                        "${p.prixPaquet} DT"
                                    else
                                        "${p.prix} DT",
                                    fontWeight = FontWeight.ExtraBold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }

                            Row {
                                IconButton(onClick = { onEdit(p) }) {
                                    Icon(Icons.Default.Edit, contentDescription = "Modifier", tint = MaterialTheme.colorScheme.primary)
                                }
                                IconButton(onClick = { productToDelete = p }) {
                                    Icon(Icons.Default.Delete, contentDescription = "Supprimer", tint = Color.Red)
                                }
                            }
                        }
                    }
                }
            }
        }

        // Overlay scanner
        if (showScanner) {
            BarcodeScannerView(
                onBarcodeDetected = { code ->
                    searchQuery = code
                    scanFlashActive = true // déclenche le flash vert de confirmation
                },
                onClose = { showScanner = false }
            )

            // Flash vert de confirmation, puis fermeture automatique du scanner
            if (scanFlashActive) {
                LaunchedEffect(scanFlashActive) {
                    delay(400) // durée du flash
                    scanFlashActive = false
                    showScanner = false
                }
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
    }

    if (productToDelete != null) {
        AlertDialog(
            onDismissRequest = { productToDelete = null },
            title = { Text("Supprimer le produit ?") },
            text = { Text("Voulez-vous vraiment supprimer '${productToDelete?.nom}' ? Cette action est irréversible.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        onDelete(productToDelete!!)
                        productToDelete = null
                    },
                    colors = ButtonDefaults.textButtonColors(contentColor = Color.Red)
                ) {
                    Text("Supprimer")
                }
            },
            dismissButton = {
                TextButton(onClick = { productToDelete = null }) {
                    Text("Annuler")
                }
            }
        )
    }
}
