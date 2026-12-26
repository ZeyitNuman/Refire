package com.refire.app

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.time.temporal.ChronoUnit

private const val EN_UZUN_HEDEF = 40
private const val EN_UZUN_SOZ = 160

/** Kullanıcının uğruna çalıştığı şey. Tarihi olmayabilir. */
data class Hedef(val ad: String, val tarih: LocalDate? = null) {
    /** Tarih yoksa veya geçtiyse null. */
    fun kalanGun(bugun: LocalDate): Long? =
        tarih?.let { ChronoUnit.DAYS.between(bugun, it) }?.takeIf { it >= 0 }
}

@Composable
fun kalanGunYaz(gun: Long): String =
    if (gun == 0L) stringResource(R.string.goal_today) else pluralStringResource(R.plurals.goal_days_left, gun.toInt(), gun)

fun tarihYaz(tarih: LocalDate): String = tarih.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.LONG))

/** Tek satırda hedef ve kalan gün. */
@Composable
fun hedefYaz(hedef: Hedef, bugun: LocalDate): String {
    val kalan = hedef.kalanGun(bugun) ?: return hedef.ad
    return "${hedef.ad} · ${kalanGunYaz(kalan)}"
}

/** Hedef engel ekranında, söz ise yalnızca Focus yarıda bırakılırken görünür. */
@Composable
fun HedefEkrani(
    hedef: Hedef?,
    soz: String,
    kaydet: (Hedef?, String) -> Unit,
    geri: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var ad by rememberSaveable { mutableStateOf(hedef?.ad.orEmpty()) }
    var tarihMetni by rememberSaveable { mutableStateOf(hedef?.tarih?.toString()) }
    var yeniSoz by rememberSaveable { mutableStateOf(soz) }
    var takvimAcik by rememberSaveable { mutableStateOf(false) }
    val tarih = tarihMetni?.let(LocalDate::parse)

    Sayfa(stringResource(R.string.goal_title), modifier, stringResource(R.string.goal_explain), geri) {
        Kart {
            Text(stringResource(R.string.goal_question), style = MaterialTheme.typography.titleLarge)
            OutlinedTextField(
                value = ad,
                onValueChange = { ad = it.take(EN_UZUN_HEDEF) },
                modifier = Modifier.fillMaxWidth(),
                label = { Text(stringResource(R.string.goal_name)) },
                singleLine = true,
            )
            OutlinedButton(onClick = { takvimAcik = true }, modifier = Modifier.fillMaxWidth()) {
                Text(tarih?.let(::tarihYaz) ?: stringResource(R.string.goal_pick_date))
            }
            if (tarih != null) {
                TextButton(onClick = { tarihMetni = null }) { Text(stringResource(R.string.goal_no_date)) }
            }
        }
        Kart {
            Text(stringResource(R.string.promise_title), style = MaterialTheme.typography.titleLarge)
            Aciklama(stringResource(R.string.promise_explain))
            OutlinedTextField(
                value = yeniSoz,
                onValueChange = { yeniSoz = it.take(EN_UZUN_SOZ) },
                modifier = Modifier.fillMaxWidth(),
                label = { Text(stringResource(R.string.promise_label)) },
                minLines = 2,
            )
        }
        AnaDugme(stringResource(R.string.save)) {
            kaydet(ad.trim().takeIf { it.isNotEmpty() }?.let { Hedef(it, tarih) }, yeniSoz.trim())
            geri()
        }
    }
    if (takvimAcik) {
        Takvim(tarih, kapat = { takvimAcik = false }) { tarihMetni = it.toString() }
    }
}

/** Material takvimi günleri UTC milisaniye olarak verir; saat dilimi günü kaydırmasın diye hep UTC'de kalırız. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun Takvim(secili: LocalDate?, kapat: () -> Unit, sec: (LocalDate) -> Unit) {
    val bugun = LocalDate.now()
    val durum = rememberDatePickerState(
        initialSelectedDateMillis = secili?.atStartOfDay(ZoneOffset.UTC)?.toInstant()?.toEpochMilli(),
        yearRange = bugun.year..bugun.year + 10,
        selectableDates = object : SelectableDates {
            override fun isSelectableDate(utcTimeMillis: Long) = utcGun(utcTimeMillis) > bugun
        },
    )
    DatePickerDialog(
        onDismissRequest = kapat,
        confirmButton = {
            TextButton(
                onClick = {
                    durum.selectedDateMillis?.let { sec(utcGun(it)) }
                    kapat()
                },
                enabled = durum.selectedDateMillis != null,
            ) { Text(stringResource(R.string.goal_date_ok)) }
        },
        dismissButton = { TextButton(onClick = kapat) { Text(stringResource(R.string.back)) } },
    ) { DatePicker(durum) }
}

private fun utcGun(ms: Long): LocalDate = Instant.ofEpochMilli(ms).atZone(ZoneOffset.UTC).toLocalDate()
