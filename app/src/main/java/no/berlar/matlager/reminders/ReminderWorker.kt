package no.berlar.matlager.reminders

import no.berlar.matlager.language.*

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import androidx.work.*
import no.berlar.matlager.MainActivity
import no.berlar.matlager.MatlagerApplication
import no.berlar.matlager.R
import no.berlar.matlager.data.DateKind
import java.time.LocalDate
import java.util.concurrent.TimeUnit

class ReminderWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val app = applicationContext as MatlagerApplication
        val settings = app.repository.dao.settings() ?: return Result.success()
        if (!settings.reminders) return Result.success()
        if (Build.VERSION.SDK_INT >= 33 && ContextCompat.checkSelfPermission(app, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) return Result.success()
        return try {
            val today = LocalDate.now().toEpochDay()
            val inventory = app.repository.dao.snapshot()
            val due = inventory.batches.filter { settings.shouldNotify(it, today) }
            val manager = app.getSystemService(NotificationManager::class.java)
            manager.createNotificationChannel(NotificationChannel(CHANNEL, Words.EXPIRY_REMINDERS(), NotificationManager.IMPORTANCE_DEFAULT))
            if (due.isEmpty()) { manager.cancel(110); return Result.success() }
            val intent = Intent(app, MainActivity::class.java).putExtra("show_expiry", true)
            val pending = PendingIntent.getActivity(app, 110, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
            val count = due.sumOf { it.quantity.toLong() }
            val summary = due.sortedBy { it.dateEpochDay }.take(5).joinToString("\n") { batch ->
                val product = inventory.products.first { it.id == batch.productId }
                "${product.name}: ${DateKind.parse(batch.dateKind).displayLabel.lowercase()} ${LocalDate.ofEpochDay(requireNotNull(batch.dateEpochDay))}"
            }
            manager.notify(110, NotificationCompat.Builder(app, CHANNEL).setSmallIcon(R.drawable.ic_matlager)
                .setContentTitle(if (count == 1L) Words.ONE_REMINDER() else Words.REMINDER_TITLE(count))
                .setContentText(if (settings.warningDays == 1) Words.ONE_DAY_BODY() else Words.REMINDER_BODY(settings.warningDays))
                .setStyle(NotificationCompat.BigTextStyle().bigText(summary)).setContentIntent(pending).setAutoCancel(true).build())
            Result.success()
        } catch (e: kotlinx.coroutines.CancellationException) { throw e }
        catch (_: Exception) { Result.retry() }
    }

    companion object {
        private const val CHANNEL = "expiry"
        fun schedule(context: Context, intervalDays: Int?) {
            val work = WorkManager.getInstance(context)
            if (intervalDays == null) {
                work.cancelUniqueWork("matlager-expiry")
                context.getSystemService(NotificationManager::class.java).cancel(110)
                return
            }
            work.enqueueUniquePeriodicWork("matlager-expiry", ExistingPeriodicWorkPolicy.UPDATE,
                PeriodicWorkRequestBuilder<ReminderWorker>(intervalDays.toLong(), TimeUnit.DAYS).build())
        }
        fun checkNow(context: Context) {
            WorkManager.getInstance(context).enqueueUniqueWork("matlager-expiry-now", ExistingWorkPolicy.REPLACE,
                OneTimeWorkRequestBuilder<ReminderWorker>().build())
        }
    }
}
