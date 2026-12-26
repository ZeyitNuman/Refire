package com.refire.app

import android.graphics.RuntimeShader
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.withInfiniteAnimationFrameMillis
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.FloatState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.MotionDurationScale
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.coerceAtMost
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.lerp
import kotlin.math.sin
import kotlinx.coroutines.currentCoroutineContext

const val ATES_KOR = 0f
const val ATES_MOLA = 0.4f
const val ATES_HARLI = 1f

/**
 * Canlı ateş. [guc] 0'a yakınken kor, 1'de harlı alevdir; aradaki geçiş yumuşaktır.
 * Android 13'ten itibaren ekran kartında hesaplanır, eskilerde sade bir alev çizilir.
 */
@Composable
fun Ates(guc: Float, modifier: Modifier = Modifier, enUzun: Dp = 260.dp) {
    val seviye = animateFloatAsState(guc, tween(2_000), label = "ates")
    val zaman = remember { mutableFloatStateOf(0f) }
    LaunchedEffect(Unit) {
        // Telefonda animasyonları kapatan kullanıcıda ateş sabit durur.
        if (currentCoroutineContext()[MotionDurationScale]?.scaleFactor == 0f) return@LaunchedEffect
        val ilk = withInfiniteAnimationFrameMillis { it }
        while (true) withInfiniteAnimationFrameMillis { zaman.floatValue = (it - ilk) % 600_000 / 1000f }
    }
    // Yan çevrilmiş telefonda alev ekranı kaplayıp sayacı aşağı itmesin.
    val enCok = if (LocalConfiguration.current.screenHeightDp < 480) 110.dp else enUzun
    val alan = modifier.fillMaxWidth().height(lerp(150.dp, 260.dp, seviye.value).coerceAtMost(enCok))
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        GercekciAtes(zaman, { seviye.value }, alan)
    } else {
        SadeAtes(zaman, { seviye.value }, alan)
    }
}

@RequiresApi(Build.VERSION_CODES.TIRAMISU)
@Composable
private fun GercekciAtes(zaman: FloatState, guc: () -> Float, modifier: Modifier) {
    val golgelendirici = remember { RuntimeShader(ATES_KODU) }
    Spacer(
        modifier.drawWithCache {
            golgelendirici.setFloatUniform("boyut", size.width, size.height)
            val firca = ShaderBrush(golgelendirici)
            onDrawBehind {
                golgelendirici.setFloatUniform("zaman", zaman.floatValue)
                golgelendirici.setFloatUniform("guc", guc())
                drawRect(firca)
            }
        }
    )
}

/** "Köz" ve "Yangın" seviyelerinin resmi. */
@RequiresApi(Build.VERSION_CODES.TIRAMISU)
@Composable
fun GercekciSeviye(seviye: Seviye, zaman: FloatState, modifier: Modifier) {
    val golgelendirici = remember(seviye) { RuntimeShader(if (seviye == Seviye.KOZ) KOZ_KODU else YANGIN_KODU) }
    Spacer(
        modifier.drawWithCache {
            golgelendirici.setFloatUniform("boyut", size.width, size.height)
            val firca = ShaderBrush(golgelendirici)
            onDrawBehind {
                golgelendirici.setFloatUniform("zaman", zaman.floatValue)
                drawRect(firca)
            }
        }
    )
}

@Composable
private fun SadeAtes(zaman: FloatState, guc: () -> Float, modifier: Modifier) {
    val alev = remember { Path() }
    Canvas(modifier) {
        val t = zaman.floatValue
        val g = guc()
        val taban = Offset(size.width / 2, size.height * 0.94f)
        drawCircle(
            brush = Brush.radialGradient(
                listOf(Color(0xFFFF6A1F).copy(alpha = 0.15f + 0.25f * g), Color.Transparent),
                center = Offset(taban.x, taban.y - size.height * 0.25f),
                radius = size.height * 0.6f,
            ),
            center = Offset(taban.x, taban.y - size.height * 0.25f),
            radius = size.height * 0.6f,
        )
        KATMANLAR.forEachIndexed { sira, (oran, renk) ->
            val dalga = sin(t * (3.1f + sira) + sira * 1.7f)
            val boy = size.height * (0.08f + 0.76f * g) * oran * (1f + 0.05f * dalga)
            val en = size.height * (0.06f + 0.22f * g) * oran
            val uc = taban.x + en * 0.35f * sin(t * 2.3f + sira)
            alev.reset()
            alev.moveTo(taban.x, taban.y)
            alev.cubicTo(taban.x - en * 1.5f, taban.y, taban.x - en, taban.y - boy * 0.55f, uc, taban.y - boy)
            alev.cubicTo(taban.x + en * 0.5f, taban.y - boy * 0.6f, taban.x + en * 1.6f, taban.y, taban.x, taban.y)
            drawPath(alev, renk)
        }
    }
}

