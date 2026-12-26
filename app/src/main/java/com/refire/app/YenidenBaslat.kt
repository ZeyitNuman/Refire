package com.refire.app

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.SystemClock
import android.provider.Settings
import java.time.LocalDateTime

/** Telefon yeniden başlayınca veya Refire güncellenince planın çalışmaya devam etmesini sağlar. */
class YenidenBaslat : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == Intent.ACTION_BOOT_COMPLETED) {
            val ayarlar = Ayarlar(context)
            ayarlar.gorulenAcilis = acilisSayisi(context)
            ayarlar.acilisKacti = false
        }
        when (intent.action) {
            Intent.ACTION_BOOT_COMPLETED, Intent.ACTION_MY_PACKAGE_REPLACED -> servisiEslestir(context)
        }
    }
}

/** Android açılış haberini telefon açıldıktan bir süre sonra yollar; ondan önce karar verilmez. */
private const val ACILIS_PAYI_MS = 3 * 60_000L

private fun acilisSayisi(context: Context): Int =
    Settings.Global.getInt(context.contentResolver, Settings.Global.BOOT_COUNT, 0)

/** Bazı telefonlar izin verilmedikçe açılışta uygulamaları başlatmaz ve bunu söylemez; biz fark ederiz. */
fun acilisiDenetle(context: Context, ayarlar: Ayarlar) {
    val simdiki = acilisSayisi(context)
    val gorulen = ayarlar.gorulenAcilis
    if (gorulen == simdiki) return
    if (gorulen != null) {
        if (SystemClock.elapsedRealtime() < ACILIS_PAYI_MS) return
        ayarlar.acilisKacti = true
    }
    ayarlar.gorulenAcilis = simdiki
}

enum class AcilisUyarisi { ONCEDEN, KACTI }

/** Xiaomi'de baştan, diğer telefonlarda ancak gerçekten başlatılmadıysa uyarılır. */
fun acilisUyarisiSec(ayarlar: Ayarlar): AcilisUyarisi? = when {
    ayarlar.acilisKacti -> AcilisUyarisi.KACTI
    xiaomiMi() && !ayarlar.otomatikBaslatmaGoruldu -> AcilisUyarisi.ONCEDEN
    else -> null
}

/** Yapılacak iş varsa servisi başlatır veya yeni ayarları okutur, yoksa durdurur. */
fun servisiEslestir(context: Context) {
    hatirlatmayiKur(context)
    val servis = Intent(context, EngelServisi::class.java)
    val gerekli = Ayarlar(context).odak.servisGerekliMi(LocalDateTime.now())
    if (!gerekli) {
        context.stopService(servis)
    } else if (kullanimErisimiVarMi(context) && ustteGostermeVarMi(context)) {
        context.startForegroundService(servis)
    }
}
