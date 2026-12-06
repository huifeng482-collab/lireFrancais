package com.lecrit.frenchreader.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class FrenchTokenizerTest {

    @Test
    fun `elision prefixes are stripped from core French words`() {
        val text = "C'est l'histoire d'accord qu'il n'est pas là et s'appelle Marc."

        val histoireFromCore = FrenchTokenizer.extractWordAt(text, text.indexOf("histoire") + 2)
        assertNotNull(histoireFromCore)
        assertEquals("histoire", histoireFromCore?.word)
        assertEquals("histoire", text.substring(histoireFromCore!!.highlightStart, histoireFromCore.highlightEnd))

        // Tapping on the prefix 'l' or apostrophe still resolves to core word "histoire"
        val histoireFromPrefix = FrenchTokenizer.extractWordAt(text, text.indexOf("l'histoire"))
        assertEquals("histoire", histoireFromPrefix?.word)
        val histoireFromApostrophe = FrenchTokenizer.extractWordAt(text, text.indexOf("l'histoire") + 1)
        assertEquals("histoire", histoireFromApostrophe?.word)

        assertEquals("accord", FrenchTokenizer.extractWordAt(text, text.indexOf("accord"))?.word)
        assertEquals("il", FrenchTokenizer.extractWordAt(text, text.indexOf("qu'il") + 3)?.word)
        assertEquals("est", FrenchTokenizer.extractWordAt(text, text.indexOf("n'est") + 2)?.word)
        assertEquals("appelle", FrenchTokenizer.extractWordAt(text, text.indexOf("s'appelle") + 2)?.word)
    }

    @Test
    fun `typographic curly apostrophe and stacked elisions work correctly`() {
        val text = "Elle revient d’aujourd'hui et travaille jusqu’à l’après-midi."

        val aujourdhui = FrenchTokenizer.extractWordAt(text, text.indexOf("aujourd"))
        assertEquals("aujourd'hui", aujourdhui?.word)

        val a = FrenchTokenizer.extractWordAt(text, text.indexOf("jusqu’à") + 6)
        assertEquals("à", a?.word)

        val apresMidi = FrenchTokenizer.extractWordAt(text, text.indexOf("après-midi"))
        assertEquals("après-midi", apresMidi?.word)
    }

    @Test
    fun `hyphenated compounds are extracted as a whole regardless of tap position`() {
        val text = "Aujourd'hui, peut-être que c'est-à-dire le week-end arrive."

        val peutEtreLeft = FrenchTokenizer.extractWordAt(text, text.indexOf("peut-être"))
        val peutEtreHyphen = FrenchTokenizer.extractWordAt(text, text.indexOf("peut-être") + 4)
        val peutEtreRight = FrenchTokenizer.extractWordAt(text, text.indexOf("peut-être") + 6)

        assertEquals("peut-être", peutEtreLeft?.word)
        assertEquals("peut-être", peutEtreHyphen?.word)
        assertEquals("peut-être", peutEtreRight?.word)

        val cestADire = FrenchTokenizer.extractWordAt(text, text.indexOf("c'est-à-dire") + 6)
        assertEquals("c'est-à-dire", cestADire?.word)

        val weekEnd = FrenchTokenizer.extractWordAt(text, text.indexOf("week-end") + 5)
        assertEquals("week-end", weekEnd?.word)
    }

    @Test
    fun `french guillemets and surrounding punctuation are ignored`() {
        val text = "On parle souvent du « déjeuner » ou d'un «l'histoire», (d'accord) !"

        val dejeuner = FrenchTokenizer.extractWordAt(text, text.indexOf("déjeuner"))
        assertEquals("déjeuner", dejeuner?.word)

        val histoire = FrenchTokenizer.extractWordAt(text, text.indexOf("l'histoire") + 3)
        assertEquals("histoire", histoire?.word)

        val accord = FrenchTokenizer.extractWordAt(text, text.indexOf("d'accord") + 2)
        assertEquals("accord", accord?.word)
    }

    @Test
    fun `tapping whitespace or standalone punctuation returns null`() {
        val text = "Bonjour, « les amis » !"

        assertNull(FrenchTokenizer.extractWordAt(text, text.indexOf(",")))
        assertNull(FrenchTokenizer.extractWordAt(text, text.indexOf(" ")))
        assertNull(FrenchTokenizer.extractWordAt(text, text.indexOf("«")))
        assertNull(FrenchTokenizer.extractWordAt(text, text.indexOf("!")))
        assertNull(FrenchTokenizer.extractWordAt(text, -1))
        assertNull(FrenchTokenizer.extractWordAt(text, text.length))
    }

    @Test
    fun `sentence extraction returns only the full sentence containing the selected word`() {
        val text = "Première phrase ici. Deuxième phrase avec « un exemple », peut-être utile ! Troisième phrase."

        val result = FrenchTokenizer.extractWordAt(text, text.indexOf("peut-être"))
        assertNotNull(result)
        assertEquals("peut-être", result?.word)
        assertEquals("Deuxième phrase avec « un exemple », peut-être utile !", result?.sentence)
    }
}
