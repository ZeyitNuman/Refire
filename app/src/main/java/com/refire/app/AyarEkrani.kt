package com.refire.app

import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.Card
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import java.time.LocalDate

/** Bir kez ayarlanıp unutulan her şey burada; ana ekranda yalnızca Focus kalsın diye. */
@Composable
fun AyarEkrani(
    uygulamalar: String,
    ritim: Ritim,
    beklemeDk: Int,
    hedef: Hedef?,
    arkadasKilidi: Boolean,
    sozlerAcik: Boolean,
    sozleriAc: (Boolean) -> Unit,
    turuGoster: () -> Unit,
    git: (Ekran) -> Unit,
    geri: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Sayfa(stringResource(R.string.settings_title), modifier, geri = geri) {
        Card(Modifier.fillMaxWidth()) {
            Satir(stringResource(R.string.row_apps), uygulamalar.ifEmpty { stringResource(R.string.apps_none) }) {
                git(Ekran.UYGULAMALAR)
            }
            Cizgi()
            Satir(stringResource(R.string.rhythm_title), ritimAdi(ritim)) { git(Ekran.MOLA) }
            Cizgi()
            Satir(stringResource(R.string.wait_title), stringResource(R.string.wait_row, beklemeDk)) {
                git(Ekran.BEKLEME)
            }
        }
        Card(Modifier.fillMaxWidth()) {
            Satir(
                stringResource(R.string.goal_title),
                hedef?.let { hedefYaz(it, LocalDate.now()) } ?: stringResource(R.string.goal_none),
            ) { git(Ekran.HEDEF) }
            Cizgi()
            Satir(
                stringResource(R.string.friend_title),
                stringResource(if (arkadasKilidi) R.string.row_on else R.string.row_off),
            ) { git(Ekran.ARKADAS) }
            Cizgi()
            Row(
                modifier = Modifier
                    .toggleable(sozlerAcik, role = Role.Switch, onValueChange = sozleriAc)
                    .padding(horizontal = 20.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text(stringResource(R.string.quotes_title), style = MaterialTheme.typography.titleMedium)
                    Aciklama(stringResource(R.string.quotes_detail))
                }
                Switch(checked = sozlerAcik, onCheckedChange = null)
            }
        }
        Card(Modifier.fillMaxWidth()) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                DilSatiri()
                Cizgi()
            }
            Satir(stringResource(R.string.tour_replay), stringResource(R.string.tour_replay_detail), turuGoster)
        }
    }
}

@RequiresApi(Build.VERSION_CODES.TIRAMISU)
@Composable
private fun DilSatiri() {
    val context = LocalContext.current
    var acik by remember { mutableStateOf(false) }
    val telefonla = stringResource(R.string.language_system)
    Box {
        Satir(stringResource(R.string.language_title), secilenDil(context)?.ad ?: telefonla) { acik = true }
        DropdownMenu(expanded = acik, onDismissRequest = { acik = false }) {
            for (dil in listOf(null) + Dil.entries) {
                DropdownMenuItem(
                    text = { Text(dil?.ad ?: telefonla) },
                    onClick = {
                        acik = false
                        dilSec(context, dil)
                    },
                )
            }
        }
    }
}

@Composable
private fun Cizgi() = HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
