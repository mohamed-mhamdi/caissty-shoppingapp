package com.example.myapplication.presentation.auth

import android.content.Context
import android.print.PrintManager
import android.text.TextUtils
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.example.myapplication.data.remote.model.StaffAccount
import kotlinx.coroutines.launch

@Composable
fun StaffAccountDialog(viewModel: AuthViewModel, onDismiss: () -> Unit) {
    var profile by remember { mutableStateOf<com.example.myapplication.data.remote.model.ProfileResponse?>(null) }
    var shopId by remember { mutableStateOf<String?>(null) }
    var firstName by remember { mutableStateOf("") }
    var lastName by remember { mutableStateOf("") }
    var result by remember { mutableStateOf<StaffAccount?>(null) }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var printView by remember { mutableStateOf<WebView?>(null) }
    val scope = rememberCoroutineScope()
    val context = LocalContext.current

    LaunchedEffect(Unit) {
        try {
            val details = viewModel.profile()
            profile = details
            shopId = details.user.shopId ?: details.shops.firstOrNull()?.id
        } catch (exception: IllegalStateException) {
            error = exception.message
        }
    }

    DisposableEffect(Unit) {
        onDispose { printView?.destroy() }
    }

    AlertDialog(
        onDismissRequest = { if (!busy) onDismiss() },
        title = { Text(if (result == null) "Ajouter un membre" else "Compte créé") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                val staff = result
                if (staff == null) {
                    profile?.let { ShopPicker(it.shops, shopId) { selected -> shopId = selected } }
                    OutlinedTextField(firstName, { firstName = it.take(80) }, label = { Text("Prénom") },
                        enabled = !busy, singleLine = true)
                    OutlinedTextField(lastName, { lastName = it.take(80) }, label = { Text("Nom") },
                        enabled = !busy, singleLine = true)
                } else {
                    Text(staff.displayName)
                    SelectionContainer {
                        Text("Email : ${staff.email}\nMot de passe : ${staff.password}")
                    }
                    Text("Conservez ces identifiants. Le mot de passe est affiché une seule fois. Le même badge peut servir à chaque connexion jusqu’à son remplacement.")
                }
                error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            }
        },
        confirmButton = {
            val staff = result
            if (staff == null) {
                Button(enabled = !busy && firstName.isNotBlank() && lastName.isNotBlank() && shopId != null, onClick = {
                    busy = true
                    error = null
                    scope.launch {
                        try {
                            result = viewModel.createStaff(firstName, lastName, shopId)
                        } catch (exception: IllegalStateException) {
                            error = exception.message
                        } finally {
                            busy = false
                        }
                    }
                }) { Text(if (busy) "Création…" else "Créer") }
            } else {
                Button(onClick = {
                    printView?.destroy()
                    printView = printBadge(context, staff)
                }) { Text("Imprimer le badge") }
            }
        },
        dismissButton = {
            TextButton(enabled = !busy, onClick = onDismiss) {
                Text(if (result == null) "Annuler" else "Fermer")
            }
        }
    )
}

private fun printBadge(context: Context, staff: StaffAccount): WebView {
    val widths = staff.badgeBars.split(' ')
    var x = 12
    val bars = buildString {
        for (symbol in widths) {
            symbol.forEachIndexed { index, digit ->
                val width = digit.digitToInt()
                if (index % 2 == 0) append("<rect x='$x' width='$width' height='64'/>")
                x += width
            }
        }
    }
    val name = TextUtils.htmlEncode(staff.displayName)
    val html = """
        <html lang="fr"><meta charset="utf-8"><body style="font:16px sans-serif;padding:24px">
        <h1>Caissty · $name</h1><p>Dans l’application, choisissez « Scanner un badge ».</p>
        <svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 ${x + 12} 64" width="120mm" height="25mm">$bars</svg>
        </body></html>
    """.trimIndent()
    return WebView(context).apply {
        webViewClient = object : WebViewClient() {
            private var printed = false
            override fun onPageFinished(view: WebView, url: String?) {
                if (printed) return
                printed = true
                val manager = context.getSystemService(Context.PRINT_SERVICE) as PrintManager
                manager.print("Badge Caissty", view.createPrintDocumentAdapter("Badge Caissty"), null)
            }
        }
        loadDataWithBaseURL(null, html, "text/html", "UTF-8", null)
    }
}
