package com.refire.app

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import kotlin.math.abs

@Composable
fun KarneEkrani(
    karne: Karne,
    toplamFocusSn: Int,
    seri: Int,
    kibrit: Int,
    geri: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Sayfa(stringResource(R.string.report_title), modifier, geri = geri) {
        Kart {
            Text(stringResource(R.string.report_this_week), style = MaterialTheme.typography.titleMedium)
            Text(
                text = sureYaz(karne.toplam.focusSn / 60),
                style = MaterialTheme.typography.displaySmall,
            )
            Aciklama(farkYaz(karne))
            HaftaGrafigi(karne)
        }
        Seviyeler(toplamFocusSn)
        Kart {
            Text(denemeYaz(karne.toplam), style = MaterialTheme.typography.titleMedium)
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = pluralStringResource(R.plurals.streak_now, seri, seri),
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.titleMedium,
                )
                Icon(painterResource(R.drawable.ic_kibrit), contentDescription = null, tint = Color.Unspecified)
                Text(pluralStringResource(R.plurals.matches, kibrit, kibrit), style = MaterialTheme.typography.titleMedium)
            }
            Aciklama(stringResource(R.string.streak_explain, SERI_ESIGI_DK, KIBRIT_GUNU))
        }
    }
}

/** Üstte seçilen seviyenin büyük resmi, altta hepsi. Dokunulan seviye yukarıda canlanır. */
@Composable
private fun Seviyeler(toplamFocusSn: Int) {
    val simdiki = seviye(toplamFocusSn)
    var secili by rememberSaveable { mutableStateOf(simdiki ?: Seviye.entries.first()) }
    val kalan = kalanDakika(secili, toplamFocusSn)

    Kart {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(4.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            key(secili) { SeviyeResmi(secili, kazanildi = kalan == 0, Modifier.size(150.dp), canli = true) }
            Text(seviyeAdi(secili), style = MaterialTheme.typography.headlineMedium)
            if (kalan == 0) {
                Aciklama(stringResource(if (secili == simdiki) R.string.level_current else R.string.level_done))
            } else {
                LinearProgressIndicator(
                    progress = { seviyeYolu(secili, toplamFocusSn) },
                    modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp).height(10.dp),
                    trackColor = MaterialTheme.colorScheme.outlineVariant,
                )
                Aciklama(stringResource(R.string.level_wait, sureYaz(kalan)))
            }
        }
        for (sirasi in Seviye.entries.chunked(3)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                for (basamak in sirasi) SeviyeRozeti(basamak, basamak == secili, toplamFocusSn) { secili = basamak }
            }
        }
    }
}

