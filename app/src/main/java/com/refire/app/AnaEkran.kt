package com.refire.app

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.coerceIn
import androidx.compose.ui.unit.dp
import java.time.Duration
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.temporal.ChronoUnit
import kotlin.math.roundToInt

private const val DILIM_DK = 30
private const val EN_COK_DILIM = 12

/** Alevin dışındaki her şeyin tuttuğu yer; alev kalanına sığar ki bugünün kartı kesilmesin. */
private val ODAK_ICERIGI = 480.dp
private val BASLAT_ICERIGI = 656.dp
private val MOLA_DUGMESI = 76.dp
private val EN_KISA_ALEV = 90.dp
private val EN_UZUN_ALEV = 260.dp

/** Bakınca tek bir şey söylesin: başla ya da devam et. Ayarlar çarkın, ayrıntılar karnenin arkasında. */
@Composable
fun AnaEkran(
    odak: Odak,
    an: LocalDateTime,
    odakta: Boolean,
    donus: Int,
    focusDakika: Int,
    motivasyonVar: Boolean,
    engelDurduruldu: Boolean,
    acilisUyarisi: AcilisUyarisi?,
    acilisUyarisiniKapat: () -> Unit,
    seri: Int,
    hafta: List<SeriGunu>,
    hedefSor: Boolean,
    hedefSorma: () -> Unit,
    sozlerAcik: Boolean,
    hedefTarihi: LocalDate?,
    basla: (Oturum) -> Unit,
    uzat: () -> Unit,
    suresizYap: () -> Unit,
    eklenenSaat: Int?,
    uzatmayiGeriAl: () -> Unit,
    bitir: () -> Unit,
    molayaCik: () -> Unit,
    molayiBitir: () -> Unit,
    git: (Ekran) -> Unit,
    modifier: Modifier = Modifier,
) {
    val dakika = an.truncatedTo(ChronoUnit.MINUTES)
    val degisim = remember(odak, dakika) { odak.sonrakiDegisim(dakika) }
    val molada = odakta && odak.moladaMi(an)
    val molaHazir = odakta && !molada && odak.molaZamani(an)?.let { an >= it } == true

    BoxWithConstraints(modifier.fillMaxSize()) {
        val gorunen = maxHeight
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                // Boş kalan yer aralara dağılsın, altta tek parça durmasın.
                .heightIn(min = gorunen)
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            val kalanYer = gorunen - (if (odakta) ODAK_ICERIGI else BASLAT_ICERIGI) - if (molaHazir) MOLA_DUGMESI else 0.dp
            Ates(
                guc = if (molada) ATES_MOLA else if (odakta) ATES_HARLI else ATES_KOR + seriGucu(seri),
                enUzun = kalanYer.coerceIn(EN_KISA_ALEV, EN_UZUN_ALEV),
            )
            Spacer(Modifier.weight(1f))
            when {
                molada -> Mola(odak, an, molayiBitir)
                odakta -> Odakta(odak, an, degisim, molayaCik, uzat, suresizYap, eklenenSaat, uzatmayiGeriAl, bitir)
                else -> {
                    if (sozlerAcik) {
                        UnluSozYazisi(
                            liste = R.array.quotes_home,
                            sira = an.toLocalDate().toEpochDay().toInt(),
                            yazi = MaterialTheme.typography.titleMedium,
                        )
                    } else {
                        Text(stringResource(R.string.home_idle), style = MaterialTheme.typography.headlineMedium)
                    }
                    Baslat(odak, an, hedefTarihi, basla) { git(Ekran.MOLA) }
                }
            }

            Spacer(Modifier.weight(1f))
            if (engelDurduruldu) EngelUyarisi()
            if (acilisUyarisi != null) AcilisKarti(acilisUyarisi, acilisUyarisiniKapat)
            if (!motivasyonVar) MotivasyonDaveti { git(Ekran.MOTIVASYON) }
            if (hedefSor && !odakta && motivasyonVar) HedefDaveti({ git(Ekran.HEDEF) }, hedefSorma)
            Bugun(donus, focusDakika, seri, hafta) { git(Ekran.KARNE) }
        }
        IconButton(onClick = { git(Ekran.AYARLAR) }, modifier = Modifier.align(Alignment.TopEnd).padding(8.dp).turDuragi(Durak.AYARLAR)) {
            Icon(
                painter = painterResource(R.drawable.ic_ayar),
                contentDescription = stringResource(R.string.settings_title),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/** Focus'un ne zaman biteceği. */
private enum class SureTuru(val ad: Int) {
    SURELI(R.string.length_timer),
    SURESIZ(R.string.length_unlimited),
    TARIH(R.string.length_date),
}

/** Focus'un ne zaman biteceği seçilir: belli bir süre, kullanıcı durdurana kadar veya bir tarihe kadar. */
@Composable
private fun Baslat(
    odak: Odak,
    an: LocalDateTime,
    hedefTarihi: LocalDate?,
    basla: (Oturum) -> Unit,
    ritimiAc: () -> Unit,
) {
    var tur by rememberSaveable { mutableStateOf(SureTuru.SURELI) }
    var dilim by rememberSaveable { mutableIntStateOf(2) }
    var tarihMetni by rememberSaveable { mutableStateOf<String?>(null) }
    var takvimAcik by rememberSaveable { mutableStateOf(false) }
    val simdi = an.truncatedTo(ChronoUnit.MINUTES)
    // Hedefin tarihi hazır gelir; kullanıcı başka gün seçebilir.
    val tarih = (tarihMetni?.let(LocalDate::parse) ?: hedefTarihi)?.takeIf { it > an.toLocalDate() }

    Card(Modifier.fillMaxWidth().turDuragi(Durak.BASLA)) {
        SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth().padding(start = 16.dp, top = 12.dp, end = 16.dp)) {
            SureTuru.entries.forEachIndexed { sira, secenek ->
                SegmentedButton(
                    selected = tur == secenek,
                    onClick = { tur = secenek },
                    shape = SegmentedButtonDefaults.itemShape(sira, SureTuru.entries.size),
                    icon = {},
                    contentPadding = PaddingValues(horizontal = 4.dp),
                ) { Text(stringResource(secenek.ad), maxLines = 1, overflow = TextOverflow.Ellipsis) }
            }
        }
        when (tur) {
            SureTuru.SURELI -> {
                SureSecimi(odak, an, dilim) { dilim = it }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Satir(ritimAdi(odak.ritim), ritimOzeti(odak.ritim), ritimiAc)
            }
            SureTuru.SURESIZ -> HepKapaliOzeti(stringResource(R.string.unlimited_title))
            SureTuru.TARIH -> {
                HepKapaliOzeti(
                    if (tarih == null) {
                        stringResource(R.string.date_question)
                    } else {
                        val gun = ChronoUnit.DAYS.between(an.toLocalDate(), tarih).toInt()
                        pluralStringResource(R.plurals.days_count, gun, gun)
                    }
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Satir(
                    stringResource(R.string.date_row),
                    tarih?.let(::tarihYaz) ?: stringResource(R.string.goal_pick_date),
                ) { takvimAcik = true }
            }
        }
    }
    AnaDugme(stringResource(R.string.focus_start), etkin = tur != SureTuru.TARIH || tarih != null) {
        basla(
            when (tur) {
                SureTuru.SURELI -> Oturum(simdi, simdi.plusMinutes(dilim * DILIM_DK.toLong()))
                SureTuru.SURESIZ -> Oturum(simdi, bitis = null)
                SureTuru.TARIH -> Oturum(simdi, tarih?.atStartOfDay(), hepKapali = true)
            }
        )
    }
    if (takvimAcik) Takvim(tarih, kapat = { takvimAcik = false }) { tarihMetni = it.toString() }
}

@Composable
private fun HepKapaliOzeti(baslik: String) {
    Column(Modifier.fillMaxWidth().padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = baslik,
            style = MaterialTheme.typography.headlineLarge,
            color = MaterialTheme.colorScheme.primary,
            textAlign = TextAlign.Center,
        )
        Aciklama(
            stringResource(R.string.unlimited_detail, HEP_KAPALI_GUNLUK_SAAT),
            Modifier.padding(top = 8.dp),
            TextAlign.Center,
        )
    }
}

@Composable
private fun SureSecimi(odak: Odak, an: LocalDateTime, dilim: Int, sec: (Int) -> Unit) {
    val sure = dilim * DILIM_DK
    val molalar = odak.ritim.bolumler(sure.toLong()).count { it.mola }
    val bitis = saatYaz(an.plusMinutes(sure.toLong()))
    val surgu = stringResource(R.string.duration_question)

    Column(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = sureYaz(sure),
            style = MaterialTheme.typography.displayMedium,
            color = MaterialTheme.colorScheme.primary,
        )
        Aciklama(
            if (molalar == 0) {
                stringResource(R.string.duration_summary_none, bitis)
            } else {
                pluralStringResource(R.plurals.duration_summary, molalar, bitis, molalar)
            }
        )
        Slider(
            value = dilim.toFloat(),
            onValueChange = { sec(it.roundToInt()) },
            modifier = Modifier.semantics { contentDescription = surgu },
            valueRange = 1f..EN_COK_DILIM.toFloat(),
            steps = EN_COK_DILIM - 2,
            colors = SliderDefaults.colors(
                activeTickColor = Color.Transparent,
                inactiveTickColor = Color.Transparent,
            ),
        )
    }
}

@Composable
private fun Odakta(
    odak: Odak,
    an: LocalDateTime,
    bitis: LocalDateTime?,
    molayaCik: () -> Unit,
    uzat: () -> Unit,
    suresizYap: () -> Unit,
    eklenenSaat: Int?,
    uzatmayiGeriAl: () -> Unit,
    bitir: () -> Unit,
) {
    val hepKapali = odak.hepKapali(an)
    val acilBitis = odak.acilBitis?.takeIf { an < it }
    val molaZamani = odak.molaZamani(an)
    val molaHazir = molaZamani != null && an >= molaZamani
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        if (bitis != null) GeriSayim(an, bitis) else if (hepKapali != null) GecenSure(hepKapali.baslangic, an)
        // Aynı anda tek bir bilgi: en acili hangisiyse o.
        Aciklama(
            when {
                acilBitis != null -> stringResource(R.string.apps_open_until, saatYaz(acilBitis))
                hepKapali?.bitis != null -> stringResource(R.string.until_date, tarihYaz(hepKapali.bitis.toLocalDate()))
                hepKapali != null -> stringResource(R.string.until_stop)
                molaHazir -> stringResource(R.string.break_ready)
                molaZamani != null && (bitis == null || molaZamani < bitis) ->
                    stringResource(R.string.break_at, saatYaz(molaZamani))
                else -> stringResource(R.string.home_focus)
            },
            hizalama = TextAlign.Center,
        )
    }
    if (molaHazir) AnaDugme(stringResource(R.string.take_break, odak.ritim.mola), tikla = molayaCik)
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            if (hepKapali == null) {
                OutlinedButton(onClick = uzat, modifier = Modifier.weight(1f)) {
                    Text(stringResource(R.string.focus_extend))
                }
            }
            OutlinedButton(onClick = bitir, modifier = Modifier.weight(1f)) {
                Text(stringResource(R.string.focus_stop))
            }
        }
        // Yeri hep ayrılır; çıkınca düğmeler parmağın altından kaymasın.
        Box(Modifier.height(48.dp), contentAlignment = Alignment.Center) {
            when {
                eklenenSaat == null -> if (hepKapali == null) {
                    TextButton(onClick = suresizYap) { Text(stringResource(R.string.make_unlimited)) }
                }
                eklenenSaat > 0 -> TextButton(onClick = uzatmayiGeriAl) {
                    Text(stringResource(R.string.extend_undo, eklenenSaat))
                }
                else -> TextButton(onClick = uzatmayiGeriAl) { Text(stringResource(R.string.undo)) }
            }
        }
    }
}

