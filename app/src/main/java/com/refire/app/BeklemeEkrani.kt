package com.refire.app

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp

/**
 * Vazgeçmeden önce ne kadar bekleneceğini kullanıcı kendisi seçer.
 * [geri] yoksa ilk açılıştaki sorudur: seçim yapılınca uygulamaya geçilir.
 */
@Composable
fun BeklemeEkrani(
    secili: Int?,
    sec: (Int) -> Unit,
    geri: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    Sayfa(
        baslik = stringResource(if (geri == null) R.string.wait_question else R.string.wait_title),
        modifier = modifier,
        aciklama = stringResource(R.string.wait_explain),
        geri = geri,
    ) {
        Text(stringResource(R.string.wait_advice), style = MaterialTheme.typography.titleMedium)
        val seviyeler = stringArrayResource(R.array.wait_levels)
        Column(Modifier.selectableGroup(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            BEKLEME_SECENEKLERI.forEachIndexed { sira, dakika ->
                SecimKarti(
                    baslik = stringResource(R.string.wait_minutes, dakika),
                    aciklama = seviyeler[sira],
                    secili = dakika == secili,
                    sec = { sec(dakika) },
                )
            }
        }
        Aciklama(stringResource(R.string.wait_note, GIRIS_CEZASI_SN))
    }
}

/** İlk açılışta, karşılamadan sonra bir kez sorulur. */
@Composable
fun BeklemeSorusu(sec: (Int) -> Unit) {
    Scaffold { bosluk -> BeklemeEkrani(null, sec, geri = null, modifier = Modifier.padding(bosluk)) }
}
