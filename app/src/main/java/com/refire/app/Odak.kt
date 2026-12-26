package com.refire.app

import java.time.LocalDateTime
import java.time.temporal.ChronoUnit

/** Acil girişte uygulamanın açık kaldığı süre. */
const val ACIL_GIRIS_DK = 5L

/** Vazgeçmeden önce en az bu kadar beklenir; video daha uzunsa video kadar. Kullanıcı uzatabilir. */
const val EN_AZ_BEKLEME_SN = 60

/** Kapalı uygulamaya her girişten sonra, o günün sonuna kadar beklemeye eklenen süre. */
const val GIRIS_CEZASI_SN = 30

/** Kullanıcının seçebileceği bekleme süreleri, dakika. İlki en kısası ve varsayılandır. */
val BEKLEME_SECENEKLERI = listOf(1, 3, 5, 10)

/** Mola bitmeden bu kadar saniye önce haber verilir: izlenen kısa videoyu bitirmeye yetsin. */
private const val MOLA_UYARISI_SN = 30

private const val TARANAN_DAKIKA = 8L * 24 * 60

/** Hep kapalı Focus gece de sürer; uyku çalışma sayılmasın diye bir güne en çok bu kadar yazılır. */
const val HEP_KAPALI_GUNLUK_SAAT = 8

/**
 * "Şimdi odaklan" ile elle başlatılan çalışma. [bitis] yoksa kullanıcı durdurana kadar sürer.
 * [hepKapali] günler, aylar sürebilen Focus'tur: mola vermez.
 */
data class Oturum(
    val baslangic: LocalDateTime,
    val bitis: LocalDateTime?,
    val hepKapali: Boolean = bitis == null,
) {
    operator fun contains(an: LocalDateTime): Boolean = an >= baslangic && (bitis == null || an < bitis)
}

/** Ne kadar çalışınca ne kadar mola kazanıldığı, dakika olarak. Gevşekten sıkıya sıralıdır. */
enum class Ritim(val calisma: Long, val mola: Long) {
    DENEME(1, 1), // Yalnızca geliştirme sürümünde görünür.
    KISA(25, 5),
    ORTA(50, 10),
    UZUN(90, 15),
    MOLASIZ(0, 0);

    fun dahaGevsekMi(digeri: Ritim): Boolean = ordinal < digeri.ordinal
}

/** Bir odağın çalışma veya mola parçası. */
data class Bolum(val mola: Boolean, val dakika: Long)

/** Mola hakkı doğar doğmaz kullanılırsa verilen süre nasıl bölünür? */
fun Ritim.bolumler(sure: Long): List<Bolum> {
    if (this == Ritim.MOLASIZ) return listOf(Bolum(mola = false, sure))
    val sonuc = mutableListOf<Bolum>()
    var kalan = sure
    while (kalan > calisma) {
        sonuc += Bolum(mola = false, calisma)
        kalan -= calisma
        val molaSuresi = minOf(mola, kalan)
        sonuc += Bolum(mola = true, molaSuresi)
        kalan -= molaSuresi
    }
    if (kalan > 0) sonuc += Bolum(mola = false, kalan)
    return sonuc
}

/** [giris], bugün pes edip kapalı uygulamaya kaç kez girildiğidir. Video uzun olsa da ek süre üstüne eklenir. */
fun beklemeSuresi(videoMs: Long?, enAzSn: Int = EN_AZ_BEKLEME_SN, giris: Int = 0): Int =
    maxOf(enAzSn, (((videoMs ?: 0L) + 999) / 1000).toInt()) + giris * GIRIS_CEZASI_SN

