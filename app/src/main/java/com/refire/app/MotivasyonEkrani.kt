package com.refire.app

import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.result.contract.ActivityResultContracts.PickVisualMedia.ImageAndVideo
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import java.io.File
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

private val SATIR_BOYU = 92.dp
private val SATIR_ARASI = 12.dp

/** Motivasyon listesinin ekran durumu. Kopyalama, kullanıcı başka sekmeye geçse de sürer. */
class MotivasyonListesi(private val kaynak: Motivasyonlar, private val kapsam: CoroutineScope) {
    var liste by mutableStateOf(kaynak.hepsi())
        private set
    var siradaki by mutableStateOf(kaynak.siradaki())
        private set
    var ekleniyor by mutableStateOf(false)
        private set
    var hataVar by mutableStateOf(false)
        private set

    /** Sonunda logo bulunan videolar ve önerilen kesim yerleri, dosya adıyla. */
    var logolular by mutableStateOf(emptyMap<String, Kirpma>())
        private set
    /** Kırpma ekranında açık olan video. */
    var kirpma by mutableStateOf<Kirpma?>(null)
        private set
    var kirpmaHatasi by mutableStateOf(false)
        private set
    /** Kesimden sonra süre ve kapak yeniden okunsun diye artar. */
    var surum by mutableIntStateOf(0)
        private set
    private var araniyor = false

    fun ekle(secilenler: List<Uri>) {
        if (secilenler.isEmpty()) return
        kapsam.launch {
            ekleniyor = true
            hataVar = secilenler.map { kaynak.ekle(it) }.any { eklendi -> !eklendi }
            ekleniyor = false
            yenile()
            logoAra()
        }
    }

    /** Kayıt listeye eklenince [sonra] çağrılır. */
    fun sesEkle(kayit: File, sonra: () -> Unit) {
        kapsam.launch {
            hataVar = !kaynak.sesEkle(kayit)
            yenile()
            sonra()
        }
    }

    fun basariEkle(cekim: File, sonra: (Boolean) -> Unit) {
        kapsam.launch {
            val oldu = kaynak.basariEkle(cekim)
            yenile()
            sonra(oldu)
        }
    }

    /** Sonunda logo olan videoları işaretler. Kesme ekranını yalnızca kullanıcı açar. */
    fun logolariAra() {
        kapsam.launch { logoAra() }
    }

    private suspend fun logoAra() {
        if (araniyor) return
        araniyor = true
        try {
            for (video in kaynak.bakilmayanlar()) {
                if (video.name in logolular) continue
                val oneri = kaynak.kirpmaOner(video)
                if (oneri != null && oneri.logoBulundu) logolular += (video.name to oneri) else kaynak.bakildi(video)
            }
        } finally {
            araniyor = false
        }
    }

    /** Logo aramak saniyeler sürer; işaretlenmemiş video beklemeden, tamamı seçili açılır. */
    fun kirpmayiAc(dosya: File) {
        kapsam.launch {
            if (kirpma == null) kirpma = logolular[dosya.name] ?: kaynak.kirpmaOner(dosya, logoAra = false)
        }
    }

    fun kes(basMs: Long, sonMs: Long) {
        val acik = kirpma ?: return
        kapsam.launch {
            kirpmaHatasi = false
            // Yalnızca baş değiştiyse dosyaya dokunmaya gerek yok.
            if (sonMs >= acik.sureMs || kaynak.kirp(acik.dosya, sonMs)) {
                kaynak.basiniSec(acik.dosya, basMs)
                kirpmayiKapat()
                surum++
            } else {
                kirpmaHatasi = true
            }
        }
    }

    /** Karar verildi: kesildi ya da böyle kalacak. Logo işareti de kalkar. */
    fun kirpmayiKapat() {
        kirpma?.let {
            kaynak.bakildi(it.dosya)
            logolular -= it.dosya.name
        }
        kirpma = null
        kirpmaHatasi = false
    }

    fun sil(dosya: File) {
        kaynak.sil(dosya)
        yenile()
    }

    fun tasi(dosya: File, yon: Int) {
        val eskiYer = liste.indexOf(dosya)
        val yeniYer = eskiYer + yon
        if (eskiYer < 0 || yeniYer !in liste.indices) return
        kaynak.diz(liste.toMutableList().apply { add(yeniYer, removeAt(eskiYer)) })
        yenile()
    }

