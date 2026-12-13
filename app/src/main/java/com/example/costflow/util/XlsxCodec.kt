package com.example.costflow.util

import android.util.Xml
import org.xmlpull.v1.XmlPullParser
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.StringReader
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

/**
 * 最小可用的 OOXML(xlsx) 读写，零第三方依赖。
 * 一个文件两个 sheet：「账单」+「借还往来」，避免备份导出两份表。
 * 单元格统一 inlineStr（金额写数值），因此不需要 sharedStrings 即可写出；
 * 读取侧则兼容 Excel/WPS 另存产生的 sharedStrings、inlineStr、数值与 str 等形式。
 */
object XlsxCodec {

    const val SHEET_BILLS = "账单"
    const val SHEET_LOANS = "借还往来"
    const val LOAN_HEADER = "日期,借款人,类型,金额,备注,约定还款日"
    const val MIME = "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"

    private const val MAIN_NS = "http://schemas.openxmlformats.org/spreadsheetml/2006/main"
    private const val REL_NS = "http://schemas.openxmlformats.org/officeDocument/2006/relationships"
    private const val PKG_REL_NS = "http://schemas.openxmlformats.org/package/2006/relationships"
    private const val XML_DECL = "<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>"

    data class BackupSheets(
        val bills: List<List<String>>,
        val loans: List<List<String>>
    )

    /** 用文件魔数区分 xlsx 与 CSV（CSV 兼容 iOS 原版导出） */
    fun isXlsx(bytes: ByteArray): Boolean =
        bytes.size >= 4 && bytes[0] == 0x50.toByte() && bytes[1] == 0x4B.toByte() &&
            bytes[2] == 0x03.toByte() && bytes[3] == 0x04.toByte()

    // ---------------------------------------------------------------- 写

    /**
     * @param billRows 7 列：日期,类型,金额,分类,账户,收付款人,备注
     * @param loanRows 6 列：日期,借款人,类型,金额,备注,约定还款日
     */
    fun build(
        billRows: List<List<String>>,
        loanRows: List<List<String>>,
        billHeader: String = CsvCodec.HEADER,
        loanHeader: String = LOAN_HEADER
    ): ByteArray {
        val out = ByteArrayOutputStream()
        ZipOutputStream(out).use { zip ->
            put(zip, "[Content_Types].xml", contentTypes())
            put(zip, "_rels/.rels", rootRels())
            put(zip, "xl/workbook.xml", workbook())
            put(zip, "xl/_rels/workbook.xml.rels", workbookRels())
            put(zip, "xl/styles.xml", styles())
            put(zip, "xl/worksheets/sheet1.xml", sheet(billHeader.split(','), billRows, 2))
            put(zip, "xl/worksheets/sheet2.xml", sheet(loanHeader.split(','), loanRows, 3))
        }
        return out.toByteArray()
    }

    private fun put(zip: ZipOutputStream, name: String, content: String) {
        zip.putNextEntry(ZipEntry(name))
        zip.write(content.toByteArray(Charsets.UTF_8))
        zip.closeEntry()
    }

    private fun contentTypes() = XML_DECL +
        "<Types xmlns=\"http://schemas.openxmlformats.org/package/2006/content-types\">" +
        "<Default Extension=\"rels\" ContentType=\"application/vnd.openxmlformats-package.relationships+xml\"/>" +
        "<Default Extension=\"xml\" ContentType=\"application/xml\"/>" +
        "<Override PartName=\"/xl/workbook.xml\" ContentType=\"application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml\"/>" +
        "<Override PartName=\"/xl/worksheets/sheet1.xml\" ContentType=\"application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml\"/>" +
        "<Override PartName=\"/xl/worksheets/sheet2.xml\" ContentType=\"application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml\"/>" +
        "<Override PartName=\"/xl/styles.xml\" ContentType=\"application/vnd.openxmlformats-officedocument.spreadsheetml.styles+xml\"/>" +
        "</Types>"

    private fun rootRels() = XML_DECL +
        "<Relationships xmlns=\"$PKG_REL_NS\">" +
        "<Relationship Id=\"rId1\" Type=\"$REL_NS/officeDocument\" Target=\"xl/workbook.xml\"/>" +
        "</Relationships>"

    private fun workbook() = XML_DECL +
        "<workbook xmlns=\"$MAIN_NS\" xmlns:r=\"$REL_NS\">" +
        "<sheets>" +
        "<sheet name=\"$SHEET_BILLS\" sheetId=\"1\" r:id=\"rId1\"/>" +
        "<sheet name=\"$SHEET_LOANS\" sheetId=\"2\" r:id=\"rId2\"/>" +
        "</sheets></workbook>"

    private fun workbookRels() = XML_DECL +
        "<Relationships xmlns=\"$PKG_REL_NS\">" +
        "<Relationship Id=\"rId1\" Type=\"$REL_NS/worksheet\" Target=\"worksheets/sheet1.xml\"/>" +
        "<Relationship Id=\"rId2\" Type=\"$REL_NS/worksheet\" Target=\"worksheets/sheet2.xml\"/>" +
        "<Relationship Id=\"rId3\" Type=\"$REL_NS/styles\" Target=\"styles.xml\"/>" +
        "</Relationships>"

