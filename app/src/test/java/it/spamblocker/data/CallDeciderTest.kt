package it.spamblocker.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CallDeciderTest {

    private val base = Settings()

    private fun blockList(vararg n: String) = NumberList(
        "b", "Spam", ListType.BLOCK,
        entries = n.map { NumberEntry(PhoneNumbers.normalizeEntry(it)!!) },
    )

    private fun allowList(vararg n: String) = NumberList(
        "a", "Amici", ListType.ALLOW,
        entries = n.map { NumberEntry(PhoneNumbers.normalizeEntry(it)!!) },
    )

    @Test fun italianNumbersPass() {
        assertEquals(Decision.Allow, CallDecider.decide("+393331234567", base, emptyList()))
        assertEquals(Decision.Allow, CallDecider.decide("3331234567", base, emptyList()))
        assertEquals(Decision.Allow, CallDecider.decide("0039 06 1234567", base, emptyList()))
    }

    @Test fun foreignNumbersBlockedInAllForeignMode() {
        assertTrue(CallDecider.decide("+447911123456", base, emptyList()) is Decision.Block)
        assertTrue(CallDecider.decide("+12025550123", base, emptyList()) is Decision.Block)
        assertTrue(CallDecider.decide("0033612345678", base, emptyList()) is Decision.Block)
    }

    @Test fun selectedModeBlocksOnlyChosenCountries() {
        val s = base.copy(countryMode = CountryMode.SELECTED, blockedCountries = setOf("GB"))
        assertTrue(CallDecider.decide("+442071234567", s, emptyList()) is Decision.Block)
        assertEquals(Decision.Allow, CallDecider.decide("+33612345678", s, emptyList()))
    }

    @Test fun customBlockListWorksWithAnyFormat() {
        val lists = listOf(blockList("333 123 4567"))
        assertTrue(CallDecider.decide("+393331234567", base, lists) is Decision.Block)
        assertTrue(CallDecider.decide("3331234567", base, lists) is Decision.Block)
        assertEquals(Decision.Allow, CallDecider.decide("+393339999999", base, lists))
    }

    @Test fun prefixEntries() {
        val lists = listOf(blockList("0899*"))
        assertTrue(CallDecider.decide("+390899123456", base, lists) is Decision.Block)
        assertEquals(Decision.Allow, CallDecider.decide("+39061234567", base, lists))
    }

    @Test fun allowListBeatsCountryBlock() {
        val lists = listOf(allowList("+447911123456"))
        assertEquals(Decision.Allow, CallDecider.decide("+447911123456", base, lists))
    }

    @Test fun disabledListIgnored() {
        val lists = listOf(blockList("3331234567").copy(enabled = false))
        assertEquals(Decision.Allow, CallDecider.decide("3331234567", base, lists))
    }

    @Test fun hiddenNumbers() {
        assertEquals(Decision.Allow, CallDecider.decide(null, base, emptyList()))
        assertTrue(CallDecider.decide("", base.copy(blockHidden = true), emptyList()) is Decision.Block)
    }

    @Test fun masterSwitchOff() {
        assertEquals(Decision.Allow, CallDecider.decide("+447911123456", base.copy(enabled = false), emptyList()))
    }

    @Test fun multipleAllowedCountries() {
        val s = base.copy(allowedCountries = setOf("IT", "FR"))
        assertEquals(Decision.Allow, CallDecider.decide("+33612345678", s, emptyList()))
        assertTrue(CallDecider.decide("+442071234567", s, emptyList()) is Decision.Block)
    }

    @Test fun whitelistOnlyMode() {
        val s = base.copy(whitelistOnly = true)
        val lists = listOf(allowList("3331234567"))
        assertEquals(Decision.Allow, CallDecider.decide("+393331234567", s, lists))
        // italiano ma non in white list -> bloccato
        assertTrue(CallDecider.decide("+393339999999", s, lists) is Decision.Block)
        // contatto in rubrica
        assertEquals(Decision.Allow, CallDecider.decide("+393339999999", s, lists) { true })
        assertTrue(CallDecider.decide("+393339999999", s.copy(whitelistAllowContacts = false), lists) { true } is Decision.Block)
        // nascosto
        assertTrue(CallDecider.decide(null, s, lists) is Decision.Block)
    }

    @Test fun otherHomeCountry() {
        // Utente nel Regno Unito: i numeri nazionali sono britannici, l'Italia è estero
        val s = base.copy(homeRegion = "GB", allowedCountries = setOf("GB"))
        assertEquals(Decision.Allow, CallDecider.decide("020 7123 4567", s, emptyList()))
        assertTrue(CallDecider.decide("+393331234567", s, emptyList()) is Decision.Block)
        assertEquals("+4420*", PhoneNumbers.normalizeEntry("020*", "GB"))
    }
}
