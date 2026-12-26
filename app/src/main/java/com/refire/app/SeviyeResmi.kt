package com.refire.app

import android.os.Build
import androidx.compose.animation.core.withInfiniteAnimationFrameMillis
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.MotionDurationScale
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlinx.coroutines.currentCoroutineContext

private val BEYAZ_SICAK = Color(0xFFFFF3CF)
private val SARI = Color(0xFFFFC24D)
private val TURUNCU = Color(0xFFFF7A2F)
private val KIRMIZI = Color(0xFFD93A0B)
private val KOYU = Color(0xFF2B1A14)

/** Her seviyenin kendi resmi. [canli] olan hafifçe hareket eder; kazanılmamışlar soluk durur. */
@Composable
fun SeviyeResmi(seviye: Seviye, kazanildi: Boolean, modifier: Modifier = Modifier, canli: Boolean = false) {
    val zaman = remember { mutableFloatStateOf(0f) }
    if (canli) {
        LaunchedEffect(Unit) {
            if (currentCoroutineContext()[MotionDurationScale]?.scaleFactor == 0f) return@LaunchedEffect
            val ilk = withInfiniteAnimationFrameMillis { it }
            while (true) withInfiniteAnimationFrameMillis { zaman.floatValue = (it - ilk) % 600_000 / 1000f }
        }
    }
    val gorunur = modifier.alpha(if (kazanildi || canli) 1f else 0.45f)
    if ((seviye == Seviye.KOZ || seviye == Seviye.YANGIN) && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        GercekciSeviye(seviye, zaman, gorunur)
        return
    }
    Canvas(gorunur) {
        val t = zaman.floatValue
        when (seviye) {
            Seviye.KIVILCIM -> kivilcim(t)
            Seviye.KOZ -> koz(t)
            Seviye.ALEV -> {
                isilti(Offset(0.5f, 0.62f), 0.5f, 0.5f)
                alev(0.5f, 0.92f, 0.78f, 0.27f, t)
            }
            Seviye.YANGIN -> yangin(t)
            Seviye.VOLKAN -> volkan(t)
            Seviye.GUNES -> gunes(t)
        }
    }
}

/** Buradaki bütün ölçüler resmin kenarına oranlıdır, 0 ile 1 arası. */
private fun DrawScope.yer(x: Float, y: Float) = Offset(x * size.width, y * size.height)

private fun DrawScope.isilti(merkez: Offset, yaricap: Float, guc: Float, renk: Color = TURUNCU) {
    val o = yer(merkez.x, merkez.y)
    val r = yaricap * size.minDimension
    drawCircle(Brush.radialGradient(listOf(renk.copy(alpha = guc), Color.Transparent), o, r), r, o)
}

private fun DrawScope.alev(x: Float, taban: Float, boy: Float, en: Float, t: Float) {
    val katmanlar = listOf(1f to KIRMIZI, 0.8f to TURUNCU, 0.58f to SARI, 0.34f to BEYAZ_SICAK)
    katmanlar.forEachIndexed { sira, (oran, renk) ->
        val dalga = sin(t * (2.6f + sira * 0.7f) + sira + x * 9f)
        val b = boy * oran * (1f + 0.04f * dalga)
        val e = en * oran
        val uc = x + e * (0.18f + 0.22f * dalga)
        val yol = Path().apply {
            val a = yer(x, taban)
            moveTo(a.x, a.y)
            egri(this, x - e * 1.25f, taban, x - e * 1.15f, taban - b * 0.42f, x - e * 0.45f, taban - b * 0.62f)
            egri(this, x - e * 0.15f, taban - b * 0.74f, x - e * 0.1f, taban - b * 0.86f, uc, taban - b)
            egri(this, x + e * 0.35f, taban - b * 0.78f, x + e * 0.5f, taban - b * 0.68f, x + e * 0.72f, taban - b * 0.5f)
            egri(this, x + e * 1.2f, taban - b * 0.25f, x + e * 1.05f, taban, x, taban)
        }
        drawPath(yol, renk)
    }
}

private fun DrawScope.egri(yol: Path, x1: Float, y1: Float, x2: Float, y2: Float, x3: Float, y3: Float) {
    val a = yer(x1, y1)
    val b = yer(x2, y2)
    val c = yer(x3, y3)
    yol.cubicTo(a.x, a.y, b.x, b.y, c.x, c.y)
}

/** Dört köşeli parlak yıldız. */
private fun DrawScope.yildiz(x: Float, y: Float, r: Float, renk: Color) {
    val yol = Path()
    for (i in 0 until 8) {
        val aci = i * PI / 4 - PI / 2
        val uzak = if (i % 2 == 0) r else r * 0.2f
        val o = yer(x + uzak * cos(aci).toFloat(), y + uzak * sin(aci).toFloat())
        if (i == 0) yol.moveTo(o.x, o.y) else yol.lineTo(o.x, o.y)
    }
    yol.close()
    drawPath(yol, renk)
}