@Composable
private fun Mola(odak: Odak, an: LocalDateTime, molayiBitir: () -> Unit) {
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        odak.molaBitis?.let { GeriSayim(an, it, MaterialTheme.colorScheme.tertiary) }
        Aciklama(stringResource(R.string.home_break), hizalama = TextAlign.Center)
    }
    AnaDugme(stringResource(R.string.end_break), tikla = molayiBitir)
}

@Composable
private fun GeriSayim(
    an: LocalDateTime,
    bitis: LocalDateTime,
    renk: Color = MaterialTheme.colorScheme.primary,
) {
    BuyukSure(Duration.between(an, bitis).seconds, kalanGun(an, bitis), renk)
}

/** Sonu olmayan Focus'ta geri sayım yerine ne kadar dayanıldığı görünür. */
@Composable
private fun GecenSure(baslangic: LocalDateTime, an: LocalDateTime) =
    BuyukSure(
        saniye = Duration.between(baslangic, an).seconds,
        gun = Duration.between(baslangic, an).toDays().toInt().takeIf { it > 0 },
        renk = MaterialTheme.colorScheme.primary,
    )

/** [gun] verilirse saat yerine gün sayısı yazılır. */
@Composable
private fun BuyukSure(saniye: Long, gun: Int?, renk: Color) {
    val sn = saniye.coerceAtLeast(0)
    Text(
        text = if (gun != null) {
            pluralStringResource(R.plurals.days_count, gun, gun)
        } else {
            "%d:%02d:%02d".format(sn / 3600, sn / 60 % 60, sn % 60)
        },
        style = MaterialTheme.typography.displayLarge,
        color = renk,
    )
}

