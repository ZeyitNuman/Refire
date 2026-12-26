package com.refire.app

import java.io.File
import javax.xml.parsers.DocumentBuilderFactory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.w3c.dom.Element

class UnluSozlerTest {
    /** Her dilin strings.xml'indeki söz listeleri, adlarıyla. */
    private val diller = listOf("values", "values-tr").map { listeleriOku(it) }

    private fun listeleriOku(klasor: String): Map<String, List<String>> {
        val xml = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(File("src/main/res/$klasor/strings.xml"))
        val diziler = xml.getElementsByTagName("string-array")
        return (0 until diziler.length).map { diziler.item(it) as Element }
            .filter { it.getAttribute("name").startsWith("quotes_") }
            .associate { dizi ->
                val satirlar = dizi.getElementsByTagName("item")
                dizi.getAttribute("name") to (0 until satirlar.length).map { satirlar.item(it).textContent }
            }
    }

    @Test
    fun herSozunMetniVeKaynagiVar() {
        for (listeler in diller) assertEquals(setOf("quotes_home", "quotes_block", "quotes_done"), listeler.keys)
        for (satir in diller.flatMap { it.values }.flatten()) {
            assertEquals(satir, 1, satir.count { it == '|' })
            val soz = unluSozOku(satir)
            assertTrue(satir, soz.metin.isNotEmpty() && soz.kaynak.isNotEmpty())
        }
    }

    @Test
    fun sozlerEkranaSigacakKadarKisaVeTekrarsiz() {
        for ((ad, satirlar) in diller.flatMap { it.entries }) {
            assertEquals(ad, satirlar.size, satirlar.toSet().size)
            for (satir in satirlar) assertTrue(satir, unluSozOku(satir).metin.length <= 100)
        }
    }
}
