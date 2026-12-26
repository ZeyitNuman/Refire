package com.refire.app

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.PixelFormat
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import android.provider.Settings
import android.util.Log
import android.view.View
import android.view.WindowManager
import java.time.LocalDateTime
import java.time.temporal.ChronoUnit
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private const val KANAL = "engelleme"
private const val BILDIRIM_ID = 1
private const val SEANS_KANALI = "seans"
private const val SEANS_BILDIRIM_ID = 2
private const val ODAK_ARALIGI_MS = 500L
private const val EKRAN_KAPALI_ARALIGI_MS = 2_000L
private const val SERBEST_ARALIGI_MS = 10_000L
private const val PERDE_BEKLEME_MS = 150L
private const val EN_COK_DENEME = 5
private const val GERIYE_BAKIS_MS = 3 * 60 * 60_000L
private const val FOCUS_KAYIT_SN = 15

/** Öndeki uygulamayı izler; odak sırasında engelli bir uygulama öndeyse engel ekranını açar. */
class EngelServisi : Service() {

    private val kapsam = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val ayarlar by lazy { Ayarlar(this) }
    private var izleme: Job? = null
    private var perde: View? = null
    private val molaSonu by lazy { MolaSonu(this) }

    private var sonSayim: LocalDateTime? = null
    private var birikenMs = 0L
    private var bildirimAnahtari: Any? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        kapsam.launch(Dispatchers.Main) {
            EngelActivity.acik.collect { acik -> if (acik) perdeyiKaldir() }
        }
    }

    /** Ayarlar her değiştiğinde yeniden çağrılır; izleme yeni ayarlarla baştan başlar. */
    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        onPlanaCik()
        izleme?.cancel()
        izleme = kapsam.launch { izle() }
        _calisiyor.value = true
        return START_STICKY
    }

    override fun onDestroy() {
        kapsam.cancel()
        perdeyiKaldir()
        molaSonu.birak()
        _calisiyor.value = false
        super.onDestroy()
    }

    private suspend fun izle() {
        val kullanim = getSystemService(UsageStatsManager::class.java)
        val guc = getSystemService(PowerManager::class.java)
        val olay = UsageEvents.Event()

        var ondeki: String? = null
        var ondekiZamani = 0L
        var deneme = 0
        // İlk sorguda geriye bakıyoruz ki odak başladığında önde ne olduğunu bilelim.
        var sorguBaslangici = System.currentTimeMillis() - GERIYE_BAKIS_MS

        while (true) {
            val an = LocalDateTime.now()
            val odak = ayarlar.odak
            focusuSay(odak, an)
            ayarlar.seansiKapat(an)?.let(::seansiBildir)
            if (!odak.servisGerekliMi(an)) {
                stopSelf()
                return
            }
            bildirimiYenile(odak, an)

            val odakta = odak.odaktaMi(an)
            if (odakta && guc.isInteractive) {
                val simdi = System.currentTimeMillis()
                val olaylar = kullanim.queryEvents(sorguBaslangici, simdi)
                while (olaylar.hasNextEvent()) {
                    olaylar.getNextEvent(olay)
                    if (olay.eventType == UsageEvents.Event.ACTIVITY_RESUMED &&
                        olay.timeStamp >= ondekiZamani
                    ) {
                        ondeki = olay.packageName
                        ondekiZamani = olay.timeStamp
                    }
                }
                // Sistem olayları biraz geç yazabiliyor, o yüzden aralıklar 2 saniye üst üste biniyor.
                sorguBaslangici = simdi - 2_000
            }

            withContext(Dispatchers.Main) {
                molaSonu.izle(odak, an, ondeki, engelliUygulamada = ondeki in ayarlar.engellenenler)
            }

            val engellenen = ondeki?.takeIf { it in ayarlar.engellenenler && odak.engelliMi(an) }
            if (engellenen == null) {
                deneme = 0
                withContext(Dispatchers.Main) { perdeyiKaldir() }
            } else if (guc.isInteractive && !EngelActivity.acik.value) {
                deneme++
                // Hangi uygulamanın açıldığı kullanıcının telefonunda kayda geçmesin.
                if (BuildConfig.DEBUG) Log.i("Refire", "engelleniyor: $engellenen, deneme $deneme")
                withContext(Dispatchers.Main) {
                    // Ekran hiç gelmiyorsa kullanıcı boş perdenin arkasında kalmasın.
                    if (deneme <= EN_COK_DENEME) perdeyiCek() else perdeyiKaldir()
                    engelEkraniniAc(engellenen)
                }
                if (deneme == EN_COK_DENEME) ayarlar.engelDurduruldu = true
            }
            delay(
                when {
                    !odakta -> SERBEST_ARALIGI_MS
                    // Günlerce süren Focus, ekran kapalıyken pili boşuna harcamasın.
                    !guc.isInteractive && !odak.moladaMi(an) -> EKRAN_KAPALI_ARALIGI_MS
                    else -> ODAK_ARALIGI_MS
                }
            )
        }
    }

    private fun focusuSay(odak: Odak, an: LocalDateTime) {
        sonSayim?.let { birikenMs += odak.focusSuresi(it, an) }
        sonSayim = an
        val saniye = (birikenMs / 1000).toInt()
        if (saniye >= FOCUS_KAYIT_SN || (saniye > 0 && !odak.odaktaMi(an))) {
            val sayilan = odak.sayilacakSure(saniye, ayarlar.gun(an.toLocalDate()).focusSn, an)
            if (sayilan > 0) ayarlar.focusEkle(sayilan)
            birikenMs -= saniye * 1000L
        }
    }

    /**
     * Engel ekranı gelene kadar uygulamanın önünü kapatır. Xiaomi arka plandan ekran açmayı
     * ancak uygulamanın görünür bir penceresi varsa kabul ediyor; kısa bekleme bunun için.
     */
    private suspend fun perdeyiCek() {
        if (perde != null || !Settings.canDrawOverlays(this)) return
        val gorunum = View(this).apply { setBackgroundColor(getColor(R.color.refire_background)) }
        val ayar = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.OPAQUE,
        )
        getSystemService(WindowManager::class.java).addView(gorunum, ayar)
        perde = gorunum
        delay(PERDE_BEKLEME_MS)
    }

    private fun perdeyiKaldir() {
        perde?.let { getSystemService(WindowManager::class.java).removeView(it) }
        perde = null
    }

    private fun engelEkraniniAc(paket: String) {
        startActivity(
            Intent(this, EngelActivity::class.java)
                .putExtra(EngelActivity.EK_PAKET, paket)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_NO_ANIMATION)
        )
    }

    private fun onPlanaCik() {
        getSystemService(NotificationManager::class.java).createNotificationChannel(
            NotificationChannel(KANAL, getString(R.string.channel_name), NotificationManager.IMPORTANCE_LOW)
        )
        // Android bunu bizim sonraki güncellememizden geç gösterebiliyor; baştan doğru metinle başlasın.
        val bildirim = durumBildirimi(ayarlar.odak, LocalDateTime.now())
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(BILDIRIM_ID, bildirim, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        } else {
            startForeground(BILDIRIM_ID, bildirim)
        }
        bildirimAnahtari = null
    }

    /** Bildirim metni dakikada bir veya ayar değişince hesaplanır. */
    private fun bildirimiYenile(odak: Odak, an: LocalDateTime) {
        val dakika = an.truncatedTo(ChronoUnit.MINUTES)
        // Dil değişince metin de hemen değişsin.
        val anahtar = listOf(odak, dakika, odak.moladaMi(an), resources.configuration.locales)
        if (anahtar == bildirimAnahtari) return
        bildirimAnahtari = anahtar
        getSystemService(NotificationManager::class.java).notify(BILDIRIM_ID, durumBildirimi(odak, an))
    }

    private fun durumBildirimi(odak: Odak, an: LocalDateTime): Notification {
        val degisim = odak.sonrakiDegisim(an)
        return when {
            odak.odaktaMi(an) && odak.moladaMi(an) && odak.molaBitis != null -> bildirim(
                getString(R.string.notification_break),
                getString(R.string.notification_break_left, kalanYaz(an, odak.molaBitis)),
            )
            odak.odaktaMi(an) && degisim != null -> bildirim(
                getString(R.string.notification_focus),
                getString(R.string.notification_focus_left, kalanYaz(an, degisim)),
            )
            odak.odaktaMi(an) -> bildirim(
                getString(R.string.notification_focus),
                getString(R.string.until_stop),
            )
            degisim != null -> bildirim(
                getString(R.string.notification_ready),
                getString(
                    R.string.notification_next,
                    resources.getStringArray(R.array.days)[degisim.dayOfWeek.ordinal],
                    saatYaz(degisim),
                ),
            )
            else -> bildirim(getString(R.string.notification_ready))
        }
    }

    /** Saniye saymaz, dakikada bir değişir: göz ucuyla bakınca yetsin, dikkat çekmesin. */
    private fun kalanYaz(an: LocalDateTime, bitis: LocalDateTime): String {
        val gun = kalanGun(an, bitis)
        if (gun != null) return resources.getQuantityString(R.plurals.days_count, gun, gun)
        return sureYaz(resources, ((ChronoUnit.SECONDS.between(an, bitis) + 59) / 60).toInt())
    }

    /** Focus bittiğinde kullanıcı genelde başka uygulamadadır; sonucu bildirimle haber veririz. */
    private fun seansiBildir(seans: Seans) {
        val yonetici = getSystemService(NotificationManager::class.java)
        yonetici.createNotificationChannel(
            NotificationChannel(SEANS_KANALI, getString(R.string.channel_session), NotificationManager.IMPORTANCE_DEFAULT)
        )
        yonetici.notify(
            SEANS_BILDIRIM_ID,
            Notification.Builder(this, SEANS_KANALI)
                .setSmallIcon(R.drawable.ic_bildirim)
                .setColor(getColor(R.color.refire_orange))
                .setContentTitle(getString(R.string.session_done))
                .setContentText(getString(R.string.session_notification, seans.kayit.focusSn / 60))
                .setContentIntent(uygulamayiAc())
                .setAutoCancel(true)
                .build(),
        )
    }

    private fun uygulamayiAc(): PendingIntent = PendingIntent.getActivity(
        this,
        0,
        Intent(this, MainActivity::class.java),
        PendingIntent.FLAG_IMMUTABLE,
    )

    private fun bildirim(baslik: String, metin: String? = null): Notification {
        return Notification.Builder(this, KANAL)
            .setSmallIcon(R.drawable.ic_bildirim)
            .setColor(getColor(R.color.refire_orange))
            .setContentTitle(baslik)
            .setContentText(metin)
            .setContentIntent(uygulamayiAc())
            .setOnlyAlertOnce(true)
            .setOngoing(true)
            .build()
    }

    companion object {
        private val _calisiyor = MutableStateFlow(false)
        val calisiyor: StateFlow<Boolean> = _calisiyor

        fun seansBildiriminiKaldir(context: Context) =
            context.getSystemService(NotificationManager::class.java).cancel(SEANS_BILDIRIM_ID)
    }
}
