package com.refire.app

import java.time.LocalDate
import java.time.LocalDateTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class KayitVeKirpmaTest {
    private val carsamba = LocalDate.of(2026, 12, 23)

    @Test
    fun kayitYazilipAyniOkunur() {
        val kayit = GunKaydi(3600, 14, 2)
        assertEquals(kayit, gunKaydiOku(kayit.yaz()))
        val seans = Seans(kayit, erken = true, bitis = LocalDateTime.of(2026, 12, 23, 20, 15, 3, 5_000))
        assertEquals(seans, seansOku(seans.yaz()))
    }

    @Test
    fun bozukKayitBosGunSayilir() {
        assertEquals(GunKaydi(), gunKaydiOku(""))
        assertEquals(GunKaydi(), gunKaydiOku("a,b,c"))
    }

    @Test
    fun yarimHaftaGecenHaftaninAyniGunuyleKarsilastirilir() {
        val kayitlar = mapOf(
            carsamba.minusDays(2) to GunKaydi(1000, 3, 1),
            carsamba to GunKaydi(500, 1, 0),
            carsamba.minusDays(8) to GunKaydi(700), // Geçen salı.
            carsamba.minusDays(5) to GunKaydi(9000), // Geçen cuma, karşılaştırmaya girmez.
        )
        val karne = karne(carsamba) { kayitlar[it] ?: GunKaydi() }
        assertEquals(GunKaydi(1500, 4, 1), karne.toplam)
        assertEquals(1500, karne.gunler[0].focusSn + karne.gunler[2].focusSn)
        assertEquals(800, karne.farkSn)
        assertEquals(9700, karne.gecenToplamSn)
    }

    @Test
    fun seviyelerSaatleKazanilir() {
        assertNull(seviye(10 * 3600 - 1))
        assertEquals(Seviye.KIVILCIM, seviye(10 * 3600))
        assertEquals(Seviye.ALEV, seviye(100 * 3600))
        assertEquals(0.5f, seviyeIlerlemesi(5 * 3600), 0.001f)
        assertEquals(1f, seviyeIlerlemesi(2000 * 3600), 0f)
    }

    @Test
    fun hedefTarihiGecinceGeriSayimKalkar() {
        assertEquals(120L, Hedef("YKS", carsamba.plusDays(120)).kalanGun(carsamba))
        assertEquals(0L, Hedef("YKS", carsamba).kalanGun(carsamba))
        assertNull(Hedef("YKS", carsamba.minusDays(1)).kalanGun(carsamba))
        assertNull(Hedef("Kitap").kalanGun(carsamba))
    }

    @Test
    fun basariVideosuSiradakiOlur() {
        val adlar = listOf("a", "b", "c")
        assertEquals("yeni", siradakiAd(siradakiYap(adlar, "b", "yeni"), "b"))
        assertEquals("yeni", siradakiAd(siradakiYap(adlar, "c", "yeni"), "c"))
        assertEquals("yeni", siradakiAd(siradakiYap(adlar, null, "yeni"), null))
    }

    @Test
    fun eskiSonucGosterilmez() {
        val an = carsamba.atTime(20, 0)
        val seans = Seans(GunKaydi(3000), erken = false, bitis = an)
        assertTrue(seans.gosterilirMi(an.plusHours(2)))
        assertFalse(seans.gosterilirMi(an.plusHours(13)))
    }

    /** Hareketli bir görüntü, [logo] anından sonra donuk arka plan ve ortada oynayan logo. */
    private fun video(logo: Long, ortaOynar: Boolean = true): (Long) -> IntArray = { ms ->
        IntArray(KARE_PX * KARE_PX) { i ->
            val ortada = i % KARE_PX in 12..19 && i / KARE_PX in 12..19
            when {
                ms < logo -> ((ms / 40 + i) * 37 % 200).toInt()
                ortada && ortaOynar -> (ms / 10 % 200).toInt()
                else -> 20
            }
        }
    }

    @Test
    fun logonunBasladigiYerBulunur() {
        val bulunan = logoBaslangici(16_283, video(12_250))!!
        assertTrue("bulunan $bulunan", bulunan in 12_250..12_300)
    }

    @Test
    fun logosuzVideodaOneriCikmaz() {
        assertNull("hareketli", logoBaslangici(16_000, video(99_000)))
        assertNull("bastan sona donuk", logoBaslangici(16_000, video(0)))
        assertNull("donuk ama logosuz", logoBaslangici(16_000, video(12_000, ortaOynar = false)))
        assertNull("cok kisa", logoBaslangici(16_000, video(15_200)))
        assertNull("kare okunamadi", logoBaslangici(16_000) { null })
    }
}
