package com.example.myapplication.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.myapplication.db.SettingsEntity
import com.example.myapplication.model.*
import com.example.myapplication.recognition.ProductTextMatch
import com.example.myapplication.recognition.ProductTextMatcher
import com.example.myapplication.ui.theme.Moutarde
import com.example.myapplication.ui.theme.VertPrincipal
import kotlinx.coroutines.delay

@OptIn(ExperimentalMaterial3Api::class)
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
    var afficherConfirmationVider by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    var isSearching by remember { mutableStateOf(false) }
    var menuOuvert by remember { mutableStateOf(false) }
    var scannerVisible by remember { mutableStateOf(true) }
    var ligneSelectionnee by remember { mutableStateOf<LignePanier?>(null) }
    var reconnaissanceTexteActive by remember { mutableStateOf(false) }
    var resultatsReconnaissance by remember { mutableStateOf<List<ProductTextMatch>>(emptyList()) }
    var texteDetecte by remember { mutableStateOf("") }
    var messageReconnaissance by remember { mutableStateOf<String?>(null) }

    val nombreArticles = panier.lignes.sumOf { it.quantite }
    val filteredSearch = remember(searchQuery, produits) {
        if (searchQuery.length >= 2) {
            produits.asSequence()
                .filter {
                    it.nom.contains(searchQuery, ignoreCase = true) ||
                        it.codeBarre.contains(searchQuery)
                }
                .take(8)
                .toList()
        } else emptyList()
    }

    LaunchedEffect(reconnaissanceTexteActive) {
        if (reconnaissanceTexteActive) {
            delay(5_000)
            reconnaissanceTexteActive = false
            messageReconnaissance =
                "Aucun texte lisible. Rapprochez le produit et évitez les reflets."
        }
    }

    if (codeInconnu != null) {
        AlertDialog(
            onDismissRequest = onIgnorerCodeInconnu,
            title = { Text("Produit inconnu") },
            text = { Text("Le code $codeInconnu n'est pas encore dans vos produits.") },
            confirmButton = {
                Button(onClick = { onAjouterCodeInconnu(codeInconnu) }) {
                    Text("Ajouter le produit")
                }
            },
            dismissButton = {
                TextButton(onClick = onIgnorerCodeInconnu) { Text("Ignorer") }
            }
        )
    }

    if (afficherSaisieManuelle) {
        AlertDialog(
            onDismissRequest = { afficherSaisieManuelle = false },
            title = { Text("Saisir un code-barres") },
            text = {
                OutlinedTextField(
                    value = codeManuel,
                    onValueChange = { codeManuel = it.filter(Char::isDigit) },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    label = { Text("Code-barres") },
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Number,
                        imeAction = ImeAction.Done
                    ),
                    keyboardActions = KeyboardActions(onDone = {
                        if (codeManuel.isNotBlank()) {
                            onCodeManuelValide(codeManuel)
                            codeManuel = ""
                            afficherSaisieManuelle = false
                        }
                    })
                )
            },
            confirmButton = {
                Button(
                    enabled = codeManuel.isNotBlank(),
                    onClick = {
                        onCodeManuelValide(codeManuel)
                        codeManuel = ""
                        afficherSaisieManuelle = false
                    }
                ) { Text("Ajouter") }
            },
            dismissButton = {
                TextButton(onClick = { afficherSaisieManuelle = false }) { Text("Annuler") }
            }
        )
    }

    if (afficherConfirmationVider) {
        AlertDialog(
            onDismissRequest = { afficherConfirmationVider = false },
            title = { Text("Vider le panier ?") },
            text = { Text("Tous les articles du panier seront retirés.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        panier.vider()
                        afficherConfirmationVider = false
                    },
                    colors = ButtonDefaults.textButtonColors(
                        contentColor = MaterialTheme.colorScheme.error
                    )
                ) { Text("Vider") }
            },
            dismissButton = {
                TextButton(onClick = { afficherConfirmationVider = false }) { Text("Annuler") }
            }
        )
    }

    messageReconnaissance?.let { message ->
        AlertDialog(
            onDismissRequest = { messageReconnaissance = null },
            title = { Text("Reconnaissance du produit") },
            text = { Text(message) },
            confirmButton = {
                TextButton(onClick = { messageReconnaissance = null }) { Text("Compris") }
            }
        )
    }

    if (resultatsReconnaissance.isNotEmpty()) {
        ModalBottomSheet(
            onDismissRequest = { resultatsReconnaissance = emptyList() }
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .padding(bottom = 24.dp)
            ) {
                Text(
                    "Produits possibles",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    "Touchez le bon produit pour l'ajouter au panier.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(12.dp))
                resultatsReconnaissance.forEach { match ->
                    ListItem(
                        headlineContent = {
                            Text(
                                match.produit.nom,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        },
                        supportingContent = {
                            Text("Correspondance ${formatConfidence(match.confidence)}")
                        },
                        leadingContent = { PhotoProduit(match.produit, 48) },
                        trailingContent = { Icon(Icons.Default.Add, "Ajouter") },
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .clickable {
                                onBarcodeDetected(match.produit.codeBarre)
                                resultatsReconnaissance = emptyList()
                            }
                    )
                    HorizontalDivider()
                }
                if (texteDetecte.isNotBlank()) {
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        "Texte lu : ${texteDetecte.replace('\n', ' ').take(120)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }

    ligneSelectionnee?.let { ligne ->
        ModalBottomSheet(onDismissRequest = { ligneSelectionnee = null }) {
            EditeurLignePanier(
                ligne = ligne,
                onQuantiteChange = {
                    panier.changerQuantite(ligne, it)
                    if (it <= 0) ligneSelectionnee = null
                },
                onBasculerMode = { panier.basculerModeCigarette(ligne) },
                onSupprimer = {
                    panier.supprimerLigne(ligne)
                    ligneSelectionnee = null
                }
            )
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        if (scannerVisible) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(172.dp)
            ) {
                if (cameraAutorisee) {
                    BarcodeScannerView(
                        triggerFlash = flashActive,
                        showCloseButton = false,
                        recognizeText = reconnaissanceTexteActive,
                        onTextDetected = { text ->
                            reconnaissanceTexteActive = false
                            texteDetecte = text
                            val matches = ProductTextMatcher.findMatches(text, produits)
                            if (matches.isEmpty()) {
                                messageReconnaissance =
                                    "Texte détecté, mais aucun produit du catalogue ne correspond suffisamment."
                            } else {
                                resultatsReconnaissance = matches
                            }
                        },
                        onBarcodeDetected = onBarcodeDetected,
                        onClose = {}
                    )
                    Surface(
                        modifier = Modifier
                            .align(Alignment.Center)
                            .fillMaxWidth(0.72f)
                            .height(76.dp),
                        shape = RoundedCornerShape(12.dp),
                        color = Color.Transparent,
                        border = BorderStroke(2.dp, Color.White.copy(alpha = 0.9f))
                    ) {}
                } else {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(MaterialTheme.colorScheme.surfaceVariant),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Text(
                            "La caméra est nécessaire pour scanner",
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Button(onClick = onDemanderCamera) { Text("Autoriser") }
                    }
                }

                Row(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 7.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = Color.Black.copy(alpha = 0.6f)
                    ) {
                        Text(
                            if (reconnaissanceTexteActive) "Cadrez le nom du produit" else "Cadrez le code-barres",
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            color = Color.White,
                            fontSize = 11.sp
                        )
                    }
                    FilledTonalButton(
                        onClick = {
                            reconnaissanceTexteActive = !reconnaissanceTexteActive
                            messageReconnaissance = null
                        },
                        modifier = Modifier.height(38.dp),
                        contentPadding = PaddingValues(horizontal = 11.dp)
                    ) {
                        if (reconnaissanceTexteActive) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                strokeWidth = 2.dp
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Lecture…", fontSize = 12.sp)
                        } else {
                            Icon(
                                Icons.Default.TextFields,
                                contentDescription = null,
                                modifier = Modifier.size(17.dp)
                            )
                            Spacer(modifier = Modifier.width(5.dp))
                            Text("Lire l'étiquette", fontSize = 12.sp)
                        }
                    }
                }

                IconButton(
                    onClick = { scannerVisible = false },
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(6.dp)
                        .background(Color.Black.copy(alpha = 0.55f), RoundedCornerShape(50))
                ) {
                    Icon(
                        Icons.Default.ExpandLess,
                        contentDescription = "Réduire le scanner",
                        tint = Color.White
                    )
                }

                if (sparkleActive) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(VertPrincipal.copy(alpha = 0.35f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Surface(shape = RoundedCornerShape(50), color = VertPrincipal) {
                            Text(
                                "Produit ajouté",
                                modifier = Modifier.padding(horizontal = 18.dp, vertical = 8.dp),
                                color = Color.White,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        } else {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { scannerVisible = true },
                color = MaterialTheme.colorScheme.surfaceVariant
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Scanner un produit", fontWeight = FontWeight.SemiBold)
                    Icon(Icons.Default.ExpandMore, contentDescription = "Afficher le scanner")
                }
            }
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(horizontal = 12.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (nombreArticles == 0) "Panier" else
                        "Panier · $nombreArticles article${if (nombreArticles > 1) "s" else ""}",
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                IconButton(onClick = { isSearching = !isSearching }) {
                    Icon(
                        if (isSearching) Icons.Default.Clear else Icons.Default.Search,
                        contentDescription = if (isSearching) "Fermer la recherche" else "Rechercher"
                    )
                }
                Box {
                    IconButton(onClick = { menuOuvert = true }) {
                        Icon(Icons.Default.MoreVert, contentDescription = "Plus d'actions")
                    }
                    DropdownMenu(
                        expanded = menuOuvert,
                        onDismissRequest = { menuOuvert = false }
                    ) {
                        DropdownMenuItem(
                            text = { Text("Saisir un code-barres") },
                            leadingIcon = { Icon(Icons.Default.Keyboard, null) },
                            onClick = {
                                menuOuvert = false
                                afficherSaisieManuelle = true
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Vider le panier") },
                            leadingIcon = { Icon(Icons.Default.DeleteOutline, null) },
                            enabled = !panier.estVide,
                            onClick = {
                                menuOuvert = false
                                afficherConfirmationVider = true
                            }
                        )
                    }
                }
            }

            if (isSearching) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    placeholder = { Text("Nom ou code-barres") },
                    leadingIcon = { Icon(Icons.Default.Search, null) },
                    trailingIcon = {
                        if (searchQuery.isNotEmpty()) {
                            IconButton(onClick = { searchQuery = "" }) {
                                Icon(Icons.Default.Clear, contentDescription = "Effacer")
                            }
                        }
                    }
                )
                if (searchQuery.length >= 2) {
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 180.dp),
                        elevation = CardDefaults.cardElevation(defaultElevation = 6.dp)
                    ) {
                        if (filteredSearch.isEmpty()) {
                            Text(
                                "Aucun produit trouvé",
                                modifier = Modifier.padding(16.dp),
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        } else {
                            LazyColumn {
                                items(filteredSearch, key = { it.codeBarre }) { produit ->
                                    ListItem(
                                        headlineContent = {
                                            Text(
                                                produit.nom,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        },
                                        supportingContent = { Text(produit.codeBarre) },
                                        trailingContent = {
                                            Text(
                                                "%.3f DT".format(produit.prix),
                                                fontWeight = FontWeight.Bold
                                            )
                                        },
                                        modifier = Modifier.clickable {
                                            onBarcodeDetected(produit.codeBarre)
                                            isSearching = false
                                            searchQuery = ""
                                        }
                                    )
                                    HorizontalDivider()
                                }
                            }
                        }
                    }
                }
                Spacer(modifier = Modifier.height(6.dp))
            }

            Box(modifier = Modifier.weight(1f)) {
                if (panier.estVide) {
                    Column(
                        modifier = Modifier.fillMaxSize(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Text("Votre panier est vide", fontWeight = FontWeight.SemiBold)
                        Text(
                            "Scannez ou recherchez un produit",
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontSize = 13.sp
                        )
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        items(
                            items = panier.lignes,
                            key = { "${it.produit.codeBarre}-${it.modeVente}" }
                        ) { ligne ->
                            LignePanierCompacte(
                                ligne = ligne,
                                onClick = { ligneSelectionnee = ligne }
                            )
                        }
                    }
                }
            }

            Button(
                onClick = onCheckout,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 10.dp)
                    .height(58.dp),
                enabled = !panier.estVide,
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = Moutarde,
                    contentColor = Color.Black
                )
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Encaisser", fontSize = 17.sp, fontWeight = FontWeight.Bold)
                    Text(
                        "%.3f DT".format(panier.total),
                        fontSize = 19.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                }
            }
        }
    }
}

@Composable
private fun LignePanierCompacte(ligne: LignePanier, onClick: () -> Unit) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            PhotoProduit(ligne.produit, 44)
            Spacer(modifier = Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    ligne.produit.nom,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    fontWeight = FontWeight.SemiBold
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        "%.3f DT".format(ligne.prixUnitaire),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontSize = 12.sp
                    )
                    if (ligne.produit.categorie == CategorieProduit.CIGARETTE) {
                        Text(
                            text = if (ligne.modeVente == ModeVente.PAQUET) " · Paquet" else " · Unité",
                            color = VertPrincipal,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
            Surface(
                shape = RoundedCornerShape(50),
                color = MaterialTheme.colorScheme.secondaryContainer
            ) {
                Text(
                    "×${ligne.quantite}",
                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp
                )
            }
            Spacer(modifier = Modifier.width(10.dp))
            Text(
                "%.3f".format(ligne.sousTotal),
                fontWeight = FontWeight.Bold,
                color = VertPrincipal
            )
        }
    }
}

@Composable
private fun EditeurLignePanier(
    ligne: LignePanier,
    onQuantiteChange: (Int) -> Unit,
    onBasculerMode: () -> Unit,
    onSupprimer: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp)
            .padding(bottom = 28.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            PhotoProduit(ligne.produit, 58)
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    ligne.produit.nom,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    "Sous-total : %.3f DT".format(ligne.sousTotal),
                    color = VertPrincipal,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }

        Spacer(modifier = Modifier.height(20.dp))
        Text("Quantité", fontWeight = FontWeight.SemiBold)
        Spacer(modifier = Modifier.height(8.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedButton(
                onClick = { onQuantiteChange(ligne.quantite - 1) },
                modifier = Modifier.size(52.dp),
                contentPadding = PaddingValues(0.dp)
            ) { Icon(Icons.Default.Remove, contentDescription = "Diminuer") }
            Text(
                ligne.quantite.toString(),
                modifier = Modifier.padding(horizontal = 28.dp),
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold
            )
            Button(
                onClick = { onQuantiteChange(ligne.quantite + 1) },
                modifier = Modifier.size(52.dp),
                contentPadding = PaddingValues(0.dp)
            ) { Icon(Icons.Default.Add, contentDescription = "Augmenter") }
        }

        if (ligne.produit.categorie == CategorieProduit.CIGARETTE) {
            Spacer(modifier = Modifier.height(20.dp))
            Text("Mode de vente", fontWeight = FontWeight.SemiBold)
            Spacer(modifier = Modifier.height(8.dp))
            OutlinedButton(onClick = onBasculerMode, modifier = Modifier.fillMaxWidth()) {
                Text(
                    if (ligne.modeVente == ModeVente.PAQUET) {
                        "Par paquet · Appuyer pour passer à l'unité"
                    } else {
                        "À l'unité · Appuyer pour passer au paquet"
                    }
                )
            }
        }

        Spacer(modifier = Modifier.height(14.dp))
        TextButton(
            onClick = onSupprimer,
            modifier = Modifier.fillMaxWidth(),
            colors = ButtonDefaults.textButtonColors(
                contentColor = MaterialTheme.colorScheme.error
            )
        ) {
            Icon(Icons.Default.DeleteOutline, contentDescription = null)
            Spacer(modifier = Modifier.width(8.dp))
            Text("Retirer du panier")
        }
    }
}

@Composable
private fun PhotoProduit(produit: Produit, taille: Int) {
    if (produit.photoBitmap != null) {
        Image(
            bitmap = produit.photoBitmap!!.asImageBitmap(),
            contentDescription = null,
            modifier = Modifier
                .size(taille.dp)
                .clip(RoundedCornerShape(10.dp)),
            contentScale = ContentScale.Crop
        )
    } else {
        Box(
            modifier = Modifier
                .size(taille.dp)
                .background(
                    MaterialTheme.colorScheme.surfaceVariant,
                    RoundedCornerShape(10.dp)
                ),
            contentAlignment = Alignment.Center
        ) {
            Text(
                produit.nom.take(1).uppercase(),
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

private fun formatConfidence(confidence: Float): String =
    "${(confidence * 100).toInt()} %"