private val KATMANLAR = listOf(
    1f to Color(0xFFD93A0B),
    0.78f to Color(0xFFFF7A2F),
    0.55f to Color(0xFFFFB545),
    0.32f to Color(0xFFFFF0C2),
)

/** İki ateşin de kullandığı girdiler ve yumuşak gürültü. */
private const val ATES_ORTAK = """
uniform float2 boyut;
uniform float zaman;

float rastgele(float2 p) {
    return fract(sin(dot(p, float2(127.1, 311.7))) * 43758.5453);
}

float gurultu(float2 p) {
    float2 i = floor(p);
    float2 f = fract(p);
    f = f * f * (3.0 - 2.0 * f);
    return mix(
        mix(rastgele(i), rastgele(i + float2(1.0, 0.0)), f.x),
        mix(rastgele(i + float2(0.0, 1.0)), rastgele(i + float2(1.0, 1.0)), f.x),
        f.y);
}

float katmanli(float2 p) {
    float toplam = 0.0;
    float agirlik = 0.5;
    for (int i = 0; i < 4; i++) {
        toplam += agirlik * gurultu(p);
        p = p * 2.03 + float2(17.0, 9.2);
        agirlik *= 0.5;
    }
    return toplam;
}
"""

/** Yükselirken bükülen, dillere ayrılıp saydamlaşan alev; çevresinde sıcaklık, üstünde kıvılcımlar. */
private const val ATES_KODU = ATES_ORTAK + """
uniform float guc;

half4 main(float2 nokta) {
    // x ortada 0, y altta 0; ikisi de yüksekliğe göre ölçekli.
    float x = (nokta.x - 0.5 * boyut.x) / boyut.y;
    float y = 1.0 - nokta.y / boyut.y - 0.11;

    float yukseklik = mix(0.30, 0.80, guc);
    float genislik = mix(0.11, 0.25, guc);
    float yakin = mix(1.9, 1.0, guc);
    float ust = clamp(y / yukseklik, 0.0, 1.0);

    // Sıcak hava yükselirken kıvrılır: gürültüyü başka bir gürültüyle büküyoruz.
    float2 p = float2(x * 5.0, y * 2.7) * yakin - float2(0.0, zaman * 1.55);
    float2 bukum = float2(katmanli(p + float2(0.0, -zaman * 0.35)), katmanli(p + float2(5.2, 1.3))) - 0.47;
    float duman = katmanli(p * 1.25 + bukum * 2.4);
    // İnce, parlak lifler.
    float lif = 1.0 - abs(2.0 * gurultu(float2(x * 15.0, y * 4.2) * yakin
        + bukum * 5.0 - float2(0.0, zaman * 2.6)) - 1.0);

    float s = x + bukum.x * mix(0.16, 0.34, guc) * ust
        + (gurultu(float2(y * 2.2 - zaman * 0.9, 7.0)) - 0.5) * 0.13 * ust * guc;

    // Yan yana uzayıp kısalan diller; ortadaki en uzunu.
    float dil = gurultu(float2(s * 11.0 * yakin + 3.0, zaman * 1.25));
    float tepe = yukseklik * (0.60 + 0.46 * dil) * (1.0 - 1.1 * abs(s) / (genislik * 2.2));
    float h = y / max(tepe, 0.02);
    float govde = genislik * sqrt(clamp((y / yukseklik + 0.07) * 4.6, 0.0, 1.0)) * (1.0 - 0.45 * ust);

    float yogunluk = min((govde - abs(s)) / genislik * 1.7, (1.08 - h) * 1.35);
    yogunluk += (duman - 0.47) * mix(0.35, 2.3, ust);
    yogunluk *= smoothstep(-0.05, 0.02, y);

    float alev = smoothstep(0.02, 0.42, yogunluk);
    // Uca doğru incelip saydamlaşır.
    alev *= mix(1.0, 0.72, ust);
    float isi = clamp(yogunluk * 0.74 * (1.0 - 0.52 * ust) + (lif - 0.5) * 0.34, 0.0, 1.0);

    float3 renk = mix(float3(0.42, 0.035, 0.0), float3(0.96, 0.23, 0.015), smoothstep(0.02, 0.30, isi));
    renk = mix(renk, float3(1.0, 0.53, 0.07), smoothstep(0.24, 0.52, isi));
    renk = mix(renk, float3(1.0, 0.80, 0.34), smoothstep(0.50, 0.76, isi));
    renk = mix(renk, float3(1.0, 0.96, 0.80), smoothstep(0.74, 0.98, isi));
    float parlaklik = mix(0.9, 1.0, guc);
    float3 sonuc = renk * alev * parlaklik;
    float saydamlik = alev * parlaklik;

    // Çevreye yayılan sıcaklık; hafifçe titrer.
    float titreme = 0.9 + 0.1 * gurultu(float2(zaman * 5.0, 1.0));
    float halka = exp(-6.5 * length(float2(x * 0.8, y - 0.26 * yukseklik)));
    float isik = halka * mix(0.40, 0.66, guc) * titreme * (1.0 - alev);
    sonuc += float3(1.0, 0.34, 0.07) * isik;
    saydamlik += isik * 0.7;

    // Kıvılcımlar: her biri kendi hızıyla yükselip söner.
    for (int i = 0; i < 9; i++) {
        float no = float(i);
        float tur = zaman * (0.22 + 0.05 * rastgele(float2(no, 2.0))) + rastgele(float2(no, 5.0));
        float yol = fract(tur);
        float yan = (rastgele(float2(no, floor(tur))) - 0.5) * 0.55 * (0.35 + yol)
            + 0.03 * sin(zaman * 3.0 + no * 2.0);
        float2 yer = float2(yan * mix(0.6, 1.0, guc), yol * mix(0.75, 1.0, guc));
        float kivilcim = smoothstep(0.008, 0.0, length(float2(x, y) - yer))
            * (1.0 - yol) * mix(0.8, 1.0, guc);
        sonuc += float3(1.0, 0.70, 0.28) * kivilcim;
        saydamlik += kivilcim;
    }

    // Kenarlarda kesilmiş gibi durmasın.
    float kenar = smoothstep(0.0, 0.12, nokta.y / boyut.y) * smoothstep(1.0, 0.94, nokta.y / boyut.y)
        * smoothstep(0.0, 0.2, nokta.x / boyut.x) * smoothstep(1.0, 0.8, nokta.x / boyut.x);
    saydamlik = clamp(saydamlik, 0.0, 1.0) * kenar;
    sonuc = min(sonuc * kenar, float3(saydamlik));
    return half4(half3(sonuc), half(saydamlik));
}
"""

