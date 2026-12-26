package com.refire.app

import android.Manifest
import android.net.Uri
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.lifecycle.compose.LifecycleResumeEffect
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.temporal.ChronoUnit
import kotlinx.coroutines.delay

/** Simgesi olanlar alt menüde durur, diğerleri onların üstüne açılır. */
enum class Ekran(@StringRes val ad: Int = 0, @DrawableRes val simge: Int = 0) {
    ANA(R.string.tab_focus, R.drawable.ic_bildirim),
    PLAN(R.string.tab_plan, R.drawable.ic_takvim),
    MOTIVASYON(R.string.tab_motivation, R.drawable.ic_video),
    MOLA,
    BEKLEME,
    ARKADAS,
    SES,
    HEDEF,
    KARNE,
    AYARLAR,
    IZIN,
    UYGULAMALAR,
    BLOK;

    val sekmeMi: Boolean get() = simge != 0
}

private const val YENI_BLOK = -1
private const val GERI_AL_SN = 60L

/** Yanlışlıkla eklenen saat veya süresiz yapılan Focus kısa süre geri alınabilir. [saat] 0 ise süresiz yapılmıştır. */
private data class Uzatma(val onceki: Oturum?, val saat: Int, val an: LocalDateTime)

/** Ekranlar arası geçişi ve hepsinin paylaştığı durumu tutar. */
@Composable
fun Uygulama(
    ayarlar: Ayarlar,
    ilkAcilis: Boolean,
    gelenler: List<Uri>,
    gelenlerAlindi: () -> Unit,
) {
    val context = LocalContext.current
    val kapsam = rememberCoroutineScope()
    val calisiyor by EngelServisi.calisiyor.collectAsState()
    val motivasyonlar = remember { MotivasyonListesi(Motivasyonlar(context.applicationContext, ayarlar), kapsam) }

    var an by remember { mutableStateOf(LocalDateTime.now()) }
    var odak by remember { mutableStateOf(ayarlar.odak) }
    var bloklar by remember { mutableStateOf(ayarlar.bloklar) }
    var engellenenler by remember { mutableStateOf(ayarlar.engellenenler) }
    var arkadasSifresi by remember { mutableStateOf(ayarlar.arkadasSifresi) }
    var seri by remember { mutableIntStateOf(ayarlar.seri.bugun(LocalDate.now())) }
    var beklemeDk by remember { mutableIntStateOf(ayarlar.beklemeDk ?: BEKLEME_SECENEKLERI.first()) }
    var donus by remember { mutableIntStateOf(ayarlar.gun(LocalDate.now()).dayanma) }
    var focusDakika by remember { mutableIntStateOf(ayarlar.gun(LocalDate.now()).focusSn / 60) }
    var bitenSeans by remember { mutableStateOf(ayarlar.bitenSeans) }
    var hedef by remember { mutableStateOf(ayarlar.hedef) }
    var sozlerAcik by remember { mutableStateOf(ayarlar.sozlerAcik) }
    var turBekliyor by remember { mutableStateOf(ayarlar.turBekliyor) }
    val tur = remember { Tur() }
    var hedefSorulmasin by remember { mutableStateOf(ayarlar.hedefSorulmasin) }
    var acilisUyarisi by remember { mutableStateOf<AcilisUyarisi?>(null) }
    var engelDurduruldu by remember { mutableStateOf(ayarlar.engelDurduruldu) }
    var kullanimIzni by remember { mutableStateOf(kullanimErisimiVarMi(context)) }
    var ustteIzni by remember { mutableStateOf(ustteGostermeVarMi(context)) }

    fun yenile() {
        an = LocalDateTime.now()
        odak = ayarlar.odak
        bloklar = ayarlar.bloklar
        engellenenler = ayarlar.engellenenler
        beklemeDk = ayarlar.beklemeDk ?: BEKLEME_SECENEKLERI.first()
        arkadasSifresi = ayarlar.arkadasSifresi
        seri = ayarlar.seri.bugun(an.toLocalDate())
        // Servis çalışıyorsa Focus'un bittiğini o yakalar ve bildirir.
        if (!EngelServisi.calisiyor.value) ayarlar.seansiKapat(an)
        val bugunku = ayarlar.gun(an.toLocalDate())
        donus = bugunku.dayanma
        focusDakika = bugunku.focusSn / 60
        bitenSeans = ayarlar.bitenSeans?.takeIf { it.gosterilirMi(an) }
        hedef = ayarlar.hedef
        sozlerAcik = ayarlar.sozlerAcik
        hedefSorulmasin = ayarlar.hedefSorulmasin
        turBekliyor = ayarlar.turBekliyor
        engelDurduruldu = ayarlar.engelDurduruldu
        acilisiDenetle(context, ayarlar)
        acilisUyarisi = acilisUyarisiSec(ayarlar)
        kullanimIzni = kullanimErisimiVarMi(context)
        ustteIzni = ustteGostermeVarMi(context)
    }
    // Saat ilerleyince veya kullanıcı başka ekrandan dönünce burası kendini yenilesin.
    LaunchedEffect(Unit) {
        while (true) {
            yenile()
            delay(1_000)
        }
    }

    // Bildirim izni verilmese de servis çalışır, yalnızca bildirimi görünmez.
    val bildirimIzni = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { servisiEslestir(context) }

    // İzin yeni verildiyse veya telefon servisi kapattıysa, süren odak ve plan burada devam eder.
    LifecycleResumeEffect(Unit) {
        servisiEslestir(context)
        seriHatirlatmasiniKaldir(context)
        MolaSonu.bildirimiKaldir(context)
        onPauseOrDispose { }
    }

    /** Ayarı kaydeder, servise bildirir ve ekranı hemen yeniler. */
    fun kaydet(degisiklik: Ayarlar.() -> Unit) {
        ayarlar.degisiklik()
        servisiEslestir(context)
        yenile()
    }

    val odakta = calisiyor && odak.odaktaMi(an)
    val izinlerTamam = kullanimIzni && ustteIzni

    var birakiyor by remember { mutableStateOf(false) }
    var uzatma by remember { mutableStateOf<Uzatma?>(null) }
    val geriAlinabilir = uzatma?.takeIf { an < it.an.plusSeconds(GERI_AL_SN) }
    var kilitliIslem by remember { mutableStateOf<(() -> Unit)?>(null) }

    /** Odaktayken kuralı gevşeten işlem önce kilit ekranından geçer. Mola da odağa dahildir. */
    fun gevset(islem: () -> Unit) {
        birakiyor = false
        if (odakta) kilitliIslem = islem else islem()
    }

    var gecmis by rememberSaveable {
        val ilk = arrayListOf(Ekran.ANA)
        // İzinler kurulumun parçası olsun, ilk engelde sürpriz çıkmasın.
        if (ilkAcilis && !izinlerTamam) ilk += Ekran.IZIN
        mutableStateOf(ilk)
    }
    var blokSirasi by rememberSaveable { mutableIntStateOf(YENI_BLOK) }
    fun git(ekran: Ekran) {
        gecmis = when {
            ekran == Ekran.ANA -> arrayListOf(Ekran.ANA)
            ekran.sekmeMi -> arrayListOf(Ekran.ANA, ekran)
            else -> ArrayList(gecmis + ekran)
        }
    }
    fun geri() {
        gecmis = ArrayList(gecmis.dropLast(1))
    }

    LaunchedEffect(gelenler) {
        if (gelenler.isNotEmpty()) {
            git(Ekran.MOTIVASYON)
            motivasyonlar.ekle(gelenler)
            gelenlerAlindi()
        }
    }

    kilitliIslem?.let { islem ->
        KilitEkrani(
            soz = if (birakiyor) ayarlar.soz else "",
            vazgec = { kilitliIslem = null },
            devamEt = {
                islem()
                kilitliIslem = null
            },
        )
        return
    }

    bitenSeans?.takeIf { !odakta }?.let { seans ->
        // Refire arkada açıkken de burası çalışır; bildirim ancak sonuç gerçekten görülünce kalksın.
        LifecycleResumeEffect(seans) {
            EngelServisi.seansBildiriminiKaldir(context)
            onPauseOrDispose { }
        }
        SeansSonuEkrani(seans, ayarlar.toplamFocusSn, sozlerAcik, motivasyonlar) { kaydet { this.bitenSeans = null } }
        return
    }

    motivasyonlar.kirpma?.takeIf { gecmis.last() == Ekran.MOTIVASYON }?.let { kirpma ->
        KirpmaEkrani(kirpma, motivasyonlar.kirpmaHatasi, motivasyonlar::kes, motivasyonlar::kirpmayiKapat)
        return
    }

    /** Planı kaydeder; yeni hali daha gevşekse önce sorar. */
    fun planiKaydet(yeni: List<Blok>, sonra: () -> Unit = {}) {
        val islem = {
            kaydet { this.bloklar = yeni }
            sonra()
        }
        if (gevsetirMi(bloklar.haftalikPlan(), yeni.haftalikPlan())) gevset(islem) else islem()
    }

    /** Mola düzeni ana ekrandan da ayrıntı sayfasından da buradan değişir. */
    fun ritimiSec(secilen: Ritim) {
        val degistir = { kaydet { ritim = secilen } }
        if (secilen.dahaGevsekMi(odak.ritim)) gevset(degistir) else degistir()
    }

    fun izinIste() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            bildirimIzni.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    BackHandler(enabled = gecmis.size > 1) { geri() }
    val ekran = gecmis.last()

    val turda = turBekliyor && ekran == Ekran.ANA
    CompositionLocalProvider(LocalTur provides tur) {
        // Tur açıkken ekran okuyucu da yalnızca turu görsün.
        Box(if (turda) Modifier.clearAndSetSemantics { } else Modifier) {
                Scaffold(
                    bottomBar = {
                        if (ekran.sekmeMi) AltMenu(ekran, ::git)
                    },
                ) { bosluk ->
                    // Klavye açılınca yazı kutuları altında kalmasın.
                    val alan = Modifier.padding(bosluk).consumeWindowInsets(bosluk).imePadding()
                    when (ekran) {
                        Ekran.ANA -> AnaEkran(
                            odak = odak,
                            an = an,
                            odakta = odakta,
                            donus = donus,
                            focusDakika = focusDakika,
                            motivasyonVar = motivasyonlar.liste.isNotEmpty(),
                            engelDurduruldu = engelDurduruldu,
                            acilisUyarisi = acilisUyarisi,
                            acilisUyarisiniKapat = {
                                kaydet {
                                    otomatikBaslatmaGoruldu = true
                                    acilisKacti = false
                                }
                            },
                            seri = seri,
                            hafta = remember(an.toLocalDate(), focusDakika, seri) { ayarlar.seriHaftasi(an.toLocalDate()) },
                            hedefSor = hedef == null && !hedefSorulmasin,
                            hedefSorma = { kaydet { this.hedefSorulmasin = true } },
                            sozlerAcik = sozlerAcik,
                            hedefTarihi = hedef?.tarih,
                            basla = { yeni ->
                                if (engellenenler.isEmpty()) {
                                    git(Ekran.UYGULAMALAR)
                                } else if (!izinlerTamam) {
                                    git(Ekran.IZIN)
                                } else {
                                    uzatma = if (yeni.hepKapali) Uzatma(onceki = null, saat = 0, an = LocalDateTime.now()) else null
                                    kaydet {
                                        oturum = yeni
                                        // Önceki Focus'tan kalan mola yenisini açık başlatmasın.
                                        molaBitis = null
                                    }
                                    izinIste()
                                }
                            },
                            uzat = {
                                uzatma = Uzatma(
                                    onceki = if (geriAlinabilir != null) geriAlinabilir.onceki else odak.oturum,
                                    saat = (geriAlinabilir?.saat ?: 0) + 1,
                                    an = LocalDateTime.now(),
                                )
                                kaydet { oturum = odak.uzat(an, 1) }
                            },
                            suresizYap = {
                                uzatma = Uzatma(onceki = odak.oturum, saat = 0, an = LocalDateTime.now())
                                kaydet { oturum = odak.suresizYap(an) }
                            },
                            eklenenSaat = geriAlinabilir?.saat,
                            // İlk seçilen sürenin altına inemez: yalnızca eklenen kısım geri gider.
                            uzatmayiGeriAl = {
                                geriAlinabilir?.let { kaydet { oturum = it.onceki } }
                                uzatma = null
                            },
                            bitir = {
                                gevset {
                                    uzatma = null
                                    kaydet { odagiBitir() }
                                }
                                birakiyor = true
                            },
                            molayaCik = { kaydet { molayaCik() } },
                            molayiBitir = { kaydet { molaBitis = LocalDateTime.now() } },
                            git = ::git,
                            modifier = alan,
                        )

                        Ekran.PLAN -> PlanEkrani(
                            an = an,
                            bloklar = bloklar,
                            ac = { sira, acik ->
                                planiKaydet(bloklar.mapIndexed { i, blok -> if (i == sira) blok.copy(acik = acik) else blok })
                            },
                            duzenle = { sira ->
                                blokSirasi = sira
                                git(Ekran.BLOK)
                            },
                            ekle = {
                                blokSirasi = YENI_BLOK
                                git(Ekran.BLOK)
                            },
                            modifier = alan,
                        )

                        Ekran.BLOK -> {
                            val eski = bloklar.getOrNull(blokSirasi)
                            BlokEkrani(
                                eski = eski,
                                bugun = an.dayOfWeek,
                                ritim = odak.ritim,
                                ritimiDegistir = { git(Ekran.MOLA) },
                                kaydet = { blok ->
                                    val yeni = if (eski == null) bloklar + blok else bloklar - eski + blok
                                    planiKaydet(yeni.distinct().sortedBy { it.aralik.baslangic }) {
                                        geri()
                                        if (izinlerTamam) izinIste() else git(Ekran.IZIN)
                                    }
                                },
                                sil = eski?.let { { planiKaydet(bloklar - it) { geri() } } },
                                geri = ::geri,
                                modifier = alan,
                            )
                        }

                        Ekran.MOTIVASYON -> MotivasyonEkrani(motivasyonlar, ::gevset, { git(Ekran.SES) }, alan)

                        Ekran.AYARLAR -> AyarEkrani(
                            uygulamalar = remember(engellenenler) { uygulamaAdlari(context, engellenenler) },
                            ritim = odak.ritim,
                            beklemeDk = beklemeDk,
                            hedef = hedef,
                            arkadasKilidi = arkadasSifresi != null,
                            sozlerAcik = sozlerAcik,
                            sozleriAc = { kaydet { this.sozlerAcik = it } },
                            turuGoster = {
                                kaydet { this.turBekliyor = true }
                                git(Ekran.ANA)
                            },
                            git = ::git,
                            geri = ::geri,
                            modifier = alan,
                        )

                        Ekran.HEDEF -> HedefEkrani(
                            hedef = hedef,
                            soz = ayarlar.soz,
                            kaydet = { yeni, soz ->
                                kaydet {
                                    this.hedef = yeni
                                    this.soz = soz
                                }
                            },
                            geri = ::geri,
                            modifier = alan,
                        )

                        Ekran.KARNE -> KarneEkrani(
                            seri = seri,
                            kibrit = ayarlar.seri.kalanKibrit(an.toLocalDate()),
                            karne = remember(an.toLocalDate(), focusDakika, donus) { karne(an.toLocalDate(), ayarlar::gun) },
                            toplamFocusSn = ayarlar.toplamFocusSn,
                            geri = ::geri,
                            modifier = alan,
                        )

                        Ekran.SES -> SesKaydiEkrani(motivasyonlar, ::geri, alan)

                        Ekran.ARKADAS -> ArkadasKilidiEkrani(
                            kayit = arkadasSifresi,
                            ac = { kaydet { this.arkadasSifresi = it } },
                            kapat = { kaydet { this.arkadasSifresi = null } },
                            geri = ::geri,
                            modifier = alan,
                        )

                        Ekran.MOLA -> MolaEkrani(odak.ritim, ::ritimiSec, ::geri, alan)

                        Ekran.BEKLEME -> BeklemeEkrani(
                            secili = beklemeDk,
                            sec = { dakika ->
                                val degistir = { kaydet { this.beklemeDk = dakika } }
                                if (dakika < beklemeDk) gevset(degistir) else degistir()
                            },
                            geri = ::geri,
                            modifier = alan,
                        )

                        Ekran.UYGULAMALAR -> UygulamaSecimi(
                            secili = engellenenler,
                            degistir = { paket, engelle ->
                                val degistir = {
                                    kaydet { this.engellenenler = if (engelle) engellenenler + paket else engellenenler - paket }
                                }
                                if (engelle) degistir() else gevset(degistir)
                            },
                            geri = ::geri,
                            modifier = alan,
                        )

                        Ekran.IZIN -> IzinEkrani(kullanimIzni, ustteIzni, ::geri, alan)
                    }
                }
        }
        if (turda) {
            // Focus sürerken süre kartı ekranda yok; o durak atlanır.
            TanitimTuru(tur, if (odakta) Durak.entries - Durak.BASLA else Durak.entries) {
                tur.durak = null
                kaydet { this.turBekliyor = false }
            }
        }
    }
}

@Composable
private fun AltMenu(secili: Ekran, git: (Ekran) -> Unit) {
    NavigationBar {
        for (sekme in Ekran.entries.filter { it.sekmeMi }) {
            NavigationBarItem(
                selected = sekme == secili,
                onClick = { git(sekme) },
                modifier = when (sekme) {
                    Ekran.MOTIVASYON -> Modifier.turDuragi(Durak.MOTIVASYON)
                    Ekran.PLAN -> Modifier.turDuragi(Durak.PLAN)
                    else -> Modifier
                },
                icon = { Icon(painterResource(sekme.simge), contentDescription = null) },
                label = { Text(stringResource(sekme.ad)) },
            )
        }
    }
}
