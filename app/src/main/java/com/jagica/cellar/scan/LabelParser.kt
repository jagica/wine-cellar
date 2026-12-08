package com.jagica.cellar.scan

import java.text.Normalizer
import java.util.Calendar

/** One line of OCR text with its height in pixels (bigger = more important on a label). */
data class OcrLine(val text: String, val height: Int)

data class LabelGuess(
    val producer: String = "",
    val name: String = "",
    val vintage: Int? = null,
    val colour: String? = null,
    val appellation: String = "",
    val region: String = "",
    val country: String = "",
    val grapes: String = "",
)

/**
 * Turns OCR lines from a wine label into a best guess of the wine fields.
 * Pure heuristics, no network. The user always checks the result in the form.
 */
object LabelParser {

    private val currentYear = Calendar.getInstance().get(Calendar.YEAR)

    private val producerWords = listOf(
        "chateau", "chateaux", "domaine", "domaines", "clos", "maison", "caves", "cave", "weingut", "weinhaus", "bodega", "bodegas",
        "tenuta", "cantina", "quinta", "mas", "castello", "fattoria", "schloss", "vignobles", "famille", "estate",
    )

    /** Lines that are never producer or name. */
    private val boilerplate = listOf(
        "mis en bouteille", "mise en bouteille", "bottled by", "produce of", "product of", "produit de",
        "contains sulfites", "contient des sulfites", "sulfites", "allergen", "abgefullt", "erzeugerabfullung",
        "imbottigliato", "embotellado", "www.", ".com", "% vol", "%vol", "alc.", "vol.", " ml", " cl", "75cl",
        "750ml", "75 cl", "750 ml", "vin de france", "wine of", "lot ",
    )

    private val colourWords = listOf(
        "Sparkling" to listOf("champagne", "cremant", "cava", "prosecco", "sekt", "spumante", "mousseux",
            "brut", "petillant", "franciacorta", "methode traditionnelle"),
        "Fortified" to listOf("porto", "port wine", "sherry", "jerez", "madeira", "marsala", "banyuls", "maury"),
        "Sweet" to listOf("sauternes", "barsac", "moelleux", "liquoreux", "tokaji", "beerenauslese",
            "trockenbeerenauslese", "eiswein", "vendanges tardives", "selection de grains nobles", "passito"),
        "Rosé" to listOf("rose", "rosado", "rosato", "weissherbst"),
        "White" to listOf("blanc", "white", "bianco", "blanco", "weiss", "branco"),
        "Red" to listOf("rouge", "red wine", "rosso", "tinto", "rot"),
    )

