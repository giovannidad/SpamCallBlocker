package it.spamblocker.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import android.Manifest
import android.content.pm.PackageManager
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import it.spamblocker.data.CountryMode
import it.spamblocker.data.ListType
import it.spamblocker.data.LogEntry
import it.spamblocker.data.NumberList
import it.spamblocker.data.PhoneNumbers
import it.spamblocker.data.Repository
import java.text.DateFormat
import java.util.Date

// ======================= STATO =======================

@Composable
fun StatusScreen(repo: Repository, hasRole: Boolean, onRequestRole: () -> Unit, modifier: Modifier) {
    val settings by repo.settings.collectAsStateWithLifecycle()
    val lists by repo.lists.collectAsStateWithLifecycle()
    val log by repo.log.collectAsStateWithLifecycle()

    Column(
        modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text("Blocca Chiamate", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)

        if (!hasRole) {
            Card(colors = CardDefaults.cardColors(containerColor = Color(0xFFFFEBEE))) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("⚠️ Protezione non attiva", fontWeight = FontWeight.Bold)
                    Text(
                        "Per rifiutare le chiamate in automatico l'app deve essere impostata come " +
                            "\"App ID chiamante e spam\" (filtro chiamate) predefinita."
                    )
                    Button(onClick = onRequestRole) { Text("Attiva protezione") }
                }
            }
        } else {
            Card(colors = CardDefaults.cardColors(containerColor = Color(0xFFE8F5E9))) {
                Text("✅ App impostata come filtro chiamate", Modifier.padding(16.dp), fontWeight = FontWeight.Bold)
            }
        }

        SwitchRow(
            title = "Blocco attivo",
            subtitle = "Interruttore generale",
            checked = settings.enabled,
            onChange = { v -> repo.updateSettings { it.copy(enabled = v) } },
        )
        WhitelistModeRows(repo)
        SwitchRow(
            title = "Blocca numeri nascosti",
            subtitle = "Chiamate con numero privato / sconosciuto",
            checked = settings.blockHidden,
            onChange = { v -> repo.updateSettings { it.copy(blockHidden = v) } },
        )
        SwitchRow(
            title = "Icona nella barra di stato",
            subtitle = "Mostra lo scudo in alto quando la protezione è attiva",
            checked = settings.showStatusIcon,
            onChange = { v -> repo.updateSettings { it.copy(showStatusIcon = v) } },
        )

        HorizontalDivider()
        val countryText = when {
            settings.whitelistOnly -> "Modalità solo white list attiva: il blocco per paese non serve"
            !settings.countryBlockingEnabled -> "Blocco per paese disattivato"
            settings.countryMode == CountryMode.ALLOWED_ONLY -> "Consentiti solo: " +
                settings.allowedCountries.joinToString(" ") { PhoneNumbers.flag(it) + " +" + PhoneNumbers.dialCode(it) } +
                " — tutti gli altri paesi bloccati"
            else -> "Bloccati ${settings.blockedCountries.size} paesi selezionati"
        }
        Text("🌍 $countryText")
        val blockLists = lists.filter { it.enabled && it.type == ListType.BLOCK }
        val allowLists = lists.filter { it.enabled && it.type == ListType.ALLOW }
        Text("🚫 ${blockLists.sumOf { it.entries.size }} numeri in ${blockLists.size} black list attive")
        Text("✅ ${allowLists.sumOf { it.entries.size }} numeri in ${allowLists.size} white list attive")
        Text("🕑 ${log.size} chiamate bloccate nel registro")

        HorizontalDivider()
        Text(
            "Nota: le white list hanno la precedenza su tutto, quindi puoi bloccare l'estero " +
                "ma lasciar passare singoli numeri stranieri che conosci.",
            style = MaterialTheme.typography.bodySmall,
        )

        HorizontalDivider()
        AboutSection()
    }
}

