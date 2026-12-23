package com.example.myapplication.ui

import android.graphics.Bitmap
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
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
import com.example.myapplication.db.SettingsEntity
import com.example.myapplication.model.CategorieProduit
import com.example.myapplication.model.Produit
import com.example.myapplication.ui.theme.Moutarde
import com.example.myapplication.ui.theme.VertPrincipal
import com.example.myapplication.repository.Money

@Composable
fun EcranAjout(
    produits: List<Produit>,
    produitAmodifier: Produit? = null,
    initialCodeBarre: String = "",
    settings: SettingsEntity,
    onEnregistrer: (Produit) -> Unit,
    onScannerClic: () -> Unit,
    onCodeBarreScanne: suspend (String) -> com.example.myapplication.repository.ProduitCatalogue? = { null }
) {
    // Initialiser les états avec les valeurs du produit si on est en mode modification
    var codeBarre by remember(produitAmodifier, initialCodeBarre) { 
        mutableStateOf(produitAmodifier?.codeBarre ?: initialCodeBarre) 
    }
    var nom by remember(produitAmodifier) { mutableStateOf(produitAmodifier?.nom ?: "") }
    var categorie by remember(produitAmodifier) { mutableStateOf(produitAmodifier?.categorie ?: CategorieProduit.NORMAL) }
    var prix by remember(produitAmodifier) { mutableStateOf(produitAmodifier?.prix?.toString() ?: "") }
    var prixPaquet by remember(produitAmodifier) { mutableStateOf(produitAmodifier?.prixPaquet?.toString() ?: "") }
    var prixUnite by remember(produitAmodifier) { mutableStateOf(produitAmodifier?.prixUnite?.toString() ?: "") }
    var capturedPhoto by remember(produitAmodifier) { mutableStateOf<Bitmap?>(produitAmodifier?.photoBitmap) }
    
    var prixAchat by remember(produitAmodifier) { mutableStateOf(produitAmodifier?.prixAchat?.toString() ?: "") }
    var fournisseur by remember(produitAmodifier) { mutableStateOf(produitAmodifier?.fournisseur ?: "") }
    var stockInitial by remember(produitAmodifier) { mutableStateOf(produitAmodifier?.stockActuel?.toString() ?: "") }
    var stockMinimum by remember(produitAmodifier) { mutableStateOf(produitAmodifier?.stockMinimum?.toString() ?: "") }
    var notes by remember(produitAmodifier) { mutableStateOf(produitAmodifier?.notes ?: "") }

    var afficherSaisieManuelle by remember { mutableStateOf(false) }
    val salePrice = Money.parse(prix)
    val packPrice = Money.parse(prixPaquet)
    val unitPrice = Money.parse(prixUnite)
    val purchasePrice = Money.parse(prixAchat)
    val validSalePrice = if (categorie == CategorieProduit.NORMAL) salePrice != null && salePrice > 0
        else packPrice != null && packPrice > 0 && unitPrice != null && unitPrice > 0
    val validStock = !settings.stockManagement ||
        listOf(stockInitial, stockMinimum).all { it.isBlank() || (it.toIntOrNull() ?: -1) >= 0 }

    val photoLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicturePreview()
    ) { bitmap ->
        if (bitmap != null) capturedPhoto = bitmap
    }
