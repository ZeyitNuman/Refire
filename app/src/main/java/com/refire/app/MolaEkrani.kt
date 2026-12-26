package com.refire.app

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp

// Düzenler yan yana karşılaştırılabilsin diye hepsi aynı süre üzerinden çizilir.
private const val ORNEK_DK = 180L

/** Kullanıcıya sunulan düzenler. Test düzeni yalnızca geliştirme sürümünde, en sonda görünür. */
private val secilebilirRitimler: List<Ritim> =
    Ritim.entries.filter { it != Ritim.DENEME } + listOfNotNull(Ritim.DENEME.takeIf { BuildConfig.DEBUG })

/** Düzenlerin ayrıntılı karşılaştırması. Ana ekrandan ve plandan açılır. */
@Composable
fun MolaEkrani(secili: Ritim, sec: (Ritim) -> Unit, geri: () -> Unit, modifier: Modifier = Modifier) {
    Sayfa(
        baslik = stringResource(R.string.rhythm_title),
        modifier = modifier,
        aciklama = stringResource(R.string.rhythm_explain),
        geri = geri,
    ) {
        BolumAnahtari()
        Column(Modifier.selectableGroup(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            for (ritim in secilebilirRitimler) {
                RitimSecenegi(ritim, ritim == secili) { sec(ritim) }
            }
        }
        Aciklama(stringResource(R.string.rhythm_shared))
        if (BuildConfig.DEBUG) Aciklama(stringResource(R.string.rhythm_test_note))
    }
}

@Composable
private fun RitimSecenegi(ritim: Ritim, secili: Boolean, sec: () -> Unit) {
    SecimKarti(ritimAdi(ritim), ritimOzeti(ritim), secili, sec = sec) {
        if (ritim != Ritim.DENEME) BolumCubugu(ritim.bolumler(ORNEK_DK))
    }
}
