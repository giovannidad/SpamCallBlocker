package it.spamblocker.ui

import android.Manifest
import android.app.role.RoleManager
import android.os.Build
import android.os.Bundle
import android.telephony.TelephonyManager
import java.util.Locale
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import it.spamblocker.service.StatusNotifier
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import it.spamblocker.data.Repository

class MainActivity : ComponentActivity() {

    private val roleManager by lazy { getSystemService(RoleManager::class.java) }
    private val hasRole = mutableStateOf(false)

    private val roleRequest =
        registerForActivityResult(ActivityResultContracts.StartActivityForResult()) {
            refreshRole()
            askNotificationPermission()
        }

    private val notificationPermission =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { refreshRole() }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val repo = Repository.get(this)
        setContent {
            MaterialTheme(colorScheme = lightColorScheme(primary = Color(0xFF0B3D91))) {
                val settings by repo.settings.collectAsStateWithLifecycle()
                if (!settings.onboarded) {
                    OnboardingScreen(suggestedCountry()) { allowed, home ->
                        repo.updateSettings(onboardingSettings(allowed, home))
                        requestRole() // chiede il ruolo, o il permesso notifiche se il ruolo c'è già
                    }
                } else {
                    AppRoot(
                        repo = repo,
                        hasRole = hasRole.value,
                        onRequestRole = ::requestRole,
                    )
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        refreshRole()
    }

    private fun refreshRole() {
        hasRole.value = roleManager.isRoleHeld(RoleManager.ROLE_CALL_SCREENING)
        StatusNotifier.update(this)
    }

    private fun askNotificationPermission() {
        if (Build.VERSION.SDK_INT >= 33 && hasRole.value && !StatusNotifier.canNotify(this)) {
            notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    /** Paese della SIM, poi della rete, poi della lingua del telefono. */
    private fun suggestedCountry(): String {
        val tm = getSystemService(TelephonyManager::class.java)
        val candidates = listOf(tm?.simCountryIso, tm?.networkCountryIso, Locale.getDefault().country)
        val known = it.spamblocker.data.PhoneNumbers.allCountries.map { it.region }.toSet()
        return candidates.mapNotNull { it?.uppercase() }.firstOrNull { it in known } ?: "IT"
    }

    private fun requestRole() {
        if (roleManager.isRoleAvailable(RoleManager.ROLE_CALL_SCREENING)) {
            if (roleManager.isRoleHeld(RoleManager.ROLE_CALL_SCREENING)) askNotificationPermission()
            else roleRequest.launch(roleManager.createRequestRoleIntent(RoleManager.ROLE_CALL_SCREENING))
        }
    }
}

private enum class Tab(val label: String, val emoji: String) {
    STATUS("Stato", "🛡️"),
    COUNTRIES("Paesi", "🌍"),
    LISTS("Liste", "📋"),
    LOG("Registro", "🕑"),
}

@Composable
private fun AppRoot(repo: Repository, hasRole: Boolean, onRequestRole: () -> Unit) {
    var tab by rememberSaveable { mutableStateOf(Tab.STATUS) }
    Scaffold(
        bottomBar = {
            NavigationBar {
                Tab.entries.forEach { t ->
                    NavigationBarItem(
                        selected = tab == t,
                        onClick = { tab = t },
                        icon = { Text(t.emoji) },
                        label = { Text(t.label) },
                    )
                }
            }
        },
    ) { padding ->
        val m = Modifier.padding(padding)
        when (tab) {
            Tab.STATUS -> StatusScreen(repo, hasRole, onRequestRole, m)
            Tab.COUNTRIES -> CountriesScreen(repo, m)
            Tab.LISTS -> ListsScreen(repo, m)
            Tab.LOG -> LogScreen(repo, m)
        }
    }
}