    private fun styles() = XML_DECL +
        "<styleSheet xmlns=\"$MAIN_NS\">" +
        "<fonts count=\"2\">" +
        "<font><sz val=\"11\"/><name val=\"Calibri\"/></font>" +
        "<font><b/><sz val=\"11\"/><name val=\"Calibri\"/></font>" +
        "</fonts>" +
        "<fills count=\"2\"><fill><patternFill patternType=\"none\"/></fill>" +
        "<fill><patternFill patternType=\"gray125\"/></fill></fills>" +
        "<borders count=\"1\"><border><left/><right/><top/><bottom/><diagonal/></border></borders>" +
        "<cellStyleXfs count=\"1\"><xf numFmtId=\"0\" fontId=\"0\" fillId=\"0\" borderId=\"0\"/></cellStyleXfs>" +
        "<cellXfs count=\"2\">" +
        "<xf numFmtId=\"0\" fontId=\"0\" fillId=\"0\" borderId=\"0\" xfId=\"0\"/>" +
        "<xf numFmtId=\"0\" fontId=\"1\" fillId=\"0\" borderId=\"0\" xfId=\"0\" applyFont=\"1\"/>" +
        "</cellXfs>" +
        "<cellStyles count=\"1\"><cellStyle name=\"Normal\" xfId=\"0\" builtinId=\"0\"/></cellStyles>" +
        "</styleSheet>"

    /** [amountColumn] 指定金额列（0 基），该列写数值便于在 Excel 里直接编辑 */
    private fun sheet(header: List<String>, rows: List<List<String>>, amountColumn: Int): String {
        val sb = StringBuilder(XML_DECL)
        sb.append("<worksheet xmlns=\"$MAIN_NS\">")
        sb.append("<sheetViews><sheetView workbookViewId=\"0\"/></sheetViews>")
        sb.append("<sheetFormatPr defaultRowHeight=\"15\"/>")
        sb.append("<cols><col min=\"1\" max=\"").append(header.size.coerceAtLeast(1))
            .append("\" width=\"20\" customWidth=\"1\"/></cols>")
        sb.append("<sheetData>")
        appendRow(sb, 1, header, -1, true)
        rows.forEachIndexed { i, row -> appendRow(sb, i + 2, row, amountColumn, false) }
        sb.append("</sheetData></worksheet>")
        return sb.toString()
    }

    private fun appendRow(
        sb: StringBuilder,
        rowNumber: Int,
        values: List<String>,
        amountColumn: Int,
        bold: Boolean
    ) {
        sb.append("<row r=\"").append(rowNumber).append("\">")
        values.forEachIndexed { col, raw ->
            val value = sanitize(raw)
            val ref = columnName(col) + rowNumber
            val style = if (bold) " s=\"1\"" else ""
            if (col == amountColumn && !bold && value.toDoubleOrNull() != null) {
                sb.append("<c r=\"").append(ref).append("\"").append(style)
                    .append("><v>").append(value).append("</v></c>")
            } else {
                sb.append("<c r=\"").append(ref).append("\"").append(style)
                    .append(" t=\"inlineStr\"><is><t xml:space=\"preserve\">")
                    .append(escapeXml(value))
                    .append("</t></is></c>")
            }
        }
        sb.append("</row>")
    }

    private fun columnName(index: Int): String {
        var n = index + 1
        val sb = StringBuilder()
        while (n > 0) {
            val rem = (n - 1) % 26
            sb.insert(0, ('A'.code + rem).toChar())
            n = (n - 1) / 26
        }
        return sb.toString()
    }

    private fun escapeXml(s: String): String = buildString(s.length) {
        for (c in s) when (c) {
            '&' -> append("&amp;")
            '<' -> append("&lt;")
            '>' -> append("&gt;")
            '"' -> append("&quot;")
            '\'' -> append("&apos;")
            else -> append(c)
        }
    }

    /** 去掉 XML 1.0 不允许的控制字符，避免备注里的特殊字符破坏文件 */
    private fun sanitize(s: String): String = buildString(s.length) {
        for (c in s) {
            val code = c.code
            if (code == 0x9 || code == 0xA || code == 0xD || code in 0x20..0xD7FF ||
                code in 0xE000..0xFFFD
            ) append(c)
        }
    }

    // ---------------------------------------------------------------- 读

