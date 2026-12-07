package it.spamblocker.data

/**
 * Logica pura di decisione (testabile senza Android).
 *
 * Ordine di priorità:
 *  1. Interruttore generale spento -> lascia passare
 *  2. Numero in una lista "Consentiti" attiva -> lascia passare
 *  3. Numero in una lista "Bloccati" attiva -> blocca
 *  4. Numero nascosto -> blocca se l'opzione è attiva
 *  5. Prefisso internazionale di un paese consentito -> lascia passare
 *  6. Altri paesi -> blocca secondo la modalità scelta
 */
object CallDecider {

    fun decide(rawNumber: String?, settings: Settings, lists: List<NumberList>): Decision {
        if (!settings.enabled) return Decision.Allow

        if (rawNumber.isNullOrBlank()) {
            return if (settings.blockHidden) Decision.Block("Numero nascosto") else Decision.Allow
        }

        val parsed = PhoneNumbers.parse(rawNumber, settings.homeRegion)
        val e164 = parsed?.e164 ?: PhoneNumbers.clean(rawNumber)

        val active = lists.filter { it.enabled }
        active.filter { it.type == ListType.ALLOW }.forEach { list ->
            if (list.entries.any { PhoneNumbers.matches(it.number, e164, rawNumber) }) return Decision.Allow
        }
        active.filter { it.type == ListType.BLOCK }.forEach { list ->
            if (list.entries.any { PhoneNumbers.matches(it.number, e164, rawNumber) }) {
                return Decision.Block("Lista \"${list.name}\"")
            }
        }

        if (!settings.countryBlockingEnabled || parsed == null) return Decision.Allow

        // Si confronta il prefisso internazionale: +39 consentito vale anche per San Marino e Vaticano,
        // +1 consentito vale per tutto il Nord America, ecc.
        val allowedCodes = (settings.allowedCountries + settings.homeRegion).map(PhoneNumbers::dialCode).toSet()
        if (parsed.countryCode in allowedCodes) return Decision.Allow

        val country = PhoneNumbers.countryName(parsed.regionCode)
        return when (settings.countryMode) {
            CountryMode.ALLOWED_ONLY -> Decision.Block("Estero: $country (+${parsed.countryCode})")
            CountryMode.SELECTED ->
                if (parsed.regionCode != null && parsed.regionCode in settings.blockedCountries) {
                    Decision.Block("Paese bloccato: $country (+${parsed.countryCode})")
                } else Decision.Allow
        }
    }
}