    /** Appellation or region keyword -> (region, country). Matched without accents, case-insensitive. */
    private val places: List<Triple<String, String, String>> = listOf(
        // France – Bordeaux
        Triple("pauillac", "Bordeaux", "France"), Triple("margaux", "Bordeaux", "France"),
        Triple("saint-julien", "Bordeaux", "France"), Triple("saint-estephe", "Bordeaux", "France"),
        Triple("pessac-leognan", "Bordeaux", "France"), Triple("saint-emilion", "Bordeaux", "France"),
        Triple("pomerol", "Bordeaux", "France"), Triple("haut-medoc", "Bordeaux", "France"),
        Triple("medoc", "Bordeaux", "France"), Triple("graves", "Bordeaux", "France"),
        Triple("sauternes", "Bordeaux", "France"), Triple("bordeaux", "Bordeaux", "France"),
        // France – Burgundy
        Triple("chablis", "Burgundy", "France"), Triple("gevrey-chambertin", "Burgundy", "France"),
        Triple("nuits-saint-georges", "Burgundy", "France"), Triple("vosne-romanee", "Burgundy", "France"),
        Triple("pommard", "Burgundy", "France"), Triple("volnay", "Burgundy", "France"),
        Triple("meursault", "Burgundy", "France"), Triple("puligny-montrachet", "Burgundy", "France"),
        Triple("chassagne-montrachet", "Burgundy", "France"), Triple("pouilly-fuisse", "Burgundy", "France"),
        Triple("macon", "Burgundy", "France"), Triple("bourgogne", "Burgundy", "France"),
        Triple("beaujolais", "Beaujolais", "France"), Triple("morgon", "Beaujolais", "France"),
        Triple("fleurie", "Beaujolais", "France"),
        // France – others
        Triple("champagne", "Champagne", "France"), Triple("alsace", "Alsace", "France"),
        Triple("sancerre", "Loire", "France"), Triple("pouilly-fume", "Loire", "France"),
        Triple("vouvray", "Loire", "France"), Triple("chinon", "Loire", "France"),
        Triple("muscadet", "Loire", "France"), Triple("saumur", "Loire", "France"), Triple("loire", "Loire", "France"),
        Triple("chateauneuf-du-pape", "Rhône", "France"), Triple("cote-rotie", "Rhône", "France"),
        Triple("hermitage", "Rhône", "France"), Triple("crozes-hermitage", "Rhône", "France"),
        Triple("gigondas", "Rhône", "France"), Triple("vacqueyras", "Rhône", "France"),
        Triple("cotes du rhone", "Rhône", "France"), Triple("languedoc", "Languedoc", "France"),
        Triple("pic saint-loup", "Languedoc", "France"), Triple("corbieres", "Languedoc", "France"),
        Triple("minervois", "Languedoc", "France"), Triple("roussillon", "Roussillon", "France"),
        Triple("bandol", "Provence", "France"), Triple("provence", "Provence", "France"),
        Triple("cahors", "South West", "France"), Triple("madiran", "South West", "France"),
        Triple("jura", "Jura", "France"),
        // Luxembourg, Germany, Austria
        Triple("moselle luxembourgeoise", "Moselle", "Luxembourg"), Triple("cremant de luxembourg", "Moselle", "Luxembourg"),
        Triple("luxembourg", "Moselle", "Luxembourg"),
        Triple("mosel", "Mosel", "Germany"), Triple("rheingau", "Rheingau", "Germany"),
        Triple("rheinhessen", "Rheinhessen", "Germany"), Triple("pfalz", "Pfalz", "Germany"),
        Triple("nahe", "Nahe", "Germany"), Triple("baden", "Baden", "Germany"),
        Triple("wachau", "Wachau", "Austria"), Triple("kamptal", "Kamptal", "Austria"),
        // Italy
        Triple("barolo", "Piedmont", "Italy"), Triple("barbaresco", "Piedmont", "Italy"),
        Triple("piemonte", "Piedmont", "Italy"), Triple("chianti", "Tuscany", "Italy"),
        Triple("brunello di montalcino", "Tuscany", "Italy"), Triple("bolgheri", "Tuscany", "Italy"),
        Triple("toscana", "Tuscany", "Italy"), Triple("valpolicella", "Veneto", "Italy"),
        Triple("amarone", "Veneto", "Italy"), Triple("prosecco", "Veneto", "Italy"),
        Triple("sicilia", "Sicily", "Italy"), Triple("etna", "Sicily", "Italy"),
        // Spain, Portugal
        Triple("rioja", "Rioja", "Spain"), Triple("ribera del duero", "Ribera del Duero", "Spain"),
        Triple("priorat", "Catalonia", "Spain"), Triple("rias baixas", "Galicia", "Spain"),
        Triple("rueda", "Castilla y León", "Spain"), Triple("cava", "Catalonia", "Spain"),
        Triple("douro", "Douro", "Portugal"), Triple("dao", "Dão", "Portugal"),
        Triple("alentejo", "Alentejo", "Portugal"), Triple("vinho verde", "Minho", "Portugal"),
        // New world
        Triple("napa valley", "California", "USA"), Triple("sonoma", "California", "USA"),
        Triple("california", "California", "USA"), Triple("barossa", "South Australia", "Australia"),
        Triple("mendoza", "Mendoza", "Argentina"), Triple("marlborough", "Marlborough", "New Zealand"),
        Triple("stellenbosch", "Western Cape", "South Africa"), Triple("maipo", "Central Valley", "Chile"),
    )

