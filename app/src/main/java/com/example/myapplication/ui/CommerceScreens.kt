package com.example.myapplication.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.myapplication.db.Client
import com.example.myapplication.repository.CashDay
import com.example.myapplication.repository.CommerceError
import com.example.myapplication.repository.CommerceRepository
import com.example.myapplication.repository.Money
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import java.text.DateFormat
import java.util.Date

@Composable
private fun AmountField(label: String, value: String, onChange: (String) -> Unit) {
    OutlinedTextField(value, onChange, Modifier.fillMaxWidth(), label = { Text(label) },
        singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal))
}

@Composable
private fun LargeAction(label: String, enabled: Boolean = true, action: () -> Unit) {
    Button(action, Modifier.fillMaxWidth().heightIn(min = 54.dp), enabled = enabled) { Text(label) }
}

@Composable
private fun Message(message: String?) {
    if (message != null) Text(message, color = MaterialTheme.colorScheme.error)
}

@Composable
fun CheckoutDialog(total: Long, clients: List<Client>, busy: Boolean, onDismiss: () -> Unit,
                   save: (Long?, Long?, (Long?, String?) -> Unit) -> Unit) {
    var credit by rememberSaveable { mutableStateOf(false) }
    var received by rememberSaveable { mutableStateOf("") }
    var selectedId by rememberSaveable { mutableStateOf<Long?>(null) }
    var error by rememberSaveable { mutableStateOf<String?>(null) }
    var saleId by rememberSaveable { mutableStateOf<Long?>(null) }
    val amount = Money.parse(received)
    val selected = clients.firstOrNull { it.id == selectedId }
    val change = amount?.minus(total)
    AlertDialog(
        onDismissRequest = { if (!busy) onDismiss() },
        title = { Text(if (saleId == null) "Encaisser" else "Vente enregistrée") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(Money.label(total), style = MaterialTheme.typography.headlineLarge, fontWeight = FontWeight.Bold)
                if (saleId != null) {
                    Text("Vente n° ${saleId}")
                    Text(if (credit) "Ajoutée au crédit client." else "Monnaie rendue · ${Money.label(change ?: 0L)}")
                } else {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(!credit, { credit = false; error = null }, { Text("Espèces") }, enabled = !busy)
                        FilterChip(credit, { credit = true; error = null }, { Text("Crédit / Kridi") }, enabled = !busy)
                    }
                    if (credit) {
                        if (clients.isEmpty()) Text("Ajoutez d’abord un client dans l’onglet Clients.")
                        clients.forEach { client ->
                            FilterChip(client.id == selectedId, { selectedId = client.id }, { Text(client.name) }, enabled = !busy)
                        }
                        if (selected != null) Text("Nouveau solde · ${Money.label(selected.balance + total)}")
                        Text("Cette vente ne fait pas entrer d’espèces.")
                    } else {
                        AmountField("Montant reçu (DT)", received) { if (!busy) received = it }
                        TextButton({ received = Money.label(total).removeSuffix(" DT") },
                            Modifier.heightIn(min = 48.dp), enabled = !busy) { Text("Montant exact") }
                        if (change != null && change >= 0) Text("À rendre · ${Money.label(change)}", fontWeight = FontWeight.Bold)
                        if (received.isNotEmpty() && (change == null || change < 0))
                            Message("Saisissez un montant valide, au moins égal au total.")
                    }
                    Message(error)
                }
            }
        },
        confirmButton = {
            val canSave = if (credit) selected != null else change != null && change >= 0
            Button(onClick = {
                if (saleId != null) onDismiss()
                else if (!busy) save(if (credit) selectedId else null, amount) { id, issue ->
                    saleId = id
                    error = issue
                }
            }, modifier = Modifier.heightIn(min = 48.dp), enabled = !busy && (saleId != null || canSave)) {
                Text(when { saleId != null -> "Nouvelle vente"; busy -> "Enregistrement…"; else -> "Confirmer" })
            }
        },
        dismissButton = {
            if (saleId == null) TextButton(onDismiss, Modifier.heightIn(min = 48.dp), enabled = !busy) { Text("Retour") }
        }
    )
}