private fun DrawScope.kivilcim(t: Float) {
    val nabiz = 1f + 0.08f * sin(t * 4f)
    isilti(Offset(0.5f, 0.52f), 0.42f * nabiz, 0.55f)
    yildiz(0.5f, 0.52f, 0.34f * nabiz, TURUNCU)
    yildiz(0.5f, 0.52f, 0.24f * nabiz, SARI)
    yildiz(0.5f, 0.52f, 0.14f * nabiz, BEYAZ_SICAK)
    val parcalar = listOf(0.2f to 0.28f, 0.79f to 0.22f, 0.84f to 0.7f, 0.22f to 0.78f, 0.62f to 0.1f)
    parcalar.forEachIndexed { i, (x, y) ->
        val parlak = 0.65f + 0.35f * sin(t * 3f + i * 2f)
        yildiz(x, y, 0.07f, SARI.copy(alpha = parlak))
    }
}

/** Yer, boy ve dönüş: arkadan öne doğru üst üste binen kömürler. */
private val KOMURLER = listOf(
    floatArrayOf(0.50f, 0.50f, 0.13f, 0.4f), floatArrayOf(0.35f, 0.57f, 0.13f, 1.9f), floatArrayOf(0.65f, 0.57f, 0.135f, 3.1f),
    floatArrayOf(0.21f, 0.70f, 0.125f, 0.9f), floatArrayOf(0.79f, 0.70f, 0.125f, 2.4f), floatArrayOf(0.50f, 0.66f, 0.15f, 5.2f),
    floatArrayOf(0.35f, 0.78f, 0.14f, 4.0f), floatArrayOf(0.66f, 0.79f, 0.14f, 1.2f),
)

/** Üstü küllenmiş kömürlerin arasından sızan kor. */
private fun DrawScope.koz(t: Float) {
    val nefes = 0.85f + 0.15f * sin(t * 1.5f)
    isilti(Offset(0.5f, 0.62f), 0.5f, 0.6f * nefes)
    alev(0.40f, 0.56f, 0.24f, 0.06f, t + 1f)
    alev(0.60f, 0.56f, 0.28f, 0.065f, t + 2.6f)
    alev(0.50f, 0.54f, 0.38f, 0.085f, t)

    // Kömürlerin altındaki parlak yatak; aralarda görünen ışık bu.
    val yatak = Path()
    yumru(yatak, 0.5f, 0.71f, 0.39f, 0.21f, 0f, 0f)
    val orta = yer(0.5f, 0.72f)
    drawPath(
        yatak,
        Brush.radialGradient(
            0f to BEYAZ_SICAK, 0.45f to SARI, 0.8f to TURUNCU, 1f to KIRMIZI, center = orta, radius = 0.4f * size.width,
        ),
    )
    KOMURLER.forEachIndexed { i, (x, y, r, don) ->
        val sicak = 0.75f + 0.25f * sin(t * 1.7f + i * 1.9f)
        val yol = Path()
        yumru(yol, x, y, r, r * 0.8f, don, 0.10f)
        val tepe = yer(x - r * 0.12f, y - r * 0.4f)
        drawPath(
            yol,
            Brush.radialGradient(
                0f to Color(0xFF8A7468),
                0.35f to Color(0xFF4B362E),
                0.68f to Color(0xFF3A1D14),
                0.86f to KIRMIZI.copy(alpha = sicak).uzerine(Color(0xFF3A1D14)),
                1f to SARI.copy(alpha = sicak).uzerine(KIRMIZI),
                center = tepe,
                radius = r * 1.15f * size.minDimension,
            ),
        )
    }
    for (i in 0 until 5) {
        val yol = (t * 0.22f + i * 0.23f) % 1f
        val o = yer(0.28f + 0.11f * i + 0.03f * sin(t * 2f + i), 0.5f - 0.42f * yol)
        drawCircle(SARI.copy(alpha = 1f - yol), 0.012f * size.minDimension, o)
    }
}

/** Köşeleri yumuşak, hafif eğri büğrü taş biçimi. */
private fun DrawScope.yumru(yol: Path, x: Float, y: Float, en: Float, boy: Float, don: Float, girinti: Float) {
    val sayi = 7
    val noktalar = (0 until sayi).map { k ->
        val aci = k * 2 * PI / sayi + don
        val uzak = 1f + girinti * sin(k * 2.6f + don * 3f)
        yer(x + en * uzak * cos(aci).toFloat(), y + boy * uzak * sin(aci).toFloat())
    }
    val ilk = (noktalar.last() + noktalar.first()) / 2f
    yol.moveTo(ilk.x, ilk.y)
    for (k in 0 until sayi) {
        val orta = (noktalar[k] + noktalar[(k + 1) % sayi]) / 2f
        yol.quadraticTo(noktalar[k].x, noktalar[k].y, orta.x, orta.y)
    }
    yol.close()
}

private fun Color.uzerine(alttaki: Color) = Color(
    red = red * alpha + alttaki.red * (1 - alpha),
    green = green * alpha + alttaki.green * (1 - alpha),
    blue = blue * alpha + alttaki.blue * (1 - alpha),
)

