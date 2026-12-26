package com.refire.app

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.temporal.TemporalAdjusters

/** Bir günde ne kadar Focus yapıldığı ve kapalı uygulamalara karşı ne yapıldığı. */
data class GunKaydi(val focusSn: Int = 0, val dayanma: Int = 0, val giris: Int = 0) {
    fun ekle(digeri: GunKaydi) =
        GunKaydi(focusSn + digeri.focusSn, dayanma + digeri.dayanma, giris + digeri.giris)

    fun yaz(): String = "$focusSn,$dayanma,$giris"
}

/** Bozuk kayıt uygulamayı çökertmesin, boş gün sayılsın. */
fun gunKaydiOku(metin: String): GunKaydi {
    val sayilar = metin.split(",").map { it.toIntOrNull() ?: return GunKaydi() }
    return if (sayilar.size == 3) GunKaydi(sayilar[0], sayilar[1], sayilar[2]) else GunKaydi()
}

/** Bundan kısa süren Focus için sonuç ekranı çıkmaz, saniye. */
const val EN_KISA_SEANS_SN = 60

/** Sonuç bu kadar saat içinde görülmezse artık gösterilmez. */
private const val SONUC_OMRU_SAAT = 12L

/** Biten bir Focus'un sonucu. [erken] kullanıcının yarıda bıraktığını söyler. */
data class Seans(val kayit: GunKaydi, val erken: Boolean, val bitis: LocalDateTime) {
    val deneme: Int get() = kayit.dayanma + kayit.giris

    fun gosterilirMi(an: LocalDateTime): Boolean = an < bitis.plusHours(SONUC_OMRU_SAAT)

    fun yaz(): String = "${kayit.yaz()};$erken;$bitis"
}

fun seansOku(metin: String): Seans {
    val (kayit, erken, bitis) = metin.split(";")
    return Seans(gunKaydiOku(kayit), erken.toBoolean(), LocalDateTime.parse(bitis))
}

/** Pazartesiden pazara bir hafta ve önceki haftayla karşılaştırması. */
data class Karne(
    val gunler: List<GunKaydi>,
    val bugun: DayOfWeek,
    /** Geçen haftanın aynı gününe kadarki süre; yarım hafta tam haftayla karşılaştırılmasın. */
    val gecenAyniGuneSn: Int,
    val gecenToplamSn: Int,
) {
    val toplam: GunKaydi = gunler.fold(GunKaydi(), GunKaydi::ekle)
    val farkSn: Int get() = toplam.focusSn - gecenAyniGuneSn
}

fun karne(bugun: LocalDate, gun: (LocalDate) -> GunKaydi): Karne {
    val pazartesi = bugun.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
    val gecen = (0L..6L).map { gun(pazartesi.minusWeeks(1).plusDays(it)).focusSn }
    return Karne(
        gunler = (0L..6L).map { gun(pazartesi.plusDays(it)) },
        bugun = bugun.dayOfWeek,
        gecenAyniGuneSn = gecen.take(bugun.dayOfWeek.value).sum(),
        gecenToplamSn = gecen.sum(),
    )
}

/** Toplam Focus saatiyle kazanılan seviyeler. Seri düşse de seviye hiç düşmez. */
enum class Seviye(val saat: Int) {
    KIVILCIM(10),
    KOZ(40),
    ALEV(100),
    YANGIN(250),
    VOLKAN(500),
    GUNES(1000);

    val saniye: Int get() = saat * 3600
}

fun seviye(toplamSn: Int): Seviye? = Seviye.entries.lastOrNull { toplamSn >= it.saniye }

fun sonrakiSeviye(toplamSn: Int): Seviye? = Seviye.entries.firstOrNull { toplamSn < it.saniye }

/** Bir önceki seviyeden [hedef] seviyeye ne kadar yaklaşıldığı, 0 ile 1 arası. */
fun seviyeYolu(hedef: Seviye, toplamSn: Int): Float {
    val taban = Seviye.entries.getOrNull(hedef.ordinal - 1)?.saniye ?: 0
    return ((toplamSn - taban).toFloat() / (hedef.saniye - taban)).coerceIn(0f, 1f)
}

/** Sıradaki seviyeye ne kadar yaklaşıldığı. */
fun seviyeIlerlemesi(toplamSn: Int): Float = sonrakiSeviye(toplamSn)?.let { seviyeYolu(it, toplamSn) } ?: 1f
