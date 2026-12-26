package com.refire.app

import android.content.Context
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime

/** İlk açılışta seçili gelen uygulamalar; kullanıcı listeyi değiştirebilir. */
private val ILK_ENGELLENENLER = setOf(
    "com.instagram.android",
    "com.zhiliaoapp.musically", // TikTok
    "com.ss.android.ugc.trill", // TikTok, bazı bölgelerde
    "com.google.android.youtube",
)

private val KAYIT_KILIDI = Any()

/** Kullanıcının seçimleri ve kayıtları. Yalnızca telefonda saklanır. */
class Ayarlar(context: Context) {
    private val kayit = context.getSharedPreferences("ayarlar", Context.MODE_PRIVATE)

    var karsilandi: Boolean
        get() = kayit.getBoolean("karsilandi", false)
        set(deger) = kayit.edit().putBoolean("karsilandi", deger).apply()

    /** Kurulum bitince açılır, tur bitince veya atlanınca kapanır. Güncelleyen eski kullanıcıya çıkmaz. */
    var turBekliyor: Boolean
        get() = kayit.getBoolean("tur_bekliyor", false)
        set(deger) = kayit.edit().putBoolean("tur_bekliyor", deger).apply()

    val odak: Odak
        get() = Odak(bloklar.haftalikPlan(), oturum, ritim, molaBitis, acilBitis, planAtla)

    var bloklar: List<Blok>
        get() = kayit.getString("bloklar", null)?.let(::bloklariOku) ?: eskiPlan().bloklar()
        set(deger) = kayit.edit().putString("bloklar", bloklariYaz(deger)).apply()

    /** İlk sürüm saatleri gün gün saklıyordu. */
    private fun eskiPlan(): HaftalikPlan = DayOfWeek.entries.associateWith { gun ->
        araliklariOku(kayit.getString("gun_${gun.value}", "").orEmpty())
    }

    var engellenenler: Set<String>
        get() = kayit.getStringSet("engellenenler", null)?.toSet() ?: ILK_ENGELLENENLER
        set(deger) = kayit.edit().putStringSet("engellenenler", deger).apply()

    var oturum: Oturum?
        get() {
            val baslangic = zamanOku("oturum_baslangic") ?: return null
            val bitis = zamanOku("oturum_bitis")
            val hepKapali = kayit.getBoolean("oturum_hep_kapali", false)
            return if (bitis == null && !hepKapali) null else Oturum(baslangic, bitis, hepKapali)
        }
        set(deger) = kayit.edit()
            .putString("oturum_baslangic", deger?.baslangic?.toString())
            .putString("oturum_bitis", deger?.bitis?.toString())
            .putBoolean("oturum_hep_kapali", deger?.hepKapali == true)
            .apply()

    var ritim: Ritim
        get() = Ritim.entries.firstOrNull { it.name == kayit.getString("ritim", null) } ?: Ritim.UZUN
        set(deger) = kayit.edit().putString("ritim", deger.name).apply()

    /** Arkadaş kilidi açıksa şifrenin tuzlanmış özeti, kapalıysa null. */
    var arkadasSifresi: String?
        get() = kayit.getString("arkadas_sifresi", null)
        set(deger) = kayit.edit().putString("arkadas_sifresi", deger).apply()

    var seri: Seri
        get() = Seri(
            gun = kayit.getInt("seri_gun", 0),
            sonGun = kayit.getString("seri_son", null)?.let(LocalDate::parse),
            kibrit = kayit.getInt("seri_kibrit", 1),
        )
        set(deger) = kayit.edit()
            .putInt("seri_gun", deger.gun)
            .putString("seri_son", deger.sonGun?.toString())
            .putInt("seri_kibrit", deger.kibrit)
            .apply()

    /** Geçmişte kibritle kurtarılan günler; hafta şeridinde görünür. */
    private var kibritliGunler: Set<String>
        get() = kayit.getStringSet("kibritli_gunler", null)?.toSet().orEmpty()
        set(deger) = kayit.edit().putStringSet("kibritli_gunler", deger).apply()

    /** Pazartesiden pazara bu haftanın seri durumu. */
    fun seriHaftasi(bugun: LocalDate): List<SeriGunu> {
        val kibritli = kibritliGunler + seri.kurtarilan(bugun).map { it.toString() }
        return DayOfWeek.entries.map { gun ->
            val tarih = bugun.with(gun)
            SeriGunu(
                gun = gun,
                oran = (gun(tarih).focusSn / (SERI_ESIGI_DK * 60f)).coerceAtMost(1f),
                kibritli = tarih.toString() in kibritli,
                bugun = tarih == bugun,
            )
        }
    }

