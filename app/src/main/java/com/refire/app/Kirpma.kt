package com.refire.app

import android.graphics.Bitmap
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMetadataRetriever
import android.media.MediaMuxer
import android.os.Build
import android.util.Log
import androidx.core.graphics.scale
import java.io.File
import java.io.IOException
import java.nio.ByteBuffer
import kotlin.math.abs

/** Karşılaştırma için her kare bu kenar uzunluğunda gri bir resme küçültülür. */
const val KARE_PX = 32
private const val KENAR_PX = 6

private const val SONDAN_BAK_MS = 300L
private const val ADIM_MS = 500L
private const val HASSASLIK_MS = 40L
private const val EN_KISA_LOGO_MS = 1_500L
private const val EN_UZUN_LOGO_MS = 6_500L

/** Kenarlar bundan az değişiyorsa arka plan donmuş sayılır. Gerçek videolarda 0,1'e karşı en az 4 ölçüldü. */
private const val DONUK_FARK = 1.5f
private const val OYNAYAN_FARK = 1.5f

/** Kırpma ekranına giden video: şu anki başlangıcı ve bitmesi önerilen an. */
data class Kirpma(val dosya: File, val sureMs: Long, val basMs: Long, val sonMs: Long, val logoBulundu: Boolean)

/**
 * Instagram'dan inen videoların sonuna eklenen logolu bölümün başladığı an, milisaniye.
 * O bölümde arka plan donar, yalnızca ortadaki logo oynar; aranan iz budur. Yoksa null.
 * [kare] verilen andaki kareyi [KARE_PX] x [KARE_PX] parlaklık olarak verir.
 */
fun logoBaslangici(sureMs: Long, kare: (Long) -> IntArray?): Long? {
    var sabit = sureMs - SONDAN_BAK_MS
    val sonKare = kare(sabit) ?: return null
    var ortaOynadi = false
    var hareketli = -1L
    while (hareketli < 0) {
        val an = sabit - ADIM_MS
        // Bu kadar uzun donuk kalan şey logo değil, videonun kendisidir.
        if (an <= 0 || sureMs - an > EN_UZUN_LOGO_MS) return null
        val simdiki = kare(an) ?: return null
        if (fark(simdiki, sonKare, kenarMi = true) >= DONUK_FARK) {
            hareketli = an
        } else {
            sabit = an
            if (fark(simdiki, sonKare, kenarMi = false) >= OYNAYAN_FARK) ortaOynadi = true
        }
    }
    while (sabit - hareketli > HASSASLIK_MS) {
        val orta = (sabit + hareketli) / 2
        val ortadaki = kare(orta) ?: return null
        if (fark(ortadaki, sonKare, kenarMi = true) >= DONUK_FARK) hareketli = orta else sabit = orta
    }
    return sabit.takeIf { ortaOynadi && sureMs - it >= EN_KISA_LOGO_MS }
}

private fun fark(a: IntArray, b: IntArray, kenarMi: Boolean): Float {
    var toplam = 0
    var sayi = 0
    val ic = KENAR_PX until KARE_PX - KENAR_PX
    for (y in 0 until KARE_PX) for (x in 0 until KARE_PX) {
        if ((x in ic && y in ic) == kenarMi) continue
        toplam += abs(a[y * KARE_PX + x] - b[y * KARE_PX + x])
        sayi++
    }
    return toplam.toFloat() / sayi
}

/** Videonun verilen andaki karesi, küçük ve gri. */
fun kucukKare(okuyucu: MediaMetadataRetriever, ms: Long): IntArray? {
    val us = ms * 1000
    val kare = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
        okuyucu.getScaledFrameAtTime(us, MediaMetadataRetriever.OPTION_CLOSEST, KARE_PX * 4, KARE_PX * 4)
    } else {
        okuyucu.getFrameAtTime(us, MediaMetadataRetriever.OPTION_CLOSEST)
    } ?: return null
    val noktalar = IntArray(KARE_PX * KARE_PX)
    kare.copy(Bitmap.Config.ARGB_8888, false).scale(KARE_PX, KARE_PX)
        .getPixels(noktalar, 0, KARE_PX, 0, 0, KARE_PX, KARE_PX)
    for (i in noktalar.indices) {
        val renk = noktalar[i]
        noktalar[i] = ((renk shr 16 and 0xFF) * 3 + (renk shr 8 and 0xFF) * 6 + (renk and 0xFF)) / 10
    }
    return noktalar
}

/**
 * Videonun [sonMs] sonrasını atar. Görüntü yeniden sıkıştırılmaz, parçalar olduğu gibi kopyalanır:
 * bu yüzden bir saniyeden kısa sürer ve kalite düşmez. Olmazsa false döner, [kaynak] değişmez.
 */
fun sonunuKes(kaynak: File, hedef: File, sonMs: Long, donus: Int): Boolean {
    val okuyucu = MediaExtractor()
    var yazici: MediaMuxer? = null
    return try {
        okuyucu.setDataSource(kaynak.path)
        val yeni = MediaMuxer(hedef.path, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4).also { yazici = it }
        yeni.setOrientationHint(donus)
        val izler = mutableMapOf<Int, Int>()
        var enBuyukParca = 1 shl 20
        for (iz in 0 until okuyucu.trackCount) {
            val bicim = okuyucu.getTrackFormat(iz)
            val tur = bicim.getString(MediaFormat.KEY_MIME).orEmpty()
            if (!tur.startsWith("video/") && !tur.startsWith("audio/")) continue
            if (bicim.containsKey(MediaFormat.KEY_MAX_INPUT_SIZE)) {
                enBuyukParca = maxOf(enBuyukParca, bicim.getInteger(MediaFormat.KEY_MAX_INPUT_SIZE))
            }
            izler[iz] = yeni.addTrack(bicim)
            okuyucu.selectTrack(iz)
        }
        yeni.start()

        val parca = ByteBuffer.allocate(enBuyukParca)
        val bilgi = MediaCodec.BufferInfo()
        val bitenler = mutableSetOf<Int>()
        while (bitenler.size < izler.size) {
            val iz = okuyucu.sampleTrackIndex
            if (iz < 0) break
            // Kareler gösterim sırasında gelmez. Sınırı geçen ilk kareden sonrakiler ona bağlı olabilir,
            // o yüzden iz orada biter; yoksa son karelerde bozulma görünür.
            if (okuyucu.sampleTime >= sonMs * 1000) bitenler += iz
            if (iz !in bitenler) {
                bilgi.offset = 0
                bilgi.size = okuyucu.readSampleData(parca, 0)
                bilgi.presentationTimeUs = okuyucu.sampleTime
                bilgi.flags = if (okuyucu.sampleFlags and MediaExtractor.SAMPLE_FLAG_SYNC != 0) {
                    MediaCodec.BUFFER_FLAG_KEY_FRAME
                } else {
                    0
                }
                yeni.writeSampleData(izler.getValue(iz), parca, bilgi)
            }
            okuyucu.advance()
        }
        yeni.stop()
        true
    } catch (hata: IOException) {
        Log.w("Refire", "video kesilemedi", hata)
        false
    } catch (hata: RuntimeException) {
        // Desteklenmeyen biçimde MediaMuxer bu hataları fırlatıyor.
        Log.w("Refire", "video kesilemedi", hata)
        false
    } finally {
        okuyucu.release()
        try {
            yazici?.release()
        } catch (hata: RuntimeException) {
            Log.w("Refire", "yazici kapanamadi", hata)
        }
    }
}
