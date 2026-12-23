package com.example.myapplication

import androidx.hilt.navigation.compose.hiltViewModel
import dagger.hilt.android.AndroidEntryPoint
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import android.content.pm.PackageManager
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.myapplication.db.SettingsEntity
import com.example.myapplication.domain.model.SubscriptionStatus
import com.example.myapplication.model.Produit
import com.example.myapplication.presentation.auth.*
import com.example.myapplication.presentation.subscription.*
import com.example.myapplication.ui.*
import com.example.myapplication.ui.theme.*
import com.example.myapplication.viewmodel.*
import com.example.myapplication.service.ExportService
import com.example.myapplication.repository.Money
import kotlinx.coroutines.launch

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MyApplicationTheme(darkTheme = false, dynamicColor = false) {
                MainContainer()
            }
        }
    }
}

enum class Ecran { CAISSE, AJOUT, LISTE_PRODUITS, CLIENTS, CLOTURE, HISTORIQUE, STATS, PARAMETRES, A_PROPOS }

@Composable
fun MainContainer() {
    if (BuildConfig.CLASSROOM_DEMO) {
        DemoContainer()
        return
    }
    // Mode démo : l'application s'essaie sans compte ni serveur, tout reste sur le téléphone.
    var demoLocale by rememberSaveable { mutableStateOf(false) }
    if (demoLocale) {
        DemoContainer(onQuitter = { demoLocale = false })
        return
    }
    val authViewModel: AuthViewModel = hiltViewModel()
    val subStatus by authViewModel.subscriptionStatus.collectAsState()

    // Splash/Initialization
    LaunchedEffect(Unit) {
        authViewModel.checkSubscription()
    }

    when (subStatus) {
        null -> {
            Box(Modifier.fillMaxSize(), contentAlignment = androidx.compose.ui.Alignment.Center) {
                CircularProgressIndicator()
            }
        }
        SubscriptionStatus.Unauthorized -> {
            LoginScreen(
                viewModel = authViewModel,
                onLoginSuccess = { authViewModel.checkSubscription() },
                onDemo = { demoLocale = true }
            )
        }
        SubscriptionStatus.Active, is SubscriptionStatus.OfflineGrace -> {
            LaunchedEffect(authViewModel) { authViewModel.syncWhileOpen() }
            var showProfile by remember { mutableStateOf(false) }
            var showStaff by remember { mutableStateOf(false) }
            AppPrincipale(
                onLogout = { authViewModel.logout() },
                onProfile = { showProfile = true },
                onAddStaff = if (authViewModel.isOwner) ({ showStaff = true }) else null
            )
            if (showProfile) ProfileDialog(authViewModel, onDismiss = { showProfile = false })
            if (showStaff) StaffAccountDialog(authViewModel, onDismiss = { showStaff = false })
        }
        else -> {
            SubscriptionBlockingScreen(
                status = subStatus!!,
                onLogout = { authViewModel.logout() },
                onRetry = { authViewModel.checkSubscription() }
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppPrincipale(onLogout: () -> Unit = {}, onAddStaff: (() -> Unit)? = null,
                  onProfile: () -> Unit = {}, demo: Boolean = false,
                  onQuitterDemo: (() -> Unit)? = null) {
    val caisseViewModel: CaisseViewModel = viewModel()
    val settingsViewModel: SettingsViewModel = viewModel()
    val salesViewModel: SalesViewModel = viewModel()
    
    val context = LocalContext.current
    val settings by settingsViewModel.settings.collectAsState()
    val allProduits by caisseViewModel.allProduits.collectAsState()
    val allVentes by salesViewModel.allVentes.collectAsState()
    
    var ecranActuel by rememberSaveable { mutableStateOf(Ecran.CAISSE) }
    var checkoutTotal by remember { mutableStateOf<Long?>(null) }
    val clients by caisseViewModel.commerce.clients.collectAsState(emptyList())
    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)
    val scope = rememberCoroutineScope()

    var scannedCodeForAjout by remember { mutableStateOf("") }
    var showScannerOverlay by remember { mutableStateOf(false) }
    
    var produitAmodifier by remember { mutableStateOf<Produit?>(null) }
    fun navigate(target: Ecran) {
        produitAmodifier = null
        scannedCodeForAjout = ""
        showScannerOverlay = false
        ecranActuel = target
    }
    BackHandler(ecranActuel != Ecran.CAISSE && !drawerState.isOpen) {
        navigate(if (ecranActuel == Ecran.AJOUT && produitAmodifier != null) Ecran.LISTE_PRODUITS else Ecran.CAISSE)
    }

    var cameraAutorisee by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, android.Manifest.permission.CAMERA) ==
                PackageManager.PERMISSION_GRANTED
        )
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { isGranted ->
        cameraAutorisee = isGranted
        if (isGranted) {
            if (ecranActuel == Ecran.AJOUT) showScannerOverlay = true
        }
    }

    ModalNavigationDrawer(
        drawerState = drawerState,
        drawerContent = {
            ModalDrawerSheet {
                Spacer(modifier = Modifier.height(12.dp))
                NavigationDrawerItem(
                    label = { Text("Nouvelle vente") },
                    selected = ecranActuel == Ecran.CAISSE,
                    onClick = { 
                        ecranActuel = Ecran.CAISSE
                        produitAmodifier = null
                        scope.launch { drawerState.close() } 
                    },
                    icon = { Icon(Icons.Default.ShoppingCart, null) }
                )
                NavigationDrawerItem(
                    label = { Text("Ajouter un produit") },
                    selected = ecranActuel == Ecran.AJOUT && produitAmodifier == null,
                    onClick = { 
                        ecranActuel = Ecran.AJOUT
                        produitAmodifier = null
                        scope.launch { drawerState.close() } 
                    },
                    icon = { Icon(Icons.Default.Add, null) }
                )
                NavigationDrawerItem(
                    label = { Text("Liste des produits") },
                    selected = ecranActuel == Ecran.LISTE_PRODUITS,
                    onClick = { 
                        ecranActuel = Ecran.LISTE_PRODUITS
                        produitAmodifier = null
                        scope.launch { drawerState.close() } 
                    },
                    icon = { Icon(Icons.AutoMirrored.Filled.List, null) }
                )
                NavigationDrawerItem(
                    label = { Text("Historique des ventes") },
                    selected = ecranActuel == Ecran.HISTORIQUE,
                    onClick = { 
                        ecranActuel = Ecran.HISTORIQUE
                        produitAmodifier = null
                        scope.launch { drawerState.close() } 
                    },
                    icon = { Icon(Icons.Default.History, null) }
                )
                NavigationDrawerItem(label = { Text("Clients et crédit") }, selected = ecranActuel == Ecran.CLIENTS,
                    icon = { Icon(Icons.Default.Person, null) },
                    onClick = { navigate(Ecran.CLIENTS); scope.launch { drawerState.close() } })
                NavigationDrawerItem(label = { Text("Clôture de caisse") }, selected = ecranActuel == Ecran.CLOTURE,
                    icon = { Icon(Icons.Default.Lock, null) },
                    onClick = { navigate(Ecran.CLOTURE); scope.launch { drawerState.close() } })
                if (settings?.advancedStats == true) {
                    NavigationDrawerItem(
                        label = { Text("Statistiques") },
                        selected = ecranActuel == Ecran.STATS,
                        onClick = { 
                            ecranActuel = Ecran.STATS
                            produitAmodifier = null
                            scope.launch { drawerState.close() } 
                        },
                        icon = { Icon(Icons.Default.BarChart, null) }
                    )
                }
                HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
                NavigationDrawerItem(
                    label = { Text("Paramètres") },
                    selected = ecranActuel == Ecran.PARAMETRES,
                    onClick = { 
                        ecranActuel = Ecran.PARAMETRES
                        produitAmodifier = null
                        scope.launch { drawerState.close() } 
                    },
                    icon = { Icon(Icons.Default.Settings, null) }
                )
                NavigationDrawerItem(
                    label = { Text("À propos") },
                    selected = ecranActuel == Ecran.A_PROPOS,
                    onClick = { 
                        ecranActuel = Ecran.A_PROPOS
                        produitAmodifier = null
                        scope.launch { drawerState.close() } 
                    },
                    icon = { Icon(Icons.Default.Info, null) }
                )
                if (onAddStaff != null) {
                    NavigationDrawerItem(
                        label = { Text("Ajouter un membre de l’équipe") },
                        selected = false,
                        onClick = {
                            scope.launch { drawerState.close() }
                            onAddStaff()
                        },
                        icon = { Icon(Icons.Default.PersonAdd, null) }
                    )
                }
                if (!demo) NavigationDrawerItem(
                    label = { Text("Profil") },
                    selected = false,
                    onClick = {
                        scope.launch { drawerState.close() }
                        onProfile()
                    },
                    icon = { Icon(Icons.Default.Person, null) }
                )
                if (demo && onQuitterDemo != null) NavigationDrawerItem(
                    label = { Text("Quitter la démo") },
                    selected = false,
                    onClick = {
                        scope.launch { drawerState.close() }
                        onQuitterDemo()
                    },
                    icon = { Icon(Icons.AutoMirrored.Filled.ExitToApp, null) }
                )
                if (!demo) NavigationDrawerItem(
                    label = { Text("Se déconnecter") },
                    selected = false,
                    onClick = {
                        scope.launch { drawerState.close() }
                        onLogout()
                    },
                    icon = { Icon(Icons.AutoMirrored.Filled.ExitToApp, null) }
                )
            }
        }
    ) {
        Scaffold(
            bottomBar = {
                NavigationBar {
                    listOf(Triple(Ecran.CAISSE, "Vente", Icons.Default.ShoppingCart),
                        Triple(Ecran.LISTE_PRODUITS, "Produits", Icons.AutoMirrored.Filled.List),
                        Triple(Ecran.CLIENTS, "Clients", Icons.Default.Person),
                        Triple(Ecran.HISTORIQUE, "Suivi", Icons.Default.History)).forEach { (page, label, icon) ->
                        val selected = ecranActuel == page ||
                            (page == Ecran.LISTE_PRODUITS && ecranActuel == Ecran.AJOUT) ||
                            (page == Ecran.HISTORIQUE && ecranActuel in listOf(Ecran.CLOTURE, Ecran.STATS))
                        NavigationBarItem(selected, { navigate(page) },
                            icon = { Icon(icon, null) }, label = { Text(label) })
                    }
                }
            },
            topBar = {
                TopAppBar(
                    title = {
                        Text(
                            when {
                                ecranActuel == Ecran.CLIENTS -> "Clients"
                                ecranActuel == Ecran.CLOTURE -> "Clôture de caisse"
                                demo && ecranActuel == Ecran.CAISSE -> "Caissty Démo"
                                produitAmodifier != null -> "✏️ Modifier"
                                ecranActuel == Ecran.CAISSE -> "🧾 Caisse"
                                ecranActuel == Ecran.AJOUT -> "🛒 Ajouter"
                                ecranActuel == Ecran.LISTE_PRODUITS -> "📦 Produits"
                                ecranActuel == Ecran.HISTORIQUE -> "📜 Historique"
                                ecranActuel == Ecran.STATS -> "📈 Stats"
                                ecranActuel == Ecran.PARAMETRES -> "⚙️ Paramètres"
                                else -> "ℹ️ À propos"
                            },
                            fontWeight = FontWeight.Bold
                        )
                    },
                    navigationIcon = {
                        IconButton(onClick = { scope.launch { drawerState.open() } }) {
                            Icon(Icons.Default.Menu, contentDescription = "Menu")
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = VertPrincipal,
                        titleContentColor = Color.White,
                        navigationIconContentColor = Color.White
                    )
                )
            }
        ) { padding ->
            Surface(modifier = Modifier.padding(padding)) {
                when (ecranActuel) {
                    Ecran.CAISSE -> EcranCaisse(
                        panier = caisseViewModel.panier,
                        produits = allProduits,
                        settings = settings ?: SettingsEntity(),
                        sparkleActive = caisseViewModel.sparkleActive.value,
                        flashActive = caisseViewModel.flashActive.value,
                        onBarcodeDetected = { code -> if (checkoutTotal == null) caisseViewModel.scanProduit(code) },
                        onCodeManuelValide = { code -> caisseViewModel.scanProduit(code) },
                        onReconnaitreProduit = { bitmap ->
                            caisseViewModel.reconnaitreProduit(bitmap)
                        },
                        onCheckout = { checkoutTotal = caisseViewModel.panier.lignes.sumOf {
                            Money.fromDinars(it.prixUnitaire) * it.quantite
                        } },
                        onQuickAdd = caisseViewModel::ajouterProduit,
                        demo = demo,
                        scannerPaused = checkoutTotal != null,
                        cameraAutorisee = cameraAutorisee,
                        onDemanderCamera = {
                            permissionLauncher.launch(android.Manifest.permission.CAMERA)
                        },
                        codeInconnu = caisseViewModel.codeInconnu.value,
                        onAjouterCodeInconnu = { code ->
                            caisseViewModel.ignorerCodeInconnu()
                            produitAmodifier = null
                            scannedCodeForAjout = code
                            ecranActuel = Ecran.AJOUT
                        },
                        onIgnorerCodeInconnu = { caisseViewModel.ignorerCodeInconnu() }
                    )
                    Ecran.AJOUT -> EcranAjout(
                        produits = allProduits,
                        produitAmodifier = produitAmodifier,
                        initialCodeBarre = scannedCodeForAjout,
                        settings = settings ?: SettingsEntity(),
                        onEnregistrer = { 
                            val returnToSale = scannedCodeForAjout.isNotBlank() &&
                                caisseViewModel.panier.lignes.isNotEmpty() && produitAmodifier == null
                            caisseViewModel.enregistrerProduit(it)
                            scannedCodeForAjout = "" 
                            if (returnToSale) {
                                ecranActuel = Ecran.CAISSE
                            } else if (produitAmodifier != null) {
                                ecranActuel = Ecran.LISTE_PRODUITS
                                produitAmodifier = null
                            }
                        },
                        onScannerClic = {
                            if (cameraAutorisee) showScannerOverlay = true
                            else permissionLauncher.launch(android.Manifest.permission.CAMERA)
                        },
                        onCodeBarreScanne = { code -> caisseViewModel.chercherDansCatalogue(code) }
                    )
                    Ecran.LISTE_PRODUITS -> ProduitListScreen(
                        produits = allProduits,
                        onAdd = { navigate(Ecran.AJOUT) },
                        onEdit = { 
                            produitAmodifier = it
                            ecranActuel = Ecran.AJOUT
                        },
                        onDelete = { caisseViewModel.supprimerProduit(it) }
                    )
                    Ecran.HISTORIQUE -> HistoryScreen(
                        viewModel = salesViewModel,
                        onClosing = { navigate(Ecran.CLOTURE) },
                        onStats = if (settings?.advancedStats == true) ({ navigate(Ecran.STATS) }) else null
                    )
                    Ecran.CLIENTS -> ClientsScreen(caisseViewModel.commerce)
                    Ecran.CLOTURE -> CashClosingScreen(caisseViewModel.commerce)
                    Ecran.STATS -> StatsScreen(
                        viewModel = salesViewModel
                    )
                    Ecran.PARAMETRES -> SettingsScreen(
                        settings = settings ?: SettingsEntity(),
                        onSettingsChanged = { settingsViewModel.updateSettings(it) },
                        onExportProducts = {
                            ExportService(context).exportToCSV(allProduits)
                        },
                        onExportSales = {
                            ExportService(context).exportSalesToCSV(allVentes)
                        }
                    )
                    Ecran.A_PROPOS -> Box(Modifier.fillMaxSize(), contentAlignment = androidx.compose.ui.Alignment.Center) {
                        Column(horizontalAlignment = androidx.compose.ui.Alignment.CenterHorizontally) {
                            Text("Caissty v1.0", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
                            Text("Développé pour les commerçants.", color = Color.Gray)
                        }
                    }
                }
            }
        }

        checkoutTotal?.let { total ->
            CheckoutDialog(total, clients, caisseViewModel.checkoutBusy, { checkoutTotal = null }) { client, amount, done ->
                caisseViewModel.encaisser(settings?.stockManagement == true, client, amount, done)
            }
        }
        if (showScannerOverlay && ecranActuel == Ecran.AJOUT) {
            BarcodeScannerView(
                onBarcodeDetected = { code ->
                    scannedCodeForAjout = code
                    showScannerOverlay = false
                },
                onClose = { showScannerOverlay = false }
            )
        }
    }
}