    fun yenile() {
        liste = kaynak.hepsi()
        siradaki = kaynak.siradaki()
    }

    suspend fun kapak(dosya: File): Bitmap? = kaynak.kapak(dosya)

    suspend fun sure(dosya: File): Long? = kaynak.sure(dosya)
}

@Composable
fun MotivasyonEkrani(
    motivasyonlar: MotivasyonListesi,
    gevset: (() -> Unit) -> Unit,
    sesKaydet: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val secici = rememberLauncherForActivityResult(
        ActivityResultContracts.PickMultipleVisualMedia()
    ) { motivasyonlar.ekle(it) }
    val liste = motivasyonlar.liste
    // Engel ekranı sırayı ilerletmiş olabilir.
    LaunchedEffect(Unit) {
        motivasyonlar.yenile()
        motivasyonlar.logolariAra()
    }

    Sayfa(
        baslik = stringResource(R.string.motivation_title),
        modifier = modifier,
        aciklama = when (liste.size) {
            0 -> stringResource(R.string.motivation_empty)
            1 -> stringResource(R.string.motivation_detail_one, kacTane(liste))
            else -> stringResource(R.string.motivation_detail, kacTane(liste))
        },
    ) {
        if (liste.isNotEmpty()) {
            Column(verticalArrangement = Arrangement.spacedBy(SATIR_ARASI)) {
                for ((sira, dosya) in liste.withIndex()) {
                    key(dosya.name) {
                        MotivasyonSatiri(motivasyonlar, dosya, sira) {
                            // Yalnızca sonuncuyu silmek engeli hafifletir.
                            if (liste.size == 1) gevset { motivasyonlar.sil(dosya) } else motivasyonlar.sil(dosya)
                        }
                    }
                }
            }
        }
        if (motivasyonlar.hataVar) {
            Text(stringResource(R.string.motivation_error), color = MaterialTheme.colorScheme.error)
        }
        AnaDugme(
            metin = stringResource(
                if (motivasyonlar.ekleniyor) R.string.motivation_adding else R.string.motivation_add
            ),
            etkin = !motivasyonlar.ekleniyor,
        ) { secici.launch(PickVisualMediaRequest(ImageAndVideo)) }
        OutlinedButton(onClick = sesKaydet, modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp)) {
            Icon(painterResource(R.drawable.ic_mikrofon), contentDescription = null)
            Text(stringResource(R.string.voice_title), Modifier.padding(start = 8.dp))
        }
        // İpuçları isteyene açılır; her girişte okunacak bir şey değil.
        var ipucuAcik by rememberSaveable { mutableStateOf(false) }
        TextButton(onClick = { ipucuAcik = !ipucuAcik }, modifier = Modifier.fillMaxWidth()) {
            Text(stringResource(R.string.motivation_tip_title))
        }
        if (ipucuAcik) {
            Aciklama(stringResource(R.string.motivation_tip))
            Aciklama(stringResource(R.string.motivation_kept))
        }
    }
}

@Composable
private fun kacTane(liste: List<File>): String {
    val resim = liste.count { it.resimMi }
    val ses = liste.count { it.sesMi }
    val video = liste.size - resim - ses
    return listOfNotNull(
        video.takeIf { it > 0 }?.let { pluralStringResource(R.plurals.motivation_count_videos, it, it) },
        resim.takeIf { it > 0 }?.let { pluralStringResource(R.plurals.motivation_count_images, it, it) },
        ses.takeIf { it > 0 }?.let { pluralStringResource(R.plurals.motivation_count_voices, it, it) },
    ).joinToString(", ")
}

