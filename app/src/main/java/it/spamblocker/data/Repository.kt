package it.spamblocker.data

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import org.json.JSONArray
import org.json.JSONObject
import it.spamblocker.service.StatusNotifier
import java.util.UUID

/**
 * Archivio locale (SharedPreferences + JSON). Tutti i dati restano sul telefono.
 * Singleton, così il servizio di filtro e l'interfaccia condividono lo stesso stato.
 */
class Repository private constructor(context: Context) {

    private val appContext: Context = context.applicationContext
    private val prefs: SharedPreferences =
        appContext.getSharedPreferences("spamblocker", Context.MODE_PRIVATE)

    private val _settings = MutableStateFlow(loadSettings())
    val settings: StateFlow<Settings> = _settings.asStateFlow()

    private val _lists = MutableStateFlow(loadLists())
    val lists: StateFlow<List<NumberList>> = _lists.asStateFlow()

    private val _log = MutableStateFlow(loadLog())
    val log: StateFlow<List<LogEntry>> = _log.asStateFlow()

    // ---------- Impostazioni ----------

    fun updateSettings(transform: (Settings) -> Settings) {
        _settings.update(transform)
        val s = _settings.value
        prefs.edit()
            .putBoolean("onboarded", s.onboarded)
            .putString("homeRegion", s.homeRegion)
            .putStringSet("allowedCountries", s.allowedCountries)
            .putBoolean("showStatusIcon", s.showStatusIcon)
            .putBoolean("whitelistOnly", s.whitelistOnly)
            .putBoolean("whitelistAllowContacts", s.whitelistAllowContacts)
            .putBoolean("enabled", s.enabled)
            .putBoolean("countryBlockingEnabled", s.countryBlockingEnabled)
            .putString("countryMode", s.countryMode.name)
            .putStringSet("blockedCountries", s.blockedCountries)
            .putBoolean("blockHidden", s.blockHidden)
            .apply()
        StatusNotifier.update(appContext)
    }

    private fun loadSettings() = Settings(
        onboarded = prefs.getBoolean("onboarded", false),
        homeRegion = prefs.getString("homeRegion", null) ?: "IT",
        allowedCountries = prefs.getStringSet("allowedCountries", null)?.toSet() ?: setOf("IT"),
        showStatusIcon = prefs.getBoolean("showStatusIcon", true),
        whitelistOnly = prefs.getBoolean("whitelistOnly", false),
        whitelistAllowContacts = prefs.getBoolean("whitelistAllowContacts", true),
        enabled = prefs.getBoolean("enabled", true),
        countryBlockingEnabled = prefs.getBoolean("countryBlockingEnabled", true),
        countryMode = runCatching {
            CountryMode.valueOf(prefs.getString("countryMode", null) ?: "")
        }.getOrDefault(CountryMode.ALLOWED_ONLY),
        blockedCountries = prefs.getStringSet("blockedCountries", emptySet())!!.toSet(),
        blockHidden = prefs.getBoolean("blockHidden", false),
    )

    // ---------- Liste ----------

    fun createList(name: String, type: ListType): NumberList {
        val list = NumberList(UUID.randomUUID().toString(), name.trim(), type)
        mutateLists { it + list }
        return list
    }

    fun renameList(id: String, name: String) = mutateList(id) { it.copy(name = name.trim()) }
    fun setListEnabled(id: String, enabled: Boolean) = mutateList(id) { it.copy(enabled = enabled) }
    fun setListType(id: String, type: ListType) = mutateList(id) { it.copy(type = type) }
    fun deleteList(id: String) = mutateLists { lists -> lists.filterNot { it.id == id } }

    /** @return false se il numero non è valido o è già presente. */
    fun addNumber(listId: String, raw: String, label: String): Boolean {
        val normalized = PhoneNumbers.normalizeEntry(raw, _settings.value.homeRegion) ?: return false
        var added = false
        mutateList(listId) { list ->
            if (list.entries.any { it.number == normalized }) list
            else {
                added = true
                list.copy(entries = list.entries + NumberEntry(normalized, label.trim()))
            }
        }
        return added
    }

    fun removeNumber(listId: String, number: String) =
        mutateList(listId) { l -> l.copy(entries = l.entries.filterNot { it.number == number }) }

    private fun mutateList(id: String, transform: (NumberList) -> NumberList) =
        mutateLists { lists -> lists.map { if (it.id == id) transform(it) else it } }

    private fun mutateLists(transform: (List<NumberList>) -> List<NumberList>) {
        _lists.update(transform)
        val arr = JSONArray()
        _lists.value.forEach { l ->
            arr.put(JSONObject().apply {
                put("id", l.id)
                put("name", l.name)
                put("type", l.type.name)
                put("enabled", l.enabled)
                put("entries", JSONArray().apply {
                    l.entries.forEach { e -> put(JSONObject().put("number", e.number).put("label", e.label)) }
                })
            })
        }
        prefs.edit().putString("lists", arr.toString()).apply()
    }

    private fun loadLists(): List<NumberList> {
        val json = prefs.getString("lists", null) ?: return emptyList()
        return runCatching {
            val arr = JSONArray(json)
            (0 until arr.length()).map { i ->
                val o = arr.getJSONObject(i)
                val entries = o.getJSONArray("entries")
                NumberList(
                    id = o.getString("id"),
                    name = o.getString("name"),
                    type = runCatching { ListType.valueOf(o.getString("type")) }.getOrDefault(ListType.BLOCK),
                    enabled = o.optBoolean("enabled", true),
                    entries = (0 until entries.length()).map { j ->
                        val e = entries.getJSONObject(j)
                        NumberEntry(e.getString("number"), e.optString("label"))
                    },
                )
            }
        }.getOrDefault(emptyList())
    }

    // ---------- Registro chiamate bloccate ----------

    fun addLog(entry: LogEntry) {
        _log.update { (listOf(entry) + it).take(MAX_LOG) }
        saveLog()
        StatusNotifier.update(appContext)
    }

    /** Chiamate bloccate dalla mezzanotte di oggi. */
    fun blockedToday(): Int {
        val midnight = java.util.Calendar.getInstance().apply {
            set(java.util.Calendar.HOUR_OF_DAY, 0); set(java.util.Calendar.MINUTE, 0)
            set(java.util.Calendar.SECOND, 0); set(java.util.Calendar.MILLISECOND, 0)
        }.timeInMillis
        return _log.value.count { it.timestamp >= midnight }
    }

    fun clearLog() {
        _log.value = emptyList()
        saveLog()
    }

    private fun saveLog() {
        val arr = JSONArray()
        _log.value.forEach {
            arr.put(JSONObject().put("number", it.number).put("ts", it.timestamp).put("reason", it.reason))
        }
        prefs.edit().putString("log", arr.toString()).apply()
    }

    private fun loadLog(): List<LogEntry> {
        val json = prefs.getString("log", null) ?: return emptyList()
        return runCatching {
            val arr = JSONArray(json)
            (0 until arr.length()).map { i ->
                val o = arr.getJSONObject(i)
                LogEntry(o.getString("number"), o.getLong("ts"), o.getString("reason"))
            }
        }.getOrDefault(emptyList())
    }

    companion object {
        private const val MAX_LOG = 300

        @Volatile private var instance: Repository? = null

        fun get(context: Context): Repository =
            instance ?: synchronized(this) {
                instance ?: Repository(context).also { instance = it }
            }
    }
}