private fun DrawScope.yangin(t: Float) {
    isilti(Offset(0.5f, 0.6f), 0.56f, 0.6f)
    alev(0.32f, 0.9f, 0.66f, 0.15f, t + 1f)
    alev(0.69f, 0.9f, 0.7f, 0.15f, t + 2.2f)
    alev(0.13f, 0.92f, 0.4f, 0.11f, t + 3f)
    alev(0.88f, 0.92f, 0.42f, 0.11f, t + 4.1f)
    alev(0.5f, 0.94f, 0.88f, 0.21f, t)
    for (i in 0 until 5) {
        val yol = (t * 0.25f + i * 0.21f) % 1f
        val o = yer(0.2f + 0.15f * i, 0.55f - 0.5f * yol)
        drawCircle(SARI.copy(alpha = 1f - yol), 0.014f * size.minDimension, o)
    }
}

private fun DrawScope.volkan(t: Float) {
    isilti(Offset(0.5f, 0.36f), 0.44f, 0.65f)
    // Püsküren lav parçaları yay çizerek düşer.
    for (i in 0 until 9) {
        val yol = (t * 0.35f + i / 9f) % 1f
        val yon = (i - 4) / 4f
        val x = 0.5f + yon * 0.34f * yol
        val y = 0.42f - 1.35f * yol * (1f - yol) + 0.1f * yol
        drawCircle(
            if (i % 2 == 0) SARI else TURUNCU,
            (0.026f - 0.014f * yol) * size.minDimension,
            yer(x, y),
        )
    }
    alev(0.5f, 0.46f, 0.34f, 0.085f, t)
    val dag = Path().apply {
        val sol = yer(0.04f, 0.93f)
        moveTo(sol.x, sol.y)
        egri(this, 0.24f, 0.86f, 0.32f, 0.6f, 0.4f, 0.42f)
        egri(this, 0.45f, 0.47f, 0.55f, 0.47f, 0.6f, 0.42f)
        egri(this, 0.68f, 0.6f, 0.76f, 0.86f, 0.96f, 0.93f)
        close()
    }
    drawPath(
        dag,
        Brush.verticalGradient(
            listOf(Color(0xFFA85A3C), Color(0xFF7D4835), Color(0xFF5A382C)),
            startY = 0.4f * size.height,
            endY = 0.93f * size.height,
        ),
    )
    val lav = 0.85f + 0.15f * sin(t * 2f)
    for ((genislik, renk) in listOf(0.075f to KIRMIZI, 0.045f to TURUNCU, 0.018f to BEYAZ_SICAK)) {
        val akinti = Path().apply {
            val a = yer(0.5f, 0.46f)
            moveTo(a.x, a.y)
            egri(this, 0.44f, 0.58f, 0.58f, 0.64f, 0.5f, 0.76f)
            egri(this, 0.46f, 0.82f, 0.5f, 0.86f, 0.47f, 0.91f)
        }
        val yan = Path().apply {
            val a = yer(0.52f, 0.62f)
            moveTo(a.x, a.y)
            egri(this, 0.6f, 0.68f, 0.62f, 0.74f, 0.68f, 0.84f)
        }
        drawPath(akinti, renk.copy(alpha = lav), style = Stroke(genislik * size.minDimension, cap = StrokeCap.Round))
        drawPath(yan, renk.copy(alpha = lav), style = Stroke(genislik * 0.6f * size.minDimension, cap = StrokeCap.Round))
    }
}

private fun DrawScope.gunes(t: Float) {
    isilti(Offset(0.5f, 0.5f), 0.5f, 0.75f, SARI)
    rotate(t * 6f) {
        for (i in 0 until 12) {
            rotate(i * 30f) {
                val uc = if (i % 2 == 0) 0.045f else 0.12f
                val isin = Path().apply {
                    val a = yer(0.455f, 0.24f)
                    val b = yer(0.5f, uc + 0.012f * sin(t * 2f + i))
                    val c = yer(0.545f, 0.24f)
                    moveTo(a.x, a.y); lineTo(b.x, b.y); lineTo(c.x, c.y); close()
                }
                drawPath(isin, if (i % 2 == 0) SARI else TURUNCU)
            }
        }
    }
    val o = yer(0.5f, 0.5f)
    val r = 0.26f * size.minDimension
    drawCircle(
        Brush.radialGradient(0f to Color.White, 0.45f to BEYAZ_SICAK, 0.8f to SARI, 1f to TURUNCU, center = o, radius = r),
        r,
        o,
    )
    // Yüzeydeki kıvrımlar.
    for (i in 0 until 3) {
        drawArc(
            TURUNCU.copy(alpha = 0.35f),
            startAngle = 200f + i * 95f + t * 4f,
            sweepAngle = 55f,
            useCenter = false,
            topLeft = yer(0.5f - 0.17f + i * 0.02f, 0.5f - 0.17f + i * 0.015f),
            size = Size(0.32f * size.width, 0.32f * size.height),
            style = Stroke(0.02f * size.minDimension, cap = StrokeCap.Round),
        )
    }
}