/** Engelleme kararının dayandığı her şey. Ekran da servis de aynı kuralı buradan okur. */
data class Odak(
    val plan: HaftalikPlan = emptyMap(),
    val oturum: Oturum? = null,
    val ritim: Ritim = Ritim.UZUN,
    val molaBitis: LocalDateTime? = null,
    val acilBitis: LocalDateTime? = null,
    /** Bu ana kadar haftalık plan sayılmaz: kullanıcı süren bloğu erken bitirmiştir. */
    val planAtla: LocalDateTime? = null,
) {
    fun odaktaMi(an: LocalDateTime): Boolean =
        (yasakMi(plan, an) && !(planAtla != null && an < planAtla)) || (oturum != null && an in oturum)

    /** Süren hep kapalı oturum, yoksa null. */
    fun hepKapali(an: LocalDateTime): Oturum? = oturum?.takeIf { it.hepKapali && an in it }

    /** Çalışılan sürenin karneye yazılacak kısmı. [bugunSn], bugün şimdiye kadar yazılandır. */
    fun sayilacakSure(saniye: Int, bugunSn: Int, an: LocalDateTime): Int =
        if (hepKapali(an) == null || yasakMi(plan, an)) saniye
        else saniye.coerceAtMost((HEP_KAPALI_GUNLUK_SAAT * 3600 - bugunSn).coerceAtLeast(0))

    fun moladaMi(an: LocalDateTime): Boolean = molaBitis != null && an < molaBitis

    /** Mola bitmek üzereyse kalan saniye, değilse null. Molayla birlikte Focus da bitiyorsa uyarıya gerek yok. */
    fun molaninSonSaniyeleri(an: LocalDateTime): Int? {
        if (molaBitis == null || !moladaMi(an) || !odaktaMi(molaBitis)) return null
        return ((ChronoUnit.MILLIS.between(an, molaBitis) + 999) / 1000).toInt().takeIf { it <= MOLA_UYARISI_SN }
    }

    fun engelliMi(an: LocalDateTime): Boolean =
        odaktaMi(an) && !moladaMi(an) && !(acilBitis != null && an < acilBitis)

    /** Arka plan servisinin şimdi veya ileride yapacak işi var mı? */
    fun servisGerekliMi(an: LocalDateTime): Boolean =
        !plan.bosMu() || (oturum != null && an in oturum)

    /** Süren odağı bitirir. Haftalık plandaki blok silinmez, yalnızca bu seferlik atlanır. */
    fun bitir(an: LocalDateTime): Odak {
        val elleBiten = copy(oturum = null)
        if (!elleBiten.odaktaMi(an)) return elleBiten
        return elleBiten.copy(planAtla = elleBiten.sonrakiDegisim(an) ?: an.plusDays(1))
    }

    /** İki an arasında molasız çalışılan süre, milisaniye. */
    fun focusSuresi(baslangic: LocalDateTime, bitis: LocalDateTime): Long {
        var toplam = 0L
        var an = baslangic
        while (an < bitis) {
            val sonraki = minOf(an.plusMinutes(1), bitis)
            if (odaktaMi(an) && !moladaMi(an)) toplam += ChronoUnit.MILLIS.between(an, sonraki)
            an = sonraki
        }
        return toplam
    }

    /** Odak/serbest durumunun bir sonraki değişeceği an. Hiç değişmeyecekse null. */
    fun sonrakiDegisim(an: LocalDateTime): LocalDateTime? {
        var simdi = an.truncatedTo(ChronoUnit.MINUTES)
        // Aylar sürebilen oturumda dakika dakika aranmaz, doğrudan sonuna bakılır.
        hepKapali(an)?.let { oturum ->
            val son = oturum.bitis ?: return null
            if (!odaktaMi(son)) return son
            simdi = son
        }
        val durum = odaktaMi(simdi)
        return (1..TARANAN_DAKIKA).asSequence()
            .map { simdi.plusMinutes(it) }
            .firstOrNull { odaktaMi(it) != durum }
    }

    /** Süren odağı, ister elle ister planla başlamış olsun, verilen saat kadar uzatan oturum. */
    fun uzat(an: LocalDateTime, saat: Long): Oturum {
        val simdi = an.truncatedTo(ChronoUnit.MINUTES)
        return Oturum(oturum?.takeIf { an in it }?.baslangic ?: simdi, (sonrakiDegisim(an) ?: simdi).plusHours(saat))
    }

    /** Süren odağı, kullanıcı durdurana kadar sürecek hale getiren oturum. */
    fun suresizYap(an: LocalDateTime): Oturum =
        Oturum(oturum?.takeIf { an in it }?.baslangic ?: an.truncatedTo(ChronoUnit.MINUTES), bitis = null)

    /** Sıradaki molanın hak edileceği an. Geçmişteyse mola hazırdır. Mola yoksa null. */
    fun molaZamani(an: LocalDateTime): LocalDateTime? {
        if (ritim == Ritim.MOLASIZ || !odaktaMi(an) || hepKapali(an) != null) return null
        val odakBasi = odakBaslangici(an)
        val sayacBasi = if (molaBitis != null && molaBitis > odakBasi) molaBitis else odakBasi
        return sayacBasi.plusMinutes(ritim.calisma)
    }

    fun molaHazirMi(an: LocalDateTime): Boolean = molaZamani(an)?.let { an >= it } ?: false

    private fun odakBaslangici(an: LocalDateTime): LocalDateTime {
        val simdi = an.truncatedTo(ChronoUnit.MINUTES)
        val sonSerbest = (1..TARANAN_DAKIKA).asSequence()
            .map { simdi.minusMinutes(it) }
            .firstOrNull { !odaktaMi(it) }
        return sonSerbest?.plusMinutes(1) ?: simdi.minusMinutes(TARANAN_DAKIKA)
    }
}
