package com.refire.app

import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SeriVeSifreTest {
    private val pazartesi = LocalDate.of(2026, 12, 21)

    @Test
    fun hicFocusYoksaSeriSifir() {
        assertEquals(0, Seri().bugun(pazartesi))
    }

    @Test
    fun artArdaGunlerSeriyiBuyutur() {
        val seri = Seri().say(pazartesi).say(pazartesi.plusDays(1)).say(pazartesi.plusDays(2))
        assertEquals(3, seri.bugun(pazartesi.plusDays(2)))
    }

    @Test
    fun ayniGunIkinciKezSayilmaz() {
        assertEquals(1, Seri().say(pazartesi).say(pazartesi).gun)
    }

    @Test
    fun dunSayildiysaBugunHenuzKaybedilmedi() {
        val seri = Seri(5, pazartesi)
        assertEquals(5, seri.bugun(pazartesi.plusDays(1)))
    }

    @Test
    fun kacirilanHerGunSeriyiYariyaIndirir() {
        val seri = Seri(8, pazartesi, kibrit = 0)
        assertEquals(4, seri.bugun(pazartesi.plusDays(2)))
        assertEquals(2, seri.bugun(pazartesi.plusDays(3)))
        assertEquals(0, seri.bugun(pazartesi.plusDays(100)))
    }

    @Test
    fun kacirdiktanSonraYarisindanDevamEder() {
        val seri = Seri(8, pazartesi, kibrit = 0).say(pazartesi.plusDays(2))
        assertEquals(5, seri.gun)
    }

    @Test
    fun kibritKacirilanGunuKurtarir() {
        val seri = Seri(8, pazartesi, kibrit = 1)
        assertEquals(8, seri.bugun(pazartesi.plusDays(2)))
        assertEquals(listOf(pazartesi.plusDays(1)), seri.kurtarilan(pazartesi.plusDays(2)))
        assertEquals(Seri(9, pazartesi.plusDays(2), kibrit = 0), seri.say(pazartesi.plusDays(2)))
        // İkinci kaçırılan günü kurtaracak kibrit kalmadı.
        assertEquals(4, seri.bugun(pazartesi.plusDays(3)))
    }

    @Test
    fun yediGundeBirKibritKazanilirEnCokIkiTane() {
        var seri = Seri()
        val kibritler = (0L until 21).map { gun -> seri.say(pazartesi.plusDays(gun)).also { seri = it }.kibrit }
        assertEquals(1, kibritler[5])
        assertEquals(2, kibritler[6])
        assertEquals(2, kibritler[20])
    }

    @Test
    fun kibritDunHenuzKaybedilmediyseHarcanmaz() {
        val seri = Seri(3, pazartesi, kibrit = 1)
        assertEquals(1, seri.kalanKibrit(pazartesi.plusDays(1)))
        assertTrue(seri.kurtarilan(pazartesi.plusDays(1)).isEmpty())
    }

    @Test
    fun seviyeYoluOncekiSeviyedenBaslar() {
        assertEquals(0.5f, seviyeYolu(Seviye.KOZ, 25 * 3600))
        assertEquals(0f, seviyeYolu(Seviye.ALEV, 25 * 3600))
        assertEquals(1f, seviyeYolu(Seviye.KIVILCIM, 25 * 3600))
    }

    @Test
    fun seriAtesiHarliAtesinAltindaKalir() {
        assertEquals(0f, seriGucu(0))
        assertTrue(seriGucu(7) < seriGucu(14))
        assertEquals(seriGucu(14), seriGucu(400))
        assertTrue(ATES_KOR + seriGucu(400) < ATES_HARLI)
    }

    @Test
    fun dogruSifreGecerYanlisiGecmez() {
        val kayit = sifreKaydi("4821")
        assertTrue(sifreDogruMu(kayit, "4821"))
        assertFalse(sifreDogruMu(kayit, "4822"))
        assertFalse(sifreDogruMu(kayit, ""))
    }

    @Test
    fun sifreninKendisiSaklanmaz() {
        val kayit = sifreKaydi("4821")
        assertFalse(kayit.contains("4821"))
        // Tuz rastgele: aynı şifre iki kez farklı saklanır.
        assertNotEquals(kayit, sifreKaydi("4821"))
    }

    @Test
    fun bozukKayitSifreyiKabulEtmez() {
        assertFalse(sifreDogruMu("bozuk", "4821"))
    }

    @Test
    fun sifreEnAzDortRakam() {
        assertFalse(gecerliSifreMi("123"))
        assertFalse(gecerliSifreMi("12a4"))
        assertTrue(gecerliSifreMi("1234"))
    }
}
