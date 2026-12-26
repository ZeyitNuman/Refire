package com.refire.app

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.MediaStore
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import java.io.File

/** Başarı videosunun en uzun süresi, saniye. Her kaçışta izleneceği için kısa tutulur. */
private const val EN_UZUN_BASARI_SN = 30

/** Telefonun kendi kamerasını açar; bu yüzden Refire kamera izni istemez. */
private class BasariCek : ActivityResultContracts.CaptureVideo() {
    override fun createIntent(context: Context, input: Uri): Intent =
        super.createIntent(context, input)
            .putExtra(MediaStore.EXTRA_DURATION_LIMIT, EN_UZUN_BASARI_SN)
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION)
            .apply { clipData = ClipData.newRawUri(null, input) }
}

/** Focus bitince uygulamada bir kez görünen sonuç. */
@Composable
fun SeansSonuEkrani(
    seans: Seans,
    toplamFocusSn: Int,
    sozlerAcik: Boolean,
    motivasyonlar: MotivasyonListesi,
    kapat: () -> Unit,
) {
    BackHandler(onBack = kapat)
    val yeniSeviye = seviye(toplamFocusSn).takeIf { it != seviye(toplamFocusSn - seans.kayit.focusSn) }

    Scaffold(
        bottomBar = {
            AnaDugme(
                metin = stringResource(R.string.session_close),
                modifier = Modifier.navigationBarsPadding().padding(horizontal = 20.dp, vertical = 12.dp),
                tikla = kapat,
            )
        },
    ) { bosluk ->
        Column(
            modifier = Modifier
                .padding(bosluk)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Ates(if (seans.erken) ATES_MOLA else ATES_HARLI)
            Text(
                text = stringResource(if (seans.erken) R.string.session_early else R.string.session_done),
                style = MaterialTheme.typography.headlineMedium,
            )
            Text(
                text = sureYaz(seans.kayit.focusSn / 60),
                style = MaterialTheme.typography.displayMedium,
                color = MaterialTheme.colorScheme.primary,
            )
            Text(
                text = denemeYaz(seans.kayit),
                style = MaterialTheme.typography.titleLarge,
                textAlign = TextAlign.Center,
            )
            // Bitiş anı söz seçer: ekran yenilense de aynı söz kalır.
            if (sozlerAcik && !seans.erken) UnluSozYazisi(R.array.quotes_done, seans.bitis.minute)
            Kart {
                SeviyeCubugu(toplamFocusSn, yeni = yeniSeviye != null)
            }
            if (!seans.erken) BasariVideosu(motivasyonlar)
        }
    }
}

@Composable
private fun BasariVideosu(motivasyonlar: MotivasyonListesi) {
    val context = LocalContext.current
    val dosya = remember { File(context.cacheDir, "cekim/basari.mp4") }
    var eklendi by rememberSaveable { mutableStateOf(false) }
    var hata by rememberSaveable { mutableStateOf(false) }
    val kamera = rememberLauncherForActivityResult(remember { BasariCek() }) { cekildi ->
        if (cekildi && dosya.length() > 0) {
            motivasyonlar.basariEkle(dosya) { oldu ->
                eklendi = oldu
                hata = !oldu
            }
        } else {
            dosya.delete()
        }
    }

    Kart {
        Text(stringResource(R.string.success_title), style = MaterialTheme.typography.titleLarge)
        if (eklendi) {
            Aciklama(stringResource(R.string.success_added))
        } else {
            Aciklama(stringResource(R.string.success_explain, EN_UZUN_BASARI_SN))
            OutlinedButton(
                onClick = {
                    hata = false
                    dosya.parentFile?.mkdirs()
                    try {
                        kamera.launch(FileProvider.getUriForFile(context, "${context.packageName}.dosya", dosya))
                    } catch (_: ActivityNotFoundException) {
                        hata = true
                    }
                },
                modifier = Modifier.fillMaxWidth(),
            ) { Text(stringResource(R.string.success_record)) }
        }
        if (hata) Text(stringResource(R.string.success_failed), color = MaterialTheme.colorScheme.error)
    }
}
