package com.refire.app

import android.app.LocaleManager
import android.content.Context
import android.os.Build
import android.os.LocaleList
import androidx.annotation.RequiresApi

/** Kendi adıyla yazılır: dili yanlışlıkla değiştiren de geri dönebilsin. */
enum class Dil(val kod: String, val ad: String) {
    INGILIZCE("en", "English"),
    TURKCE("tr", "Türkçe"),
}

/** Uygulama için seçilen dil; telefonla aynıysa null. Android 13'ten eskide hep telefonun dili geçerli. */
@RequiresApi(Build.VERSION_CODES.TIRAMISU)
fun secilenDil(context: Context): Dil? {
    val diller = context.getSystemService(LocaleManager::class.java).applicationLocales
    return if (diller.isEmpty) null else Dil.entries.find { it.kod == diller[0].language }
}

/** Seçimi Android saklar ve açık ekranları yeni dilde yeniden kurar. */
@RequiresApi(Build.VERSION_CODES.TIRAMISU)
fun dilSec(context: Context, dil: Dil?) {
    context.getSystemService(LocaleManager::class.java).applicationLocales =
        if (dil == null) LocaleList.getEmptyLocaleList() else LocaleList.forLanguageTags(dil.kod)
}