/** Yan yana yükselen dillerden oluşan alev duvarı; ortası yüksek, kenarları alçak. */
private const val YANGIN_KODU = ATES_ORTAK + """
half4 main(float2 nokta) {
    float x = (nokta.x - 0.5 * boyut.x) / boyut.y;
    float y = 1.0 - nokta.y / boyut.y - 0.07;
    float t = zaman + 4.0;

    float2 p = float2(x * 5.5, y * 3.0 - t * 1.5);
    float2 bukum = float2(katmanli(p + float2(0.0, -t * 0.3)), katmanli(p + float2(5.2, 1.3))) - 0.47;
    float duman = katmanli(p * 1.4 + bukum * 2.6);
    float lif = 1.0 - abs(2.0 * gurultu(float2(x * 17.0, y * 5.0 - t * 2.6) + bukum * 5.0) - 1.0);

    float ust = clamp(y / 0.8, 0.0, 1.0);
    float s = x + bukum.x * 0.22 * ust;
    float dil = 0.65 * gurultu(float2(s * 8.0 + 2.0, t * 0.9)) + 0.35 * gurultu(float2(s * 17.0, t * 1.6 + 5.0));
    float tepe = (0.34 + 0.62 * dil) * (1.0 - 2.4 * s * s);
    float h = y / max(tepe, 0.05);
    float kenar = smoothstep(0.47, 0.34, abs(s) + 0.05 * dil);

    float yogunluk = (1.06 - h) * 1.25 + (duman - 0.47) * mix(0.8, 2.4, ust);
    yogunluk = min(yogunluk, 1.25) - (1.0 - kenar) * 1.6;
    yogunluk *= smoothstep(-0.04, 0.02, y + 0.03 * duman);

    float alev = smoothstep(0.02, 0.40, yogunluk) * mix(1.0, 0.75, ust);
    float isi = clamp(yogunluk * 0.66 * (1.0 - 0.55 * ust) + (lif - 0.5) * 0.42, 0.0, 1.0);
    float3 renk = mix(float3(0.42, 0.035, 0.0), float3(0.96, 0.23, 0.015), smoothstep(0.02, 0.28, isi));
    renk = mix(renk, float3(1.0, 0.53, 0.07), smoothstep(0.24, 0.50, isi));
    renk = mix(renk, float3(1.0, 0.80, 0.34), smoothstep(0.48, 0.74, isi));
    renk = mix(renk, float3(1.0, 0.96, 0.80), smoothstep(0.74, 0.98, isi));
    float3 sonuc = renk * alev;
    float saydamlik = alev;

    float isik = exp(-6.5 * length(float2(x * 0.8, y - 0.25))) * 0.6 * (1.0 - alev);
    sonuc += float3(1.0, 0.34, 0.07) * isik;
    saydamlik += isik * 0.7;

    for (int i = 0; i < 14; i++) {
        float no = float(i);
        float tur = t * (0.28 + 0.12 * rastgele(float2(no, 2.0))) + rastgele(float2(no, 5.0));
        float yol = fract(tur);
        float yan = (rastgele(float2(no, floor(tur))) - 0.5) * 0.8 + 0.04 * sin(t * 3.0 + no * 2.0);
        float kivilcim = smoothstep(0.012, 0.0, length(float2(x - yan, y - 0.15 - yol * 0.75))) * (1.0 - yol);
        sonuc += float3(1.0, 0.70, 0.28) * kivilcim;
        saydamlik += kivilcim;
    }

    float sinir = smoothstep(0.0, 0.06, nokta.y / boyut.y) * smoothstep(1.0, 0.97, nokta.y / boyut.y)
        * smoothstep(0.0, 0.08, nokta.x / boyut.x) * smoothstep(1.0, 0.92, nokta.x / boyut.x);
    saydamlik = clamp(saydamlik, 0.0, 1.0) * sinir;
    sonuc = min(sonuc * sinir, float3(saydamlik));
    return half4(half3(sonuc), half(saydamlik));
}
"""

