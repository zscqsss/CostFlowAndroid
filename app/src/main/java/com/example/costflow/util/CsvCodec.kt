package com.example.costflow.util

/** CSV 与 iOS 版 SettingsView.buildCSV() 格式完全一致：带 BOM、逗号/引号/换行转义 */
object CsvCodec {

    const val HEADER = "日期,类型,金额,分类,账户,收付款人,备注"

    fun escape(field: String): String =
        if (field.contains(",") || field.contains("\"") || field.contains("\n")) {
            "\"" + field.replace("\"", "\"\"") + "\""
        } else field

    fun build(rows: List<List<String>>): String {
        val lines = buildList {
            add(HEADER)
            rows.forEach { row -> add(row.joinToString(",") { escape(it) }) }
        }
        return "\uFEFF" + lines.joinToString("\n")
    }

    /** 逐字符解析，兼容引号包裹、双引号转义、CRLF 与 BOM */
    fun parse(text: String): List<List<String>> {
        val source = text.removePrefix("\uFEFF")
        val rows = mutableListOf<List<String>>()
        val row = mutableListOf<String>()
        val field = StringBuilder()
        var inQuotes = false
        var i = 0
        while (i < source.length) {
            val c = source[i]
            when {
                inQuotes -> {
                    if (c == '"') {
                        if (i + 1 < source.length && source[i + 1] == '"') {
                            field.append('"')
                            i++
                        } else inQuotes = false
                    } else field.append(c)
                }
                c == '"' -> inQuotes = true
                c == ',' -> { row.add(field.toString()); field.clear() }
                c == '\n' -> {
                    row.add(field.toString()); field.clear()
                    rows.add(row.toList()); row.clear()
                }
                c == '\r' -> Unit
                else -> field.append(c)
            }
            i++
        }
        if (field.isNotEmpty() || row.isNotEmpty()) {
            row.add(field.toString())
            rows.add(row.toList())
        }
        return rows
    }
}
