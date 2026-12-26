package com.refire.app

import java.time.DayOfWeek
import java.time.LocalDateTime

/**
 * Yasak bir aralık. Saatler gün başından itibaren dakikadır: 19.30 = 1170.
 * Başlangıç dahil, bitiş hariçtir. Bitiş başlangıçtan büyük değilse aralık ertesi güne geçer.
 */
data class Aralik(val baslangic: Int, val bitis: Int) {
    val ertesiGuneGeciyor: Boolean get() = bitis <= baslangic

    /** Aralığın uzunluğu, dakika olarak. */
    val sure: Int get() = if (ertesiGuneGeciyor) bitis - baslangic + 24 * 60 else bitis - baslangic
}

typealias HaftalikPlan = Map<DayOfWeek, List<Aralik>>

val HAFTA_ICI = DayOfWeek.entries.filter { it < DayOfWeek.SATURDAY }
val HAFTA_SONU = DayOfWeek.entries.filter { it >= DayOfWeek.SATURDAY }

fun HaftalikPlan.bosMu(): Boolean = values.all { it.isEmpty() }

fun yasakMi(plan: HaftalikPlan, an: LocalDateTime): Boolean {
    val dakika = an.hour * 60 + an.minute

    val bugundenYasak = plan[an.dayOfWeek].orEmpty().any { aralik ->
        dakika >= aralik.baslangic && (aralik.ertesiGuneGeciyor || dakika < aralik.bitis)
    }
    // Pazartesi 23.00-07.00 aralığının sabah kısmı salı gününe düşer.
    val dundenYasak = plan[an.dayOfWeek.minus(1)].orEmpty().any { aralik ->
        aralik.ertesiGuneGeciyor && dakika < aralik.bitis
    }
    return bugundenYasak || dundenYasak
}

/** Kullanıcının haftalık planındaki tek satır: hangi günler, hangi saatler, açık mı. */
data class Blok(val gunler: Set<DayOfWeek>, val aralik: Aralik, val acik: Boolean = true)

/** Açık blokları gün gün saatlere çevirir; engelleme kuralı bunu okur. */
fun List<Blok>.haftalikPlan(): HaftalikPlan = DayOfWeek.entries.associateWith { gun ->
    filter { it.acik && gun in it.gunler }.map { it.aralik }.distinct()
}

/** Aynı saatleri olan günleri tek blokta toplar. */
fun HaftalikPlan.bloklar(): List<Blok> =
    entries.flatMap { (gun, araliklar) -> araliklar.map { it to gun } }
        .groupBy({ it.first }, { it.second })
        .map { (aralik, gunler) -> Blok(gunler.toSet(), aralik) }

/** Eski planda kapalı olup yenisinde açılan bir dakika varsa true. */
fun gevsetirMi(eski: HaftalikPlan, yeni: HaftalikPlan): Boolean {
    val haftaBasi = LocalDateTime.of(2026, 12, 21, 0, 0) // Herhangi bir pazartesi.
    return (0L until 7 * 24 * 60).any { dakika ->
        val an = haftaBasi.plusMinutes(dakika)
        yasakMi(eski, an) && !yasakMi(yeni, an)
    }
}

fun bloklariYaz(bloklar: List<Blok>): String = bloklar.joinToString(";") { blok ->
    val gunler = blok.gunler.sorted().joinToString("") { it.value.toString() }
    "$gunler|${araliklariYaz(listOf(blok.aralik))}|${if (blok.acik) 1 else 0}"
}

fun bloklariOku(metin: String): List<Blok> =
    metin.split(";").filter { it.isNotEmpty() }.map { satir ->
        val (gunler, aralik, acik) = satir.split("|")
        Blok(gunler.map { DayOfWeek.of(it.digitToInt()) }.toSet(), araliklariOku(aralik).single(), acik == "1")
    }

fun araliklariYaz(araliklar: List<Aralik>): String =
    araliklar.joinToString(",") { "${it.baslangic}-${it.bitis}" }

fun araliklariOku(metin: String): List<Aralik> =
    metin.split(",").filter { it.isNotEmpty() }.map { parca ->
        val (baslangic, bitis) = parca.split("-").map { it.toInt() }
        Aralik(baslangic, bitis)
    }
