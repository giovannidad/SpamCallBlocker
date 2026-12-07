package it.spamblocker.service

import android.Manifest
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.ContactsContract
import android.telecom.Call
import android.telecom.CallScreeningService
import android.util.Log
import it.spamblocker.data.CallDecider
import it.spamblocker.data.Decision
import it.spamblocker.data.LogEntry
import it.spamblocker.data.Repository

/**
 * Android chiama onScreenCall() per ogni chiamata in arrivo (finché l'app ha il ruolo
 * "app di filtro chiamate / ID chiamante e spam"). Va risposto entro ~5 secondi.
 */
class BlockerScreeningService : CallScreeningService() {

    override fun onScreenCall(callDetails: Call.Details) {
        if (callDetails.callDirection != Call.Details.DIRECTION_INCOMING) {
            respondToCall(callDetails, CallResponse.Builder().build())
            return
        }

        val number = callDetails.handle?.schemeSpecificPart
        val repo = Repository.get(this)
        val decision = runCatching {
            CallDecider.decide(number, repo.settings.value, repo.lists.value) { isContact(it) }
        }.getOrElse {
            Log.e(TAG, "Errore nella valutazione della chiamata", it)
            Decision.Allow
        }

        val response = when (decision) {
            is Decision.Block -> {
                repo.addLog(LogEntry(number ?: "Nascosto", System.currentTimeMillis(), decision.reason))
                CallResponse.Builder()
                    .setDisallowCall(true)   // non far squillare
                    .setRejectCall(true)     // rifiuta la chiamata (il chiamante sente occupato)
                    .setSkipCallLog(false)   // resta visibile nel registro chiamate di sistema
                    .setSkipNotification(true)
                    .build()
            }
            Decision.Allow -> CallResponse.Builder().build()
        }
        respondToCall(callDetails, response)
    }

    /** Cerca il numero in rubrica (serve il permesso READ_CONTACTS; senza, risponde false). */
    private fun isContact(number: String): Boolean {
        if (checkSelfPermission(Manifest.permission.READ_CONTACTS) != PackageManager.PERMISSION_GRANTED) return false
        val uri = Uri.withAppendedPath(ContactsContract.PhoneLookup.CONTENT_FILTER_URI, Uri.encode(number))
        return runCatching {
            contentResolver.query(uri, arrayOf(ContactsContract.PhoneLookup._ID), null, null, null)
                ?.use { it.count > 0 } ?: false
        }.getOrDefault(false)
    }

    private companion object {
        const val TAG = "BlockerScreening"
    }
}
