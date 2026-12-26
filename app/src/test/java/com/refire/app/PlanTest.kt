package com.refire.app

import java.time.DayOfWeek
import java.time.DayOfWeek.MONDAY
import java.time.DayOfWeek.SUNDAY
import java.time.LocalDateTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** 21 Aralık 2026 pazartesidir. */
fun an(gun: DayOfWeek, saat: Int, dakika: Int = 0): LocalDateTime =
    LocalDateTime.of(2026, 12, 20 + gun.value, saat, dakika)

val aksam = Aralik(19 * 60, 22 * 60)
val gece = Aralik(23 * 60, 7 * 60)

class PlanTest {

    @Test
    fun ayniGunIcindekiAralik() {
        val plan = mapOf(MONDAY to listOf(aksam))
        assertFalse(yasakMi(plan, an(MONDAY, 18, 59)))
        assertTrue(yasakMi(plan, an(MONDAY, 19)))
        assertTrue(yasakMi(plan, an(MONDAY, 21, 59)))
        assertFalse(yasakMi(plan, an(MONDAY, 22)))
    }

    @Test
    fun aralikYalnizcaKendiGunundeGecerli() {
        val plan = HAFTA_ICI.associateWith { listOf(aksam) }
        for (gun in HAFTA_ICI) assertTrue(yasakMi(plan, an(gun, 20)))
        for (gun in HAFTA_SONU) assertFalse(yasakMi(plan, an(gun, 20)))
    }

    @Test
    fun geceyiGecenAralikErtesiSabahSurer() {
        val plan = mapOf(MONDAY to listOf(gece))
        assertFalse(yasakMi(plan, an(MONDAY, 2))) // Pazartesi sabahı pazar gecesine aittir.
        assertTrue(yasakMi(plan, an(MONDAY, 23)))
        assertTrue(yasakMi(plan, an(DayOfWeek.TUESDAY, 2)))
        assertFalse(yasakMi(plan, an(DayOfWeek.TUESDAY, 7)))
        assertFalse(yasakMi(plan, an(DayOfWeek.TUESDAY, 23)))
    }

    @Test
    fun pazarGecesiPazartesiyeGecer() {
        val plan = mapOf(SUNDAY to listOf(gece))
        assertTrue(yasakMi(plan, an(MONDAY, 6, 59)))
        assertFalse(yasakMi(plan, an(MONDAY, 7)))
    }

    @Test
    fun birGundeBirdenFazlaAralik() {
        val plan = mapOf(MONDAY to listOf(Aralik(9 * 60, 12 * 60), aksam))
        assertTrue(yasakMi(plan, an(MONDAY, 10)))
        assertFalse(yasakMi(plan, an(MONDAY, 15)))
        assertTrue(yasakMi(plan, an(MONDAY, 20)))
    }

    @Test
    fun sureGeceyiGecenAraliktaDaDogru() {
        assertEquals(3 * 60, aksam.sure)
        assertEquals(8 * 60, gece.sure)
        assertEquals(23 * 60 + 45, Aralik(22 * 60 + 15, 22 * 60).sure)
    }

    @Test
    fun kapaliBlokPlanaGirmez() {
        val bloklar = listOf(
            Blok(HAFTA_ICI.toSet(), aksam),
            Blok(setOf(SUNDAY), gece, acik = false),
        )
        val plan = bloklar.haftalikPlan()
        assertTrue(yasakMi(plan, an(MONDAY, 20)))
        assertFalse(yasakMi(plan, an(SUNDAY, 23, 30)))
    }

    @Test
    fun bloklarYazilipAyniOkunur() {
        val bloklar = listOf(
            Blok(HAFTA_ICI.toSet(), aksam),
            Blok(setOf(SUNDAY), gece, acik = false),
        )
        assertEquals(bloklar, bloklariOku(bloklariYaz(bloklar)))
        assertEquals(emptyList<Blok>(), bloklariOku(""))
    }

    @Test
    fun eskiPlanAyniSaatliGunleriTekBlokYapar() {
        val plan = HAFTA_ICI.associateWith { listOf(aksam) } + (SUNDAY to listOf(gece))
        assertEquals(
            setOf(Blok(HAFTA_ICI.toSet(), aksam), Blok(setOf(SUNDAY), gece)),
            plan.bloklar().toSet(),
        )
        assertEquals(plan, plan.bloklar().haftalikPlan().filterValues { it.isNotEmpty() })
    }

    @Test
    fun gevsetmeYalnizcaKapaliSaatAcilincaSayilir() {
        val plan = mapOf(MONDAY to listOf(aksam))
        assertTrue(gevsetirMi(plan, emptyMap()))
        assertTrue(gevsetirMi(plan, mapOf(MONDAY to listOf(Aralik(20 * 60, 22 * 60)))))
        assertFalse(gevsetirMi(plan, mapOf(MONDAY to listOf(Aralik(18 * 60, 23 * 60)))))
        assertFalse(gevsetirMi(plan, plan + (SUNDAY to listOf(gece))))
    }

    @Test
    fun araliklarYazilipAyniOkunur() {
        val araliklar = listOf(aksam, gece)
        assertEquals(araliklar, araliklariOku(araliklariYaz(araliklar)))
        assertEquals(emptyList<Aralik>(), araliklariOku(""))
    }
}