// Prefill automatique depuis le catalogue de reference quand un code-barres
// inconnu est scanne en mode "nouveau produit"
    LaunchedEffect(initialCodeBarre) {
        if (produitAmodifier == null && initialCodeBarre.isNotBlank()) {
            val trouve = onCodeBarreScanne(initialCodeBarre)
            if (trouve != null) {
                nom = trouve.nom
                if (trouve.photo != null) {
                    capturedPhoto = trouve.photo
                }
                // Le prix (prix/prixPaquet/prixUnite) reste tel quel (vide) :
                // c'est au commercant de le saisir, comme demande.
            }
        }
    }
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(horizontal = 16.dp),
        contentPadding = PaddingValues(vertical = 16.dp)
    ) {
        item {
            if (produitAmodifier == null) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Button(
                        onClick = onScannerClic,
                        modifier = Modifier.weight(1f).height(56.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = VertPrincipal)
                    ) {
                        Text("📷 Scanner", fontSize = 16.sp, fontWeight = FontWeight.Bold)
                    }
                    Button(
                        onClick = { afficherSaisieManuelle = !afficherSaisieManuelle },
                        modifier = Modifier.weight(1f).height(56.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFEEEEEE))
                    ) {
                        Text("⌨️ Code manuel", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = Color.Black)
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                if (afficherSaisieManuelle) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(
                            value = codeBarre,
                            onValueChange = { codeBarre = it },
                            placeholder = { Text("Taper le code-barres") },
                            modifier = Modifier.weight(1f),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Button(
                            onClick = { afficherSaisieManuelle = false },
                            colors = ButtonDefaults.buttonColors(containerColor = Moutarde)
                        ) {
                            Text("Valider", color = Color.Black, fontWeight = FontWeight.Bold)
                        }
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                }
            } else {
                Text(
                    "Modification de : ${produitAmodifier.nom}", 
                    style = MaterialTheme.typography.titleLarge, 
                    fontWeight = FontWeight.Bold,
                    color = VertPrincipal
                )
                Spacer(modifier = Modifier.height(16.dp))
            }

            Card(
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    if (codeBarre.isNotBlank()) {
                        Text("Code : $codeBarre", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Spacer(modifier = Modifier.height(8.dp))
                    }

                    Text("Photo du produit", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(140.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant)
                            .clickable { photoLauncher.launch(null) },
                        contentAlignment = Alignment.Center
                    ) {
                        if (capturedPhoto != null) {
                            Image(
                                bitmap = capturedPhoto!!.asImageBitmap(),
                                contentDescription = null,
                                modifier = Modifier.fillMaxSize(),
                                contentScale = ContentScale.Crop
                            )
                        } else {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text("📷", fontSize = 32.sp)
                                Text("Prendre une photo", color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(12.dp))

                    Text("Informations obligatoires", fontSize = 12.sp, color = MaterialTheme.colorScheme.primary)
                    OutlinedTextField(
                        value = nom,
                        onValueChange = { nom = it },
                        label = { Text("Nom du produit *") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(8.dp))

                    if (categorie == CategorieProduit.NORMAL) {
                        OutlinedTextField(
                            value = prix,
                            onValueChange = { prix = it },
                            label = { Text("Prix de vente (DT) *") },
                            modifier = Modifier.fillMaxWidth(),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal)
                        )
                    } else {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(value = prixPaquet, onValueChange = { prixPaquet = it }, label = { Text("Prix Paquet *") }, modifier = Modifier.weight(1f), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal))
                            OutlinedTextField(value = prixUnite, onValueChange = { prixUnite = it }, label = { Text("Prix Unité *") }, modifier = Modifier.weight(1f), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal))
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))
                    Text("Catégorie", fontSize = 14.sp, fontWeight = FontWeight.Bold)
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(selected = categorie == CategorieProduit.NORMAL, onClick = { categorie = CategorieProduit.NORMAL }, label = { Text("Normal") }, modifier = Modifier.weight(1f))
                        FilterChip(selected = categorie == CategorieProduit.CIGARETTE, onClick = { categorie = CategorieProduit.CIGARETTE }, label = { Text("Cigarettes") }, modifier = Modifier.weight(1f))
                    }

                    if (settings.askPurchasePrice || settings.stockManagement) {
                        Spacer(modifier = Modifier.height(16.dp))
                        Text("Informations avancées", fontSize = 12.sp, color = MaterialTheme.colorScheme.primary)
                        
                        if (settings.askPurchasePrice) {
                            OutlinedTextField(
                                value = prixAchat,
                                onValueChange = { prixAchat = it },
                                label = { Text("Prix d'achat (DT)") },
                                modifier = Modifier.fillMaxWidth(),
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal)
                            )
                        }
                        
                        if (settings.stockManagement) {
                            Spacer(modifier = Modifier.height(8.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedTextField(value = stockInitial, onValueChange = { stockInitial = it }, label = { Text("Stock initial") }, modifier = Modifier.weight(1f), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
                                OutlinedTextField(value = stockMinimum, onValueChange = { stockMinimum = it }, label = { Text("Stock min.") }, modifier = Modifier.weight(1f), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
                            }
                        }

                        OutlinedTextField(
                            value = fournisseur,
                            onValueChange = { fournisseur = it },
                            label = { Text("Fournisseur") },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    Spacer(modifier = Modifier.height(16.dp))
            if (!validSalePrice) Text("Indiquez un prix supérieur à zéro, avec trois décimales au maximum.",
                color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (!validStock) Text("Le stock doit être un nombre entier positif ou nul.",
                color = MaterialTheme.colorScheme.error)
            Button(
                enabled = codeBarre.isNotBlank() && nom.isNotBlank() && validSalePrice && validStock &&
                    (!settings.askPurchasePrice || prixAchat.isBlank() || purchasePrice != null),
                onClick = {
                    if (codeBarre.isNotBlank() && nom.isNotBlank()) {
                                val p = Produit(
                            codeBarre = codeBarre.trim(),
                            nom = nom.trim(),
                                    categorie = categorie,
                                    photoBitmap = capturedPhoto,
                            prix = (salePrice ?: 0L) / 1000.0,
                            prixPaquet = (packPrice ?: 0L) / 1000.0,
                            prixUnite = (unitPrice ?: 0L) / 1000.0,
                            prixAchat = if (settings.askPurchasePrice) purchasePrice?.div(1000.0) else produitAmodifier?.prixAchat,
                                    fournisseur = fournisseur,
                                    stockActuel = stockInitial.toIntOrNull() ?: 0,
                                    stockMinimum = stockMinimum.toIntOrNull() ?: 0,
                                    notes = notes
                                )
                                onEnregistrer(p)
                                // Reset only if not in edit mode
                                if (produitAmodifier == null) {
                                    codeBarre = ""; nom = ""; prix = ""; prixPaquet = ""; prixUnite = ""
                                    prixAchat = ""; fournisseur = ""; stockInitial = ""; stockMinimum = ""
                                    capturedPhoto = null
                                }
                            }
                        },
                        modifier = Modifier.fillMaxWidth().height(56.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = Moutarde)
                    ) {
                        Text(
                            if (produitAmodifier != null) "💾 Mettre à jour" else "✅ Enregistrer le produit", 
                            color = Color.Black, 
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            if (produitAmodifier == null) {
                Spacer(modifier = Modifier.height(24.dp))
                Text("Produits enregistrés", fontWeight = FontWeight.Bold, fontSize = 18.sp, color = MaterialTheme.colorScheme.onBackground)
                Spacer(modifier = Modifier.height(8.dp))
            }
        }

        if (produitAmodifier == null) {
            items(produits.reversed()) { p ->
                ListItem(
                    headlineContent = { Text(p.nom, fontWeight = FontWeight.Bold) },
                    supportingContent = {
                        Text(if (p.categorie == CategorieProduit.CIGARETTE) "${p.prixPaquet} / ${p.prixUnite} DT" else "${p.prix} DT")
                    },
                    leadingContent = {
                        if (p.photoBitmap != null) {
                            Image(bitmap = p.photoBitmap!!.asImageBitmap(), contentDescription = null, modifier = Modifier.size(44.dp).clip(RoundedCornerShape(8.dp)), contentScale = ContentScale.Crop)
                        } else {
                            Box(Modifier.size(44.dp).background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(8.dp)), contentAlignment = Alignment.Center) { Text("🛒") }
                        }
                    },
                    trailingContent = {
                        Column(horizontalAlignment = Alignment.End) {
                            Text(p.codeBarre, fontSize = 10.sp, color = Color.Gray)
                            if (settings.stockManagement) {
                                Text("Stock: ${p.stockActuel}", fontSize = 12.sp, color = if (p.stockActuel <= p.stockMinimum) Color.Red else Color.Unspecified)
                            }
                        }
                    }
                )
                HorizontalDivider()
            }
        }
    }
}