/** Bugünün üç sayısı ve haftanın serisi; dokununca haftalık karne açılır. */
@Composable
private fun Bugun(donus: Int, focusDakika: Int, seri: Int, hafta: List<SeriGunu>, karneyiAc: () -> Unit) {
    Card(onClick = karneyiAc, modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.padding(start = 20.dp, top = 14.dp, end = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = stringResource(R.string.today),
                modifier = Modifier.weight(1f),
                style = MaterialTheme.typography.titleMedium,
            )
            Icon(
                painter = painterResource(R.drawable.ic_ileri),
                contentDescription = stringResource(R.string.report_title),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Row(Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
            Sayi(kisaSureYaz(focusDakika), stringResource(R.string.legend_focus))
            Sayi(pluralStringResource(R.plurals.times, donus, donus), stringResource(R.string.stat_returns))
            Sayi(pluralStringResource(R.plurals.days_count, seri, seri), stringResource(R.string.stat_streak))
        }
        HaftaSeridi(hafta, Modifier.padding(start = 16.dp, end = 16.dp, bottom = 14.dp))
    }
}

/** Dar sütunda alt satıra düşmesin diye saat kısaltılır: "1 sa 41 dk". */
@Composable
private fun kisaSureYaz(dakika: Int): String = when {
    dakika < 60 -> stringResource(R.string.duration_minutes, dakika)
    dakika % 60 == 0 -> stringResource(R.string.duration_hours_short, dakika / 60)
    else -> stringResource(R.string.duration_both_short, dakika / 60, dakika % 60)
}

/** Rakamlar büyük, birimler küçük; hep tek satır. */
@Composable
private fun RowScope.Sayi(deger: String, ad: String) {
    val birim = MaterialTheme.typography.bodyMedium.toSpanStyle()
    Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = buildAnnotatedString {
                for (harf in deger) if (harf.isDigit()) append(harf) else withStyle(birim) { append(harf) }
            },
            style = MaterialTheme.typography.titleLarge,
            maxLines = 1,
            softWrap = false,
        )
        Text(
            text = ad,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
        )
    }
}

