package it.spamblocker.service

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.role.RoleManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import it.spamblocker.R
import it.spamblocker.data.Repository
import it.spamblocker.ui.MainActivity

/**
 * Mostra lo scudo nella barra di stato in alto. Android visualizza icone nella barra di stato
 * solo tramite notifiche, quindi usiamo una notifica fissa e silenziosa "Protezione attiva".
 */
object StatusNotifier {
    private const val CHANNEL_ID = "status_v2"
    private const val OLD_CHANNEL_ID = "status"
    private const val NOTIFICATION_ID = 1

    fun update(context: Context) {
        val repo = Repository.get(context)
        val s = repo.settings.value
        val nm = NotificationManagerCompat.from(context)
        val active = s.onboarded && s.enabled && s.showStatusIcon && hasScreeningRole(context)
        if (!active || !canNotify(context)) {
            nm.cancel(NOTIFICATION_ID)
            return
        }

        ensureChannel(context)
        val open = PendingIntent.getActivity(
            context, 0,
            Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val today = repo.blockedToday()
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_shield)
            .setContentTitle("Protezione chiamate attiva")
            .setContentText(
                if (today == 0) "Nessuna chiamata bloccata oggi"
                else "Chiamate bloccate oggi: $today"
            )
            .setContentIntent(open)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setShowWhen(false)
            .setCategory(NotificationCompat.CATEGORY_STATUS)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .build()
        try {
            nm.notify(NOTIFICATION_ID, notification)
        } catch (_: SecurityException) {
            // permesso notifiche revocato nel frattempo
        }
    }

    fun canNotify(context: Context): Boolean =
        Build.VERSION.SDK_INT < 33 ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
            PackageManager.PERMISSION_GRANTED

    fun hasScreeningRole(context: Context): Boolean =
        context.getSystemService(RoleManager::class.java).isRoleHeld(RoleManager.ROLE_CALL_SCREENING)

    private fun ensureChannel(context: Context) {
        val nm = context.getSystemService(NotificationManager::class.java)
        nm.deleteNotificationChannel(OLD_CHANNEL_ID)
        if (nm.getNotificationChannel(CHANNEL_ID) != null) return
        // IMPORTANCE_DEFAULT (le notifiche "silenziose" non mostrano l'icona nella barra di stato),
        // ma senza suono né vibrazione.
        nm.createNotificationChannel(
            NotificationChannel(CHANNEL_ID, "Stato protezione", NotificationManager.IMPORTANCE_DEFAULT).apply {
                description = "Icona a scudo nella barra di stato quando il blocco è attivo"
                setSound(null, null)
                enableVibration(false)
                setShowBadge(false)
            }
        )
    }
}

/** Ripristina l'icona nella barra di stato dopo il riavvio del telefono o un aggiornamento dell'app. */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        StatusNotifier.update(context)
    }
}