@Composable
private fun WhitelistModeRows(repo: Repository) {
    val settings by repo.settings.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val contactsPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (!granted) repo.updateSettings { it.copy(whitelistAllowContacts = false) }
    }
    fun ensureContactsPermission() {
        if (context.checkSelfPermission(Manifest.permission.READ_CONTACTS) != PackageManager.PERMISSION_GRANTED) {
            contactsPermission.launch(Manifest.permission.READ_CONTACTS)
        }
    }
    SwitchRow(
        title = "Modalità solo white list",
        subtitle = "Squillano solo i numeri nelle white list: tutte le altre chiamate vengono rifiutate",
        checked = settings.whitelistOnly,
        onChange = { v ->
            repo.updateSettings { it.copy(whitelistOnly = v) }
            if (v && settings.whitelistAllowContacts) ensureContactsPermission()
        },
    )
    if (settings.whitelistOnly) {
        Row(Modifier.padding(start = 16.dp)) {
            SwitchRow(
                title = "Consenti anche i contatti in rubrica",
                subtitle = "I numeri salvati in rubrica passano sempre",
                checked = settings.whitelistAllowContacts,
                onChange = { v ->
                    repo.updateSettings { it.copy(whitelistAllowContacts = v) }
                    if (v) ensureContactsPermission()
                },
            )
        }
        val wl = repo.lists.collectAsStateWithLifecycle().value.filter { it.enabled && it.type == ListType.ALLOW }
        if (wl.isEmpty()) {
            Text(
                "⚠️ Non hai white list attive: crea una lista \"White list\" nella scheda Liste.",
                style = MaterialTheme.typography.bodySmall,
                color = Color(0xFFC62828),
            )
        }
    }
}

const val REPO_URL = "https://github.com/giovannidad/SpamCallBlocker"

@Composable
private fun AboutSection() {
    val context = LocalContext.current
    val uriHandler = LocalUriHandler.current
    val version = remember {
        runCatching { context.packageManager.getPackageInfo(context.packageName, 0).versionName }
            .getOrNull() ?: "?"
    }
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text("ℹ️ Informazioni", fontWeight = FontWeight.SemiBold)
        Text("Versione $version", style = MaterialTheme.typography.bodyMedium)
        Text(
            "GitHub: github.com/giovannidad/SpamCallBlocker",
            color = MaterialTheme.colorScheme.primary,
            textDecoration = TextDecoration.Underline,
            modifier = Modifier.clickable { uriHandler.openUri(REPO_URL) }.padding(vertical = 4.dp),
        )
    }
}

@Composable
private fun SwitchRow(title: String, subtitle: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable { onChange(!checked) }.padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, fontWeight = FontWeight.SemiBold)
            Text(subtitle, style = MaterialTheme.typography.bodySmall)
        }
        Switch(checked = checked, onCheckedChange = onChange)
    }
}

// ======================= PAESI =======================

