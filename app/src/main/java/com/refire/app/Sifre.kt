package com.refire.app

import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Base64
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

/** Arkadaş şifresi en az bu kadar rakam olmalı. */
const val EN_KISA_SIFRE = 4

/** Her yanlış denemeden sonra bir sonrakine kadar eklenen bekleme, saniye. */
const val YANLIS_SIFRE_BEKLEME_SN = 10

// Özeti hesaplamak bilerek yavaş: tahminle denemeyi zorlaştırır, tek denemede fark edilmez.
private const val TEKRAR = 60_000

/**
 * Arkadaş şifresinin kendisi değil, tuzlanmış ve yavaş hesaplanan özeti saklanır. Kayıtlara
 * bakan biri şifreyi doğrudan okuyamaz; aynı şifre iki telefonda farklı görünür.
 * Kısa bir rakam şifresi kararlı biri tarafından yine de çözülebilir: amaç kasa değil, irade desteği.
 */
fun sifreKaydi(sifre: String, tuz: ByteArray = rastgeleTuz()): String {
    val kodlayici = Base64.getEncoder()
    return kodlayici.encodeToString(tuz) + ":" + kodlayici.encodeToString(ozet(tuz, sifre))
}

fun sifreDogruMu(kayit: String, sifre: String): Boolean {
    val parcalar = kayit.split(":")
    if (parcalar.size != 2) return false
    val cozucu = Base64.getDecoder()
    val tuz = cozucu.decode(parcalar[0])
    // Süresi karşılaştırılan baytlara bağlı olmayan karşılaştırma.
    return MessageDigest.isEqual(cozucu.decode(parcalar[1]), ozet(tuz, sifre))
}

fun gecerliSifreMi(sifre: String): Boolean = sifre.length >= EN_KISA_SIFRE && sifre.all { it.isDigit() }

private fun ozet(tuz: ByteArray, sifre: String): ByteArray =
    SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
        .generateSecret(PBEKeySpec(sifre.toCharArray(), tuz, TEKRAR, 256))
        .encoded

private fun rastgeleTuz(): ByteArray = ByteArray(16).also { SecureRandom().nextBytes(it) }