    fun parse(bytes: ByteArray): BackupSheets {
        val parts = HashMap<String, String>()
        ZipInputStream(ByteArrayInputStream(bytes)).use { zip ->
            while (true) {
                val entry = zip.nextEntry ?: break
                val name = entry.name.trimStart('/')
                if (!entry.isDirectory && (name.endsWith(".xml") || name.endsWith(".rels"))) {
                    parts[name] = zip.readBytes().toString(Charsets.UTF_8)
                }
                zip.closeEntry()
            }
        }

        val shared = parts["xl/sharedStrings.xml"]?.let(::readSharedStrings).orEmpty()
        val rels = readRelationships(parts["xl/_rels/workbook.xml.rels"].orEmpty())
        val sheetByName = HashMap<String, String>()
        val sheetOrder = mutableListOf<String>()

        val workbookXml = parts["xl/workbook.xml"].orEmpty()
        if (workbookXml.isNotEmpty()) {
            eachTag(workbookXml) { parser, tag ->
                if (tag == "sheet" && parser.eventType == XmlPullParser.START_TAG) {
                    val name = parser.getAttributeValue(null, "name") ?: return@eachTag
                    val rid = parser.getAttributeValue(null, "r:id")
                        ?: parser.getAttributeValue(REL_NS, "id") ?: return@eachTag
                    val target = rels[rid] ?: return@eachTag
                    val path = if (target.startsWith("/")) target.trimStart('/') else "xl/$target"
                    sheetByName[name] = path
                    sheetOrder.add(path)
                }
            }
        }

        fun rowsOf(name: String, fallbackIndex: Int): List<List<String>> {
            val path = sheetByName[name] ?: sheetOrder.getOrNull(fallbackIndex)
                ?: "xl/worksheets/sheet${fallbackIndex + 1}.xml"
            val xml = parts[path] ?: return emptyList()
            return readSheet(xml, shared)
        }
        return BackupSheets(rowsOf(SHEET_BILLS, 0), rowsOf(SHEET_LOANS, 1))
    }

    private fun readRelationships(xml: String): Map<String, String> {
        if (xml.isEmpty()) return emptyMap()
        val result = HashMap<String, String>()
        eachTag(xml) { parser, tag ->
            if (tag == "Relationship" && parser.eventType == XmlPullParser.START_TAG) {
                val id = parser.getAttributeValue(null, "Id") ?: return@eachTag
                val target = parser.getAttributeValue(null, "Target") ?: return@eachTag
                result[id] = target
            }
        }
        return result
    }

    private fun readSharedStrings(xml: String): List<String> {
        val result = mutableListOf<String>()
        val parser = Xml.newPullParser().apply { setInput(StringReader(xml)) }
        val buf = StringBuilder()
        var inSi = false
        while (parser.eventType != XmlPullParser.END_DOCUMENT) {
            when (parser.eventType) {
                XmlPullParser.START_TAG -> if (parser.name == "si") { inSi = true; buf.clear() }
                XmlPullParser.TEXT -> if (inSi) buf.append(parser.text)
                XmlPullParser.END_TAG -> if (parser.name == "si") { result.add(buf.toString()); inSi = false }
            }
            parser.next()
        }
        return result
    }

    /** 宽松解析 worksheet：按 r 属性定位列，缺失单元格补空串 */
    private fun readSheet(xml: String, shared: List<String>): List<List<String>> {
        val rows = mutableListOf<List<String>>()
        val parser = Xml.newPullParser().apply { setInput(StringReader(xml)) }
        var cells = mutableMapOf<Int, String>()
        var cellIndex = 0
        var cellType = ""
        val value = StringBuilder()
        var capturing = false

        fun finishCell() {
            if (cellIndex < 0) return
            val text = if (cellType == "s") {
                shared.getOrNull(value.toString().trim().toIntOrNull() ?: -1).orEmpty()
            } else value.toString()
            cells[cellIndex] = text
        }

        while (parser.eventType != XmlPullParser.END_DOCUMENT) {
            when (parser.eventType) {
                XmlPullParser.START_TAG -> when (parser.name) {
                    "row" -> cells = mutableMapOf()
                    "c" -> {
                        val ref = parser.getAttributeValue(null, "r")
                        cellIndex = if (ref.isNullOrEmpty()) cells.size else columnIndex(ref)
                        cellType = parser.getAttributeValue(null, "t").orEmpty()
                        value.clear()
                        capturing = false
                    }
                    "v", "t" -> capturing = true
                }
                XmlPullParser.TEXT -> if (capturing) value.append(parser.text)
                XmlPullParser.END_TAG -> when (parser.name) {
                    "v", "t" -> capturing = false
                    "c" -> finishCell()
                    "row" -> {
                        val max = cells.keys.maxOrNull() ?: -1
                        rows.add(List(max + 1) { cells[it].orEmpty() })
                    }
                }
            }
            parser.next()
        }
        return rows
    }

    private fun columnIndex(ref: String): Int {
        var n = 0
        for (c in ref) {
            if (c in 'A'..'Z' || c in 'a'..'z') {
                n = n * 26 + (c.uppercaseChar() - 'A' + 1)
            } else break
        }
        return (n - 1).coerceAtLeast(0)
    }

    private inline fun eachTag(xml: String, block: (XmlPullParser, String) -> Unit) {
        val parser = Xml.newPullParser().apply { setInput(StringReader(xml)) }
        while (parser.eventType != XmlPullParser.END_DOCUMENT) {
            if (parser.eventType == XmlPullParser.START_TAG) block(parser, parser.name)
            parser.next()
        }
    }
}