@Composable
fun CountriesScreen(repo: Repository, modifier: Modifier) {
    val settings by repo.settings.collectAsStateWithLifecycle()
    var editAllowed by rememberSaveable { mutableStateOf(false) }

    if (editAllowed) {
        BackHandler { editAllowed = false }
        Column(modifier.fillMaxSize().padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Paesi consentiti", style = MaterialTheme.typography.headlineSmall, modifier = Modifier.weight(1f))
                Button(onClick = { editAllowed = false }) { Text("Fatto") }
            }
            Text("Le chiamate da questi prefissi passano sempre.", style = MaterialTheme.typography.bodySmall)
            CountryPicker(
                selected = settings.allowedCountries,
                exclude = emptySet(),
                onToggle = { region ->
                    repo.updateSettings { s ->
                        val next = if (region in s.allowedCountries) s.allowedCountries - region else s.allowedCountries + region
                        // almeno un paese consentito
                        if (next.isEmpty()) s else s.copy(allowedCountries = next, blockedCountries = s.blockedCountries - next)
                    }
                },
            )
        }
        return
    }

    Column(modifier.fillMaxSize().padding(horizontal = 16.dp)) {
        Spacer(Modifier.height(16.dp))
        SwitchRow(
            title = "Blocco per paese",
            subtitle = "Rifiuta le chiamate in base al prefisso internazionale",
            checked = settings.countryBlockingEnabled,
            onChange = { v -> repo.updateSettings { it.copy(countryBlockingEnabled = v) } },
        )

        Card(Modifier.fillMaxWidth().padding(vertical = 8.dp).clickable { editAllowed = true }) {
            Column(Modifier.padding(16.dp)) {
                Text("✅ Paesi consentiti", fontWeight = FontWeight.SemiBold)
                Text(
                    settings.allowedCountries.sortedBy { PhoneNumbers.countryName(it) }.joinToString(", ") {
                        "${PhoneNumbers.flag(it)} ${PhoneNumbers.countryName(it)} (+${PhoneNumbers.dialCode(it)})"
                    }
                )
                Text("Tocca per modificare", style = MaterialTheme.typography.bodySmall)
            }
        }
        if (!settings.countryBlockingEnabled) return@Column

        RadioRow(
            "Blocca tutti gli altri paesi",
            "Passano solo i numeri dei paesi consentiti",
            settings.countryMode == CountryMode.ALLOWED_ONLY,
        ) { repo.updateSettings { it.copy(countryMode = CountryMode.ALLOWED_ONLY) } }
        RadioRow(
            "Blocca solo i paesi selezionati",
            "${settings.blockedCountries.size} selezionati",
            settings.countryMode == CountryMode.SELECTED,
        ) { repo.updateSettings { it.copy(countryMode = CountryMode.SELECTED) } }

        if (settings.countryMode != CountryMode.SELECTED) return@Column

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            TextButton(onClick = {
                repo.updateSettings { s ->
                    s.copy(blockedCountries = PhoneNumbers.allCountries.map { it.region }.toSet() - s.allowedCountries)
                }
            }) { Text("Seleziona tutti") }
            TextButton(onClick = { repo.updateSettings { it.copy(blockedCountries = emptySet()) } }) {
                Text("Deseleziona tutti")
            }
        }
        CountryPicker(
            selected = settings.blockedCountries,
            exclude = settings.allowedCountries,
            onToggle = { region ->
                repo.updateSettings { s ->
                    s.copy(blockedCountries = if (region in s.blockedCountries) s.blockedCountries - region else s.blockedCountries + region)
                }
            },
        )
    }
}

/** Elenco paesi con ricerca e caselle di selezione. */
@Composable
fun CountryPicker(
    selected: Set<String>,
    exclude: Set<String>,
    onToggle: (String) -> Unit,
    modifier: Modifier = Modifier,
    pinned: String? = null,
) {
    var query by rememberSaveable { mutableStateOf("") }
    Column(modifier) {
        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            label = { Text("Cerca paese o prefisso") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
        val q = query.trim().removePrefix("+").lowercase()
        val countries = remember(q, exclude, pinned) {
            PhoneNumbers.allCountries
                .filter {
                    it.region !in exclude &&
                        (q.isEmpty() || it.name.lowercase().contains(q) || it.dialCode.toString().startsWith(q) ||
                            it.region.lowercase() == q)
                }
                .sortedBy { if (it.region == pinned) 0 else 1 }
        }
        LazyColumn(Modifier.fillMaxSize()) {
            items(countries, key = { it.region }) { c ->
                val checked = c.region in selected
                Row(
                    Modifier.fillMaxWidth().clickable { onToggle(c.region) },
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Checkbox(checked = checked, onCheckedChange = null, modifier = Modifier.padding(12.dp))
                    Text("${PhoneNumbers.flag(c.region)}  ${c.name}", Modifier.weight(1f))
                    Text("+${c.dialCode}", style = MaterialTheme.typography.bodySmall)
                }
            }
        }
    }
}

@Composable
private fun RadioRow(title: String, subtitle: String, selected: Boolean, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RadioButton(selected = selected, onClick = onClick)
        Column {
            Text(title, fontWeight = FontWeight.SemiBold)
            Text(subtitle, style = MaterialTheme.typography.bodySmall)
        }
    }
}

