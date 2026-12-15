package it.spamblocker.ui

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.CallLog
import android.provider.Settings
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import it.spamblocker.data.NumberList
import it.spamblocker.data.PhoneNumbers
import it.spamblocker.data.Repository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.text.DateFormat
import java.util.Date

private data class RecentCall(
    val raw: String,
    val normalized: String,
    val name: String,
    val timestamp: Long,
    val kind: String,
)

/** Ultimi numeri (distinti) da cui si è ricevuta una chiamata, dal più recente. */
private fun loadRecentCalls(context: Context, homeRegion: String, limit: Int = 100): List<RecentCall> {
    val result = LinkedHashMap<String, RecentCall>()
    val columns = arrayOf(
        CallLog.Calls.NUMBER, CallLog.Calls.CACHED_NAME, CallLog.Calls.DATE,
        CallLog.Calls.TYPE, CallLog.Calls.NUMBER_PRESENTATION,
    )
    context.contentResolver.query(
        CallLog.Calls.CONTENT_URI, columns,
        "${CallLog.Calls.TYPE} != ${CallLog.Calls.OUTGOING_TYPE}", null,
        "${CallLog.Calls.DATE} DESC",
    )?.use { c ->
        while (result.size < limit && c.moveToNext()) {
            if (c.getInt(4) != CallLog.Calls.PRESENTATION_ALLOWED) continue
            val raw = c.getString(0).orEmpty()
            val normalized = PhoneNumbers.normalizeEntry(raw, homeRegion) ?: continue
            if (normalized in result) continue
            val kind = when (c.getInt(3)) {
                CallLog.Calls.MISSED_TYPE -> "persa"
                CallLog.Calls.REJECTED_TYPE -> "rifiutata"
                CallLog.Calls.BLOCKED_TYPE -> "bloccata"
                CallLog.Calls.VOICEMAIL_TYPE -> "segreteria"
                else -> "ricevuta"
            }
            result[normalized] = RecentCall(raw, normalized, c.getString(1).orEmpty(), c.getLong(2), kind)
        }
    }
    return result.values.toList()
}

/** Pulsante + dialogo per aggiungere alla lista uno o più numeri presi dal registro chiamate. */
@Composable
fun RecentCallsButton(repo: Repository, list: NumberList) {
    val context = LocalContext.current
    var showPicker by remember { mutableStateOf(false) }
    var showDenied by remember { mutableStateOf(false) }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) showPicker = true else showDenied = true
    }

    OutlinedButton(
        onClick = {
            if (context.checkSelfPermission(Manifest.permission.READ_CALL_LOG) == PackageManager.PERMISSION_GRANTED) {
                showPicker = true
            } else {
                permission.launch(Manifest.permission.READ_CALL_LOG)
            }
        },
        modifier = Modifier.fillMaxWidth(),
    ) { Text("📞 Scegli dalle ultime chiamate") }

    if (showDenied) {
        AlertDialog(
            onDismissRequest = { showDenied = false },
            title = { Text("Permesso necessario") },
            text = {
                Text(
                    "Per mostrarti le ultime chiamate serve il permesso \"Registro chiamate\". " +
                        "Puoi concederlo dalle impostazioni dell'app, alla voce Autorizzazioni.\n\n" +
                        "Se la voce è disattivata (succede con le app installate da APK), " +
                        "apri prima il menu ⋮ in alto e scegli \"Consenti impostazioni con restrizioni\"."
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    showDenied = false
                    context.startActivity(
                        Intent(
                            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                            Uri.fromParts("package", context.packageName, null),
                        )
                    )
                }) { Text("Apri impostazioni") }
            },
            dismissButton = { TextButton(onClick = { showDenied = false }) { Text("Annulla") } },
        )
    }

    if (showPicker) RecentCallsDialog(repo, list) { showPicker = false }
}

@Composable
private fun RecentCallsDialog(repo: Repository, list: NumberList, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val home = repo.settings.value.homeRegion
    var calls by remember { mutableStateOf<List<RecentCall>?>(null) }
    var failed by remember { mutableStateOf(false) }
    var selected by remember { mutableStateOf(setOf<String>()) }
    val fmt = remember { DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT) }
    val existing = list.entries.map { it.number }.toSet()

    LaunchedEffect(Unit) {
        calls = withContext(Dispatchers.IO) {
            runCatching { loadRecentCalls(context, home) }.getOrElse { failed = true; emptyList() }
        }
    }

    fun toggle(n: String) {
        selected = if (n in selected) selected - n else selected + n
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Ultime chiamate") },
        text = {
            val items = calls
            when {
                items == null -> Text("Caricamento…")
                failed -> Text("Non è stato possibile leggere il registro chiamate.")
                items.isEmpty() -> Text("Nessuna chiamata ricevuta con un numero visibile.")
                else -> LazyColumn(Modifier.heightIn(max = 420.dp)) {
                    items(items, key = { it.normalized }) { call ->
                        val already = call.normalized in existing
                        Row(
                            Modifier.fillMaxWidth()
                                .clickable(enabled = !already) { toggle(call.normalized) }
                                .padding(vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Checkbox(
                                checked = already || call.normalized in selected,
                                onCheckedChange = null,
                                enabled = !already,
                                modifier = Modifier.padding(end = 12.dp),
                            )
                            Column {
                                Text(call.name.ifBlank { call.raw }, fontWeight = FontWeight.SemiBold)
                                if (call.name.isNotBlank()) Text(call.raw, style = MaterialTheme.typography.bodySmall)
                                Text(
                                    if (already) "già in questa lista"
                                    else "${call.kind} · ${fmt.format(Date(call.timestamp))}",
                                    style = MaterialTheme.typography.bodySmall,
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(enabled = selected.isNotEmpty(), onClick = {
                val added = calls.orEmpty()
                    .filter { it.normalized in selected }
                    .count { repo.addNumber(list.id, it.raw, it.name) }
                Toast.makeText(
                    context,
                    if (added == 1) "1 numero aggiunto" else "$added numeri aggiunti",
                    Toast.LENGTH_SHORT,
                ).show()
                onDismiss()
            }) { Text(if (selected.isEmpty()) "Aggiungi" else "Aggiungi (${selected.size})") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Annulla") } },
    )
}