/** Basılı tutulunca kalkar, sürüklendikçe komşularıyla yer değiştirir. */
@Composable
private fun MotivasyonSatiri(motivasyonlar: MotivasyonListesi, dosya: File, sira: Int, sil: () -> Unit) {
    val titresim = LocalHapticFeedback.current
    val adim = with(LocalDensity.current) { (SATIR_BOYU + SATIR_ARASI).toPx() }
    var kayma by remember { mutableFloatStateOf(0f) }
    var tutuluyor by remember { mutableStateOf(false) }
    val kapak by produceState<Bitmap?>(null, dosya, motivasyonlar.surum) { value = motivasyonlar.kapak(dosya) }
    val sure by produceState<Long?>(null, dosya, motivasyonlar.surum) { value = motivasyonlar.sure(dosya) }
    val ad = stringResource(
        when {
            dosya.resimMi -> R.string.motivation_picture
            dosya.sesMi -> R.string.motivation_voice
            else -> R.string.motivation_video
        },
        sira + 1,
    )
    val yukari = stringResource(R.string.motivation_up)
    val asagi = stringResource(R.string.motivation_down)
    val kirp = stringResource(R.string.trim_title)
    val logolu = dosya.name in motivasyonlar.logolular

    Surface(
        modifier = Modifier
            .zIndex(if (tutuluyor) 1f else 0f)
            .graphicsLayer {
                translationY = kayma
                val buyume = if (tutuluyor) 1.03f else 1f
                scaleX = buyume
                scaleY = buyume
            }
            .fillMaxWidth()
            .height(SATIR_BOYU)
            .then(
                if (dosya.videoMu) Modifier.clickable(onClickLabel = kirp) { motivasyonlar.kirpmayiAc(dosya) } else Modifier
            )
            .semantics {
                customActions = listOf(
                    CustomAccessibilityAction(yukari) { motivasyonlar.tasi(dosya, -1); true },
                    CustomAccessibilityAction(asagi) { motivasyonlar.tasi(dosya, 1); true },
                )
            }
            .pointerInput(dosya) {
                detectDragGesturesAfterLongPress(
                    onDragStart = {
                        tutuluyor = true
                        titresim.performHapticFeedback(HapticFeedbackType.LongPress)
                    },
                    onDragEnd = { tutuluyor = false; kayma = 0f },
                    onDragCancel = { tutuluyor = false; kayma = 0f },
                ) { degisim, miktar ->
                    degisim.consume()
                    kayma += miktar.y
                    val yer = motivasyonlar.liste.indexOf(dosya)
                    if (kayma > adim / 2 && yer < motivasyonlar.liste.lastIndex) {
                        motivasyonlar.tasi(dosya, 1)
                        kayma -= adim
                    } else if (kayma < -adim / 2 && yer > 0) {
                        motivasyonlar.tasi(dosya, -1)
                        kayma += adim
                    }
                }
            },
        shape = MaterialTheme.shapes.medium,
        color = if (tutuluyor) {
            MaterialTheme.colorScheme.primaryContainer
        } else {
            MaterialTheme.colorScheme.surfaceContainerHighest
        },
    ) {
        Row(
            modifier = Modifier.padding(start = 16.dp, end = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "${sira + 1}",
                modifier = Modifier.width(28.dp),
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.primary,
            )
            Surface(
                modifier = Modifier.size(width = 54.dp, height = 72.dp),
                shape = MaterialTheme.shapes.small,
                color = MaterialTheme.colorScheme.background,
            ) {
                kapak?.let {
                    Image(it.asImageBitmap(), null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                }
                if (dosya.sesMi) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            painter = painterResource(R.drawable.ic_mikrofon),
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                        )
                    }
                }
            }
            Column(Modifier.weight(1f)) {
                Text(
                    text = stringResource(
                        when {
                            dosya.basariMi -> R.string.success_title
                            dosya.resimMi -> R.string.motivation_kind_image
                            dosya.sesMi -> R.string.motivation_kind_voice
                            else -> R.string.motivation_kind_video
                        }
                    ),
                    style = MaterialTheme.typography.titleMedium,
                )
                sure?.let { Aciklama("%d:%02d".format(it / 60_000, it / 1000 % 60)) }
                if (logolu) {
                    Text(
                        text = stringResource(R.string.trim_logo_found),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                    )
                } else if (dosya == motivasyonlar.siradaki) {
                    Text(
                        text = stringResource(R.string.motivation_next),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.secondary,
                    )
                }
            }
            if (dosya.videoMu) {
                IconButton(onClick = { motivasyonlar.kirpmayiAc(dosya) }) {
                    Icon(
                        painter = painterResource(R.drawable.ic_makas),
                        contentDescription = stringResource(R.string.trim_button, ad),
                        tint = if (logolu) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            IconButton(onClick = sil) {
                Icon(
                    painter = painterResource(R.drawable.ic_sil),
                    contentDescription = stringResource(R.string.motivation_delete, ad),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Icon(
                painter = painterResource(R.drawable.ic_tut),
                contentDescription = null,
                tint = MaterialTheme.colorScheme.outline,
            )
        }
    }
}
