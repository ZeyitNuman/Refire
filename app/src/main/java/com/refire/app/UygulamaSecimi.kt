package com.refire.app

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.Drawable
import android.provider.Settings
import android.telecom.TelecomManager
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import java.text.Collator
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private const val SIMGE_PX = 128

class KuruluUygulama(val paket: String, val ad: String, val simge: Bitmap)

/** Kapatılabilecek uygulamalar; baştan seçili olanlar en üstte. */
suspend fun kuruluUygulamalar(context: Context, secili: Set<String>): List<KuruluUygulama> =
    withContext(Dispatchers.IO) {
        val paketler = context.packageManager
        val alfabe = Collator.getInstance()
        paketler.queryIntentActivities(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER), 0)
            .distinctBy { it.activityInfo.packageName }
            .filter { it.activityInfo.packageName !in kapatilamazlar(context) }
            .map { KuruluUygulama(it.activityInfo.packageName, it.loadLabel(paketler).toString(), it.loadIcon(paketler).resim()) }
            .sortedWith(compareBy<KuruluUygulama> { it.paket !in secili }.thenComparing({ it.ad }, alfabe))
    }

/** Refire'ın kendisi, telefon ve ayarlar: acil durumda bunlara hep ulaşılabilmeli. */
private fun kapatilamazlar(context: Context): Set<String> = setOfNotNull(
    context.packageName,
    context.getSystemService(TelecomManager::class.java)?.defaultDialerPackage,
    Intent(Settings.ACTION_SETTINGS).resolveActivity(context.packageManager)?.packageName,
)

private fun Drawable.resim(): Bitmap {
    val resim = Bitmap.createBitmap(SIMGE_PX, SIMGE_PX, Bitmap.Config.ARGB_8888)
    setBounds(0, 0, SIMGE_PX, SIMGE_PX)
    draw(Canvas(resim))
    return resim
}

/** Seçili olup telefonda kurulu olanların adları. */
fun uygulamaAdlari(context: Context, paketler: Set<String>): String =
    paketler.mapNotNull { paket ->
        try {
            val bilgi = context.packageManager.getApplicationInfo(paket, 0)
            context.packageManager.getApplicationLabel(bilgi).toString()
        } catch (_: PackageManager.NameNotFoundException) {
            null
        }
    }.sorted().joinToString(", ")

@Composable
fun UygulamaSecimi(
    secili: Set<String>,
    degistir: (String, Boolean) -> Unit,
    geri: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val uygulamalar by produceState(emptyList<KuruluUygulama>()) { value = kuruluUygulamalar(context, secili) }
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
    ) {
        item {
            SayfaBasligi(stringResource(R.string.row_apps), stringResource(R.string.apps_detail), geri)
        }
        items(uygulamalar, key = { it.paket }) { uygulama ->
            val acik = uygulama.paket in secili
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .toggleable(acik, role = Role.Switch) { degistir(uygulama.paket, it) }
                    .padding(vertical = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Image(uygulama.simge.asImageBitmap(), null, Modifier.size(40.dp))
                Text(
                    text = uygulama.ad,
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.titleMedium,
                )
                Switch(checked = acik, onCheckedChange = null)
            }
        }
    }
}
