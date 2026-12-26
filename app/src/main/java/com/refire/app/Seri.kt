package com.refire.app

import java.time.LocalDate
import java.time.temporal.ChronoUnit

/** Bir günün seriye sayılması için o gün yapılması gereken en az Focus, dakika. */
const val SERI_ESIGI_DK = 25

/** Ateşin büyümesinin durduğu seri uzunluğu, gün. */
private const val EN_BUYUK_SERI = 14

/** Seri büyüdükçe bekleyen ateşe eklenen en fazla güç. Focus'taki harlı ateşe hiç ulaşmaz. */
private const val SERI_EN_COK_GUC = 0.4f

/** Bu kadar günlük her seri bir kibrit kazandırır. */
const val KIBRIT_GUNU = 7
private const val EN_COK_KIBRIT = 2

/**
 * Art arda Focus yapılan günler. [sonGun], seriye sayılan son gündür.
 * Kaçırılan günü önce bir kibrit kurtarır. Kibrit yoksa seri sıfırlanmaz, yarıya iner: ateş sönmez, küçülür.
 */
data class Seri(val gun: Int = 0, val sonGun: LocalDate? = null, val kibrit: Int = 1) {

    private fun kacirilan(bugun: LocalDate): Int =
        sonGun?.let { ChronoUnit.DAYS.between(it, bugun) - 1 }?.coerceIn(0, 31)?.toInt() ?: 0

    /** Bugün görünen seri. Dün sayıldıysa bugün henüz kaybedilmiş değildir. */
    fun bugun(bugun: LocalDate): Int =
        if (sonGun == null) 0 else gun shr (kacirilan(bugun) - kibrit).coerceAtLeast(0)

    fun kalanKibrit(bugun: LocalDate): Int = (kibrit - kacirilan(bugun)).coerceAtLeast(0)

    /** Kibritin kurtardığı günler. */
    fun kurtarilan(bugun: LocalDate): List<LocalDate> =
        if (sonGun == null || gun == 0) emptyList()
        else (1..minOf(kacirilan(bugun), kibrit)).map { sonGun.plusDays(it.toLong()) }

    /** Bugün eşik geçildi. Aynı gün ikinci kez sayılmaz. */
    fun say(bugun: LocalDate): Seri {
        if (sonGun == bugun) return this
        val eski = bugun(bugun)
        // Baştan başlayan da bir kibritle başlar.
        val kalan = if (eski == 0) maxOf(kalanKibrit(bugun), 1) else kalanKibrit(bugun)
        val yeni = eski + 1
        val kazanilan = if (yeni % KIBRIT_GUNU == 0) 1 else 0
        return Seri(yeni, bugun, (kalan + kazanilan).coerceAtMost(EN_COK_KIBRIT))
    }
}

/** Seri büyüdükçe Focus dışındaki ateş de biraz büyür. */
fun seriGucu(gun: Int): Float = gun.coerceIn(0, EN_BUYUK_SERI).toFloat() / EN_BUYUK_SERI * SERI_EN_COK_GUC
