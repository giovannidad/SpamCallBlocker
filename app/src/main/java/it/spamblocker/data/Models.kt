package it.spamblocker.data

enum class ListType { BLOCK, ALLOW }

enum class CountryMode {
    /** Passano solo i numeri dei paesi consentiti; tutti gli altri sono bloccati. */
    ALLOWED_ONLY,
    /** Blocca solo i paesi selezionati. */
    SELECTED
}

data class NumberEntry(
    /** Numero normalizzato (E.164, es. +393331234567) oppure prefisso terminante con '*' (es. +3989*). */
    val number: String,
    val label: String = "",
)

data class NumberList(
    val id: String,
    val name: String,
    val type: ListType,
    val enabled: Boolean = true,
    val entries: List<NumberEntry> = emptyList(),
)

data class Settings(
    /** false finché l'utente non ha scelto i paesi consentiti al primo avvio. */
    val onboarded: Boolean = false,
    /** Paese "di casa": usato per interpretare i numeri senza prefisso internazionale. */
    val homeRegion: String = "IT",
    /** Paesi (codici ISO) da cui le chiamate sono sempre ammesse. */
    val allowedCountries: Set<String> = setOf("IT"),
    /** Interruttore generale: se false l'app lascia passare tutto. */
    val enabled: Boolean = true,
    val countryBlockingEnabled: Boolean = true,
    val countryMode: CountryMode = CountryMode.ALLOWED_ONLY,
    /** Codici regione ISO (es. "FR", "US") bloccati in modalità SELECTED. */
    val blockedCountries: Set<String> = emptySet(),
    /** Blocca le chiamate con numero nascosto/privato. */
    val blockHidden: Boolean = false,
    /** Modalità white list: squillano solo i numeri nelle white list (ed eventualmente i contatti). */
    val whitelistOnly: Boolean = false,
    /** In modalità white list, lascia passare anche i numeri salvati in rubrica. */
    val whitelistAllowContacts: Boolean = true,
    /** Mostra lo scudo nella barra di stato tramite una notifica fissa. */
    val showStatusIcon: Boolean = true,
)

data class LogEntry(
    val number: String,
    val timestamp: Long,
    val reason: String,
)

sealed interface Decision {
    data object Allow : Decision
    data class Block(val reason: String) : Decision
}
