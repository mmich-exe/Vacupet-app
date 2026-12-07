package com.example.vacupet.utils

import android.Manifest
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.vacupet.MainActivity
import com.example.vacupet.R
import com.example.vacupet.data.AppDatabase
import com.example.vacupet.data.Recordatorio
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

private const val CHANNEL_ID = "recordatorios_citas"
private const val EXTRA_RECORDATORIO_ID = "recordatorio_id"
private const val EXTRA_MOTIVO = "motivo"
private const val EXTRA_DESCRIPCION = "descripcion"

class RecordatorioNotificationScheduler(context: Context) {
    private val appContext = context.applicationContext
    private val alarmManager = appContext.getSystemService(Context.ALARM_SERVICE) as AlarmManager

    init {
        val channel = NotificationChannel(
            CHANNEL_ID,
            "Recordatorios de citas",
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = "Avisos para las citas y controles de tus mascotas"
        }
        appContext.getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
    }

    fun programar(recordatorio: Recordatorio) {
        if (recordatorio.fecha <= System.currentTimeMillis()) return

        val pendingIntent = crearPendingIntent(recordatorio)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && !alarmManager.canScheduleExactAlarms()) {
            alarmManager.setAndAllowWhileIdle(
                AlarmManager.RTC_WAKEUP,
                recordatorio.fecha,
                pendingIntent
            )
        } else {
            alarmManager.setExactAndAllowWhileIdle(
                AlarmManager.RTC_WAKEUP,
                recordatorio.fecha,
                pendingIntent
            )
        }
    }

    fun cancelar(recordatorioId: Int) {
        val pendingIntent = PendingIntent.getBroadcast(
            appContext,
            recordatorioId,
            Intent(appContext, RecordatorioNotificationReceiver::class.java),
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
        ) ?: return
        alarmManager.cancel(pendingIntent)
        pendingIntent.cancel()
    }

    private fun crearPendingIntent(recordatorio: Recordatorio): PendingIntent {
        val intent = Intent(appContext, RecordatorioNotificationReceiver::class.java).apply {
            putExtra(EXTRA_RECORDATORIO_ID, recordatorio.id)
            putExtra(EXTRA_MOTIVO, recordatorio.motivo)
            putExtra(EXTRA_DESCRIPCION, recordatorio.descripcion)
        }
        return PendingIntent.getBroadcast(
            appContext,
            recordatorio.id,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }
}

class RecordatorioNotificationReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val id = intent.getIntExtra(EXTRA_RECORDATORIO_ID, -1)
        val motivo = intent.getStringExtra(EXTRA_MOTIVO) ?: return
        val descripcion = intent.getStringExtra(EXTRA_DESCRIPCION).orEmpty()
        if (id < 0 || !tienePermisoNotificaciones(context)) return

        val abrirApp = PendingIntent.getActivity(
            context,
            id,
            Intent(context, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val notificacion = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_alarm)
            .setContentTitle("Recordatorio: $motivo")
            .setContentText(descripcion)
            .setStyle(NotificationCompat.BigTextStyle().bigText(descripcion))
            .setContentIntent(abrirApp)
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .build()

        NotificationManagerCompat.from(context).notify(id, notificacion)
    }

    private fun tienePermisoNotificaciones(context: Context): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
}

class RecordatorioBootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED &&
            intent.action != Intent.ACTION_MY_PACKAGE_REPLACED
        ) return

        val pendingResult = goAsync()
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                val ahora = System.currentTimeMillis()
                val recordatorios = AppDatabase.getInstance(context)
                    .recordatorioDao()
                    .obtenerFuturos(ahora)
                val scheduler = RecordatorioNotificationScheduler(context)
                recordatorios.forEach(scheduler::programar)
            } catch (exception: Exception) {
                Log.e("VacuPetNotifications", "No se pudieron restaurar los recordatorios", exception)
            } finally {
                pendingResult.finish()
            }
        }
    }
}
