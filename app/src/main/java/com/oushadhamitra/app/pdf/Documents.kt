package com.oushadhamitra.app.pdf

import android.content.Context
import android.graphics.*
import android.graphics.pdf.*
import android.net.Uri
import android.os.ParcelFileDescriptor
import com.oushadhamitra.app.data.*
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.text.*
import java.io.*

fun Context.copyLocal(uri: Uri): File {
    val f = File(filesDir, uid())
    try {
        contentResolver.openInputStream(uri)!!.use { input ->
            f.outputStream().use { out ->
                val buf = ByteArray(16384)
                var total = 0
                while (true) {
                    val n = input.read(buf)
                    if (n < 0) break
                    total += n
                    require(total <= 12 * 1024 * 1024) { "12 MB maximum" }
                    out.write(buf, 0, n)
                }
                require(total > 0)
            }
        }
        return f
    } catch (e: Exception) {
        f.delete()
        throw e
    }
}

fun <T> render(path: String, block: (PdfRenderer) -> T): T =
    ParcelFileDescriptor.open(File(path), ParcelFileDescriptor.MODE_READ_ONLY).use { fd ->
        PdfRenderer(fd).use(block)
    }

fun Context.readPdf(uri: Uri): Prescription {
    val f = copyLocal(uri)
    try {
        require(f.inputStream().use { String(it.readBytesHeader()) } == "%PDF-")
        render(f.path) { require(it.pageCount in 1..80) }
        val text =
            runCatching {
                    PDDocument.load(f).use { d ->
                        require(!d.isEncrypted)
                        val out =
                            object : Writer() {
                                val result = StringBuilder()

                                override fun write(c: CharArray, off: Int, len: Int) {
                                    require(result.length + len <= 300000)
                                    result.append(c, off, len)
                                }

                                override fun flush() {}

                                override fun close() {}
                            }
                        PDFTextStripper().writeText(d, out)
                        out.result.toString()
                    }
                }
                .getOrDefault("")
        return Prescription(uid(), f.path, text)
    } catch (e: Exception) {
        f.delete()
        throw e
    }
}

private fun InputStream.readBytesHeader() = ByteArray(5).also { require(read(it) == 5) }

data class Page(val image: Bitmap, val count: Int)

fun page(path: String, index: Int) =
    render(path) { pdf ->
        pdf.openPage(index).use { p ->
            require(p.width > 0 && p.height > 0 && p.width.toFloat() / p.height in 0.2f..5f)
            val scale = 2000f / maxOf(p.width, p.height)
            val b =
                Bitmap.createBitmap(
                    maxOf(1, (p.width * scale).toInt()),
                    maxOf(1, (p.height * scale).toInt()),
                    Bitmap.Config.ARGB_8888,
                )
            b.eraseColor(Color.WHITE)
            p.render(b, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
            Page(b, pdf.pageCount)
        }
    }

fun matches(doc: Prescription, med: String, query: String): List<PdfHighlight> {
    require(query.isNotBlank())
    val hits = mutableListOf<PdfHighlight>()
    PDDocument.load(File(doc.path)).use { pdf ->
        val reader =
            object : PDFTextStripper() {
                override fun writeString(text: String, pos: MutableList<TextPosition>) {
                    val page = pdf.getPage(currentPageNo - 1)
                    if (
                        page.rotation != 0 ||
                            pos.any { it.dir != 0f } ||
                            pos.joinToString("") { it.unicode } != text ||
                            text.length != pos.size
                    )
                        return
                    val w = page.cropBox.width
                    val h = page.cropBox.height
                    Regex(Regex.escape(query), RegexOption.IGNORE_CASE).findAll(text).forEach {
                        match ->
                        val chars = pos.slice(match.range)
                        val x = chars.minOf { it.xDirAdj } / w
                        val y =
                            (chars.minOf { it.yDirAdj - it.heightDir * 1.4f } / h).coerceAtLeast(0f)
                        val right = chars.maxOf { it.xDirAdj + it.widthDirAdj } / w
                        val bottom = chars.maxOf { it.yDirAdj + it.heightDir * .4f } / h
                        if (
                            x >= 0 &&
                                right <= 1 &&
                                bottom <= 1 &&
                                right > x &&
                                bottom > y &&
                                hits.size < 200
                        )
                            hits.add(
                                PdfHighlight(
                                    uid(),
                                    doc.id,
                                    med,
                                    currentPageNo - 1,
                                    x,
                                    y,
                                    right - x,
                                    bottom - y,
                                    0x66FFCC00,
                                    match.value,
                                )
                            )
                    }
                }
            }
        reader.writeText(
            pdf,
            object : Writer() {
                override fun write(c: CharArray, o: Int, n: Int) {}

                override fun flush() {}

                override fun close() {}
            },
        )
    }
    return hits
}

fun Context.report(uri: Uri, rows: List<String>) {
    val doc = PdfDocument()
    try {
        val paint = Paint().apply { textSize = 13f }
        (listOf("Oushadha Mitra   /   User reports only • intake unverified") + rows)
            .flatMap { it.chunked(65) }
            .chunked(36)
            .forEachIndexed { i, lines ->
                val p = doc.startPage(PdfDocument.PageInfo.Builder(595, 842, i + 1).create())
                lines.forEachIndexed { j, line ->
                    p.canvas.drawText(line, 32f, 42f + j * 21f, paint)
                }
                doc.finishPage(p)
            }
        contentResolver.openOutputStream(uri, "wt")!!.use { doc.writeTo(it) }
    } finally {
        doc.close()
    }
}
