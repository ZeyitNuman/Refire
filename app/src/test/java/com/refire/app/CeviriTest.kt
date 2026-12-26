package com.refire.app

import java.io.File
import javax.xml.parsers.DocumentBuilderFactory
import org.junit.Assert.assertEquals
import org.junit.Test
import org.w3c.dom.Element

class CeviriTest {
    private val ingilizce = oku("values")
    private val turkce = oku("values-tr")

    /** Ad -> metinler; çoğullarda ve listelerde birden çok metin olur. */
    private fun oku(klasor: String): Map<String, List<String>> {
        val kok = DocumentBuilderFactory.newInstance().newDocumentBuilder()
            .parse(File("src/main/res/$klasor/strings.xml")).documentElement
        return (0 until kok.childNodes.length).mapNotNull { kok.childNodes.item(it) as? Element }.associate { oge ->
            val satirlar = oge.getElementsByTagName("item")
            val metinler = (0 until satirlar.length).map { satirlar.item(it).textContent }
            "${oge.tagName}/${oge.getAttribute("name")}" to metinler.ifEmpty { listOf(oge.textContent) }
        }
    }

    @Test
    fun ikiDildeDeAyniYazilarVar() = assertEquals(ingilizce.keys, turkce.keys)

    /** Eksik veya fazla %1$d uygulamayı o dilde çökertir. */
    @Test
    fun yerTutucularAyni() {
        fun tutucular(metin: String) = Regex("%\\d\\$\\d*[a-z]").findAll(metin).map { it.value }.toSet()
        for ((ad, metinler) in ingilizce) {
            val beklenen = tutucular(turkce.getValue(ad).last())
            assertEquals(ad, beklenen, tutucular(metinler.last()))
        }
    }

    @Test
    fun listelerAyniUzunlukta() {
        for ((ad, metinler) in ingilizce.filterKeys { it.startsWith("string-array") }) {
            assertEquals(ad, turkce.getValue(ad).size, metinler.size)
        }
    }
}
