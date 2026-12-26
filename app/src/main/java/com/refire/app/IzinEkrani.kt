package com.refire.app

import android.provider.Settings
import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource

/**
 * İzinleri teker teker, sistemin uyarısından önce nedenini anlatarak ister.
 * Bu izinleri uygulama kendisi açamaz; Android yalnızca kullanıcının açmasına izin verir.
 */
@Composable
fun IzinEkrani(kullanimIzni: Boolean, ustteIzni: Boolean, geri: () -> Unit, modifier: Modifier = Modifier) {
    when {
        !kullanimIzni -> IzinAdimi(
            R.string.permission_usage,
            R.string.permission_usage_detail,
            Settings.ACTION_USAGE_ACCESS_SETTINGS,
            geri,
            modifier,
        )
        !ustteIzni -> IzinAdimi(
            R.string.permission_overlay,
            R.string.permission_overlay_detail,
            Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
            geri,
            modifier,
        )
        else -> Sayfa(
            baslik = stringResource(R.string.permission_done),
            modifier = modifier,
            aciklama = stringResource(R.string.permission_done_detail),
        ) {
            Ates(ATES_HARLI)
            AnaDugme(stringResource(R.string.permission_continue), tikla = geri)
        }
    }
}

@Composable
private fun IzinAdimi(
    @StringRes baslik: Int,
    @StringRes aciklama: Int,
    sayfa: String,
    geri: () -> Unit,
    modifier: Modifier,
) {
    val context = LocalContext.current
    Sayfa(stringResource(baslik), modifier, stringResource(aciklama), geri) {
        Kart { Aciklama(stringResource(R.string.permission_warning)) }
        AnaDugme(stringResource(R.string.permission_grant)) { izinSayfasiniAc(context, sayfa) }
    }
}
