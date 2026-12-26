package com.refire.app

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.media.MediaPlayer
import android.media.MediaRecorder
import android.os.Build
import android.util.Log
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import java.io.File
import java.io.IOException
import kotlinx.coroutines.delay

/** Bir ses kaydının en uzun süresi, saniye. Bekleme de en fazla bu kadar uzar. */
private const val EN_UZUN_KAYIT_SN = 180

private enum class KayitDurumu { HAZIR, KAYDEDIYOR, BITTI }

/** Mikrofonu açıp kapatan küçük yardımcı. Kayıt önce geçici bir dosyaya yazılır. */
private class SesKaydedici(private val context: Context) {
    val dosya = File(context.cacheDir, "ses_kaydi.m4a")
    private var kaydedici: MediaRecorder? = null

    fun basla(): Boolean {
        dosya.delete()
        val yeni = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            MediaRecorder(context)
        } else {
            @Suppress("DEPRECATION")
            MediaRecorder()
        }
        return try {
            yeni.setAudioSource(MediaRecorder.AudioSource.MIC)
            yeni.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
            yeni.setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
            yeni.setAudioEncodingBitRate(96_000)
            yeni.setAudioSamplingRate(44_100)
            yeni.setOutputFile(dosya.path)
            yeni.prepare()
            yeni.start()
            kaydedici = yeni
            true
        } catch (hata: IOException) {
            Log.w("Refire", "kayit baslamadi", hata)
            yeni.release()
            false
        } catch (hata: RuntimeException) {
            // Mikrofonu başka bir uygulama kullanıyorsa buraya düşer.
            Log.w("Refire", "kayit baslamadi", hata)
            yeni.release()
            false
        }
    }

    /** Çok kısa kayıtta Android hata fırlatır; o zaman dosya silinir ve false döner. */
    fun bitir(): Boolean {
        val eski = kaydedici ?: return false
        kaydedici = null
        return try {
            eski.stop()
            true
        } catch (hata: RuntimeException) {
            Log.w("Refire", "kayit cok kisa", hata)
            dosya.delete()
            false
        } finally {
            eski.release()
        }
    }

    fun iptal() {
        bitir()
        dosya.delete()
    }
}

/** Kullanıcı kendi sesini kaydeder, dinler ve motivasyon listesine ekler. */
@Composable
fun SesKaydiEkrani(motivasyonlar: MotivasyonListesi, geri: () -> Unit, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val kaydedici = remember { SesKaydedici(context.applicationContext) }
    var durum by remember { mutableStateOf(KayitDurumu.HAZIR) }
    var saniye by remember { mutableIntStateOf(0) }
    var izinYok by remember { mutableStateOf(false) }
    var hata by remember { mutableStateOf(false) }
    var eklendi by remember { mutableStateOf(false) }

    fun basla() {
        hata = false
        if (kaydedici.basla()) {
            saniye = 0
            durum = KayitDurumu.KAYDEDIYOR
        } else {
            hata = true
        }
    }

    fun bitir() {
        if (kaydedici.bitir()) {
            durum = KayitDurumu.BITTI
        } else {
            hata = true
            durum = KayitDurumu.HAZIR
        }
    }

    val izinIste = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { verildi ->
        izinYok = !verildi
        if (verildi) basla()
    }

    LaunchedEffect(durum) {
        while (durum == KayitDurumu.KAYDEDIYOR) {
            delay(1_000)
            saniye++
            if (saniye >= EN_UZUN_KAYIT_SN) bitir()
        }
    }
    // Uygulamadan çıkılırsa kayıt orada biter; mikrofon arka planda açık kalmaz.
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) {
        if (durum == KayitDurumu.KAYDEDIYOR) bitir()
    }
    // Sayfadan çıkılırsa mikrofon kapansın, eklenmeyen kayıt silinsin.
    DisposableEffect(Unit) { onDispose { if (!eklendi) kaydedici.iptal() } }

    Sayfa(
        baslik = stringResource(R.string.voice_title),
        modifier = modifier,
        aciklama = stringResource(R.string.voice_explain),
        geri = geri,
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            if (durum != KayitDurumu.BITTI) {
                val kaydediyor = durum == KayitDurumu.KAYDEDIYOR
                val etiket = stringResource(if (kaydediyor) R.string.voice_end else R.string.voice_record)
                KayitDugmesi(kaydediyor, Modifier.semantics { contentDescription = etiket }) {
                    when {
                        kaydediyor -> bitir()
                        izinVarMi(context) -> basla()
                        else -> izinIste.launch(Manifest.permission.RECORD_AUDIO)
                    }
                }
                Text(
                    text = "%d:%02d".format(saniye / 60, saniye % 60),
                    style = MaterialTheme.typography.displayMedium,
                    color = if (kaydediyor) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Aciklama(stringResource(if (kaydediyor) R.string.voice_stop else R.string.voice_start))
                Aciklama(stringResource(R.string.voice_limit, EN_UZUN_KAYIT_SN / 60))
            } else {
                Text(stringResource(R.string.voice_ready), style = MaterialTheme.typography.headlineSmall)
                Text(
                    text = "%d:%02d".format(saniye / 60, saniye % 60),
                    style = MaterialTheme.typography.displayMedium,
                    color = MaterialTheme.colorScheme.primary,
                )
                Dinle(kaydedici.dosya)
            }
        }
        if (izinYok) Text(stringResource(R.string.voice_no_permission), color = MaterialTheme.colorScheme.error)
        if (hata) Text(stringResource(R.string.voice_failed), color = MaterialTheme.colorScheme.error)
        if (durum == KayitDurumu.BITTI) {
            AnaDugme(stringResource(R.string.voice_save), etkin = !eklendi) {
                eklendi = true
                motivasyonlar.sesEkle(kaydedici.dosya, sonra = geri)
            }
            TextButton(onClick = { durum = KayitDurumu.HAZIR; saniye = 0 }, modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.voice_again))
            }
        }
    }
}

private fun izinVarMi(context: Context): Boolean =
    ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED

/** Kayıtta kırmızı kare, beklerken yuvarlak: telefonların ses kaydedicilerindeki alışıldık düğme. */
@Composable
private fun KayitDugmesi(kaydediyor: Boolean, modifier: Modifier, tikla: () -> Unit) {
    Surface(
        onClick = tikla,
        modifier = modifier.size(120.dp),
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surfaceContainerHighest,
    ) {
        Box(contentAlignment = Alignment.Center) {
            Box(
                Modifier
                    .size(if (kaydediyor) 44.dp else 72.dp)
                    .background(
                        MaterialTheme.colorScheme.primary,
                        if (kaydediyor) RoundedCornerShape(10.dp) else CircleShape,
                    )
            )
        }
    }
}

/** Kaydı listeye eklemeden önce dinletir. */
@Composable
private fun Dinle(dosya: File) {
    var caliyor by remember { mutableStateOf(false) }
    val oynatici = remember(dosya) {
        try {
            MediaPlayer().apply {
                setDataSource(dosya.path)
                prepare()
                setOnCompletionListener { caliyor = false }
            }
        } catch (hata: IOException) {
            Log.w("Refire", "kayit calinamadi", hata)
            null
        }
    }
    DisposableEffect(oynatici) { onDispose { oynatici?.release() } }
    if (oynatici == null) return
    OutlinedButton(
        onClick = {
            if (caliyor) oynatici.pause() else oynatici.start()
            caliyor = !caliyor
        },
        modifier = Modifier.fillMaxWidth(),
    ) {
        Text(stringResource(if (caliyor) R.string.voice_pause else R.string.voice_listen))
    }
}
