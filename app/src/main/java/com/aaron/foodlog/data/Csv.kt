package com.aaron.foodlog.data

object Csv {
    /** RFC-4180-ish parser: quoted fields, escaped quotes, CRLF, UTF-8 BOM. Blank rows dropped. */
    fun parse(text: String): List<List<String>> {
        val s = text.removePrefix("﻿")
        val rows = mutableListOf<List<String>>()
        var row = mutableListOf<String>()
        val field = StringBuilder()
        var inQuotes = false
        var i = 0
        while (i < s.length) {
            val ch = s[i]
            if (inQuotes) {
                if (ch == '"') {
                    if (i + 1 < s.length && s[i + 1] == '"') {
                        field.append('"'); i++
                    } else {
                        inQuotes = false
                    }
                } else {
                    field.append(ch)
                }
            } else {
                when (ch) {
                    '"' -> inQuotes = true
                    ',' -> { row.add(field.toString()); field.clear() }
                    '\r' -> Unit
                    '\n' -> {
                        row.add(field.toString()); field.clear()
                        rows.add(row); row = mutableListOf()
                    }
                    else -> field.append(ch)
                }
            }
            i++
        }
        if (field.isNotEmpty() || row.isNotEmpty()) {
            row.add(field.toString())
            rows.add(row)
        }
        return rows.filter { r -> r.any { it.isNotBlank() } }
    }

    private fun esc(v: String): String =
        if (v.any { it == ',' || it == '"' || it == '\n' || it == '\r' }) "\"" + v.replace("\"", "\"\"") + "\"" else v

    fun line(vararg values: Any?): String = values.joinToString(",") { esc(it?.toString() ?: "") }
}

data class FoodRow(
    val name: String,
    val serving: String,
    val kcal: Double,
    val protein: Double,
    val carbs: Double,
    val fat: Double,
    val fiber: Double,
    /** Measurement unit, if the CSV gave one (measure column) or it could be inferred ("100 g"). */
    val measure: Measure?,
    /** Amount of [measure] the nutrition values describe. */
    val base: Double?,
    /** True if measure came from an explicit column (applied to existing foods on re-import). */
    val measureExplicit: Boolean,
)

data class ParsedFoods(val rows: List<FoodRow>, val problems: List<String>, val fatal: String? = null)

object FoodCsv {
    private fun norm(h: String) = h.lowercase().filter { it.isLetterOrDigit() }

    /** Exact header match first, then the first header starting with one of the prefixes. */
    private fun find(headers: List<String>, exact: List<String>, prefixes: List<String> = emptyList()): Int {
        val e = headers.indexOfFirst { it in exact }
        if (e >= 0) return e
        return headers.indexOfFirst { h -> prefixes.any { h.startsWith(it) } }
    }

    private fun num(s: String?): Double? {
        if (s == null) return null
        val cleaned = s.filter { it.isDigit() || it == '.' || it == '-' }
        return cleaned.toDoubleOrNull()
    }

    private val amountUnit = Regex("""^\s*(\d+(?:\.\d+)?)\s*([A-Za-z]+)\.?\s*$""")

    /** "100 g" -> (GRAM, 100). Only weight/volume units; "1 cup" returns null. */
    private fun inferMeasure(serving: String): Pair<Measure, Double>? {
        val m = amountUnit.matchEntire(serving) ?: return null
        val measure = Measure.parse(m.groupValues[2]) ?: return null
        if (measure.isServing) return null
        val amt = m.groupValues[1].toDoubleOrNull()?.takeIf { it > 0 } ?: return null
        return measure to amt
    }

    /** Amount from a serving string if its unit matches [measure] ("150 g" with GRAM -> 150). */
    private fun inferAmount(serving: String, measure: Measure): Double? =
        inferMeasure(serving)?.takeIf { it.first == measure }?.second

    fun parseFoods(text: String): ParsedFoods {
        val table = Csv.parse(text)
        if (table.isEmpty()) return ParsedFoods(emptyList(), emptyList(), "The file is empty.")
        val headers = table.first().map(::norm)

        val iName = find(headers, listOf("name", "food", "foodname", "item", "itemname", "fooditem", "description"))
        val iKcal = find(headers, listOf("calories", "kcal", "cal", "cals", "energy", "energykcal", "calorieskcal"), listOf("calor", "kcal"))
        val iProt = find(headers, listOf("protein", "proteing", "proteingrams"), listOf("protein"))
        val iCarb = find(headers, listOf("carbs", "carbsg", "carb", "carbohydrate", "carbohydrates", "carbohydratesg", "totalcarbs", "totalcarbohydrate"), listOf("carb", "totalcarb"))
        val iFat = find(headers, listOf("fat", "fatg", "totalfat", "totalfatg"), listOf("fat", "totalfat"))
        val iFiber = find(headers, listOf("fiber", "fibre", "fiberg", "dietaryfiber"), listOf("fiber", "fibre", "dietaryfib"))
        val iServDesc = find(headers, listOf("serving", "servingdesc", "servingdescription", "portion", "servingsizedesc"))
        val iServSize = find(headers, listOf("servingsize", "servingqty", "qty", "quantity", "amount", "size"))
        val iServUnit = find(headers, listOf("servingunit", "unit", "units", "uom"))
        val iMeasure = find(headers, listOf("measure", "measurement", "measuredby", "measuretype", "logby", "logunit"))
        val iPer = find(headers, listOf("per", "basis", "baseamount", "nutritionper", "peramount"))

        if (iName < 0 || iKcal < 0) {
            return ParsedFoods(
                emptyList(), emptyList(),
                "The first row must be a header with at least a 'name' column and a 'calories' column.",
            )
        }

        val rows = mutableListOf<FoodRow>()
        val problems = mutableListOf<String>()
        table.drop(1).forEachIndexed { idx, r ->
            val lineNo = idx + 2
            fun cell(i: Int) = if (i >= 0) r.getOrNull(i)?.trim().orEmpty() else ""
            val name = cell(iName)
            if (name.isEmpty()) { problems += "Line $lineNo: no name"; return@forEachIndexed }
            val kcal = num(cell(iKcal))
            if (kcal == null) { problems += "Line $lineNo ($name): calories missing or not a number"; return@forEachIndexed }
            val serving = cell(iServDesc).ifEmpty {
                listOf(cell(iServSize), cell(iServUnit)).filter { it.isNotEmpty() }.joinToString(" ")
            }
            // Measurement: explicit column wins; otherwise infer from a serving like "100 g".
            val measureText = cell(iMeasure)
            val perAmount = num(cell(iPer))?.takeIf { it > 0 }
            val measure: Measure?
            val base: Double?
            val explicit = measureText.isNotEmpty()
            if (explicit) {
                val parsed = Measure.parse(measureText)
                if (parsed == null) problems += "Line $lineNo ($name): measure '$measureText' not recognized, using servings"
                val m = parsed ?: Measure.SERVING
                measure = m
                base = perAmount ?: inferAmount(serving, m) ?: m.defaultBase
            } else {
                val inferred = inferMeasure(serving)
                measure = inferred?.first
                base = if (inferred == null) null else (perAmount ?: inferred.second)
            }
            rows += FoodRow(
                name = name,
                serving = serving,
                kcal = kcal,
                protein = num(cell(iProt)) ?: 0.0,
                carbs = num(cell(iCarb)) ?: 0.0,
                fat = num(cell(iFat)) ?: 0.0,
                fiber = num(cell(iFiber)) ?: 0.0,
                measure = measure,
                base = base,
                measureExplicit = explicit,
            )
        }
        return ParsedFoods(rows, problems)
    }
}
