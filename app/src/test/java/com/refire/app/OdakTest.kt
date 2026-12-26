package com.refire.app

import java.time.DayOfWeek.MONDAY
import java.time.DayOfWeek.SUNDAY
import java.time.LocalDateTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class OdakTest {

    private val plan = mapOf(MONDAY to listOf(aksam))
    private val oturum = Oturum(an(SUNDAY, 14), an(SUNDAY, 19))

    @Test
    fun oturumPlanOlmadanDaEngeller() {
        val odak = Odak(oturum = oturum)
        assertFalse(odak.engelliMi(an(SUNDAY, 13, 59)))
        assertTrue(odak.engelliMi(an(SUNDAY, 14)))
        assertTrue(odak.engelliMi(an(SUNDAY, 18, 59)))
        assertFalse(odak.engelliMi(an(SUNDAY, 19)))
    }

    @Test
    fun molaCalistikcaKazanilir() {
        val odak = Odak(oturum = oturum, ritim = Ritim.UZUN)
        assertEquals(an(SUNDAY, 15, 30), odak.molaZamani(an(SUNDAY, 14, 10)))
        assertFalse(odak.molaHazirMi(an(SUNDAY, 15, 29)))
        assertTrue(odak.molaHazirMi(an(SUNDAY, 15, 30)))
    }

    @Test
    fun molaBoyuncaAcikSonraYineEngelli() {
        val odak = Odak(oturum = oturum, molaBitis = an(SUNDAY, 15, 45))
        assertFalse(odak.engelliMi(an(SUNDAY, 15, 44)))
        assertTrue(odak.engelliMi(an(SUNDAY, 15, 45)))
        // Molada da odak sürer, yani kurallar kilitli kalır.
        assertTrue(odak.odaktaMi(an(SUNDAY, 15, 44)))
    }

    @Test
    fun sonrakiMolaOncekininBitisindenSayilir() {
        val odak = Odak(oturum = oturum, ritim = Ritim.UZUN, molaBitis = an(SUNDAY, 15, 45))
        assertFalse(odak.molaHazirMi(an(SUNDAY, 15, 50)))
        assertEquals(an(SUNDAY, 17, 15), odak.molaZamani(an(SUNDAY, 15, 50)))
    }

    @Test
    fun eskiMolaYeniOdagaTasinmaz() {
        val oncekiGun = an(MONDAY, 15, 45).minusDays(1)
        val odak = Odak(plan = plan, ritim = Ritim.KISA, molaBitis = oncekiGun)
        assertEquals(an(MONDAY, 19, 25), odak.molaZamani(an(MONDAY, 19, 5)))
    }

    @Test
    fun molasizRitimdeVeSerbestZamandaMolaYok() {
        assertNull(Odak(oturum = oturum, ritim = Ritim.MOLASIZ).molaZamani(an(SUNDAY, 18)))
        assertNull(Odak(oturum = oturum).molaZamani(an(SUNDAY, 20)))
    }

    @Test
    fun acilGirisSuresiBitinceEngelDoner() {
        val odak = Odak(oturum = oturum, acilBitis = an(SUNDAY, 14, 35))
        assertFalse(odak.engelliMi(an(SUNDAY, 14, 34)))
        assertTrue(odak.engelliMi(an(SUNDAY, 14, 35)))
    }

    @Test
    fun uzatincaOdakYeniBitiseKadarSurer() {
        val elle = Odak(oturum = oturum)
        assertEquals(Oturum(an(SUNDAY, 14), an(SUNDAY, 20)), elle.uzat(an(SUNDAY, 15), 1))
        // Planla başlayan odak da uzar, planın kendisi değişmez.
        val planli = Odak(plan = plan)
        assertEquals(an(MONDAY, 23), planli.uzat(an(MONDAY, 20), 1).bitis)
    }

    @Test
    fun ritimlerGevsektenSikiyaSirali() {
        assertTrue(Ritim.KISA.dahaGevsekMi(Ritim.UZUN))
        assertTrue(Ritim.UZUN.dahaGevsekMi(Ritim.MOLASIZ))
        assertFalse(Ritim.UZUN.dahaGevsekMi(Ritim.KISA))
        val molali = Ritim.entries - Ritim.MOLASIZ
        assertEquals(molali, molali.sortedBy { it.calisma })
    }

    @Test
    fun planliOdakErkenBitinceBlokSilinmezYalnizcaAtlanir() {
        val biten = Odak(plan = plan).bitir(an(MONDAY, 20))
        assertFalse(biten.odaktaMi(an(MONDAY, 20)))
        assertFalse(biten.odaktaMi(an(MONDAY, 21, 59)))
        assertTrue(biten.odaktaMi(an(MONDAY, 20).plusWeeks(1)))
    }

    @Test
    fun elleBaslayanOdakBitincePlanaDokunulmaz() {
        val biten = Odak(plan = plan, oturum = oturum).bitir(an(SUNDAY, 15))
        assertEquals(Odak(plan = plan), biten)
    }

    @Test
    fun focusSuresineMolaVeSerbestZamanGirmez() {
        val odak = Odak(oturum = oturum, molaBitis = an(SUNDAY, 15, 45))
        // Mola bitişinden önceki her an mola sayıldığı için süre 15.45'te başlar.
        assertEquals(15 * 60_000L, odak.focusSuresi(an(SUNDAY, 15, 30), an(SUNDAY, 16)))
        assertEquals(60 * 60_000L, odak.focusSuresi(an(SUNDAY, 18), an(SUNDAY, 20)))
        assertEquals(0L, odak.focusSuresi(an(SUNDAY, 20), an(SUNDAY, 21)))
    }

    @Test
    fun sureCalismaVeMolayaBolunur() {
        assertEquals(
            listOf(Bolum(false, 25), Bolum(true, 5), Bolum(false, 25), Bolum(true, 5)),
            Ritim.KISA.bolumler(60),
        )
        assertEquals(listOf(Bolum(false, 60)), Ritim.UZUN.bolumler(60))
        assertEquals(listOf(Bolum(false, 60)), Ritim.MOLASIZ.bolumler(60))
        for (ritim in Ritim.entries) assertEquals(777L, ritim.bolumler(777).sumOf { it.dakika })
    }

    @Test
    fun beklemeEnAzBirDakikaVideoUzunsaVideoKadar() {
        assertEquals(60, beklemeSuresi(null))
        assertEquals(60, beklemeSuresi(15_000))
        assertEquals(60, beklemeSuresi(60_000))
        assertEquals(181, beklemeSuresi(180_500))
    }

    @Test
    fun secilenBeklemeKisaVideodanUstunVideoUzunsaVideoKadar() {
        assertEquals(300, beklemeSuresi(null, 300))
        assertEquals(300, beklemeSuresi(60_000, 300))
        assertEquals(421, beklemeSuresi(420_200, 300))
    }

    @Test
    fun motivasyonlarSiraylaDoner() {
        val adlar = listOf("a", "b", "c")
        assertEquals("a", siradakiAd(adlar, null))
        assertEquals("b", siradakiAd(adlar, "a"))
        assertEquals("a", siradakiAd(adlar, "c"))
        assertEquals("a", siradakiAd(adlar, "silinmis"))
        assertNull(siradakiAd(emptyList(), "a"))
    }

    @Test
    fun yeniEklenenSirayiBozmadanSonaGelir() {
        assertEquals(listOf("c", "a", "b"), siraya(listOf("a", "b", "c"), listOf("c", "silinmis", "a")))
    }

    @Test
    fun buyukResimEkranaSigacakKadarKuculur() {
        assertEquals(1, kucultme(1080, 1920, 2048))
        assertEquals(2, kucultme(4000, 3000, 2048))
        assertEquals(8, kucultme(12_000, 9_000, 2048))
    }

    @Test
    fun sonrakiDegisimiBulur() {
        val odak = Odak(plan = plan)
        assertEquals(an(MONDAY, 19), odak.sonrakiDegisim(an(MONDAY, 12, 30)))
        assertEquals(an(MONDAY, 22), odak.sonrakiDegisim(an(MONDAY, 20)))
        // Pazartesi akşamı bittiyse sıradaki, haftaya pazartesidir.
        assertEquals(an(MONDAY, 19).plusWeeks(1), odak.sonrakiDegisim(an(MONDAY, 23)))
        assertNull(Odak().sonrakiDegisim(an(MONDAY, 12)))
    }

    @Test
    fun molaninSonSaniyelerindeUyarilir() {
        val basi = LocalDateTime.of(2026, 12, 21, 10, 0)
        val molaBitis = basi.plusMinutes(30)
        val odak = Odak(oturum = Oturum(basi, basi.plusHours(1)), molaBitis = molaBitis)
        assertEquals(null, odak.molaninSonSaniyeleri(molaBitis.minusSeconds(31)))
        assertEquals(30, odak.molaninSonSaniyeleri(molaBitis.minusSeconds(30)))
        assertEquals(1, odak.molaninSonSaniyeleri(molaBitis.minusNanos(1_000_000)))
        assertEquals(null, odak.molaninSonSaniyeleri(molaBitis))
        // Focus molayla birlikte bitiyorsa dönülecek iş de yok.
        val sonMola = odak.copy(oturum = Oturum(basi, molaBitis))
        assertEquals(null, sonMola.molaninSonSaniyeleri(molaBitis.minusSeconds(10)))
    }

    @Test
    fun suresizFocusDurdurulanaKadarSurer() {
        val odak = Odak(plan = plan, oturum = Oturum(an(SUNDAY, 14), bitis = null), ritim = Ritim.KISA)
        val aylarSonra = an(SUNDAY, 3).plusMonths(7)
        assertTrue(odak.engelliMi(aylarSonra))
        assertTrue(odak.servisGerekliMi(aylarSonra))
        assertNull(odak.sonrakiDegisim(aylarSonra))
        assertNull(odak.molaZamani(aylarSonra))
        assertFalse(odak.bitir(aylarSonra).odaktaMi(aylarSonra))
        // Planlı saatte durdurulursa o blok da atlanır, yoksa Focus bitmemiş görünürdü.
        val planda = an(MONDAY, 20).plusWeeks(3)
        assertFalse(odak.bitir(planda).odaktaMi(planda))
    }

    @Test
    fun tariheKadarFocusOGunAcilir() {
        val bitis = an(SUNDAY, 0).plusMonths(7)
        val odak = Odak(oturum = Oturum(an(SUNDAY, 14), bitis, hepKapali = true))
        assertTrue(odak.engelliMi(bitis.minusMinutes(1)))
        assertFalse(odak.engelliMi(bitis))
        assertEquals(bitis, odak.sonrakiDegisim(an(MONDAY, 12).plusWeeks(1)))
        // Bittiği an planlı saate denk gelirse Focus planın sonuna kadar sürer.
        val planda = Odak(plan, Oturum(an(SUNDAY, 14), an(MONDAY, 20).plusWeeks(2), hepKapali = true))
        assertEquals(an(MONDAY, 22).plusWeeks(2), planda.sonrakiDegisim(an(MONDAY, 12).plusWeeks(1)))
    }

    @Test
    fun hepKapaliFocusGundeEnCokSekizSaatYazar() {
        val odak = Odak(plan = plan, oturum = Oturum(an(SUNDAY, 14), bitis = null))
        val sinir = HEP_KAPALI_GUNLUK_SAAT * 3600
        assertEquals(15, odak.sayilacakSure(15, 0, an(MONDAY, 12).plusWeeks(1)))
        assertEquals(5, odak.sayilacakSure(15, sinir - 5, an(MONDAY, 12).plusWeeks(1)))
        assertEquals(0, odak.sayilacakSure(15, sinir + 60, an(MONDAY, 12).plusWeeks(1)))
        // Planlı saatler ve süreli Focus gerçekten çalışılan zamandır, sınıra takılmaz.
        assertEquals(15, odak.sayilacakSure(15, sinir, an(MONDAY, 20).plusWeeks(1)))
        assertEquals(15, Odak(oturum = oturum).sayilacakSure(15, sinir, an(SUNDAY, 15)))
    }

    @Test
    fun surenFocusSuresizYapilabilir() {
        val elle = Odak(oturum = oturum)
        assertEquals(Oturum(an(SUNDAY, 14), null), elle.suresizYap(an(SUNDAY, 15)))
        val planli = Odak(plan = plan)
        assertEquals(Oturum(an(MONDAY, 20), null), planli.suresizYap(an(MONDAY, 20)))
    }

    @Test
    fun herGirisBeklemeyiUzatir() {
        assertEquals(60, beklemeSuresi(15_000, 60, giris = 0))
        assertEquals(90, beklemeSuresi(15_000, 60, giris = 1))
        assertEquals(120, beklemeSuresi(15_000, 60, giris = 2))
        // Uzun video ek süreyi yutmasın.
        assertEquals(210, beklemeSuresi(180_000, 60, giris = 1))
    }
}