    private val grapeNames = listOf(
        "Cabernet Sauvignon", "Cabernet Franc", "Merlot", "Pinot Noir", "Pinot Gris", "Pinot Grigio",
        "Pinot Blanc", "Chardonnay", "Sauvignon Blanc", "Sauvignon", "Riesling", "Syrah", "Shiraz",
        "Grenache", "Garnacha", "Mourvèdre", "Carignan", "Cinsault", "Tempranillo", "Sangiovese",
        "Nebbiolo", "Barbera", "Malbec", "Chenin Blanc", "Gewurztraminer", "Viognier", "Muscat",
        "Gamay", "Zinfandel", "Primitivo", "Grüner Veltliner", "Albariño", "Verdejo", "Touriga Nacional",
        "Auxerrois", "Rivaner", "Elbling", "Sémillon", "Petit Verdot", "Carmenère", "Pinotage",
        "Montepulciano", "Nero d'Avola", "Corvina", "Silvaner", "Müller-Thurgau", "Spätburgunder",
    )

    /** Lower case, accents removed, apostrophes unified. */
    fun norm(s: String): String = Normalizer.normalize(s, Normalizer.Form.NFD)
        .replace(Regex("\\p{Mn}+"), "")
        .replace('’', '\'')
        .lowercase()

    private fun containsWord(haystack: String, needle: String): Boolean =
        Regex("(^|[^a-z])" + Regex.escape(needle) + "($|[^a-z])").containsMatchIn(haystack)

    fun parse(lines: List<OcrLine>): LabelGuess {
        val clean = lines.map { it.copy(text = it.text.trim()) }.filter { it.text.length >= 2 }
        if (clean.isEmpty()) return LabelGuess()
        val all = norm(clean.joinToString("\n") { it.text })

        val vintage = findVintage(clean)
        val grapeList = grapeNames.filter { containsWord(all, norm(it)) }
            .let { found -> found.filterNot { g -> found.any { it != g && norm(it).contains(norm(g)) } } }
        val colour = colourWords.firstOrNull { (_, words) -> words.any { containsWord(all, it) } }?.first
            ?: colourFromGrapes(grapeList)
        val place = findPlace(all)
        val appellation = findAppellation(clean) ?: place?.first?.let { key -> titleCase(key) } ?: ""
        val grapes = grapeList.joinToString(", ")

        val candidates = clean.filter { isCandidate(it.text) }
        val producerLine = candidates.firstOrNull { l -> producerWords.any { containsWord(norm(l.text), it) } }
            ?: candidates.maxByOrNull { it.height }
        val nameLine = candidates
            .filter { it !== producerLine && !norm(it.text).contains(norm(appellation).ifBlank { "\u0000" }) }
            .maxByOrNull { it.height }

        return LabelGuess(
            producer = producerLine?.text?.let(::tidy) ?: "",
            name = nameLine?.text?.let(::tidy) ?: "",
            vintage = vintage,
            colour = colour,
            appellation = appellation,
            region = place?.second ?: "",
            country = place?.third ?: "",
            grapes = grapes,
        )
    }

    /** Prefer the tallest line holding a plausible year; ignore years inside long boilerplate lines. */
    private fun findVintage(lines: List<OcrLine>): Int? {
        val year = Regex("(?<!\\d)(19[4-9]\\d|20[0-9]\\d)(?!\\d)")
        return lines
            .flatMap { l -> year.findAll(l.text).map { it.value.toInt() to l }.toList() }
            .filter { (y, _) -> y <= currentYear }
            .filterNot { (_, l) -> norm(l.text).let { t -> t.contains("depuis") || t.contains("since") || t.contains("fonde") || t.contains("founded") || t.contains("seit") } }
            .maxByOrNull { (_, l) -> l.height }
            ?.first
    }

