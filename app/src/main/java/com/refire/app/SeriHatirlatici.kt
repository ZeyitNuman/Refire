package com.refire.app

import android.app.AlarmManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import java.time.LocalDateTime
import java.time.ZoneId

private const val KANAL = "seri"
private const val BILDIRIM_ID = 3
private const val HATIRLATMA_SAATI = 20

/** Akşam, seri o gün için henüz kurtulmadıysa günde bir kez haber verir. */
class SeriHatirlatici : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        hatirlatmayiKur(context)
        val ayarlar = Ayarlar(context)
        val an = LocalDateTime.now()
        val seri = ayarlar.seri.bugun(an.toLocalDate())
        val kalan = SERI_ESIGI_DK - ayarlar.gun(an.toLocalDate()).focusSn / 60
        // Zaten çalışan birini bölmeyelim.
        if (seri == 0 || kalan <= 0 || ayarlar.odak.odaktaMi(an)) return

        val yonetici = context.getSystemService(NotificationManager::class.java)
        yonetici.createNotificationChannel(
            NotificationChannel(KANAL, context.getString(R.string.channel_streak), NotificationManager.IMPORTANCE_DEFAULT)
        )
        yonetici.notify(
            BILDIRIM_ID,
            Notification.Builder(context, KANAL)
                .setSmallIcon(R.drawable.ic_bildirim)
                .setColor(context.getColor(R.color.refire_orange))
                .setContentTitle(context.getString(R.string.streak_reminder, seri))
                .setContentText(context.getString(R.string.streak_reminder_detail, kalan))
                .setContentIntent(
                    PendingIntent.getActivity(
                        context, 0, Intent(context, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE,
                    )
                )
                .setAutoCancel(true)
                .build(),
        )
    }
}

/** Bir sonraki akşam için kurar. Aynı alarmı yeniden kurmak eskisinin yerine geçer. */
fun hatirlatmayiKur(context: Context) {
    val an = LocalDateTime.now()
    val bugunku = an.toLocalDate().atTime(HATIRLATMA_SAATI, 0)
    val siradaki = if (an < bugunku) bugunku else bugunku.plusDays(1)
    context.getSystemService(AlarmManager::class.java).setAndAllowWhileIdle(
        AlarmManager.RTC_WAKEUP,
        siradaki.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli(),
        PendingIntent.getBroadcast(
            context, 0, Intent(context, SeriHatirlatici::class.java), PendingIntent.FLAG_IMMUTABLE,
        ),
    )
}

fun seriHatirlatmasiniKaldir(context: Context) =
    context.getSystemService(NotificationManager::class.java).cancel(BILDIRIM_ID)
