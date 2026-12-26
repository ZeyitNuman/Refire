package com.refire.app

import android.content.Intent
import android.os.Bundle
import android.os.PowerManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import java.io.File
import java.time.Duration
import java.time.LocalDateTime
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/** Engellenen uygulamanın üstüne açılan ekran. */
class EngelActivity : ComponentActivity() {
    private val ayarlar by lazy { Ayarlar(this) }
    private var sonuclandi = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        koyuTamEkran()
        val motivasyon = Motivasyonlar(this, ayarlar).siradakiniGoster()
        val sozSirasi = if (ayarlar.sozlerAcik) ayarlar.sozSirasiniIlerlet() else null
        setContent {
            RefireTema {
                // Geri tuşu engellenen uygulamaya değil, ana ekrana götürsün.
                BackHandler { iseDon() }
                EngelEkrani(
                    odak = ayarlar.odak,
                    motivasyon = motivasyon,
                    hedef = ayarlar.hedef,
                    sozSirasi = sozSirasi,
                    iseDon = ::iseDon,
                    molayaCik = {
                        ayarlar.molayaCik()
                        uygulamayaGec()
                    },
                    yineDeGir = {
                        ayarlar.acilGir()
                        uygulamayaGec()
                    },
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
    }

    override fun onResume() {
        super.onResume()
        _acik.value = true
        ayarlar.engelDurduruldu = false
    }

    override fun onPause() {
        _acik.value = false
        super.onPause()
    }

    override fun onStop() {
        super.onStop()
        // Ana ekran hareketiyle çıkan da dayanmıştır. Ekranın kapanması ise bir karar değil.
        if (!sonuclandi && getSystemService(PowerManager::class.java).isInteractive) dayandi()
        // Son uygulamalar listesinde de iz bırakmasın.
        finishAndRemoveTask()
    }

    private fun dayandi() {
        sonuclandi = true
        if (ayarlar.odak.engelliMi(LocalDateTime.now())) ayarlar.dayandi()
    }

    private fun iseDon() {
        dayandi()
        startActivity(
            Intent(Intent.ACTION_MAIN)
                .addCategory(Intent.CATEGORY_HOME)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        )
        // onStop gecikebiliyor; uygulama hemen yeniden açılırsa eski ekran değil sıradaki gelsin.
        finishAndRemoveTask()
    }

    private fun uygulamayaGec() {
        sonuclandi = true
        intent.getStringExtra(EK_PAKET)
            ?.let { packageManager.getLaunchIntentForPackage(it) }
            ?.let { startActivity(it) }
        finishAndRemoveTask()
    }

    companion object {
        const val EK_PAKET = "paket"
        private val _acik = MutableStateFlow(false)
        val acik: StateFlow<Boolean> = _acik
    }
}

@Composable
private fun EngelEkrani(
    odak: Odak,
    motivasyon: File?,
    hedef: Hedef?,
    sozSirasi: Int?,
    iseDon: () -> Unit,
    molayaCik: () -> Unit,
    yineDeGir: () -> Unit,
) {
    var an by remember { mutableStateOf(LocalDateTime.now()) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(1_000)
            an = LocalDateTime.now()
        }
    }
    val kalan = kalanBekleme(motivasyon)
    val molaYeniBitti = remember {
        odak.molaBitis?.let { Duration.between(it, an).toMinutes() == 0L } ?: false
    }
    val molaZamani = remember(odak) { odak.molaZamani(an) }

    Scaffold { bosluk ->
        MotivasyonDuzeni(motivasyon, Modifier.padding(bosluk).imePadding().padding(20.dp)) {
            if (hedef != null) {
                Text(
                    text = hedefYaz(hedef, an.toLocalDate()),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.primary,
                    textAlign = TextAlign.Center,
                )
            }
            if (sozSirasi != null && !molaYeniBitti) {
                UnluSozYazisi(R.array.quotes_block, sozSirasi)
            } else Text(
                text = stringResource(if (molaYeniBitti) R.string.break_over else R.string.block_message),
                style = if (hedef == null) MaterialTheme.typography.headlineSmall else MaterialTheme.typography.bodyLarge,
                textAlign = TextAlign.Center,
            )
            AnaDugme(stringResource(R.string.back_to_work), tikla = iseDon)

            if (molaZamani != null && an >= molaZamani) {
                OutlinedButton(onClick = molayaCik, modifier = Modifier.fillMaxWidth()) {
                    Text(stringResource(R.string.take_break, odak.ritim.mola))
                }
            } else {
                if (molaZamani != null) {
                    Aciklama(stringResource(R.string.break_at, saatYaz(molaZamani)))
                }
                VazgecmeDugmesi(
                    kalan = kalan,
                    beklemeMetni = stringResource(R.string.enter_wait, kalan / 60, kalan % 60),
                    metin = stringResource(R.string.enter_anyway, ACIL_GIRIS_DK),
                    onayla = yineDeGir,
                )
            }
        }
    }
}
