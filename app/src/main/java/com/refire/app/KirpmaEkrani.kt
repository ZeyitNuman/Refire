package com.refire.app

import android.media.MediaPlayer
import android.net.Uri
import android.widget.VideoView
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.systemGestureExclusion
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RangeSlider
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import kotlin.math.abs
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.delay
import kotlinx.coroutines.withTimeoutOrNull

private const val EN_KISA_VIDEO_MS = 1_000L
private const val ONIZLEME_MS = 3_000L
private const val EN_AZ_FARK_MS = 100L
private const val EN_COK_ATLAMA_MS = 3_000L

/** Kesilecek yer seçili gelir; kullanıcı iki ucu kaydırır, onaylar veya videoyu olduğu gibi bırakır. */
@Composable
fun KirpmaEkrani(kirpma: Kirpma, hataVar: Boolean, kes: (Long, Long) -> Unit, birak: () -> Unit) {
    BackHandler(onBack = birak)
    var bas by remember(kirpma) { mutableFloatStateOf(kirpma.basMs.toFloat()) }
    var son by remember(kirpma) { mutableFloatStateOf(kirpma.sonMs.toFloat()) }
    // Hangi uç oynatıldıysa önizleme orayı gösterir.
    var sonaBak by remember(kirpma) { mutableStateOf(kirpma.logoBulundu) }
    var kesiliyor by remember(kirpma, hataVar) { mutableStateOf(false) }
    val degisti = abs(bas - kirpma.basMs) >= EN_AZ_FARK_MS || kirpma.sureMs - son >= EN_AZ_FARK_MS
    val surgu = stringResource(R.string.trim_slider)

    Scaffold { bosluk ->
        Column(
            modifier = Modifier.padding(bosluk).padding(20.dp).fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = stringResource(if (kirpma.logoBulundu) R.string.trim_logo_title else R.string.trim_title),
                style = MaterialTheme.typography.headlineSmall,
                textAlign = TextAlign.Center,
            )
            Onizleme(kirpma, bas.toLong(), son.toLong(), sonaBak, Modifier.weight(1f).fillMaxWidth())
            RangeSlider(
                value = bas..son,
                onValueChange = { secim ->
                    if (secim.endInclusive - secim.start >= minOf(EN_KISA_VIDEO_MS, kirpma.sureMs)) {
                        if (secim.start != bas) sonaBak = false else if (secim.endInclusive != son) sonaBak = true
                        bas = secim.start
                        son = secim.endInclusive
                    }
                },
                // Uçlar ekran kenarına yakın: tutup çekince telefonun geri hareketi başlamasın.
                modifier = Modifier
                    .padding(horizontal = 16.dp)
                    .systemGestureExclusion()
                    .semantics { contentDescription = surgu },
                valueRange = 0f..kirpma.sureMs.toFloat(),
            )
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Aciklama(saniyeYaz(bas))
                Text(
                    text = stringResource(R.string.trim_length, "%.1f".format((son - bas) / 1000)),
                    style = MaterialTheme.typography.titleMedium,
                )
                Aciklama(saniyeYaz(son))
            }
            if (hataVar) Text(stringResource(R.string.trim_failed), color = MaterialTheme.colorScheme.error)
            AnaDugme(stringResource(R.string.trim_cut), etkin = degisti && !kesiliyor) {
                kesiliyor = true
                kes(bas.toLong(), if (kirpma.sureMs - son < EN_AZ_FARK_MS) kirpma.sureMs else son.toLong())
            }
            TextButton(onClick = birak, enabled = !kesiliyor) { Text(stringResource(R.string.trim_keep)) }
        }
    }
}

private fun saniyeYaz(ms: Float): String = "%d:%04.1f".format((ms / 60_000).toInt(), ms % 60_000 / 1000)

/** Oynatılan ucun birkaç saniyesini tekrar tekrar gösterir: video böyle başlayacak veya böyle bitecek. */
@Composable
private fun Onizleme(kirpma: Kirpma, basMs: Long, sonMs: Long, sonaBak: Boolean, modifier: Modifier) {
    var goruntu by remember { mutableStateOf<VideoView?>(null) }
    var oynatici by remember { mutableStateOf<MediaPlayer?>(null) }
    AndroidView(
        factory = { context ->
            VideoView(context).apply {
                setOnPreparedListener { oynatici = it }
                setOnErrorListener { _, _, _ -> true }
                goruntu = this
            }
        },
        modifier = modifier,
        onRelease = { it.stopPlayback() },
    )
    LaunchedEffect(goruntu, kirpma) { goruntu?.setVideoURI(Uri.fromFile(kirpma.dosya)) }
    LaunchedEffect(oynatici, basMs, sonMs, sonaBak) {
        val video = goruntu ?: return@LaunchedEffect
        val hazir = oynatici ?: return@LaunchedEffect
        // Sürgü kayarken her adımda baştan sarmasın.
        delay(250)
        val ilk = if (sonaBak) (sonMs - ONIZLEME_MS).coerceAtLeast(basMs) else basMs
        val bitis = if (sonaBak) sonMs else (basMs + ONIZLEME_MS).coerceAtMost(sonMs)
        while (true) {
            video.pause()
            val atladi = CompletableDeferred<Unit>()
            hazir.setOnSeekCompleteListener { atladi.complete(Unit) }
            hazir.seekTo(ilk, MediaPlayer.SEEK_CLOSEST)
            withTimeoutOrNull(EN_COK_ATLAMA_MS) { atladi.await() }
            video.start()
            delay(200)
            while (video.isPlaying && video.currentPosition < bitis) delay(40)
        }
    }
}
