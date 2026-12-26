package com.refire.app

import android.graphics.Bitmap
import android.media.MediaPlayer
import android.net.Uri
import android.util.Log
import android.widget.VideoView
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleStartEffect
import androidx.lifecycle.compose.LocalLifecycleOwner
import java.io.File
import java.time.LocalDate
import java.io.IOException
import kotlinx.coroutines.delay

/** Sıradaki videoyu, resmi veya ses kaydını gösterir; kullanıcı hiç eklemediyse ateş yanar. */
@Composable
fun MotivasyonIcerigi(dosya: File?, modifier: Modifier = Modifier) {
    Box(modifier, contentAlignment = Alignment.Center) {
        when {
            dosya == null -> Ates(ATES_HARLI)
            dosya.resimMi -> Resim(dosya)
            dosya.sesMi -> Ses(dosya)
            dosya.basariMi -> Column(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Video(dosya, Modifier.weight(1f).fillMaxWidth())
                Text(stringResource(R.string.success_playing), style = MaterialTheme.typography.titleMedium)
            }
            else -> Video(dosya, Modifier.fillMaxSize())
        }
    }
}

@Composable
private fun Resim(dosya: File) {
    val context = LocalContext.current
    val resim by produceState<Bitmap?>(null, dosya) { value = Motivasyonlar(context).resim(dosya) }
    resim?.let {
        Image(it.asImageBitmap(), stringResource(R.string.motivation_image), Modifier.fillMaxSize())
    }
}

/** Kullanıcının kendi sesi başa sararak çalar; ekranda ateş yanar. Uygulamadan çıkınca susar. */
@Composable
private fun Ses(dosya: File) {
    val oynatici = remember(dosya) {
        try {
            MediaPlayer().apply {
                setDataSource(dosya.path)
                isLooping = true
                prepare()
            }
        } catch (hata: IOException) {
            Log.w("Refire", "ses calinamadi: ${dosya.name}", hata)
            null
        }
    }
    DisposableEffect(oynatici) { onDispose { oynatici?.release() } }
    LifecycleStartEffect(oynatici) {
        oynatici?.start()
        onStopOrDispose { if (oynatici != null && oynatici.isPlaying) oynatici.pause() }
    }
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Ates(ATES_HARLI)
        Text(stringResource(R.string.voice_playing), style = MaterialTheme.typography.titleLarge)
    }
}

/** Videoyu başa sararak oynatır; ileri sarma veya durdurma düğmesi bilerek yok. */
@Composable
private fun Video(dosya: File, modifier: Modifier) {
    AndroidView(
        factory = { context ->
            VideoView(context).apply {
                val bas = Motivasyonlar(context).basi(dosya)
                setOnPreparedListener { oynatici ->
                    if (bas > 0) {
                        // Atlama bitmeden oynatılırsa ilk saniyeler yutuluyor.
                        oynatici.setOnSeekCompleteListener { start() }
                        oynatici.seekTo(bas, MediaPlayer.SEEK_CLOSEST)
                    } else {
                        oynatici.isLooping = true
                        start()
                    }
                }
                // Başı kesilen video, başa değil seçilen ana sarar.
                setOnCompletionListener { it.seekTo(bas, MediaPlayer.SEEK_CLOSEST) }
                // Video açılmazsa sistemin hata penceresi çıkmasın; sayaç zaten işliyor.
                setOnErrorListener { _, _, _ -> true }
                setVideoURI(Uri.fromFile(dosya))
            }
        },
        // VideoView bu alanın içinde videonun oranını korur.
        modifier = modifier,
        onRelease = { it.stopPlayback() },
    )
}

/**
 * Dikeyde içerik üstte, düğmeler altta; yatayda içerik solda, düğmeler sağda durur.
 * Yatay videolar telefon yan çevrilince ekranı doldursun diye.
 */
@Composable
fun MotivasyonDuzeni(dosya: File?, modifier: Modifier = Modifier, dugmeler: @Composable ColumnScope.() -> Unit) {
    BoxWithConstraints(modifier.fillMaxSize()) {
        if (maxWidth > maxHeight) {
            Row(horizontalArrangement = Arrangement.spacedBy(20.dp)) {
                MotivasyonIcerigi(dosya, Modifier.weight(1.4f).fillMaxHeight())
                Column(
                    modifier = Modifier.weight(1f).fillMaxHeight().verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    content = dugmeler,
                )
            }
        } else {
            Column(
                verticalArrangement = Arrangement.spacedBy(12.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                MotivasyonIcerigi(dosya, Modifier.weight(1f).fillMaxWidth())
                dugmeler()
            }
        }
    }
}

/** Vazgeçebilmek için kalan saniye. Ekrandan ayrılınca süre baştan başlar. */
@Composable
fun kalanBekleme(dosya: File?): Int {
    val context = LocalContext.current
    val yasamDongusu = LocalLifecycleOwner.current.lifecycle
    val ayarlar = remember { Ayarlar(context) }
    val enAzSn = remember { (ayarlar.beklemeDk ?: BEKLEME_SECENEKLERI.first()) * 60 }
    val giris = remember { ayarlar.gun(LocalDate.now()).giris }
    var kalan by remember { mutableIntStateOf(beklemeSuresi(null, enAzSn, giris)) }
    LaunchedEffect(dosya) {
        val toplam = beklemeSuresi(dosya?.let { Motivasyonlar(context).sure(it) }, enAzSn, giris)
        kalan = toplam
        while (kalan > 0) {
            delay(1_000)
            kalan = if (yasamDongusu.currentState.isAtLeast(Lifecycle.State.RESUMED)) kalan - 1 else toplam
        }
    }
    return kalan
}