/** Kor yığını: üst üste kömürler. Aralarından ve çatlaklarından ışık sızar, üstleri küllüdür. */
private const val KOZ_KODU = ATES_ORTAK + """
float yiginBoyu(float x) {
    return 0.46 * sqrt(max(0.0, 1.0 - (x * x) / 0.16));
}

half4 main(float2 nokta) {
    float x = (nokta.x - 0.5 * boyut.x) / boyut.y;
    float y = 1.0 - nokta.y / boyut.y - 0.10;
    float t = zaman + 3.0;

    // Kömürlerin arasından görünen parlak yatak; kenarı yumuşak ki dışarı taşmasın.
    float yatak = smoothstep(1.0, 0.72, length(float2(x / 0.37, (y - 0.15) / 0.25)));
    float sicaklik = 0.55 + 0.45 * katmanli(float2(x * 7.0, y * 7.0 - t * 0.35));
    float3 sonuc = mix(float3(1.0, 0.36, 0.04), float3(1.0, 0.86, 0.46), smoothstep(0.55, 0.95, sicaklik)) * yatak;
    float saydamlik = yatak;

    // Arkadan öne: üstte 2, ortada 3, altta 4 kömür.
    for (int i = 0; i < 9; i++) {
        float n = float(i);
        float2 c = i < 2 ? float2(-0.09 + 0.18 * n, 0.335)
            : (i < 5 ? float2(-0.20 + 0.20 * (n - 2.0), 0.215) : float2(-0.30 + 0.20 * (n - 5.0), 0.085));
        float r1 = rastgele(float2(n, 3.0));
        float r2 = rastgele(float2(n, 8.0));
        c += (float2(r1, r2) - 0.5) * 0.045;
        float2 d = float2(x, y) - c;
        float aci = (r2 - 0.5) * 2.4;
        float2 q = float2(d.x * cos(aci) + d.y * sin(aci), d.y * cos(aci) - d.x * sin(aci));
        float yuzey = katmanli(q * 17.0 + n * 7.0);
        // Köşeleri yuvarlak, yüzü pürüzlü parça.
        float2 yari = float2(0.082 + 0.022 * r1, 0.062 + 0.018 * r2);
        float2 k = abs(q) - yari;
        float uzak = length(max(k, float2(0.0))) + min(max(k.x, k.y), 0.0) - 0.034 + (yuzey - 0.47) * 0.045;
        float parca = smoothstep(0.004, -0.004, uzak);

        float ustte = clamp(0.5 + d.y * 6.0, 0.0, 1.0);
        float nefes = 0.5 + 0.5 * sin(t * (0.9 + r1) + r2 * 20.0);
        float3 tas = mix(float3(0.12, 0.045, 0.03), float3(0.52, 0.41, 0.36), ustte * smoothstep(0.32, 0.62, yuzey));
        tas += float3(1.0, 0.24, 0.02) * (1.0 - ustte) * (0.45 + 0.55 * nefes);
        tas += float3(1.0, 0.50, 0.10) * smoothstep(0.07, 0.0, abs(yuzey - 0.45)) * (0.35 + 0.55 * nefes);
        tas += float3(1.0, 0.40, 0.05) * smoothstep(-0.028, 0.0, uzak) * (1.0 - 0.6 * ustte);
        // Öndeki kömür arkadakinin üstüne ince gölge düşürür.
        sonuc *= 1.0 - 0.45 * smoothstep(0.03, 0.0, uzak) * (1.0 - parca) * step(0.5, saydamlik);
        sonuc = mix(sonuc, min(tas, float3(1.0)), parca);
        saydamlik = max(saydamlik, parca);
    }

    // Yığının üstünde alçak alevler.
    float2 q = float2(x * 6.0, y * 3.4 - t * 1.2);
    float bukum = katmanli(q) - 0.47;
    float dil = gurultu(float2((x + bukum * 0.12) * 9.0 + 4.0, t * 0.9));
    float ust = (y - yiginBoyu(x) * 0.80) / max(0.34 * dil * (1.0 - 5.0 * x * x), 0.02);
    float alev = smoothstep(0.0, 0.5, (1.0 - ust) + bukum * 1.6) * smoothstep(-0.3, 0.1, ust) * smoothstep(0.36, 0.22, abs(x));
    float3 alevRengi = mix(float3(1.0, 0.72, 0.22), float3(0.95, 0.22, 0.02), clamp(ust, 0.0, 1.0));
    float arkada = alev * 0.85 * (1.0 - saydamlik);
    sonuc += alevRengi * arkada;
    saydamlik += arkada;

    float isik = exp(-7.5 * length(float2(x * 0.8, y - 0.22))) * (0.55 + 0.08 * sin(t * 1.4)) * (1.0 - saydamlik);
    sonuc += float3(1.0, 0.34, 0.07) * isik;
    saydamlik += isik * 0.7;

    for (int i = 0; i < 7; i++) {
        float n = float(i);
        float tur = t * (0.18 + 0.08 * rastgele(float2(n, 2.0))) + rastgele(float2(n, 5.0));
        float yol = fract(tur);
        float yan = (rastgele(float2(n, floor(tur))) - 0.5) * 0.6 + 0.03 * sin(t * 2.0 + n * 2.0);
        float kivilcim = smoothstep(0.012, 0.0, length(float2(x - yan, y - 0.35 - yol * 0.5))) * (1.0 - yol);
        sonuc += float3(1.0, 0.70, 0.28) * kivilcim;
        saydamlik += kivilcim;
    }

    float sinir = smoothstep(0.0, 0.08, nokta.y / boyut.y) * smoothstep(1.0, 0.96, nokta.y / boyut.y)
        * smoothstep(0.0, 0.12, nokta.x / boyut.x) * smoothstep(1.0, 0.88, nokta.x / boyut.x);
    saydamlik = clamp(saydamlik, 0.0, 1.0) * sinir;
    sonuc = min(sonuc * sinir, float3(saydamlik));
    return half4(half3(sonuc), half(saydamlik));
}
"""
