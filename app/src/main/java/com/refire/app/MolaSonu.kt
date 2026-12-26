package com.refire.app

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.media.AudioAttributes
import android.os.PowerManager
import android.os.VibrationEffect
import android.os.Vibrator
import android.provider.Settings
import android.util.TypedValue
import android.view.Gravity
import android.view.WindowManager
import android.widget.TextView
import java.time.LocalDateTime
import java.time.temporal.ChronoUnit

private const val KANAL = "mola"
private const val BILDIRIM_ID = 4
private const val BILDIRIM_OMRU_MS = 15 * 60_000L
private const val KISA_TITRESIM_MS = 250L
private val TITRESIM = longArrayOf(0, 400, 250, 400)

/**
 * Molanın bittiğini haber verir. Telefona bakana son saniyelerde geri sayan bir şerit,
 * telefonu kenara koyana molanın sonunda titreşim ve bildirim.
 */
class MolaSonu(private val context: Context) {
    private val guc = context.getSystemService(PowerManager::class.java)
    private val uyanik = guc.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "Refire:mola").apply { setReferenceCounted(false) }
    private var serit: TextView? = null
    private var izlenen: LocalDateTime? = null
    private var titredi: LocalDateTime? = null
    private var kapatilan: LocalDateTime? = null

    /** Ana iş parçacığında, servis döngüsünün her turunda çağrılır. */
    fun izle(odak: Odak, an: LocalDateTime, ondeki: String?, engelliUygulamada: Boolean) {
        val bitis = odak.molaBitis
        if (bitis != null && odak.moladaMi(an) && odak.odaktaMi(bitis)) {
            if (izlenen != bitis) {
                izlenen = bitis
                bildirimiKaldir(context)
                // Ekran kapalıyken telefon uyursa mola sonunu kaçırırız; kilit en geç molayla birlikte kalkar.
                uyanik.acquire(ChronoUnit.MILLIS.between(an, bitis) + 5_000)
            }
            val kalan = odak.molaninSonSaniyeleri(an)
            // Refire'ın kendi ekranında zaten sayaç var.
            if (kalan != null && guc.isInteractive && ondeki != context.packageName && kapatilan != bitis) {
                seridiGoster(kalan, bitis)
            } else {
                seridiKaldir()
            }
            return
        }
        seridiKaldir()
        val biten = izlenen ?: return
        izlenen = null
        // "Molayı Bitir" ile kendisi dönene veya engel ekranını görecek olana ayrıca haber gerekmez.
        val kendiBitti = bitis == biten && odak.odaktaMi(an)
        if (kendiBitti && !(guc.isInteractive && engelliUygulamada)) bildir()
        uyanik.release()
    }

    fun birak() {
        seridiKaldir()
        uyanik.release()
    }

    private fun seridiGoster(kalan: Int, bitis: LocalDateTime) {
        if (!Settings.canDrawOverlays(context)) return
        val gorunum = serit ?: yeniSerit(bitis).also { serit = it }
        gorunum.text = context.getString(R.string.break_ending, kalan)
        if (titredi != bitis) {
            titredi = bitis
            titret()
        }
    }

    private fun yeniSerit(bitis: LocalDateTime): TextView {
        fun dp(deger: Int) = (deger * context.resources.displayMetrics.density).toInt()
        val gorunum = TextView(context).apply {
            setTextColor(context.getColor(R.color.refire_background))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 16f)
            typeface = Typeface.DEFAULT_BOLD
            setPadding(dp(20), dp(10), dp(20), dp(10))
            elevation = dp(6).toFloat()
            background = GradientDrawable().apply {
                cornerRadius = dp(24).toFloat()
                setColor(context.getColor(R.color.refire_orange))
            }
            // Altındaki bir düğmeyi kapatıyorsa dokununca çekilsin.
            setOnClickListener {
                kapatilan = bitis
                seridiKaldir()
            }
        }
        val ayar = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
            y = dp(12)
        }
        context.getSystemService(WindowManager::class.java).addView(gorunum, ayar)
        return gorunum
    }

    private fun seridiKaldir() {
        serit?.let { context.getSystemService(WindowManager::class.java).removeView(it) }
        serit = null
    }

    /** Bildirim türünde titreşim: telefon tamamen sessizdeyse o da susar. */
    @Suppress("DEPRECATION")
    private fun titret() {
        context.getSystemService(Vibrator::class.java).vibrate(
            VibrationEffect.createOneShot(KISA_TITRESIM_MS, VibrationEffect.DEFAULT_AMPLITUDE),
            AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_NOTIFICATION).build(),
        )
    }

    private fun bildir() {
        val yonetici = context.getSystemService(NotificationManager::class.java)
        yonetici.createNotificationChannel(
            NotificationChannel(KANAL, context.getString(R.string.channel_break), NotificationManager.IMPORTANCE_HIGH).apply {
                setSound(null, null)
                enableVibration(true)
                vibrationPattern = TITRESIM
            }
        )
        yonetici.notify(
            BILDIRIM_ID,
            Notification.Builder(context, KANAL)
                .setSmallIcon(R.drawable.ic_bildirim)
                .setColor(context.getColor(R.color.refire_orange))
                .setContentTitle(context.getString(R.string.break_ended))
                .setContentText(context.getString(R.string.break_ended_detail))
                .setContentIntent(
                    PendingIntent.getActivity(
                        context, 0, Intent(context, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE,
                    )
                )
                .setAutoCancel(true)
                .setTimeoutAfter(BILDIRIM_OMRU_MS)
                .build(),
        )
    }

    companion object {
        fun bildirimiKaldir(context: Context) =
            context.getSystemService(NotificationManager::class.java).cancel(BILDIRIM_ID)
    }
}
