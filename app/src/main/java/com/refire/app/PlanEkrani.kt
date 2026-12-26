package com.refire.app

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import java.time.DayOfWeek
import java.time.LocalDateTime
import java.time.temporal.ChronoUnit

private const val GUN_DK = 24 * 60

/** Üstte haftanın resmi, altında saatler. Yazı az: renkli olan yer Focus. */
@Composable
fun PlanEkrani(
    an: LocalDateTime,
    bloklar: List<Blok>,
    ac: (Int, Boolean) -> Unit,
    duzenle: (Int) -> Unit,
    ekle: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val plan = bloklar.haftalikPlan()
    Sayfa(
        baslik = stringResource(R.string.tab_plan),
        modifier = modifier,
        aciklama = if (plan.bosMu()) null else siradakiYaz(plan, an),
    ) {
        if (bloklar.isEmpty()) {
            BosPlan()
        } else {
            HaftaResmi(plan, an.dayOfWeek)
        }
        bloklar.forEachIndexed { sira, blok ->
            BlokKarti(blok, ac = { ac(sira, it) }, duzenle = { duzenle(sira) })
        }
        AnaDugme(stringResource(R.string.block_new), tikla = ekle)
    }
}

/** "Sıradaki: Yarın 19.00" */
@Composable
private fun siradakiYaz(plan: HaftalikPlan, an: LocalDateTime): String? {
    val dakika = an.truncatedTo(ChronoUnit.MINUTES)
    if (yasakMi(plan, dakika)) return stringResource(R.string.plan_now)
    val sonraki = remember(plan, dakika) { Odak(plan).sonrakiDegisim(dakika) } ?: return null
    val gun = when (ChronoUnit.DAYS.between(an.toLocalDate(), sonraki.toLocalDate())) {
        0L -> stringResource(R.string.today)
        1L -> stringResource(R.string.tomorrow)
        else -> stringArrayResource(R.array.days)[sonraki.dayOfWeek.ordinal]
    }
    return stringResource(R.string.plan_next, gun, saatYaz(sonraki))
}

@Composable
private fun BosPlan() {
    Column(
        modifier = Modifier.fillMaxWidth().padding(vertical = 40.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        SeviyeResmi(Seviye.ALEV, kazanildi = true, Modifier.size(120.dp), canli = true)
        Text(
            text = stringResource(R.string.plan_empty),
            style = MaterialTheme.typography.titleMedium,
            textAlign = TextAlign.Center,
        )
    }
}

/** Saat uygulamasındaki alarm satırı gibi: dokununca düzenlenir, anahtarla açılıp kapanır. */
@Composable
private fun BlokKarti(blok: Blok, ac: (Boolean) -> Unit, duzenle: () -> Unit) {
    val saatler = "${saatYaz(blok.aralik.baslangic)} – ${saatYaz(blok.aralik.bitis)}"
    val anahtar = stringResource(R.string.block_switch, gunleriYaz(blok.gunler), saatler)
    Card(onClick = duzenle, modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(20.dp).alpha(if (blok.acik) 1f else 0.5f),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(saatler, Modifier.weight(1f), style = MaterialTheme.typography.headlineMedium)
                Switch(
                    checked = blok.acik,
                    onCheckedChange = ac,
                    modifier = Modifier.semantics { contentDescription = anahtar },
                )
            }
            BlokGunleri(blok.gunler)
        }
    }
}

/** Haftanın yedi günü; blokta olanlar dolu. */
@Composable
private fun BlokGunleri(gunler: Set<DayOfWeek>) {
    val kisaGunler = stringArrayResource(R.array.days_short)
    val okunan = gunleriYaz(gunler)
    Row(
        modifier = Modifier.clearAndSetSemantics { contentDescription = okunan },
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        for (gun in DayOfWeek.entries) {
            val dolu = gun in gunler
            Box(
                modifier = Modifier
                    .size(32.dp)
                    .clip(CircleShape)
                    .background(if (dolu) MaterialTheme.colorScheme.primaryContainer else Color.Transparent),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = kisaGunler[gun.ordinal],
                    style = MaterialTheme.typography.labelMedium,
                    color = if (dolu) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.outline,
                )
            }
        }
    }
}

@Composable
fun blokOzeti(aralik: Aralik, ritim: Ritim, bolumler: List<Bolum>): String {
    val molalar = bolumler.count { it.mola }
    val sure = sureYaz(aralik.sure)
    return if (molalar == 0) {
        stringResource(R.string.block_summary_none, sure)
    } else {
        pluralStringResource(R.plurals.block_summary, molalar, sure, ritimAdi(ritim), molalar)
    }
}

/** Her sütun bir gün, yukarısı sabah, aşağısı gece; renkli kısımlar Focus. */
@Composable
private fun HaftaResmi(plan: HaftalikPlan, bugun: DayOfWeek) {
    val kisaGunler = stringArrayResource(R.array.days_short)
    val dolu = Brush.verticalGradient(listOf(MaterialTheme.colorScheme.secondary, MaterialTheme.colorScheme.primary))
    val bos = MaterialTheme.colorScheme.surfaceContainerHighest
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        for (gun in DayOfWeek.entries) {
            val parcalar = gununParcalari(plan, gun)
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Canvas(Modifier.fillMaxWidth().height(130.dp)) {
                    val kose = CornerRadius(10.dp.toPx())
                    drawRoundRect(bos, cornerRadius = kose)
                    for ((baslangic, bitis) in parcalar) {
                        val ust = size.height * baslangic / GUN_DK
                        // Çok kısa bir saat bile görünsün.
                        val boy = (size.height * (bitis - baslangic) / GUN_DK).coerceAtLeast(6.dp.toPx())
                        drawRoundRect(
                            brush = dolu,
                            topLeft = Offset(0f, ust.coerceAtMost(size.height - boy)),
                            size = Size(size.width, boy),
                            cornerRadius = CornerRadius(minOf(kose.x, boy / 2)),
                        )
                    }
                }
                Text(
                    text = kisaGunler[gun.ordinal],
                    style = MaterialTheme.typography.labelMedium,
                    color = if (gun == bugun) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

/** Bir günün dolu dakikaları; önceki geceden sarkan kısım da dahil. */
private fun gununParcalari(plan: HaftalikPlan, gun: DayOfWeek): List<Pair<Int, Int>> =
    plan[gun].orEmpty().map { it.baslangic to if (it.ertesiGuneGeciyor) GUN_DK else it.bitis } +
        plan[gun.minus(1)].orEmpty().filter { it.ertesiGuneGeciyor }.map { 0 to it.bitis }