    private fun findPlace(all: String): Triple<String, String, String>? {
        // Hyphens and spaces are treated alike ("Saint Emilion" = "Saint-Emilion").
        val text = all.replace('\n', ' ').replace('-', ' ')
        // Longest key first, so "haut-medoc" wins over "medoc", "cremant de luxembourg" over "luxembourg".
        return places.sortedByDescending { it.first.length }
            .firstOrNull { containsWord(text, it.first.replace('-', ' ')) }
    }

    private val redGrapes = setOf("cabernet sauvignon", "cabernet franc", "merlot", "pinot noir", "syrah",
        "shiraz", "grenache", "garnacha", "mourvedre", "carignan", "cinsault", "tempranillo", "sangiovese",
        "nebbiolo", "barbera", "malbec", "gamay", "zinfandel", "primitivo", "touriga nacional", "petit verdot",
        "carmenere", "pinotage", "montepulciano", "nero d'avola", "corvina", "spatburgunder")

    private fun colourFromGrapes(grapes: List<String>): String? = when {
        grapes.isEmpty() -> null
        grapes.all { norm(it) in redGrapes } -> "Red"
        grapes.none { norm(it) in redGrapes } -> "White"
        else -> null
    }

    /** "Appellation Margaux Contrôlée" -> "Margaux"; also AOC / AOP / DOC / DOCG lines. */
    private fun findAppellation(lines: List<OcrLine>): String? {
        val re = Regex("(?iu)appellation\\s+(.+?)\\s+(contr[oô]l[ée]e|prot[ée]g[ée]e)")
        for (l in lines) {
            re.find(l.text)?.let { m ->
                val v = m.groupValues[1].trim()
                if (v.isNotBlank() && v.length < 40) return titleCase(v)
            }
        }
        val re2 = Regex("^(.{3,40}?)\\s+(D\\.?O\\.?C\\.?G|D\\.?O\\.?C|D\\.?O\\.?Ca|A\\.?O\\.?C|A\\.?O\\.?P|I\\.?G\\.?P)\\.?$")
        for (l in lines) {
            re2.find(l.text.trim())?.let { return titleCase(it.groupValues[1].trim()) }
        }
        return null
    }

    private fun isCandidate(text: String): Boolean {
        val t = norm(text)
        if (boilerplate.any { t.contains(it) }) return false
        if (Regex("^[\\d\\s.,%/-]+$").matches(t)) return false // numbers only
        if (Regex("^(19|20)\\d\\d$").matches(t)) return false   // a lone vintage
        if (t.startsWith("appellation")) return false
        if (t.startsWith("grand vin") && producerWords.none { containsWord(t, it) }) return false
        return t.count { it.isLetter() } >= 3
    }

    /** Removes a trailing vintage and turns ALL CAPS into Title Case. */
    private fun tidy(s: String): String {
        val noYear = s.replace(Regex("\\s*(19|20)\\d\\d\\s*$"), "").trim()
        return if (noYear.length > 3 && noYear == noYear.uppercase()) titleCase(noYear) else noYear
    }

    private val smallWords = setOf("de", "du", "des", "la", "le", "les", "d", "di", "del", "della", "von", "und", "et", "y", "e")

    fun titleCase(s: String): String = s.lowercase().split(" ").mapIndexed { i, word ->
        if (i > 0 && word in smallWords) word
        else word.split("-").joinToString("-") { part ->
            if (part.startsWith("d'") && part.length > 2) "d'" + part.substring(2).replaceFirstChar { it.uppercase() }
            else part.replaceFirstChar { it.uppercase() }
        }
    }.joinToString(" ")
}
