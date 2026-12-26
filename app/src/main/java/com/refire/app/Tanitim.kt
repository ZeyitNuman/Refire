package com.refire.app

import androidx.activity.compose.BackHandler
import androidx.annotation.StringRes
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateRectAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp

/** Turun durakları, sırasıyla. Her durakta ateş bir seviye büyür. */
enum class Durak(@StringRes val baslik: Int, @StringRes val metin: Int, val ates: Seviye) {
    BASLA(R.string.tour_start_title, R.string.tour_start_text, Seviye.KIVILCIM),
    MOTIVASYON(R.string.tour_motivation_title, R.string.tour_motivation_text, Seviye.KOZ),
    PLAN(R.string.tour_plan_title, R.string.tour_plan_text, Seviye.ALEV),
    AYARLAR(R.string.tour_settings_title, R.string.tour_settings_text, Seviye.YANGIN),
}

/** Turun hangi durakta olduğu ve durakların ekrandaki yeri. */
class Tur {
    var durak by mutableStateOf<Durak?>(null)
    val yerler = mutableStateMapOf<Durak, Rect>()
}

val LocalTur = staticCompositionLocalOf<Tur?> { null }

/** Turda gösterilecek öğe. Sırası gelince ekrana kaydırılır ve çevresi aydınlanır. */
@Composable
fun Modifier.turDuragi(durak: Durak): Modifier {
    val tur = LocalTur.current ?: return this
    val istek = remember { BringIntoViewRequester() }
    LaunchedEffect(tur.durak == durak) {
        if (tur.durak == durak) istek.bringIntoView()
    }
    return bringIntoViewRequester(istek).onGloballyPositioned { tur.yerler[durak] = it.boundsInRoot() }
}

/** Gerçek ekranın üstünde kısa tur: çevre kararır, anlatılan yer aydınlık kalır. */
@Composable
fun TanitimTuru(tur: Tur, duraklar: List<Durak>, bitti: () -> Unit) {
    var sira by remember { mutableStateOf(0) }
    val durak = duraklar[sira.coerceAtMost(duraklar.lastIndex)]
    LaunchedEffect(durak) { tur.durak = durak }
    fun ilerle() {
        if (sira >= duraklar.lastIndex) bitti() else sira++
    }
    BackHandler { if (sira == 0) bitti() else sira-- }

    val hedef = tur.yerler[durak] ?: return
    val yogunluk = LocalDensity.current
    val pay = with(yogunluk) { 6.dp.toPx() }
    val aydinlik by animateRectAsState(hedef.inflate(pay), tween(350), label = "tur")
    val nabiz by rememberInfiniteTransition(label = "nabiz").animateFloat(
        initialValue = 0.35f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(900), RepeatMode.Reverse),
        label = "nabiz",
    )
    val karanlik = MaterialTheme.colorScheme.background.copy(alpha = 0.88f)
    val halka = MaterialTheme.colorScheme.primary
    val baslik = stringResource(durak.baslik)

    Box(
        Modifier
            .fillMaxSize()
            .semantics { paneTitle = baslik }
            // Altındaki düğmelere yanlışlıkla basılmasın; boş yere dokunmak da ilerletir.
            .pointerInput(duraklar) { detectTapGestures { ilerle() } },
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val kose = CornerRadius(minOf(24.dp.toPx(), aydinlik.height / 2))
            // Kenardaki öğelerin halkası ekranın dışına taşmasın.
            val icerde = aydinlik.intersect(Rect(0f, 0f, size.width, size.height).deflate(4.dp.toPx()))
            val delik = Path().apply { addRoundRect(RoundRect(icerde, kose)) }
            drawPath(
                Path().apply {
                    fillType = PathFillType.EvenOdd
                    addRect(Rect(0f, 0f, size.width, size.height))
                    addPath(delik)
                },
                karanlik,
            )
            drawPath(delik, halka, alpha = nabiz, style = Stroke(2.5.dp.toPx()))
        }

        val ust = WindowInsets.safeDrawing.getTop(yogunluk)
        val alt = WindowInsets.safeDrawing.getBottom(yogunluk)
        val ara = with(yogunluk) { 18.dp.roundToPx() }
        Balon(
            durak = durak,
            sira = sira,
            adet = duraklar.size,
            atla = bitti,
            ilerle = ::ilerle,
            modifier = Modifier
                .align(Alignment.TopCenter)
                .layout { olculen, sinir ->
                    val balon = olculen.measure(sinir.copy(minHeight = 0))
                    val yukaridaYer = hedef.top - ust
                    val asagidaYer = sinir.maxHeight - alt - hedef.bottom
                    val y = if (asagidaYer > yukaridaYer) hedef.bottom + ara else hedef.top - ara - balon.height
                    // Yan çevrilmiş telefonda sığmazsa en azından ekranda kalsın.
                    val enAlt = (sinir.maxHeight - alt - balon.height).coerceAtLeast(ust)
                    layout(balon.width, balon.height) { balon.place(0, y.toInt().coerceIn(ust, enAlt)) }
                }
                .padding(horizontal = 20.dp)
                .widthIn(max = 420.dp),
        )
    }
}

@Composable
private fun Balon(
    durak: Durak,
    sira: Int,
    adet: Int,
    atla: () -> Unit,
    ilerle: () -> Unit,
    modifier: Modifier,
) {
    Surface(modifier, shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.surfaceContainerHighest) {
        Column(Modifier.padding(start = 20.dp, top = 18.dp, end = 16.dp, bottom = 12.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
                SeviyeResmi(durak.ates, kazanildi = true, modifier = Modifier.size(60.dp), canli = true)
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(stringResource(durak.baslik), style = MaterialTheme.typography.titleLarge)
                    Aciklama(stringResource(durak.metin))
                }
            }
            Row(Modifier.fillMaxWidth().padding(top = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                Noktalar(sira, adet)
                Box(Modifier.weight(1f))
                val sonuncu = sira == adet - 1
                if (!sonuncu) TextButton(onClick = atla) { Text(stringResource(R.string.tour_skip)) }
                Button(onClick = ilerle) {
                    Text(stringResource(if (sonuncu) R.string.tour_done else R.string.tour_next))
                }
            }
        }
    }
}

@Composable
private fun Noktalar(sira: Int, adet: Int) {
    val dolu = MaterialTheme.colorScheme.primary
    val bos = MaterialTheme.colorScheme.outlineVariant
    val adim = stringResource(R.string.tour_step, sira + 1, adet)
    Row(Modifier.semantics { contentDescription = adim }, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        repeat(adet) { i -> Canvas(Modifier.size(8.dp)) { drawCircle(if (i <= sira) dolu else bos) } }
    }
}
