package com.refire.app

import android.content.res.Resources
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import java.time.DayOfWeek
import java.time.Duration
import java.time.LocalDateTime
import java.time.temporal.ChronoUnit
import java.util.Locale

/** Ateşli ana ekran dışındaki sayfaların ortak çerçevesi. [geri] verilirse üstte ok görünür. */
@Composable
fun Sayfa(
    baslik: String,
    modifier: Modifier = Modifier,
    aciklama: String? = null,
    geri: (() -> Unit)? = null,
    icerik: @Composable ColumnScope.() -> Unit,
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        SayfaBasligi(baslik, aciklama, geri)
        icerik()
    }
}

@Composable
fun SayfaBasligi(baslik: String, aciklama: String? = null, geri: (() -> Unit)? = null) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        if (geri != null) {
            IconButton(onClick = geri) {
                Icon(painterResource(R.drawable.ic_geri), stringResource(R.string.back))
            }
        }
        Text(baslik, style = MaterialTheme.typography.headlineMedium)
        if (aciklama != null) Aciklama(aciklama)
    }
}

@Composable
fun Aciklama(metin: String, modifier: Modifier = Modifier, hizalama: TextAlign = TextAlign.Start) {
    Text(
        text = metin,
        modifier = modifier,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = hizalama,
    )
}

@Composable
fun Kart(modifier: Modifier = Modifier, icerik: @Composable ColumnScope.() -> Unit) {
    Card(modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            content = icerik,
        )
    }
}

/** Seçenek listelerinde bir satır: başlık, açıklama, radyo düğmesi; altına ek içerik gelebilir. */
@Composable
fun SecimKarti(
    baslik: String,
    aciklama: String,
    secili: Boolean,
    sec: () -> Unit,
    ek: @Composable ColumnScope.() -> Unit = {},
) {
    Surface(
        selected = secili,
        onClick = { if (!secili) sec() },
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        color = if (secili) {
            MaterialTheme.colorScheme.primaryContainer
        } else {
            MaterialTheme.colorScheme.surfaceContainerHighest
        },
        border = if (secili) BorderStroke(2.dp, MaterialTheme.colorScheme.primary) else null,
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(baslik, style = MaterialTheme.typography.titleLarge)
                    Aciklama(aciklama)
                }
                RadioButton(selected = secili, onClick = null)
            }
            ek()
        }
    }
}

/** Dokununca başka sayfa açan satır. */
@Composable
fun Satir(baslik: String, deger: String, tikla: () -> Unit) {
    Surface(onClick = tikla, color = Color.Transparent) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text(baslik, style = MaterialTheme.typography.titleMedium)
                Aciklama(deger)
            }
            Icon(
                painter = painterResource(R.drawable.ic_ileri),
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/** Ekranın asıl işini yapan düğme. */
@Composable
fun AnaDugme(metin: String, modifier: Modifier = Modifier, etkin: Boolean = true, tikla: () -> Unit) {
    Button(
        onClick = tikla,
        modifier = modifier.fillMaxWidth().heightIn(min = 60.dp),
        enabled = etkin,
        shape = MaterialTheme.shapes.medium,
    ) {
        Text(metin, style = MaterialTheme.typography.titleLarge)
    }
}

/** Focus ve mola parçalarını uzunluklarıyla orantılı gösterir. */
@Composable
fun BolumCubugu(bolumler: List<Bolum>, modifier: Modifier = Modifier) {
    val focusRengi = MaterialTheme.colorScheme.primary
    val molaRengi = MaterialTheme.colorScheme.tertiary
    Canvas(modifier.fillMaxWidth().height(12.dp).clip(MaterialTheme.shapes.small)) {
        val toplam = bolumler.sumOf { it.dakika }.toFloat()
        val bosluk = if (bolumler.size < 40) 2.dp.toPx() else 0f
        var x = 0f
        for (bolum in bolumler) {
            val en = size.width * bolum.dakika / toplam
            drawRect(
                color = if (bolum.mola) molaRengi else focusRengi,
                topLeft = Offset(x, 0f),
                size = Size((en - bosluk).coerceAtLeast(1f), size.height),
            )
            x += en
        }
    }
}

/** Çubuktaki iki rengin ne olduğunu söyler. */
@Composable
fun BolumAnahtari() {
    Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
        for ((renk, ad) in listOf(
            MaterialTheme.colorScheme.primary to R.string.legend_focus,
            MaterialTheme.colorScheme.tertiary to R.string.legend_break,
        )) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Canvas(Modifier.width(18.dp).height(10.dp)) {
                    drawCircle(renk, radius = size.height / 2, center = Offset(size.height / 2, size.height / 2))
                }
                Aciklama(stringResource(ad))
            }
        }
    }
}

@Composable
fun sureYaz(dakika: Int): String = sureYaz(LocalResources.current, dakika)

fun sureYaz(kaynak: Resources, dakika: Int): String = when {
    dakika < 60 -> kaynak.getString(R.string.duration_minutes, dakika)
    dakika % 60 == 0 -> kaynak.getString(R.string.duration_hours, dakika / 60)
    else -> kaynak.getString(R.string.duration_both, dakika / 60, dakika % 60)
}

/** Saatle söylenemeyecek kadar uzun kalan sürede gün sayısı, kısaysa null. */
fun kalanGun(an: LocalDateTime, bitis: LocalDateTime): Int? =
    if (Duration.between(an, bitis).toHours() < 48) null
    else ChronoUnit.DAYS.between(an.toLocalDate(), bitis.toLocalDate()).toInt()

@Composable
fun gunleriYaz(gunler: Set<DayOfWeek>): String = when {
    gunler.size == 7 -> stringResource(R.string.every_day)
    gunler == HAFTA_ICI.toSet() -> stringResource(R.string.weekdays)
    gunler == HAFTA_SONU.toSet() -> stringResource(R.string.weekend)
    else -> {
        val adlar = stringArrayResource(R.array.days)
        gunler.sorted().joinToString(", ") { adlar[it.ordinal] }
    }
}

@Composable
fun ritimAdi(ritim: Ritim): String = stringResource(
    when (ritim) {
        Ritim.DENEME -> R.string.rhythm_test
        Ritim.KISA -> R.string.rhythm_pomodoro
        Ritim.ORTA -> R.string.rhythm_deep
        Ritim.UZUN -> R.string.rhythm_long
        Ritim.MOLASIZ -> R.string.rhythm_none
    }
)

@Composable
fun ritimOzeti(ritim: Ritim): String =
    if (ritim == Ritim.MOLASIZ) {
        stringResource(R.string.rhythm_none_detail)
    } else {
        stringResource(R.string.rhythm_detail, ritim.calisma, ritim.mola)
    }

/** Türkçede saat noktayla (19.00), diğer dillerde iki noktayla (19:00) yazılır. */
fun saatYaz(dakika: Int): String {
    val ayrac = if (Locale.getDefault().language == "tr") '.' else ':'
    return "%02d%c%02d".format(dakika / 60, ayrac, dakika % 60)
}

fun saatYaz(an: LocalDateTime): String = saatYaz(an.hour * 60 + an.minute)
