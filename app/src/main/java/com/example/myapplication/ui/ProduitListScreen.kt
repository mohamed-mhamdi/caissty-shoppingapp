package com.example.myapplication.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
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

@Composable
fun ProduitListScreen(
    produits: List<Produit>,
    onEdit: (Produit) -> Unit,
    onDelete: (Produit) -> Unit
) {
    var searchQuery by remember { mutableStateOf("") }
    var productToDelete by remember { mutableStateOf<Produit?>(null) }
    
    val filteredProduits = if (searchQuery.isEmpty()) {
        produits
    } else {
        produits.filter { 
            it.nom.contains(searchQuery, ignoreCase = true) || 
            it.codeBarre.contains(searchQuery) 
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        OutlinedTextField(
            value = searchQuery,
            onValueChange = { searchQuery = it },
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            placeholder = { Text("Rechercher un produit...") },
            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
            shape = RoundedCornerShape(12.dp)
        )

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
