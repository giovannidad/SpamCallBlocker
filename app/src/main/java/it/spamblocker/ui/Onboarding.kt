package it.spamblocker.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import it.spamblocker.data.CountryMode
import it.spamblocker.data.PhoneNumbers

/**
 * Primo avvio: chiede da quali paesi si vogliono ricevere chiamate.
 * [suggested] è il paese della SIM (o della lingua del telefono), preselezionato.
 */
@Composable
fun OnboardingScreen(suggested: String, onDone: (allowed: Set<String>, home: String) -> Unit) {
    var selected by rememberSaveable { mutableStateOf(listOf(suggested)) }

    Surface(Modifier.fillMaxSize()) {
        Column(Modifier.safeDrawingPadding().padding(16.dp)) {
            Text("🛡️ Benvenuto", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(8.dp))
            Text(
                "Da quali paesi vuoi ricevere chiamate?",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
            )
            Text(
                "Le chiamate da tutti gli altri paesi verranno rifiutate in automatico. " +
                    "Potrai cambiare la scelta in qualsiasi momento dalla scheda \"Paesi\".",
                style = MaterialTheme.typography.bodyMedium,
            )
            Spacer(Modifier.height(8.dp))
            Text(
                if (selected.isEmpty()) "Seleziona almeno un paese"
                else "Selezionati: " + selected.joinToString(" ") { PhoneNumbers.flag(it) + " " + PhoneNumbers.countryName(it) },
                style = MaterialTheme.typography.bodySmall,
            )
            Button(
                enabled = selected.isNotEmpty(),
                onClick = {
                    val home = if (suggested in selected) suggested else selected.first()
                    onDone(selected.toSet(), home)
                },
                modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
            ) { Text("Continua") }
            CountryPicker(
                selected = selected.toSet(),
                exclude = emptySet(),
                pinned = suggested,
                onToggle = { r -> selected = if (r in selected) selected - r else selected + r },
            )
        }
    }
}

/** Applica la scelta del primo avvio alle impostazioni. */
fun onboardingSettings(allowed: Set<String>, home: String) = { s: it.spamblocker.data.Settings ->
    s.copy(
        onboarded = true,
        allowedCountries = allowed,
        homeRegion = home,
        countryBlockingEnabled = true,
        countryMode = CountryMode.ALLOWED_ONLY,
        blockedCountries = s.blockedCountries - allowed,
    )
}