// ======================= LISTE =======================

@Composable
fun ListsScreen(repo: Repository, modifier: Modifier) {
    val lists by repo.lists.collectAsStateWithLifecycle()
    var openId by rememberSaveable { mutableStateOf<String?>(null) }
    var showCreate by remember { mutableStateOf(false) }

    val open = lists.firstOrNull { it.id == openId }
    if (open != null) {
        BackHandler { openId = null }
        ListDetailScreen(repo, open, onBack = { openId = null }, modifier)
        return
    }

    Column(modifier.fillMaxSize().padding(16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Le mie liste", style = MaterialTheme.typography.headlineSmall, modifier = Modifier.weight(1f))
            Button(onClick = { showCreate = true }) { Text("+ Nuova lista") }
        }
        Spacer(Modifier.height(12.dp))
        if (lists.isEmpty()) {
            Text(
                "Nessuna lista. Crea una \"Black list\" per rifiutare numeri specifici, " +
                    "o una \"White list\" per far passare numeri che altrimenti verrebbero bloccati.",
            )
        }
        LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items(lists, key = { it.id }) { l ->
                val st = listStyle(l.type)
                Card(
                    Modifier.fillMaxWidth().clickable { openId = l.id },
                    colors = CardDefaults.cardColors(containerColor = st.container),
                    border = BorderStroke(2.dp, st.color),
                ) {
                    Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            TypeBadge(l.type)
                            Spacer(Modifier.height(6.dp))
                            Text(l.name, fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.titleMedium)
                            Text("${l.entries.size} numeri", style = MaterialTheme.typography.bodySmall)
                        }
                        Switch(checked = l.enabled, onCheckedChange = { repo.setListEnabled(l.id, it) })
                    }
                }
            }
        }
    }

    if (showCreate) {
        ListEditDialog(
            title = "Nuova lista",
            initialName = "",
            initialType = ListType.BLOCK,
            onDismiss = { showCreate = false },
            isNew = true,
            onConfirm = { name, type ->
                openId = repo.createList(name, type).id
                showCreate = false
            },
        )
    }
}

/** Colori e testi associati al tipo di lista, usati ovunque per renderlo riconoscibile. */
private data class ListStyle(val color: Color, val container: Color, val title: String, val icon: String, val meaning: String)

private fun listStyle(type: ListType) = when (type) {
    ListType.BLOCK -> ListStyle(
        color = Color(0xFFC62828), container = Color(0xFFFFEBEE), title = "BLACK LIST", icon = "🚫",
        meaning = "I numeri di questa lista vengono sempre rifiutati",
    )
    ListType.ALLOW -> ListStyle(
        color = Color(0xFF2E7D32), container = Color(0xFFE8F5E9), title = "WHITE LIST", icon = "✅",
        meaning = "I numeri di questa lista passano sempre, anche se il loro paese è bloccato",
    )
}

@Composable
private fun TypeBadge(type: ListType) {
    val st = listStyle(type)
    Text(
        "${st.icon} ${st.title}",
        color = Color.White,
        fontWeight = FontWeight.Bold,
        style = MaterialTheme.typography.labelMedium,
        modifier = Modifier
            .background(st.color, RoundedCornerShape(50))
            .padding(horizontal = 10.dp, vertical = 3.dp),
    )
}