@Composable
private fun RowScope.SeviyeRozeti(basamak: Seviye, secili: Boolean, toplamFocusSn: Int, sec: () -> Unit) {
    Surface(
        selected = secili,
        onClick = sec,
        modifier = Modifier.weight(1f),
        shape = MaterialTheme.shapes.medium,
        color = if (secili) MaterialTheme.colorScheme.primaryContainer else Color.Transparent,
    ) {
        Column(Modifier.padding(vertical = 10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            SeviyeResmi(basamak, kazanildi = toplamFocusSn >= basamak.saniye, Modifier.size(56.dp))
            Text(seviyeAdi(basamak), style = MaterialTheme.typography.labelLarge)
            Text(
                text = stringResource(R.string.duration_hours, basamak.saat),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/** Seviyeye kalan süre. Yukarı yuvarlanır ki seviye gelmeden "0 dk kaldı" yazmasın. */
private fun kalanDakika(seviye: Seviye, toplamFocusSn: Int): Int =
    ((seviye.saniye - toplamFocusSn).coerceAtLeast(0) + 59) / 60

@Composable
private fun farkYaz(karne: Karne): String {
    val fark = karne.farkSn / 60
    return when {
        karne.gecenToplamSn == 0 -> stringResource(R.string.report_first)
        fark == 0 -> stringResource(R.string.report_same)
        fark > 0 -> stringResource(R.string.report_ahead, sureYaz(fark))
        else -> stringResource(R.string.report_behind, sureYaz(abs(fark)))
    }
}

/** Her gün bir sütun. Dokunulan günün ayrıntısı grafiğin üstünde yazar; başta bugün seçilidir. */
@Composable
private fun HaftaGrafigi(karne: Karne) {
    var secili by rememberSaveable { mutableIntStateOf(karne.bugun.ordinal) }
    val adlar = stringArrayResource(R.array.days)
    val kisaAdlar = stringArrayResource(R.array.days_short)
    val enCok = karne.gunler.maxOf { it.focusSn }.coerceAtLeast(1)

    Text(
        text = stringResource(R.string.report_day, adlar[secili], sureYaz(karne.gunler[secili].focusSn / 60)),
        style = MaterialTheme.typography.titleMedium,
    )
    Row(Modifier.fillMaxWidth()) {
        for ((sira, gun) in karne.gunler.withIndex()) {
            val aciklama = stringResource(R.string.report_day, adlar[sira], sureYaz(gun.focusSn / 60))
            Column(
                modifier = Modifier
                    .weight(1f)
                    .clip(MaterialTheme.shapes.small)
                    .clickable { secili = sira }
                    .semantics { contentDescription = aciklama }
                    .padding(vertical = 4.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Box(Modifier.height(120.dp), contentAlignment = Alignment.BottomCenter) {
                    if (gun.focusSn > 0) {
                        Box(
                            Modifier
                                .width(22.dp)
                                .fillMaxHeight((gun.focusSn.toFloat() / enCok).coerceAtLeast(0.03f))
                                .background(
                                    MaterialTheme.colorScheme.primary,
                                    RoundedCornerShape(topStart = 4.dp, topEnd = 4.dp),
                                )
                        )
                    }
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Text(
                    text = kisaAdlar[sira],
                    modifier = Modifier.padding(top = 6.dp),
                    style = MaterialTheme.typography.labelMedium,
                    color = if (sira == secili) {
                        MaterialTheme.colorScheme.onSurface
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                )
            }
        }
    }
}

/** Kaç kez kaçmaya çalıştığını dürüstçe söyler: "hepsinde" ancak hiç girmediyse yazar. */
@Composable
fun denemeYaz(kayit: GunKaydi): String {
    val deneme = kayit.dayanma + kayit.giris
    return when {
        deneme == 0 -> stringResource(R.string.escapes_none)
        kayit.giris == 0 -> pluralStringResource(R.plurals.escapes_all, deneme, deneme)
        kayit.dayanma == 0 -> pluralStringResource(R.plurals.escapes_lost, deneme, deneme)
        else -> pluralStringResource(R.plurals.escapes_some, deneme, deneme, kayit.dayanma)
    }
}

@Composable
fun seviyeAdi(seviye: Seviye): String = stringArrayResource(R.array.levels)[seviye.ordinal]

/** Şimdiki seviye ve sonrakine kalan süre; sağda sıradaki seviyenin resmi. */
@Composable
fun SeviyeCubugu(toplamFocusSn: Int, yeni: Boolean) {
    val simdiki = seviye(toplamFocusSn)
    val sonraki = sonrakiSeviye(toplamFocusSn)
    val resim = if (yeni || sonraki == null) simdiki else sonraki
    Row(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
        if (resim != null) SeviyeResmi(resim, kazanildi = true, Modifier.size(64.dp), canli = true)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (yeni && simdiki != null) {
                Text(stringResource(R.string.level_new, seviyeAdi(simdiki)), style = MaterialTheme.typography.titleLarge)
            }
            LinearProgressIndicator(
                progress = { seviyeIlerlemesi(toplamFocusSn) },
                modifier = Modifier.fillMaxWidth(),
                trackColor = MaterialTheme.colorScheme.outlineVariant,
            )
            if (sonraki != null) {
                Aciklama(
                    stringResource(R.string.level_left, seviyeAdi(sonraki), sureYaz(kalanDakika(sonraki, toplamFocusSn)))
                )
            }
        }
    }
}
