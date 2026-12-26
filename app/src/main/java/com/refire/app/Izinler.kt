package com.refire.app

import android.app.AppOpsManager
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Process
import android.provider.Settings

fun kullanimErisimiVarMi(context: Context): Boolean {
    val appOps = context.getSystemService(AppOpsManager::class.java)
    @Suppress("DEPRECATION") // Yenisi Android 10 istiyor, biz Android 8'den itibaren destekliyoruz.
    val durum = appOps.checkOpNoThrow(
        AppOpsManager.OPSTR_GET_USAGE_STATS,
        Process.myUid(),
        context.packageName,
    )
    return durum == AppOpsManager.MODE_ALLOWED
}

fun ustteGostermeVarMi(context: Context): Boolean = Settings.canDrawOverlays(context)

/** Önce doğrudan Refire'ın sayfasını dener; telefon bunu desteklemiyorsa genel listeyi açar. */
fun izinSayfasiniAc(context: Context, sayfa: String) {
    val refire = Uri.fromParts("package", context.packageName, null)
    ilkAcilaniAc(context, Intent(sayfa, refire), Intent(sayfa))
}

/** Xiaomi'nin ek izinleri kendi ekranındadır, diğer telefonlarda uygulama bilgisi açılır. */
fun ekIzinleriAc(context: Context) {
    val refire = Uri.fromParts("package", context.packageName, null)
    ilkAcilaniAc(
        context,
        Intent("miui.intent.action.APP_PERM_EDITOR").putExtra("extra_pkgname", context.packageName),
        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, refire),
    )
}

fun xiaomiMi(): Boolean = Build.MANUFACTURER.equals("xiaomi", ignoreCase = true)

/** Telefon yeniden başladığında Refire'ın da başlaması için Xiaomi bunu ayrıca istiyor. */
fun otomatikBaslatmayiAc(context: Context) {
    ilkAcilaniAc(
        context,
        Intent().setClassName(
            "com.miui.securitycenter",
            "com.miui.permcenter.autostart.AutoStartManagementActivity",
        ),
        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", context.packageName, null)),
    )
}

private fun ilkAcilaniAc(context: Context, vararg secenekler: Intent) {
    for (secenek in secenekler) {
        try {
            context.startActivity(secenek)
            return
        } catch (_: ActivityNotFoundException) {
            // Sıradaki seçenek denenir.
        } catch (_: SecurityException) {
            // Bazı üreticiler bu sayfayı dışarıya kapatıyor.
        }
    }
}