/** Scheda grande e selezionabile per scegliere il tipo di lista. */
@Composable
private fun TypeOption(type: ListType, selected: Boolean, onClick: () -> Unit) {
    val st = listStyle(type)
    Card(
        Modifier.fillMaxWidth().clickable(onClick = onClick),
        colors = CardDefaults.cardColors(containerColor = if (selected) st.container else MaterialTheme.colorScheme.surface),
        border = BorderStroke(if (selected) 3.dp else 1.dp, if (selected) st.color else Color(0xFFBDBDBD)),
    ) {
        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            RadioButton(
                selected = selected,
                onClick = onClick,
                colors = RadioButtonDefaults.colors(selectedColor = st.color),
            )
            Column(Modifier.weight(1f)) {
                Text(
                    "${st.icon} ${st.title}",
                    color = st.color,
                    fontWeight = FontWeight.Bold,
                    style = MaterialTheme.typography.titleMedium,
                )
                Text(st.meaning, style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}

@Composable
private fun ListEditDialog(
    title: String,
    initialName: String,
    initialType: ListType,
    onDismiss: () -> Unit,
    isNew: Boolean = false,
    onConfirm: (String, ListType) -> Unit,
) {
    var name by remember { mutableStateOf(initialName) }
    var type by remember { mutableStateOf(initialType) }
    val st = listStyle(type)
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Che tipo di lista vuoi creare?", fontWeight = FontWeight.SemiBold)
                TypeOption(ListType.BLOCK, type == ListType.BLOCK) { type = ListType.BLOCK }
                TypeOption(ListType.ALLOW, type == ListType.ALLOW) { type = ListType.ALLOW }
                OutlinedTextField(
                    name, { name = it },
                    label = { Text("Nome della lista") },
                    placeholder = { Text(if (type == ListType.BLOCK) "es. Call center" else "es. Amici all'estero") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            Button(
                enabled = name.isNotBlank(),
                onClick = { onConfirm(name, type) },
                colors = ButtonDefaults.buttonColors(containerColor = st.color),
            ) { Text(if (isNew) "Crea ${st.title.lowercase()}" else "Salva") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Annulla") } },
    )
}

@Composable
private fun ListDetailScreen(repo: Repository, list: NumberList, onBack: () -> Unit, modifier: Modifier) {
    val context = LocalContext.current
    var number by rememberSaveable { mutableStateOf("") }
    var label by rememberSaveable { mutableStateOf("") }
    var showEdit by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }

    Column(modifier.fillMaxSize().padding(16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = onBack) { Text("← Indietro") }
            Spacer(Modifier.weight(1f))
            TextButton(onClick = { showEdit = true }) { Text("Modifica") }
            TextButton(onClick = { confirmDelete = true }) { Text("Elimina", color = Color(0xFFC62828)) }
        }
        val st = listStyle(list.type)
        Card(
            Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = st.container),
            border = BorderStroke(2.dp, st.color),
        ) {
            Column(Modifier.padding(12.dp)) {
                TypeBadge(list.type)
                Spacer(Modifier.height(6.dp))
                Text(list.name, style = MaterialTheme.typography.headlineSmall)
                Text(st.meaning, style = MaterialTheme.typography.bodySmall)
            }
        }
        SwitchRow("Lista attiva", if (list.type == ListType.BLOCK) "I numeri verranno rifiutati" else "I numeri passeranno sempre", list.enabled) {
            repo.setListEnabled(list.id, it)
        }

        OutlinedTextField(
            value = number,
            onValueChange = { number = it },
            label = { Text("Numero (es. 333 1234567, +44 7911..., 0899*)") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
            modifier = Modifier.fillMaxWidth(),
        )
        OutlinedTextField(
            value = label,
            onValueChange = { label = it },
            label = { Text("Etichetta (facoltativa)") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                if (list.type == ListType.BLOCK) "Termina con * per bloccare un intero prefisso."
                else "Termina con * per consentire un intero prefisso.",
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.weight(1f),
            )
            Button(enabled = number.isNotBlank(), onClick = {
                if (repo.addNumber(list.id, number, label)) {
                    number = ""; label = ""
                } else {
                    Toast.makeText(context, "Numero non valido o già presente", Toast.LENGTH_SHORT).show()
                }
            }) { Text("Aggiungi") }
        }
        RecentCallsButton(repo, list)
        Spacer(Modifier.height(8.dp))
        HorizontalDivider()
        LazyColumn(Modifier.fillMaxSize()) {
            items(list.entries, key = { it.number }) { e ->
                Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(e.number, fontWeight = FontWeight.SemiBold)
                        val country = if (e.number.endsWith("*")) "prefisso"
                        else PhoneNumbers.countryName(PhoneNumbers.parse(e.number, repo.settings.value.homeRegion)?.regionCode)
                        Text(listOf(e.label, country).filter { it.isNotBlank() }.joinToString(" · "),
                            style = MaterialTheme.typography.bodySmall)
                    }
                    TextButton(onClick = { repo.removeNumber(list.id, e.number) }) { Text("Rimuovi") }
                }
                HorizontalDivider()
            }
        }
    }

    if (showEdit) {
        ListEditDialog("Modifica lista", list.name, list.type, { showEdit = false }) { name, type ->
            repo.renameList(list.id, name)
            repo.setListType(list.id, type)
            showEdit = false
        }
    }
    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("Eliminare \"${list.name}\"?") },
            text = { Text("La lista e i suoi ${list.entries.size} numeri verranno eliminati.") },
            confirmButton = {
                TextButton(onClick = { confirmDelete = false; onBack(); repo.deleteList(list.id) }) { Text("Elimina") }
            },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("Annulla") } },
        )
    }
}

