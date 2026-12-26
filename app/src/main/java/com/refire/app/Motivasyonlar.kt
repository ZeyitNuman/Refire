package com.refire.app

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.util.Log
import java.io.File
import java.io.IOException
import kotlin.math.max
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private const val EN_BUYUK_RESIM_PX = 2048
private const val KAPAK_PX = 320

/** Birçok video siyah ekranla açılıyor; kapak ilk kareden değil bu andan alınır. */
private const val KAPAK_ANI_US = 1_000_000L

private const val BASARI_EKI = "_basari"

val File.resimMi: Boolean get() = extension == "jpg"

val File.sesMi: Boolean get() = extension == "m4a"

val File.videoMu: Boolean get() = extension == "mp4"

/** Focus bitince kullanıcının kendine çektiği video. */
val File.basariMi: Boolean get() = nameWithoutExtension.endsWith(BASARI_EKI)

/**
 * Kullanıcının motivasyon videoları, resimleri ve ses kayıtları. Seçilenler uygulamanın kendi klasörüne
 * kopyalanır, böylece galeriden silinseler bile engel ekranı boş kalmaz.
 */
class Motivasyonlar(private val context: Context, private val ayarlar: Ayarlar = Ayarlar(context)) {
    // Klasör adı, yalnızca video eklenebilen ilk sürümden kaldı.
    private val klasor = File(context.filesDir, "videolar")

    /** Kullanıcının dizdiği sırayla; yeni eklenenler sona gelir. */
    fun hepsi(): List<File> {
        val adlar = klasor.listFiles { dosya -> dosya.videoMu || dosya.resimMi || dosya.sesMi }
            .orEmpty().map { it.name }.sorted()
        return siraya(adlar, ayarlar.motivasyonSirasi).map { File(klasor, it) }
    }

    /** Dosya açılamıyorsa veya yer yoksa false döner. */
    suspend fun ekle(kaynak: Uri): Boolean = withContext(Dispatchers.IO) {
        klasor.mkdirs()
        val gecici = File(klasor, "yeni.part")
        val resim = context.contentResolver.getType(kaynak).orEmpty().startsWith("image/")
        try {
            val alindi = if (resim) resmiKopyala(kaynak, gecici) else videoyuKopyala(kaynak, gecici)
            val uzanti = if (resim) "jpg" else "mp4"
            alindi && gecici.renameTo(File(klasor, "${System.currentTimeMillis()}.$uzanti"))
        } catch (hata: IOException) {
            Log.w("Refire", "dosya kopyalanamadi", hata)
            false
        } catch (hata: SecurityException) {
            Log.w("Refire", "dosyayi okuma izni yok", hata)
            false
        } finally {
            gecici.delete()
        }
    }

    private fun videoyuKopyala(kaynak: Uri, hedef: File): Boolean {
        val girdi = context.contentResolver.openInputStream(kaynak) ?: return false
        girdi.use { okunan -> hedef.outputStream().use { okunan.copyTo(it) } }
        return bilgiOku(hedef) { it.extractMetadata(MediaMetadataRetriever.METADATA_KEY_HAS_VIDEO) } == "yes"
    }