    /** Başı kesilen videoların başladığı an, dosya adıyla, milisaniye. */
    var videoBaslari: Map<String, Long>
        get() = kayit.getString("video_baslari", "").orEmpty().split(",").filter { ":" in it }
            .associate { it.substringBefore(":") to (it.substringAfter(":").toLongOrNull() ?: 0L) }
        set(deger) = kayit.edit()
            .putString("video_baslari", deger.entries.joinToString(",") { "${it.key}:${it.value}" })
            .apply()

    /** Vazgeçmeden önce en az kaç dakika beklendiği. Kullanıcı henüz seçmediyse null. */
    var beklemeDk: Int?
        get() = kayit.getInt("bekleme_dk", 0).takeIf { it > 0 }
        set(deger) = kayit.edit().putInt("bekleme_dk", deger ?: 0).apply()

    var molaBitis: LocalDateTime?
        get() = zamanOku("mola_bitis")
        set(deger) = zamanYaz("mola_bitis", deger)

    var acilBitis: LocalDateTime?
        get() = zamanOku("acil_bitis")
        set(deger) = zamanYaz("acil_bitis", deger)

    var planAtla: LocalDateTime?
        get() = zamanOku("plan_atla")
        set(deger) = zamanYaz("plan_atla", deger)

    /** Telefon engel ekranının açılmasına izin vermediyse true. */
    var engelDurduruldu: Boolean
        get() = kayit.getBoolean("engel_durduruldu", false)
        set(deger) = kayit.edit().putBoolean("engel_durduruldu", deger).apply()

    /** Refire'ın başlatıldığı son açılış. Telefon her açıldığında Android'in tuttuğu sayı bir artar. */
    var gorulenAcilis: Int?
        get() = kayit.getInt("gorulen_acilis", -1).takeIf { it >= 0 }
        set(deger) = kayit.edit().putInt("gorulen_acilis", deger ?: -1).apply()

    /** Telefon yeniden başlayınca Refire'ı başlatmadıysa true; engelleme o sırada kapalı kalmıştır. */
    var acilisKacti: Boolean
        get() = kayit.getBoolean("acilis_kacti", false)
        set(deger) = kayit.edit().putBoolean("acilis_kacti", deger).apply()

    /** Xiaomi'de otomatik başlatma hatırlatması kapatıldıysa true. */
    var otomatikBaslatmaGoruldu: Boolean
        get() = kayit.getBoolean("otomatik_baslatma_goruldu", false)
        set(deger) = kayit.edit().putBoolean("otomatik_baslatma_goruldu", deger).apply()

    /** Motivasyon videolarının ve resimlerinin dosya adları, kullanıcının dizdiği sırayla. */
    var motivasyonSirasi: List<String>
        get() = kayit.getString("video_sirasi", "").orEmpty().split(",").filter { it.isNotEmpty() }
        set(deger) = kayit.edit().putString("video_sirasi", deger.joinToString(",")).apply()

    var sonMotivasyon: String?
        get() = kayit.getString("son_video", null)
        set(deger) = kayit.edit().putString("son_video", deger).apply()

    /** Engel ekranında gösterilen hedef. Kullanıcı yazmadıysa null. */
    var hedef: Hedef?
        get() = kayit.getString("hedef", null)
            ?.let { Hedef(it, kayit.getString("hedef_tarihi", null)?.let(LocalDate::parse)) }
        set(deger) = kayit.edit()
            .putString("hedef", deger?.ad)
            .putString("hedef_tarihi", deger?.tarih?.toString())
            .apply()

    /** Focus yarıda bırakılırken gösterilen söz. Yoksa boş. */
    var soz: String
        get() = kayit.getString("soz", "").orEmpty()
        set(deger) = kayit.edit().putString("soz", deger).apply()

    /** Ana ekrandaki hedef sorusu "Şimdi değil" ile kapatıldıysa true. */
    var hedefSorulmasin: Boolean
        get() = kayit.getBoolean("hedef_sorulmasin", false)
        set(deger) = kayit.edit().putBoolean("hedef_sorulmasin", deger).apply()

    var sozlerAcik: Boolean
        get() = kayit.getBoolean("sozler_acik", true)
        set(deger) = kayit.edit().putBoolean("sozler_acik", deger).apply()