// ======================= REGISTRO =======================

@Composable
fun LogScreen(repo: Repository, modifier: Modifier) {
    val log by repo.log.collectAsStateWithLifecycle()
    val lists by repo.lists.collectAsStateWithLifecycle()
    var selected by remember { mutableStateOf<LogEntry?>(null) }
    val fmt = remember { DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT) }

    Column(modifier.fillMaxSize().padding(16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Chiamate bloccate", style = MaterialTheme.typography.headlineSmall, modifier = Modifier.weight(1f))
            if (log.isNotEmpty()) OutlinedButton(onClick = repo::clearLog) { Text("Svuota") }
        }
        Spacer(Modifier.height(8.dp))
        if (log.isEmpty()) Text("Nessuna chiamata bloccata finora.")
        Text("Tocca una voce per aggiungere il numero a una lista.", style = MaterialTheme.typography.bodySmall)
        LazyColumn {
            items(log) { e ->
                Column(Modifier.fillMaxWidth().clickable { selected = e }.padding(vertical = 8.dp)) {
                    Row {
                        Text(e.number, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                        Text(fmt.format(Date(e.timestamp)), style = MaterialTheme.typography.bodySmall)
                    }
                    Text(e.reason, style = MaterialTheme.typography.bodySmall)
                }
                HorizontalDivider()
            }
        }
    }

    selected?.let { entry ->
        val context = LocalContext.current
        AlertDialog(
            onDismissRequest = { selected = null },
            title = { Text("Aggiungi ${entry.number} a…") },
            text = {
                if (lists.isEmpty()) Text("Crea prima una lista nella scheda \"Liste\".")
                else Column {
                    lists.forEach { l ->
                        Text(
                            listStyle(l.type).icon + " " + l.name + "  (" + listStyle(l.type).title.lowercase() + ")",
                            Modifier.fillMaxWidth().clickable {
                                val ok = repo.addNumber(l.id, entry.number, "")
                                Toast.makeText(
                                    context,
                                    if (ok) "Aggiunto a \"${l.name}\"" else "Già presente o non valido",
                                    Toast.LENGTH_SHORT,
                                ).show()
                                selected = null
                            }.padding(vertical = 12.dp),
                        )
                    }
                }
            },
            confirmButton = { TextButton(onClick = { selected = null }) { Text("Chiudi") } },
        )
    }
}
