package com.refire.app

import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.unit.dp
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.launch

private val SATIR = 48.dp

// Liste bu kadar kez tekrarlanır ve ortadan başlar, böylece tekerlek iki yöne de dönüyor gibi olur.
private const val TEKRAR = 200

/** Saat uygulamasındaki gibi çevrilerek 0 ile [adet] - 1 arasında sayı seçtirir. */
@Composable
fun Tekerlek(deger: Int, adet: Int, ad: String, modifier: Modifier = Modifier, sec: (Int) -> Unit) {
    val kapsam = rememberCoroutineScope()
    val guncelSec by rememberUpdatedState(sec)
    val liste = rememberLazyListState(ilkSatir(deger, adet))
    val ortadaki by remember { derivedStateOf { liste.ortadakiSatir() } }

    LaunchedEffect(liste) {
        snapshotFlow { if (liste.isScrollInProgress) null else liste.ortadakiSatir() }
            .filterNotNull()
            .collect { guncelSec(it % adet) }
    }

    Box(
        modifier.clearAndSetSemantics {
            contentDescription = ad
            progressBarRangeInfo = ProgressBarRangeInfo(deger.toFloat(), 0f..(adet - 1).toFloat(), adet - 2)
            setProgress { hedef ->
                kapsam.launch { liste.scrollToItem(ilkSatir(hedef.roundToInt().coerceIn(0, adet - 1), adet)) }
                true
            }
        }
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxWidth().height(SATIR * 3),
            state = liste,
            flingBehavior = rememberSnapFlingBehavior(liste),
        ) {
            items(adet * TEKRAR) { satir ->
                Box(Modifier.fillMaxWidth().height(SATIR), contentAlignment = Alignment.Center) {
                    val secili = satir == ortadaki
                    Text(
                        text = "%02d".format(satir % adet),
                        style = if (secili) {
                            MaterialTheme.typography.headlineLarge
                        } else {
                            MaterialTheme.typography.titleLarge
                        },
                        color = if (secili) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.outline
                        },
                    )
                }
            }
        }
    }
}

/** Seçili değer ortada dursun diye listenin bir üstünden başlarız. */
private fun ilkSatir(deger: Int, adet: Int): Int = adet * (TEKRAR / 2) + deger - 1

private fun LazyListState.ortadakiSatir(): Int? {
    val orta = (layoutInfo.viewportStartOffset + layoutInfo.viewportEndOffset) / 2
    return layoutInfo.visibleItemsInfo.minByOrNull { abs(it.offset + it.size / 2 - orta) }?.index
}