@Composable
private fun HedefDaveti(ac: () -> Unit, sorma: () -> Unit) {
    Kart {
        Text(stringResource(R.string.goal_question), style = MaterialTheme.typography.titleLarge)
        Aciklama(stringResource(R.string.goal_invite))
        OutlinedButton(onClick = ac, modifier = Modifier.fillMaxWidth()) {
            Text(stringResource(R.string.goal_write))
        }
        TextButton(onClick = sorma, modifier = Modifier.fillMaxWidth()) {
            Text(stringResource(R.string.goal_not_now))
        }
    }
}

@Composable
private fun MotivasyonDaveti(ac: () -> Unit) {
    Kart {
        Text(stringResource(R.string.motivation_first), style = MaterialTheme.typography.titleLarge)
        Aciklama(stringResource(R.string.motivation_first_detail))
        OutlinedButton(onClick = ac, modifier = Modifier.fillMaxWidth()) {
            Text(stringResource(R.string.motivation_add))
        }
    }
}

/** Telefon yeniden başlayınca Refire'ın da başlaması için gereken izni ister. */
@Composable
private fun AcilisKarti(uyari: AcilisUyarisi, kapat: () -> Unit) {
    val context = LocalContext.current
    val kacti = uyari == AcilisUyarisi.KACTI
    Kart {
        Text(
            text = stringResource(if (kacti) R.string.autostart_missed_title else R.string.autostart_title),
            style = MaterialTheme.typography.titleLarge,
        )
        Aciklama(stringResource(if (kacti) R.string.autostart_missed_detail else R.string.autostart_detail))
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            OutlinedButton(onClick = { otomatikBaslatmayiAc(context) }, modifier = Modifier.weight(1f)) {
                Text(stringResource(R.string.autostart_open))
            }
            TextButton(onClick = kapat, modifier = Modifier.weight(1f)) {
                Text(stringResource(R.string.autostart_done))
            }
        }
    }
}

/** Yalnızca telefon engel ekranını gerçekten durdurduğunda görünür. */
@Composable
private fun EngelUyarisi() {
    val context = LocalContext.current
    Kart {
        Text(stringResource(R.string.blocked_title), style = MaterialTheme.typography.titleLarge)
        Aciklama(stringResource(R.string.blocked_detail))
        OutlinedButton(onClick = { ekIzinleriAc(context) }, modifier = Modifier.fillMaxWidth()) {
            Text(stringResource(R.string.permission_grant))
        }
    }
}
