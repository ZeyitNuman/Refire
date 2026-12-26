package com.refire.app

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private const val EN_UZUN_SIFRE = 12

/** Arkadaş kilidini açıp kapatan sayfa. [kayit] kilit kapalıyken null'dır. */
@Composable
fun ArkadasKilidiEkrani(
    kayit: String?,
    ac: (String) -> Unit,
    kapat: () -> Unit,
    geri: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Sayfa(
        baslik = stringResource(R.string.friend_title),
        modifier = modifier,
        aciklama = stringResource(R.string.friend_explain),
        geri = geri,
    ) {
        if (kayit == null) {
            SifreBelirle(ac)
        } else {
            Kart {
                Text(stringResource(R.string.friend_on), style = MaterialTheme.typography.titleLarge)
                Aciklama(stringResource(R.string.friend_on_detail))
                SifreSor(kayit, stringResource(R.string.friend_turn_off), gecti = kapat)
            }
        }
        Aciklama(stringResource(R.string.friend_forgot))
    }
}

@Composable
private fun SifreBelirle(ac: (String) -> Unit) {
    val kapsam = rememberCoroutineScope()
    var sifre by remember { mutableStateOf("") }
    var tekrar by remember { mutableStateOf("") }
    var kaydediliyor by remember { mutableStateOf(false) }
    val uyusmuyor = tekrar.isNotEmpty() && tekrar != sifre

    Kart {
        Text(stringResource(R.string.friend_how), style = MaterialTheme.typography.titleMedium)
        SifreAlani(sifre, stringResource(R.string.friend_code, EN_KISA_SIFRE)) { sifre = it }
        SifreAlani(tekrar, stringResource(R.string.friend_code_again), hata = uyusmuyor) { tekrar = it }
        if (uyusmuyor) Text(stringResource(R.string.friend_mismatch), color = MaterialTheme.colorScheme.error)
        AnaDugme(
            metin = stringResource(R.string.friend_turn_on),
            etkin = gecerliSifreMi(sifre) && sifre == tekrar && !kaydediliyor,
        ) {
            kaydediliyor = true
            kapsam.launch { ac(withContext(Dispatchers.Default) { sifreKaydi(sifre) }) }
        }
    }
}

/**
 * Arkadaşın şifresini sorar. Her yanlış denemede bir sonrakine kadar biraz daha beklenir,
 * böylece şifreyi tahminle bulmak çok uzun sürer.
 */
@Composable
fun SifreSor(kayit: String, dugme: String, gecti: () -> Unit) {
    val kapsam = rememberCoroutineScope()
    var sifre by remember { mutableStateOf("") }
    var yanlis by remember { mutableIntStateOf(0) }
    var bekle by remember { mutableIntStateOf(0) }
    var bakiliyor by remember { mutableStateOf(false) }
    LaunchedEffect(yanlis) {
        bekle = yanlis * YANLIS_SIFRE_BEKLEME_SN
        while (bekle > 0) {
            delay(1_000)
            bekle--
        }
    }

    SifreAlani(sifre, stringResource(R.string.friend_ask), hata = yanlis > 0) { sifre = it }
    if (yanlis > 0) Text(stringResource(R.string.friend_wrong), color = MaterialTheme.colorScheme.error)
    TextButton(
        onClick = {
            bakiliyor = true
            kapsam.launch {
                val dogru = withContext(Dispatchers.Default) { sifreDogruMu(kayit, sifre) }
                bakiliyor = false
                if (dogru) {
                    gecti()
                } else {
                    yanlis++
                    sifre = ""
                }
            }
        },
        enabled = !bakiliyor && bekle == 0 && sifre.length >= EN_KISA_SIFRE,
    ) {
        Text(if (bekle > 0) stringResource(R.string.friend_retry, bekle) else dugme)
    }
}

@Composable
private fun SifreAlani(deger: String, etiket: String, hata: Boolean = false, degistir: (String) -> Unit) {
    OutlinedTextField(
        value = deger,
        onValueChange = { degistir(it.filter(Char::isDigit).take(EN_UZUN_SIFRE)) },
        modifier = Modifier.fillMaxWidth(),
        label = { Text(etiket) },
        isError = hata,
        visualTransformation = PasswordVisualTransformation(),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
        singleLine = true,
    )
}

/**
 * Bekleme bitene kadar kapalı duran vazgeçme düğmesi. Arkadaş kilidi açıksa
 * düğmeye basınca önce arkadaşın şifresi sorulur.
 */
@Composable
fun VazgecmeDugmesi(kalan: Int, beklemeMetni: String, metin: String, onayla: () -> Unit) {
    val context = LocalContext.current
    val kayit = remember { Ayarlar(context).arkadasSifresi }
    var soruluyor by remember { mutableStateOf(false) }
    when {
        kalan > 0 -> TextButton(onClick = {}, enabled = false) { Text(beklemeMetni) }
        kayit == null -> TextButton(onClick = onayla) { Text(metin) }
        soruluyor -> SifreSor(kayit, stringResource(R.string.friend_confirm), gecti = onayla)
        else -> TextButton(onClick = { soruluyor = true }) { Text(metin) }
    }
}
