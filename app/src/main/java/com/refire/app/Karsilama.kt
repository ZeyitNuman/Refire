package com.refire.app

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp

private enum class Sablon(@StringRes val ad: Int, @StringRes val aciklama: Int, val bloklar: List<Blok>) {
    KENDIM(R.string.template_own, R.string.template_own_detail, emptyList()),
    AKSAM(
        R.string.template_evening,
        R.string.template_evening_detail,
        listOf(Blok(HAFTA_ICI.toSet(), Aralik(19 * 60, 22 * 60))),
    ),
    GUNDUZ(
        R.string.template_day,
        R.string.template_day_detail,
        listOf(Blok(HAFTA_ICI.toSet(), Aralik(9 * 60, 17 * 60))),
    ),
}

/** İlk açılış: tek soru, tek dokunuş. Seçilen plan sonra değiştirilebilir. */
@Composable
fun Karsilama(sec: (List<Blok>) -> Unit) {
    Scaffold { bosluk ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(bosluk)
                .verticalScroll(rememberScrollState())
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Ates(ATES_HARLI)
            Text(stringResource(R.string.app_name), style = MaterialTheme.typography.displayMedium)
            Aciklama(stringResource(R.string.welcome_message), hizalama = TextAlign.Center)
            Text(
                text = stringResource(R.string.welcome_question),
                modifier = Modifier.padding(top = 16.dp),
                style = MaterialTheme.typography.titleLarge,
            )
            for (sablon in Sablon.entries) {
                Card(onClick = { sec(sablon.bloklar) }, modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(20.dp)) {
                        Text(stringResource(sablon.ad), style = MaterialTheme.typography.titleMedium)
                        Aciklama(stringResource(sablon.aciklama))
                    }
                }
            }
        }
    }
}
