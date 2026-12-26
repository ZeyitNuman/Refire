package com.refire.app

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import java.io.File

class MainActivity : ComponentActivity() {
    private var gelenler by mutableStateOf(emptyList<Uri>())

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        koyuTamEkran()
        // Ekran yeniden kurulunca veya son uygulamalardan dönülünce aynı paylaşım tekrar eklenmesin.
        val gecmisten = intent.flags and Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY != 0
        if (savedInstanceState == null && !gecmisten) gelenler = paylasilanlar(intent)
        val ayarlar = Ayarlar(this)
        // Giriş nedenleri artık sorulmuyor; eski sürümün kaydettikleri telefonda kalmasın.
        if (savedInstanceState == null) File(filesDir, "nedenler.txt").delete()
        setContent {
            RefireTema {
                var karsilandi by remember { mutableStateOf(ayarlar.karsilandi) }
                // Önceki sürümü kullananlara da bir kez sorulur.
                var beklemeSecildi by remember { mutableStateOf(ayarlar.beklemeDk != null) }
                val ilkAcilis = remember { !karsilandi }
                when {
                    !karsilandi -> Karsilama { bloklar ->
                        ayarlar.bloklar = bloklar
                        ayarlar.karsilandi = true
                        ayarlar.turBekliyor = true
                        karsilandi = true
                    }
                    !beklemeSecildi -> BeklemeSorusu { dakika ->
                        ayarlar.beklemeDk = dakika
                        beklemeSecildi = true
                    }
                    else -> Uygulama(ayarlar, ilkAcilis, gelenler) { gelenler = emptyList() }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        gelenler = paylasilanlar(intent)
    }

    /** Galeride "Paylaş" ile Refire'a gönderilen video ve resimler. */
    private fun paylasilanlar(intent: Intent): List<Uri> = when (intent.action) {
        Intent.ACTION_SEND -> listOfNotNull(
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                intent.getParcelableExtra(Intent.EXTRA_STREAM, Uri::class.java)
            } else {
                @Suppress("DEPRECATION")
                intent.getParcelableExtra<Uri>(Intent.EXTRA_STREAM)
            }
        )
        Intent.ACTION_SEND_MULTIPLE -> {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                intent.getParcelableArrayListExtra(Intent.EXTRA_STREAM, Uri::class.java)
            } else {
                @Suppress("DEPRECATION")
                intent.getParcelableArrayListExtra<Uri>(Intent.EXTRA_STREAM)
            }.orEmpty()
        }
        else -> emptyList()
    }.filter { it.scheme == "content" } // Başka uygulama bizi kendi dosyalarımıza yönlendiremesin.
}
