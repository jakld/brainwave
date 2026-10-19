package com.jakld.brainwave.ui

import java.io.File
import javax.xml.parsers.DocumentBuilderFactory
import kotlin.test.Test
import kotlin.test.assertEquals

/** Every translatable English string has a German one, and the other way round. */
class StringsParityTest {
    private fun keys(path: String): Set<String> {
        val doc = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(File(path))
        val out = mutableSetOf<String>()
        for (tag in listOf("string", "plurals")) {
            val nodes = doc.getElementsByTagName(tag)
            for (i in 0 until nodes.length) {
                val e = nodes.item(i) as org.w3c.dom.Element
                if (e.getAttribute("translatable") != "false") out += "$tag:${e.getAttribute("name")}"
            }
        }
        return out
    }

    @Test
    fun sameKeys() {
        val en = keys("src/main/res/values/strings.xml")
        val de = keys("src/main/res/values-de/strings.xml")
        assertEquals(emptySet(), en - de, "missing in German")
        assertEquals(emptySet(), de - en, "missing in English")
    }
}