    /** Resmi ekrana yetecek boyuta indirir; fotoğraftaki konum bilgisi de böylece kopyalanmaz. */
    private fun resmiKopyala(kaynak: Uri, hedef: File): Boolean {
        val resim = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            ImageDecoder.decodeBitmap(
                ImageDecoder.createSource(context.contentResolver, kaynak)
            ) { cozucu, bilgi, _ ->
                cozucu.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                cozucu.setTargetSampleSize(kucultme(bilgi.size.width, bilgi.size.height, EN_BUYUK_RESIM_PX))
            }
        } else {
            val boyut = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.contentResolver.openInputStream(kaynak)?.use { BitmapFactory.decodeStream(it, null, boyut) }
            val ayar = BitmapFactory.Options().apply {
                inSampleSize = kucultme(boyut.outWidth, boyut.outHeight, EN_BUYUK_RESIM_PX)
            }
            context.contentResolver.openInputStream(kaynak)?.use { BitmapFactory.decodeStream(it, null, ayar) }
        } ?: return false
        return hedef.outputStream().use { resim.compress(Bitmap.CompressFormat.JPEG, 92, it) }
    }

    /** Kaydedilen sesi listenin sonuna ekler. */
    suspend fun sesEkle(kayit: File): Boolean = withContext(Dispatchers.IO) {
        klasor.mkdirs()
        try {
            kayit.copyTo(File(klasor, "${System.currentTimeMillis()}.m4a"))
            true
        } catch (hata: IOException) {
            Log.w("Refire", "ses kaydedilemedi", hata)
            false
        } finally {
            kayit.delete()
        }
    }

    /** Başarı videosunu listeye koyar; bir sonraki kaçışta sıra ona gelir. */
    suspend fun basariEkle(cekim: File): Boolean = withContext(Dispatchers.IO) {
        klasor.mkdirs()
        val oncekiler = hepsi().map { it.name }
        val yeni = File(klasor, "${System.currentTimeMillis()}$BASARI_EKI.mp4")
        try {
            cekim.copyTo(yeni)
            ayarlar.motivasyonSirasi = siradakiYap(oncekiler, ayarlar.sonMotivasyon, yeni.name)
            true
        } catch (hata: IOException) {
            Log.w("Refire", "basari videosu eklenemedi", hata)
            yeni.delete()
            false
        } finally {
            cekim.delete()
        }
    }

    /** Videonun oynamaya başladığı an, milisaniye. Baş taraf dosyada durur, yalnızca atlanır. */
    fun basi(dosya: File): Long = ayarlar.videoBaslari[dosya.name] ?: 0L

    fun basiniSec(dosya: File, ms: Long) {
        ayarlar.videoBaslari = if (ms > 0) ayarlar.videoBaslari + (dosya.name to ms) else ayarlar.videoBaslari - dosya.name
    }

    fun sil(dosya: File) {
        dosya.delete()
        basiniSec(dosya, 0)
    }

    /** Sonunda logo olup olmadığına henüz bakılmamış videolar. */
    fun bakilmayanlar(): List<File> =
        ayarlar.logoBakilanlar.let { bakilan -> hepsi().filter { it.videoMu && !it.basariMi && it.name !in bakilan } }

    fun bakildi(dosya: File) {
        val duran = hepsi().map { it.name }.toSet()
        ayarlar.logoBakilanlar = ayarlar.logoBakilanlar.intersect(duran) + dosya.name
    }

    /** Kesilecek yeri önerir. Logo bulunamazsa videonun tamamı seçili kalır; video okunamazsa null. */
    suspend fun kirpmaOner(dosya: File, logoAra: Boolean = true): Kirpma? = withContext(Dispatchers.IO) {
        bilgiOku(dosya) { okuyucu ->
            okuyucu.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull()?.let { sure ->
                val logo = if (logoAra) logoBaslangici(sure) { kucukKare(okuyucu, it) } else null
                Kirpma(dosya, sure, basi(dosya), logo ?: sure, logoBulundu = logo != null)
            }
        }
    }

    /** Videoyu [sonMs] anında keser. Dosyanın adı ve listedeki yeri aynı kalır. */
    suspend fun kirp(dosya: File, sonMs: Long): Boolean = withContext(Dispatchers.IO) {
        val gecici = File(klasor, "kesilen.part")
        val donus = bilgiOku(dosya) { it.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION) }
        try {
            // Yeni dosya gerçekten açılabiliyorsa eskisinin yerine geçer.
            sonunuKes(dosya, gecici, sonMs, donus?.toIntOrNull() ?: 0) &&
                bilgiOku(gecici) { it.extractMetadata(MediaMetadataRetriever.METADATA_KEY_HAS_VIDEO) } == "yes" &&
                gecici.renameTo(dosya)
        } finally {
            gecici.delete()
        }
    }

    fun siradaki(): File? =
        siradakiAd(hepsi().map { it.name }, ayarlar.sonMotivasyon)?.let { File(klasor, it) }

    /** Sıradakini verir ve sırayı ilerletir, böylece bir dahaki sefere başkası gelir. */
    fun siradakiniGoster(): File? = siradaki()?.also { ayarlar.sonMotivasyon = it.name }

    /** Yeni dizilişte en üstteki ilk çıkar. */
    fun diz(dosyalar: List<File>) {
        ayarlar.motivasyonSirasi = dosyalar.map { it.name }
        ayarlar.sonMotivasyon = null
    }

    /** Videonun veya ses kaydının süresi, milisaniye. Resmin süresi yoktur. */
    suspend fun sure(dosya: File): Long? = withContext(Dispatchers.IO) {
        if (dosya.resimMi) {
            null
        } else {
            bilgiOku(dosya) { it.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION) }?.toLongOrNull()
                ?.minus(basi(dosya))
        }
    }

    suspend fun kapak(dosya: File): Bitmap? = withContext(Dispatchers.IO) {
        if (dosya.sesMi) {
            null
        } else if (dosya.resimMi) {
            resimOku(dosya, KAPAK_PX)
        } else {
            bilgiOku(dosya) { okuyucu ->
                val an = basi(dosya) * 1000 + KAPAK_ANI_US
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
                    okuyucu.getScaledFrameAtTime(
                        an, MediaMetadataRetriever.OPTION_CLOSEST, KAPAK_PX, KAPAK_PX,
                    ) ?: okuyucu.frameAtTime
                } else {
                    okuyucu.getFrameAtTime(an) ?: okuyucu.frameAtTime
                }
            }
        }
    }

    suspend fun resim(dosya: File): Bitmap? = withContext(Dispatchers.IO) { resimOku(dosya, EN_BUYUK_RESIM_PX) }

    private fun resimOku(dosya: File, enBuyuk: Int): Bitmap? {
        val boyut = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(dosya.path, boyut)
        val ayar = BitmapFactory.Options().apply {
            inSampleSize = kucultme(boyut.outWidth, boyut.outHeight, enBuyuk)
        }
        return BitmapFactory.decodeFile(dosya.path, ayar)
    }

    private fun <T> bilgiOku(dosya: File, oku: (MediaMetadataRetriever) -> T?): T? {
        val okuyucu = MediaMetadataRetriever()
        return try {
            okuyucu.setDataSource(dosya.path)
            oku(okuyucu)
        } catch (hata: RuntimeException) {
            // Bozuk veya desteklenmeyen dosyada Android bu hatayı fırlatıyor.
            Log.w("Refire", "video okunamadi: ${dosya.name}", hata)
            null
        } finally {
            okuyucu.release()
        }
    }
}

/** Uzun kenarı [enBuyuk] değerine sığdıran, ikinin kuvveti olan küçültme oranı. */
fun kucultme(en: Int, boy: Int, enBuyuk: Int): Int {
    var oran = 1
    while (max(en, boy) / oran > enBuyuk) oran *= 2
    return oran
}

fun siraya(adlar: List<String>, kayitliSira: List<String>): List<String> =
    kayitliSira.filter { it in adlar } + adlar.filter { it !in kayitliSira }

/** [yeni] dosyayı, son gösterilenden hemen sonraya koyar. */
fun siradakiYap(adlar: List<String>, sonGosterilen: String?, yeni: String): List<String> =
    adlar.toMutableList().apply { add(indexOf(sonGosterilen) + 1, yeni) }

/** Son gösterilenden sonraki; sona gelince başa döner. */
fun siradakiAd(adlar: List<String>, sonGosterilen: String?): String? =
    if (adlar.isEmpty()) null else adlar[(adlar.indexOf(sonGosterilen) + 1) % adlar.size]
