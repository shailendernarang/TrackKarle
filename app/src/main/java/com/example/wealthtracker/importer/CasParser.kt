package com.example.wealthtracker.importer

/** One mutual-fund holding read from a Consolidated Account Statement. */
data class CasHolding(
    val folio: String,
    val schemeName: String,
    val isin: String,
    val units: Double,
    val nav: Double?,
    val navDate: String?,
    val costValue: Double?,
    val marketValue: Double
)

/**
 * Reads the text of a CAMS / KFintech **detailed** Consolidated Account
 * Statement (the PDF mailed after a CAS request) and returns the closing
 * position of each scheme.
 *
 * Pure Kotlin with no Android dependencies, so it can be unit tested.
 * The PDF → text step lives in [CasPdfReader].
 */
object CasParser {

    private val FOLIO = Regex("""Folio\s*No\s*[:.]?\s*([0-9A-Za-z]+(?:\s*/\s*[0-9A-Za-z]+)?)""", RegexOption.IGNORE_CASE)
    private val ISIN = Regex("""ISIN\s*:?\s*(IN[A-Z0-9]{10})""", RegexOption.IGNORE_CASE)
    private val SCHEME_CODE_PREFIX = Regex("""^[A-Za-z0-9]{2,12}-\s*""")
    private val CLOSING_UNITS = Regex("""Closing\s+Unit\s+Balance\s*:?\s*(-?[\d,]+\.?\d*)""", RegexOption.IGNORE_CASE)
    private val NAV = Regex("""NAV\s+on\s+(\d{1,2}-[A-Za-z]{3}-\d{4})\s*:?\s*(?:INR|Rs\.?|₹)?\s*([\d,]+\.?\d*)""", RegexOption.IGNORE_CASE)
    private val COST = Regex("""(?:Total\s+)?Cost\s+Value\s*:?\s*(?:INR|Rs\.?|₹)?\s*([\d,]+\.?\d*)""", RegexOption.IGNORE_CASE)
    private val MARKET = Regex("""(?:Market\s+Value|Valuation)\s+on\s+\d{1,2}-[A-Za-z]{3}-\d{4}\s*:?\s*(?:INR|Rs\.?|₹)?\s*([\d,]+\.?\d*)""", RegexOption.IGNORE_CASE)

    fun parse(text: String): List<CasHolding> {
        val lines = text.lines().map { it.replace('\u00A0', ' ').trim() }.filter { it.isNotEmpty() }
        val out = mutableListOf<CasHolding>()

        var folio: String? = null
        var scheme: String? = null
        var isin: String? = null

        var i = 0
        while (i < lines.size) {
            val line = lines[i]

            FOLIO.find(line)?.let { m ->
                folio = m.groupValues[1].replace(" ", "")
                scheme = null; isin = null
            }

            ISIN.find(line)?.let { m ->
                isin = m.groupValues[1].uppercase()
                var raw = line.substring(0, m.range.first)
                // Scheme name wrapped onto the previous line
                if (!SCHEME_CODE_PREFIX.containsMatchIn(raw) && i > 0 && SCHEME_CODE_PREFIX.containsMatchIn(lines[i - 1]) &&
                    FOLIO.find(lines[i - 1]) == null
                ) {
                    raw = lines[i - 1] + " " + raw
                }
                scheme = cleanSchemeName(raw)
            }

            val closing = CLOSING_UNITS.find(line)
            if (closing != null) {
                // Values can be on the same line or spill onto the next two
                val window = (i until minOf(i + 3, lines.size)).joinToString(" ") { lines[it] }
                val units = closing.groupValues[1].toAmount()
                val navMatch = NAV.find(window)
                val nav = navMatch?.groupValues?.get(2)?.toAmount()
                val navDate = navMatch?.groupValues?.get(1)
                val cost = COST.find(window)?.groupValues?.get(1)?.toAmount()
                var market = MARKET.find(window)?.groupValues?.get(1)?.toAmount()
                if (market == null && units != null && nav != null) market = units * nav

                val f = folio; val s = scheme; val code = isin
                if (f != null && s != null && code != null && units != null && units > 0.0005 && market != null) {
                    out += CasHolding(
                        folio = f,
                        schemeName = s,
                        isin = code,
                        units = units,
                        nav = nav,
                        navDate = navDate,
                        costValue = cost,
                        marketValue = market
                    )
                }
                scheme = null; isin = null
            }
            i++
        }
        // Same folio + ISIN can only appear once; keep the last (latest) one
        return out.associateBy { it.folio + "|" + it.isin }.values.toList()
    }

    internal fun cleanSchemeName(raw: String): String {
        var s = raw.trim()
        s = SCHEME_CODE_PREFIX.replace(s, "")
        s = s.replace(Regex("""\((?:Non-Demat|Demat)\)""", RegexOption.IGNORE_CASE), "")
        s = s.replace(Regex("""\(\s*(?:formerly|erstwhile)[^)]*\)""", RegexOption.IGNORE_CASE), "")
        s = s.replace(Regex("""\s+"""), " ")
        s = s.trim().trimEnd('-', ' ', ':').trim()
        return s
    }

    private fun String.toAmount(): Double? = replace(",", "").toDoubleOrNull()
}
