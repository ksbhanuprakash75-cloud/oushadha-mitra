package com.oushadhamitra.app.presentation

import android.content.*
import androidx.activity.result.contract.ActivityResultContracts.*
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.*
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.*
import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import com.oushadhamitra.app.R
import com.oushadhamitra.app.alarm.*
import com.oushadhamitra.app.core.*
import com.oushadhamitra.app.data.*
import com.oushadhamitra.app.domain.*
import com.oushadhamitra.app.pdf.*
import java.time.*
import kotlinx.coroutines.*

@Composable
fun Viewer(v: Model, editing: Boolean, go: (String) -> Unit) {
    val meds by v.meds.collectAsState()
    val docs by v.docs.collectAsState()
    val m = meds.find { it.id == v.focus } ?: return
    val doc = docs.find { it.id == m.doc } ?: return
    Title(m.name)
    DocumentPage(doc, v, m, editing)
    if (!editing) Act("Edit highlights") { go("Highlights") }
}

@Composable
fun DocumentPage(doc: Prescription, v: Model, m: Medicine?, editing: Boolean) {
    val all by v.marks.collectAsState()
    val marks = all.filter { it.medicine == m?.id && it.document == doc.id }
    var index by rememberSaveable(doc.id) { mutableIntStateOf(marks.firstOrNull()?.page ?: 0) }
    LaunchedEffect(marks.firstOrNull()?.id) { marks.firstOrNull()?.let { index = it.page } }
    var query by rememberSaveable { mutableStateOf(m?.name.orEmpty()) }
    var hits by remember { mutableStateOf(listOf<PdfHighlight>()) }
    var at by remember { mutableIntStateOf(0) }
    var drawing by remember { mutableStateOf(false) }
    var begin by remember { mutableStateOf(Offset.Zero) }
    var end by remember { mutableStateOf(Offset.Zero) }
    var selected by remember { mutableStateOf<PdfHighlight?>(null) }
    var green by remember { mutableStateOf(false) }
    val result by
        produceState<Result<Page>?>(null, doc.id, index) {
            value = null
            value = withContext(Dispatchers.IO) { runCatching { page(doc.path, index) } }
        }
    val loaded = result?.getOrNull()
    if (loaded != null) {
        var zoom by remember(index) { mutableFloatStateOf(1f) }
        var pan by remember(index) { mutableStateOf(Offset.Zero) }
        val bitmap = loaded.image.asImageBitmap()
        Box(
            Modifier.fillMaxWidth()
                .aspectRatio(bitmap.width.toFloat() / bitmap.height)
                .graphicsLayer { clip = true }
        ) {
            Canvas(
                Modifier.fillMaxSize()
                    .graphicsLayer {
                        scaleX = zoom
                        scaleY = zoom
                        translationX = pan.x
                        translationY = pan.y
                    }
                    .pointerInput(drawing, index, green, query, selected) {
                        if (!drawing)
                            detectTransformGestures { _, move, factor, _ ->
                                zoom = (zoom * factor).coerceIn(1f, 6f)
                                val limit =
                                    Offset(
                                        size.width * (zoom - 1) / 2,
                                        size.height * (zoom - 1) / 2,
                                    )
                                pan =
                                    Offset(
                                        (pan.x + move.x).coerceIn(-limit.x, limit.x),
                                        (pan.y + move.y).coerceIn(-limit.y, limit.y),
                                    )
                            }
                        else
                            detectDragGestures(
                                onDragStart = {
                                    begin = it
                                    end = it
                                },
                                onDragEnd = {
                                    val a = Rect(begin, end)
                                    val x =
                                        minOf(a.left, a.right).coerceIn(0f, size.width.toFloat()) /
                                            size.width
                                    val y =
                                        minOf(a.top, a.bottom).coerceIn(0f, size.height.toFloat()) /
                                            size.height
                                    val w =
                                        maxOf(a.left, a.right).coerceAtMost(size.width.toFloat()) /
                                            size.width - x
                                    val h =
                                        maxOf(a.top, a.bottom).coerceAtMost(size.height.toFloat()) /
                                            size.height - y
                                    if (w > .005 && h > .005 && m != null) {
                                        val mark =
                                            PdfHighlight(
                                                selected?.id ?: uid(),
                                                doc.id,
                                                m.id,
                                                index,
                                                x,
                                                y,
                                                w,
                                                h,
                                                if (green) 0x6600CC77 else 0x66FFCC00,
                                                query,
                                            )
                                        v.runJob { v.dao.put(mark) }
                                    }
                                    selected = null
                                    drawing = false
                                },
                            ) { change, _ ->
                                change.consume()
                                end = change.position
                            }
                    }
            ) {
                drawImage(
                    bitmap,
                    dstSize =
                        androidx.compose.ui.unit.IntSize(size.width.toInt(), size.height.toInt()),
                )
                (marks + hits)
                    .filter { it.page == index }
                    .forEach {
                        drawRect(
                            Color(it.color),
                            Offset(it.x * size.width, it.y * size.height),
                            Size(it.width * size.width, it.height * size.height),
                        )
                    }
                if (drawing)
                    drawRect(
                        Color(0x669966FF),
                        Offset(minOf(begin.x, end.x), minOf(begin.y, end.y)),
                        Size(kotlin.math.abs(begin.x - end.x), kotlin.math.abs(begin.y - end.y)),
                    )
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            TextButton({ index-- }, enabled = index > 0) {
                Text(stringResource(R.string.action_52))
            }
            Text("${index+1} / ${loaded.count}")
            TextButton({ index++ }, enabled = index + 1 < loaded.count) {
                Text(stringResource(R.string.action_53))
            }
        }
        Text("Pinch to zoom • drag to move")
    } else if (result == null) CircularProgressIndicator() else Text("Page unavailable")
    Field("Search or highlight label", query) {
        query = it
        hits = emptyList()
    }
    Act(stringResource(R.string.action_51)) {
        v.runJob({
            if (hits.isEmpty()) v.message = "No reliable text match. Use manual highlighting."
            else index = hits.first().page
        }) {
            hits = matches(doc, m?.id.orEmpty(), query)
            at = 0
        }
    }
    if (hits.isNotEmpty()) {
        Act("Next match · ${at+1}/${hits.size}") {
            at = (at + 1) % hits.size
            index = hits[at].page
        }
        if (editing)
            Act("Save this match") {
                val mark = hits[at]
                v.runJob { v.dao.put(mark) }
            }
    }
    if (editing) {
        Act(if (green) "Color · Green" else "Color · Yellow") { green = !green }
        Act(if (drawing) "Cancel drawing" else "Draw rectangle", true) {
            drawing = !drawing
            selected = null
            begin = Offset.Zero
            end = begin
        }
        marks.forEach { mark ->
            Panel {
                Text("Page ${mark.page+1} • ${mark.reference}")
                Act("Redraw") {
                    index = mark.page
                    selected = mark
                    drawing = true
                    begin = Offset.Zero
                    end = begin
                }
                Act("Delete highlight") { v.runJob { v.dao.removeMark(mark.id) } }
            }
        }
    }
}
