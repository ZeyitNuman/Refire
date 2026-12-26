package com.refire.app

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp

/**
 * Focus sırasında kuralı gevşetmek isteyenin karşısına çıkar. Video bitene kadar,
 * en az kullanıcının seçtiği süre kadar bekletir.
 * Focus yarıda bırakılıyorsa kullanıcının kendine verdiği [soz] de görünür.
 */
@Composable
fun KilitEkrani(soz: String, vazgec: () -> Unit, devamEt: () -> Unit) {
    BackHandler(onBack = vazgec)
    val context = LocalContext.current
    val motivasyon = remember { Motivasyonlar(context).siradakiniGoster() }
    val kalan = kalanBekleme(motivasyon)

    Scaffold { bosluk ->
        MotivasyonDuzeni(motivasyon, Modifier.padding(bosluk).imePadding().padding(20.dp)) {
            if (soz.isEmpty()) {
                Text(stringResource(R.string.lock_title), style = MaterialTheme.typography.headlineLarge)
                Aciklama(stringResource(R.string.lock_message), hizalama = TextAlign.Center)
            } else {
                Aciklama(stringResource(R.string.promise_reminder), hizalama = TextAlign.Center)
                Text(
                    text = stringResource(R.string.promise_quote, soz),
                    style = MaterialTheme.typography.headlineSmall,
                    textAlign = TextAlign.Center,
                )
            }
            AnaDugme(stringResource(R.string.lock_keep), tikla = vazgec)
            VazgecmeDugmesi(
                kalan = kalan,
                beklemeMetni = stringResource(R.string.lock_wait, kalan / 60, kalan % 60),
                metin = stringResource(R.string.lock_break),
                onayla = devamEt,
            )
        }
    }
}
