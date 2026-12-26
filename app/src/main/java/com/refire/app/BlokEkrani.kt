package com.refire.app

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import java.time.DayOfWeek

/** Alarm kurar gibi: saatleri çevir, günleri seç, ne olacağını aşağıda oku. */
@Composable
fun BlokEkrani(
    eski: Blok?,
    bugun: DayOfWeek,
    ritim: Ritim,
    ritimiDegistir: () -> Unit,
    kaydet: (Blok) -> Unit,
    sil: (() -> Unit)?,
    geri: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var baslangic by rememberSaveable { mutableIntStateOf(eski?.aralik?.baslangic ?: (19 * 60)) }
    var bitis by rememberSaveable { mutableIntStateOf(eski?.aralik?.bitis ?: (22 * 60)) }
    var gunler by rememberSaveable { mutableStateOf(HashSet(eski?.gunler ?: setOf(bugun))) }
    val aralik = Aralik(baslangic, bitis)
    val bolumler = ritim.bolumler(aralik.sure.toLong())

    Sayfa(
        baslik = stringResource(if (eski == null) R.string.block_new else R.string.block_edit),
        modifier = modifier,
        geri = geri,
    ) {
        Kart {
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                SaatSecici(stringResource(R.string.block_start), baslangic) { baslangic = it }
                SaatSecici(stringResource(R.string.block_end), bitis) { bitis = it }
            }
        }
        Kart {
            Text(stringResource(R.string.block_days), style = MaterialTheme.typography.titleLarge)
            GunSecici(gunler) { gun ->
                gunler = HashSet(if (gun in gunler) gunler - gun else gunler + gun)
            }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                for ((ad, secim) in listOf(
                    R.string.weekdays to HAFTA_ICI,
                    R.string.weekend to HAFTA_SONU,
                    R.string.every_day to DayOfWeek.entries,
                )) {
                    FilterChip(
                        selected = gunler == secim.toSet(),
                        onClick = { gunler = HashSet(secim) },
                        label = { Text(stringResource(ad)) },
                    )
                }
            }
        }
        Kart {
            BolumCubugu(bolumler)
            Aciklama(blokOzeti(aralik, ritim, bolumler))
            if (aralik.ertesiGuneGeciyor) Aciklama(stringResource(R.string.block_next_day))
            TextButton(onClick = ritimiDegistir) { Text(stringResource(R.string.rhythm_change)) }
        }
        AnaDugme(stringResource(R.string.save), etkin = gunler.isNotEmpty()) {
            kaydet(Blok(gunler.toSet(), aralik))
        }
        if (sil != null) {
            TextButton(onClick = sil, modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.block_delete))
            }
        }
    }
}

@Composable
private fun RowScope.SaatSecici(ad: String, dakika: Int, sec: (Int) -> Unit) {
    Column(
        modifier = Modifier.weight(1f),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(ad, style = MaterialTheme.typography.titleMedium)
        Row(verticalAlignment = Alignment.CenterVertically) {
            Tekerlek(
                deger = dakika / 60,
                adet = 24,
                ad = stringResource(R.string.wheel_hour, ad),
                modifier = Modifier.weight(1f),
            ) { sec(it * 60 + dakika % 60) }
            Text(".", style = MaterialTheme.typography.headlineMedium)
            Tekerlek(
                deger = dakika % 60,
                adet = 60,
                ad = stringResource(R.string.wheel_minute, ad),
                modifier = Modifier.weight(1f),
            ) { sec(dakika / 60 * 60 + it) }
        }
    }
}

@Composable
private fun GunSecici(secili: Set<DayOfWeek>, degistir: (DayOfWeek) -> Unit) {
    val gunler = stringArrayResource(R.array.days)
    val kisaGunler = stringArrayResource(R.array.days_short)
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        for (gun in DayOfWeek.entries) {
            val dolu = gun in secili
            Surface(
                checked = dolu,
                onCheckedChange = { degistir(gun) },
                modifier = Modifier
                    .weight(1f)
                    .aspectRatio(1f)
                    .semantics { contentDescription = gunler[gun.ordinal] },
                shape = CircleShape,
                color = if (dolu) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.background,
                border = if (dolu) null else BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text(kisaGunler[gun.ordinal], style = MaterialTheme.typography.labelMedium)
                }
            }
        }
    }
}
