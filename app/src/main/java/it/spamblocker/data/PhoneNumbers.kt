package it.spamblocker.data

import com.google.i18n.phonenumbers.NumberParseException
import com.google.i18n.phonenumbers.PhoneNumberUtil
import java.util.Locale

/** Utility su libphonenumber. */
object PhoneNumbers {
    private val util: PhoneNumberUtil = PhoneNumberUtil.getInstance()

    data class Parsed(val e164: String, val regionCode: String?, val countryCode: Int)

    /** Interpreta un numero; quelli senza prefisso internazionale sono del paese [homeRegion]. */
    fun parse(raw: String, homeRegion: String = "IT"): Parsed? {
        val cleaned = clean(raw)
        if (cleaned.isEmpty()) return null
        return try {
            val n = util.parse(cleaned, homeRegion)
            Parsed(
                e164 = util.format(n, PhoneNumberUtil.PhoneNumberFormat.E164),
                regionCode = util.getRegionCodeForNumber(n)
                    ?: util.getRegionCodeForCountryCode(n.countryCode).takeIf { it != "ZZ" },
                countryCode = n.countryCode,
            )
        } catch (_: NumberParseException) {
            null
        }
    }

    /** Toglie spazi, trattini, parentesi; converte "00" iniziale in "+". */
    fun clean(raw: String): String {
        val s = raw.trim().filter { it.isDigit() || it == '+' }
        return if (s.startsWith("00")) "+" + s.drop(2) else s
    }

    /**
     * Normalizza una voce inserita dall'utente per il salvataggio nelle liste.
     * Con paese di casa Italia:
     * - "333 1234567"    -> "+393331234567"
     * - "+44 20 7946..." -> "+44207946..."
     * - "+3989*" o "089*" -> prefisso "+3989*"
     */
    fun normalizeEntry(raw: String, homeRegion: String = "IT"): String? {
        val trimmed = raw.trim()
        if (trimmed.endsWith("*")) {
            var p = clean(trimmed.dropLast(1))
            if (p.isEmpty() || p == "+") return null
            if (!p.startsWith("+")) {
                // Prefisso nazionale: togli l'eventuale prefisso di teleselezione (es. "0" nel Regno Unito)
                val ndd = util.getNddPrefixForRegion(homeRegion, true)
                if (!ndd.isNullOrEmpty() && p.startsWith(ndd)) p = p.removePrefix(ndd)
                p = "+${dialCode(homeRegion)}$p"
            }
            return "$p*"
        }
        parse(trimmed, homeRegion)?.let { return it.e164 }
        // Numeri brevi / non validi: li teniamo così come sono (solo cifre e +)
        return clean(trimmed).takeIf { it.isNotEmpty() && it != "+" }
    }

    /** Verifica se il numero in arrivo corrisponde a una voce della lista. */
    fun matches(entry: String, incomingE164: String, incomingRaw: String): Boolean {
        if (entry.endsWith("*")) {
            val prefix = entry.dropLast(1)
            return incomingE164.startsWith(prefix)
        }
        return entry == incomingE164 || entry == clean(incomingRaw)
    }

    fun dialCode(region: String): Int = util.getCountryCodeForRegion(region)

    data class Country(val region: String, val name: String, val dialCode: Int)

    /** Tutti i paesi supportati, con nome nella lingua del telefono, ordinati per nome. */
    val allCountries: List<Country> by lazy {
        val loc = Locale.getDefault()
        util.supportedRegions
            .map { r -> Country(r, displayName(r, loc), util.getCountryCodeForRegion(r)) }
            .sortedBy { c -> c.name.lowercase(loc) }
    }

    fun countryName(region: String?): String =
        if (region == null) "?" else displayName(region, Locale.getDefault())

    /** Bandierina emoji dal codice ISO. */
    fun flag(region: String): String =
        if (region.length != 2) "" else region.uppercase().map { Character.toChars(0x1F1E6 + (it - 'A')) }
            .joinToString("") { String(it) }

    private fun displayName(region: String, loc: Locale) =
        Locale.Builder().setRegion(region).build().getDisplayCountry(loc)
}