@Composable
fun ClientsScreen(repo: CommerceRepository) {
    val clients by repo.clients.collectAsState(emptyList())
    var id by rememberSaveable { mutableStateOf<Long?>(null) }
    var name by rememberSaveable { mutableStateOf("") }
    var query by rememberSaveable { mutableStateOf("") }
    var amount by rememberSaveable { mutableStateOf("") }
    var error by rememberSaveable { mutableStateOf<String?>(null) }
    var add by rememberSaveable { mutableStateOf(false) }
    var repay by rememberSaveable { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val selected = clients.firstOrNull { it.id == id }
    fun run(action: suspend () -> Unit) {
        if (busy) return
        busy = true
        error = null
        scope.launch {
            try { action() }
            catch (cancelled: CancellationException) { throw cancelled }
            catch (e: Exception) { error = (e as? CommerceError)?.message ?: "Impossible d’enregistrer. Réessayez." }
            finally { busy = false }
        }
    }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)) {
        if (selected == null && !add) {
            Text("Crédit à récupérer", style = MaterialTheme.typography.titleLarge)
            Text(Money.label(clients.sumOf { it.balance }), style = MaterialTheme.typography.headlineMedium)
            LargeAction("Ajouter un client") { add = true; error = null }
            if (clients.isEmpty()) Text("Ajoutez votre premier client pour suivre son crédit.")
            else OutlinedTextField(query, { query = it }, Modifier.fillMaxWidth(),
                label = { Text("Rechercher un client") }, singleLine = true)
            val matches = clients.filter { it.name.contains(query.trim(), ignoreCase = true) }
            if (clients.isNotEmpty() && matches.isEmpty()) Text("Aucun client trouvé.")
            matches.forEach { client ->
                OutlinedButton({ id = client.id; error = null }, Modifier.fillMaxWidth().heightIn(min = 52.dp)) {
                    Text(client.name, Modifier.weight(1f))
                    Text(Money.label(client.balance), fontWeight = FontWeight.Bold)
                }
            }
        } else if (add) {
            TextButton({ add = false; error = null }, enabled = !busy) { Text("Retour aux clients") }
            OutlinedTextField(name, { name = it }, Modifier.fillMaxWidth(), label = { Text("Nom du client") }, singleLine = true)
            LargeAction("Enregistrer le client", name.isNotBlank() && !busy) { run {
                id = repo.createClient(name)
                add = false
                name = ""
            } }
        } else if (selected != null) {
            val flow = remember(selected.id) { repo.movements(selected.id) }
            val movements by flow.collectAsState(emptyList())
            TextButton({ id = null; repay = false; amount = ""; error = null }, enabled = !busy) { Text("Retour aux clients") }
            Text(selected.name, style = MaterialTheme.typography.titleLarge)
            Text("Reste à payer · ${Money.label(selected.balance)}", style = MaterialTheme.typography.headlineSmall)
            if (repay) {
                AmountField("Montant reçu en espèces (DT)", amount) { amount = it }
                val value = Money.parse(amount)
                if (amount.isNotBlank() && (value == null || value <= 0 || value > selected.balance))
                    Message("Saisissez un montant positif qui ne dépasse pas le solde.")
                LargeAction("Confirmer le remboursement", value != null && value > 0 && value <= selected.balance && !busy) {
                    run { repo.repay(selected.id, requireNotNull(value)); repay = false; amount = "" }
                }
            } else if (selected.balance > 0) LargeAction("Remboursement") { repay = true; error = null }
            HorizontalDivider()
            if (movements.isEmpty()) Text("Aucun mouvement pour ce client.")
            movements.forEach { movement ->
                ListItem(
                    headlineContent = { Text(if (movement.amount > 0) "Vente à crédit n° ${movement.saleId}" else "Remboursement") },
                    supportingContent = { Text(DateFormat.getDateTimeInstance().format(Date(movement.time))) },
                    trailingContent = { Text(Money.label(movement.amount)) })
            }
        }
        Message(error)
    }
}

@Composable
fun CashClosingScreen(repo: CommerceRepository) {
    val day = remember { CashDay.at() }
    val sales by remember(day) { repo.cashSales(day) }.collectAsState(0L)
    val repayments by remember(day) { repo.repayments(day) }.collectAsState(0L)
    val saved by remember(day) { repo.closing(day) }.collectAsState(null)
    var opening by rememberSaveable { mutableStateOf("0") }
    var counted by rememberSaveable { mutableStateOf("") }
    var note by rememberSaveable { mutableStateOf("") }
    var error by rememberSaveable { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    var confirm by rememberSaveable { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val record = saved
    val openingValue = Money.parse(opening)
    val countedValue = Money.parse(counted)
    val expected = record?.expected ?: ((openingValue ?: 0) + sales + repayments)
    val difference = record?.difference ?: countedValue?.minus(expected)
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Journée du ${DateFormat.getDateInstance().format(Date(day.start))}", style = MaterialTheme.typography.titleLarge)
        Text("Ventes en espèces · ${Money.label(record?.sales ?: sales)}")
        Text("Remboursements reçus · ${Money.label(record?.repayments ?: repayments)}")
        Text("Les ventes à crédit n’entrent pas dans les espèces attendues.")
        if (record == null) AmountField("Fonds de départ (DT)", opening) { opening = it }
        else Text("Fonds de départ · ${Money.label(record.opening)}")
        HorizontalDivider()
        Text("Espèces attendues · ${Money.label(expected)}", style = MaterialTheme.typography.titleLarge)
        if (record == null) AmountField("Espèces comptées (DT)", counted) { counted = it }
        else Text("Espèces comptées · ${Money.label(record.counted)}")
        if (difference != null) Text("Écart · ${Money.label(difference)}", fontWeight = FontWeight.Bold)
        if (record == null) {
            if (difference != null && difference != 0L) {
                OutlinedTextField(note, { note = it }, Modifier.fillMaxWidth(), label = { Text("Motif de l’écart") })
            }
            LargeAction("Clôturer la journée",
                openingValue != null && countedValue != null && (difference == 0L || note.isNotBlank()) && !busy) { confirm = true }
        } else {
            if (record.note.isNotBlank()) Text("Motif · ${record.note}")
            Text("Journée clôturée", fontWeight = FontWeight.Bold)
        }
        Message(error)
    }
    if (confirm) AlertDialog(onDismissRequest = { confirm = false },
        title = { Text("Confirmer la clôture ?") },
        text = { Text("Les ventes et remboursements de cette journée seront bloqués après la clôture.") },
        dismissButton = { TextButton({ confirm = false }) { Text("Vérifier") } },
        confirmButton = {
            Button({
                if (!busy && openingValue != null && countedValue != null) {
                    busy = true
                    confirm = false
                    error = null
                    scope.launch {
                        try { repo.close(day, openingValue, countedValue, if (difference == 0L) "" else note) }
                        catch (cancelled: CancellationException) { throw cancelled }
                        catch (e: Exception) { error = (e as? CommerceError)?.message ?: "Clôture non enregistrée. Réessayez." }
                        finally { busy = false }
                    }
                }
            }) { Text("Confirmer") }
        })
}