    /** Engel ekranında sıradaki ünlü sözün numarası; her çağrıda ilerler ki aynı söz üst üste gelmesin. */
    fun sozSirasiniIlerlet(): Int {
        val sira = kayit.getInt("soz_sirasi", 0)
        kayit.edit().putInt("soz_sirasi", sira + 1).apply()
        return sira
    }

    /** Sonunda logo aranmış ve kullanıcıya sorulmuş videolar; bir daha sorulmaz. */
    var logoBakilanlar: Set<String>
        get() = kayit.getStringSet("logo_bakilanlar", null)?.toSet().orEmpty()
        set(deger) = kayit.edit().putStringSet("logo_bakilanlar", deger).apply()

    fun gun(tarih: LocalDate): GunKaydi =
        kayit.getString("kayit_$tarih", null)?.let(::gunKaydiOku) ?: eskiSayac(tarih)

    /** 0.3 sürümü yalnızca son günü ayrı sayaçlarda tutuyordu. */
    private fun eskiSayac(tarih: LocalDate): GunKaydi {
        fun oku(ad: String) =
            if (kayit.getString("${ad}_gunu", "") == tarih.toString()) kayit.getInt("${ad}_sayisi", 0) else 0
        return GunKaydi(focusSn = oku("focus"), dayanma = oku("donus"))
    }

    val toplamFocusSn: Int
        get() = kayit.getInt("toplam_focus", eskiSayac(LocalDate.now()).focusSn)

    /** Son Focus'un sonucu, kullanıcı görüp kapatana kadar. */
    var bitenSeans: Seans?
        get() = kayit.getString("biten_seans", null)?.let(::seansOku)
        set(deger) = kayit.edit().putString("biten_seans", deger?.yaz()).apply()

    private var surenSeans: GunKaydi
        get() = gunKaydiOku(kayit.getString("suren_seans", "").orEmpty())
        set(deger) = kayit.edit().putString("suren_seans", deger.yaz()).apply()

    /** Kapalı uygulamaya girmeden engel ekranından ayrıldı. */
    fun dayandi() = ekle(GunKaydi(dayanma = 1))

    fun focusEkle(saniye: Int) {
        ekle(GunKaydi(focusSn = saniye))
        val bugun = LocalDate.now()
        if (gun(bugun).focusSn < SERI_ESIGI_DK * 60) return
        val eski = seri
        if (eski.sonGun == bugun) return
        val kurtarilan = eski.kurtarilan(bugun)
        if (kurtarilan.isNotEmpty()) kibritliGunler = kurtarilan.map { it.toString() }.toSet()
        seri = eski.say(bugun)
    }

    /** Servis ve engel ekranı ayrı iş parçacıklarından yazar; biri diğerinin eklediğini silmesin. */
    private fun ekle(yeni: GunKaydi) = synchronized(KAYIT_KILIDI) {
        val bugun = LocalDate.now()
        kayit.edit()
            .putInt("toplam_focus", toplamFocusSn + yeni.focusSn)
            .putString("kayit_$bugun", gun(bugun).ekle(yeni).yaz())
            .apply()
        surenSeans = surenSeans.ekle(yeni)
    }

    /** Focus sona erdiyse sonucunu saklar ve döndürür. Süren veya çok kısa Focus'ta null. */
    fun seansiKapat(an: LocalDateTime, erken: Boolean = false): Seans? = synchronized(KAYIT_KILIDI) {
        val suren = surenSeans
        if (suren == GunKaydi() || odak.odaktaMi(an)) return null
        surenSeans = GunKaydi()
        if (suren.focusSn < EN_KISA_SEANS_SN) return null
        Seans(suren, erken, an).also { bitenSeans = it }
    }

    fun odagiBitir() {
        val an = LocalDateTime.now()
        // Sonu olmayan Focus'u durdurmak yarıda bırakmak değildir.
        val suresiz = odak.hepKapali(an)?.bitis == null && odak.hepKapali(an) != null
        val biten = odak.bitir(an)
        oturum = biten.oturum
        planAtla = biten.planAtla
        seansiKapat(an, erken = !suresiz)
    }

    fun molayaCik() {
        molaBitis = LocalDateTime.now().plusMinutes(ritim.mola)
    }

    fun acilGir() {
        acilBitis = LocalDateTime.now().plusMinutes(ACIL_GIRIS_DK)
        ekle(GunKaydi(giris = 1))
    }

    private fun zamanOku(ad: String): LocalDateTime? =
        kayit.getString(ad, null)?.let(LocalDateTime::parse)

    private fun zamanYaz(ad: String, zaman: LocalDateTime?) =
        kayit.edit().putString(ad, zaman?.toString()).apply()
}
