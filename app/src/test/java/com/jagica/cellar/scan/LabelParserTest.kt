package com.jagica.cellar.scan

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class LabelParserTest {
    private fun parse(vararg l: Pair<String, Int>) = LabelParser.parse(l.map { OcrLine(it.first, it.second) })

    @Test fun bordeaux() {
        val g = parse(
            "GRAND VIN DE BORDEAUX" to 20, "CHÂTEAU LYNCH-BAGES" to 80, "PAUILLAC" to 40,
            "APPELLATION PAUILLAC CONTRÔLÉE" to 18, "2016" to 50, "Mis en bouteille au château" to 12,
            "13,5% vol" to 12, "750 ml" to 12,
        )
        assertEquals("Château Lynch-Bages", g.producer)
        assertEquals(2016, g.vintage)
        assertEquals("Pauillac", g.appellation)
        assertEquals("Bordeaux", g.region)
        assertEquals("France", g.country)
    }

    @Test fun luxembourgCremant() {
        val g = parse(
            "Domaines Vinsmoselle" to 30, "Poll-Fabaire" to 60, "Crémant de Luxembourg" to 25,
            "Brut" to 20, "Cuvée Millésime 2019" to 22,
        )
        assertEquals("Domaines Vinsmoselle", g.producer)
        assertEquals("Poll-Fabaire", g.name)
        assertEquals("Sparkling", g.colour)
        assertEquals("Luxembourg", g.country)
        assertEquals(2019, g.vintage)
    }

    @Test fun riojaColourFromGrapes() {
        val g = parse("BODEGAS MUGA" to 70, "RESERVA" to 40, "2018" to 30, "RIOJA" to 30, "Tempranillo Garnacha" to 15)
        assertEquals("Bodegas Muga", g.producer)
        assertEquals("Red", g.colour)
        assertEquals("Spain", g.country)
    }

    @Test fun foundingYearIsNotVintage() {
        val g = parse("Weingut Dr. Loosen" to 50, "Riesling Kabinett" to 30, "Gegründet seit 1805" to 60, "2021" to 30)
        assertEquals(2021, g.vintage)
        assertEquals("White", g.colour)
    }

    @Test fun empty() {
        val g = parse()
        assertEquals("", g.producer)
        assertNull(g.vintage)
    }

    @Test fun titleCase() {
        assertEquals("Château d'Yquem", LabelParser.titleCase("CHÂTEAU D'YQUEM"))
        assertEquals("Côtes du Rhône", LabelParser.titleCase("CÔTES DU RHÔNE"))
    }
}
