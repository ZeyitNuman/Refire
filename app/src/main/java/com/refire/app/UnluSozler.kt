package com.refire.app

import androidx.annotation.ArrayRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp

data class UnluSoz(val metin: String, val kaynak: String)

/** Sözler strings.xml'de "söz|yazar, eser" biçiminde durur; başka dile çevrilince orada değişir. */
fun unluSozOku(satir: String): UnluSoz =
    UnluSoz(satir.substringBefore('|').trim(), satir.substringAfter('|').trim())

/** [liste] içinden [sira] numaralı söz; sona gelince başa döner. */
@Composable
fun UnluSozYazisi(
    @ArrayRes liste: Int,
    sira: Int,
    modifier: Modifier = Modifier,
    yazi: TextStyle = MaterialTheme.typography.titleLarge,
) {
    val sozler = stringArrayResource(liste)
    val soz = unluSozOku(sozler[Math.floorMod(sira, sozler.size)])
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = stringResource(R.string.promise_quote, soz.metin),
            style = yazi,
            textAlign = TextAlign.Center,
        )
        Text(
            text = soz.kaynak,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
    }
}
