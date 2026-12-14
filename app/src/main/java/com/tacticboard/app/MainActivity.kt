@file:OptIn(ExperimentalMaterial3Api::class)

package com.tacticboard.app

import android.graphics.Paint
import android.graphics.Typeface
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

private const val PITCH_RATIO = 105f / 68f

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { App() }
    }
}

enum class Dlg { FORMATION, TEMPLATES, SAVE, LOAD }

@Composable
fun App() {
    val state = remember { BoardState() }
    var dialog by remember { mutableStateOf<Dlg?>(null) }

    MaterialTheme(colorScheme = darkColorScheme(primary = Color(0xFF66BB6A))) {
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
            Surface(Modifier.fillMaxSize().systemBarsPadding(), color = Color(0xFF10151A)) {
                BoxWithConstraints(Modifier.fillMaxSize()) {
                    val landscape = maxWidth > maxHeight
                    if (landscape) {
                        Row(Modifier.fillMaxSize()) {
                            Box(
                                Modifier.weight(1f).fillMaxHeight().padding(8.dp),
                                contentAlignment = Alignment.Center
                            ) { PitchView(state, Modifier.aspectRatio(PITCH_RATIO)) }
                            Column(
                                Modifier.width(300.dp).fillMaxHeight()
                                    .verticalScroll(rememberScrollState()).padding(8.dp)
                            ) { Controls(state) { dialog = it } }
                        }
                    } else {
                        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
                            Box(Modifier.padding(8.dp)) {
                                PitchView(state, Modifier.fillMaxWidth().aspectRatio(PITCH_RATIO))
                            }
                            Column(Modifier.padding(horizontal = 8.dp, vertical = 4.dp)) {
                                Controls(state) { dialog = it }
                            }
                        }
                    }
                }
            }
            when (dialog) {
                Dlg.FORMATION -> FormationDialog(state) { dialog = null }
                Dlg.TEMPLATES -> TemplatesDialog(state) { dialog = null }
                Dlg.SAVE -> SaveDialog(state) { dialog = null }
                Dlg.LOAD -> LoadDialog(state) { dialog = null }
                null -> {}
            }
        }
    }
}

@Composable
fun ScrollRow(content: @Composable RowScope.() -> Unit) {
    Row(
        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
        content = content
    )
}

@Composable
fun Controls(state: BoardState, show: (Dlg) -> Unit) {
    val scope = rememberCoroutineScope()
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text("🧭 الأدوات", fontSize = 13.sp, color = Color(0xFFB0BEC5))
        ScrollRow {
            Tool.values().forEach { t ->
                FilterChip(selected = state.tool == t, onClick = { state.tool = t }, label = { Text(t.label) })
            }
            OutlinedButton(onClick = { state.undo() }) { Text("↩️ تراجع") }
        }
        Text("🎞️ اللقطات", fontSize = 13.sp, color = Color(0xFFB0BEC5))
        ScrollRow {
            state.frames.indices.forEach { i ->
                FilterChip(
                    selected = i == state.index,
                    onClick = { if (!state.playing) state.index = i },
                    label = { Text("${i + 1}") }
                )
            }
        }
        ScrollRow {
            FilledTonalButton(onClick = { if (!state.playing) state.addFrame() }) { Text("➕ لقطة جديدة") }
            FilledTonalButton(onClick = { if (!state.playing) state.deleteFrame() }) { Text("🗑️ حذف اللقطة") }
            Button(onClick = { state.togglePlay(scope) }) {
                Text(if (state.playing) "⏹️ إيقاف" else "▶️ تشغيل")
            }
        }
        Text("📋 الخطط", fontSize = 13.sp, color = Color(0xFFB0BEC5))
        ScrollRow {
            FilledTonalButton(onClick = { show(Dlg.FORMATION) }) { Text("⚽ التشكيلات") }
            FilledTonalButton(onClick = { show(Dlg.TEMPLATES) }) { Text("📋 خطط جاهزة") }
            FilledTonalButton(onClick = { show(Dlg.SAVE) }) { Text("💾 حفظ") }
            FilledTonalButton(onClick = { show(Dlg.LOAD) }) { Text("📂 فتح") }
            OutlinedButton(onClick = { state.newBoard() }) { Text("🆕 جديد") }
        }
        ScrollRow {
            Button(
                onClick = { state.cycleColor(true) },
                colors = ButtonDefaults.buttonColors(
                    containerColor = state.homeColor,
                    contentColor = if (state.homeColor.luminance() > 0.5f) Color.Black else Color.White
                )
            ) { Text("لون الفريق الأول") }
            Button(
                onClick = { state.cycleColor(false) },
                colors = ButtonDefaults.buttonColors(
                    containerColor = state.awayColor,
                    contentColor = if (state.awayColor.luminance() > 0.5f) Color.Black else Color.White
                )
            ) { Text("لون الفريق التاني") }
        }
        Text(
            "💡 ارسم الأسهم على اللقطة، بعدين اضغط «لقطة جديدة» وحرّك اللاعبين والكورة لمكانهم الجديد، وكرر. وبعدها اضغط ▶ تشغيل عشان تشوف الهدف أو الخطة متحركة.",
            fontSize = 12.sp, color = Color(0xFF90A4AE)
        )
    }
}

// ================= الملعب =================

@Composable
fun PitchView(state: BoardState, modifier: Modifier = Modifier) {
    val paint = remember {
        Paint().apply {
            isAntiAlias = true
            textAlign = Paint.Align.CENTER
            typeface = Typeface.DEFAULT_BOLD
        }
    }
    Canvas(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .pointerInput(state.tool, state.playing) {
                if (state.playing) return@pointerInput
                val w = size.width.toFloat()
                val h = size.height.toFloat()
                fun norm(o: Offset) = Pt((o.x / w).coerceIn(0f, 1f), (o.y / h).coerceIn(0f, 1f))
                val tool = state.tool
                if (tool == Tool.ERASE) {
                    detectTapGestures { o -> state.eraseNear(norm(o), w, h) }
                } else if (tool == Tool.MOVE) {
                    var grabbed: Int? = null
                    detectDragGestures(
                        onDragStart = { o -> grabbed = state.hit(norm(o), w, h) },
                        onDrag = { c, _ ->
                            c.consume()
                            val g = grabbed
                            if (g != null) state.moveItem(g, norm(c.position))
                        },
                        onDragEnd = { grabbed = null },
                        onDragCancel = { grabbed = null }
                    )
                } else {
                    val type = tool.shapeType!!
                    detectDragGestures(
                        onDragStart = { o ->
                            val p = norm(o)
                            state.preview = Shape(type, p, p)
                        },
                        onDrag = { c, _ ->
                            c.consume()
                            state.preview = state.preview?.copy(b = norm(c.position))
                        },
                        onDragEnd = { state.commitPreview(w, h) },
                        onDragCancel = { state.preview = null }
                    )
                }
            }
    ) {
        val fr = state.displayFrame()
        drawPitch()
        val w = size.width
        val h = size.height
        val s = w / 105f
        val sw = max(3f, 0.42f * s)

        fr.shapes.forEach { drawShape(it, w, h, sw) }
        state.preview?.let { drawShape(it, w, h, sw) }

        val r = 2.9f * s
        fr.players.forEachIndexed { i, p ->
            val col = if (i < 11) state.homeColor else state.awayColor
            val c = Offset(p.x * w, p.y * h)
            drawCircle(Color(0x55000000), r + 1.5f, c + Offset(0f, 2f))
            drawCircle(col, r, c)
            drawCircle(Color(0xCC000000), r, c, style = Stroke(width = max(2f, 0.25f * s)))
            drawIntoCanvas { cv ->
                paint.color = (if (col.luminance() > 0.5f) Color.Black else Color.White).toArgb()
                paint.textSize = r * 1.1f
                val fm = paint.fontMetrics
                cv.nativeCanvas.drawText("${i % 11 + 1}", c.x, c.y - (fm.ascent + fm.descent) / 2f, paint)
            }
        }

        val bc = Offset(fr.ball.x * w, fr.ball.y * h)
        drawCircle(Color(0x55000000), 1.6f * s + 1.5f, bc + Offset(0f, 2f))
        drawCircle(Color.White, 1.6f * s, bc)
        drawCircle(Color.Black, 1.6f * s, bc, style = Stroke(width = max(2f, 0.22f * s)))
    }
}

private fun DrawScope.drawPitch() {
    val w = size.width
    val h = size.height
    val s = w / 105f
    val sw = max(2f, 0.4f * s)
    drawRect(Color(0xFF2E7D32))
    val stripes = 14
    for (i in 0 until stripes step 2) {
        drawRect(Color(0x14FFFFFF), Offset(w * i / stripes, 0f), Size(w / stripes, h))
    }
    val lc = Color.White.copy(alpha = 0.92f)
    val st = Stroke(width = sw)
    drawRect(lc, Offset(sw / 2, sw / 2), Size(w - sw, h - sw), style = st)
    drawLine(lc, Offset(w / 2, 0f), Offset(w / 2, h), sw)
    drawCircle(lc, 9.15f * s, Offset(w / 2, h / 2), style = st)
    drawCircle(lc, 0.45f * s, Offset(w / 2, h / 2))
    // مناطق الجزاء ومنطقة المرمى
    drawRect(lc, Offset(0f, 13.84f * s), Size(16.5f * s, 40.32f * s), style = st)
    drawRect(lc, Offset(w - 16.5f * s, 13.84f * s), Size(16.5f * s, 40.32f * s), style = st)
    drawRect(lc, Offset(0f, 24.84f * s), Size(5.5f * s, 18.32f * s), style = st)
    drawRect(lc, Offset(w - 5.5f * s, 24.84f * s), Size(5.5f * s, 18.32f * s), style = st)
    // نقط الجزاء وأقواسها
    drawCircle(lc, 0.45f * s, Offset(11f * s, 34f * s))
    drawCircle(lc, 0.45f * s, Offset(94f * s, 34f * s))
    val arcSize = Size(18.3f * s, 18.3f * s)
    drawArc(lc, -53f, 106f, false, Offset(11f * s - 9.15f * s, 34f * s - 9.15f * s), arcSize, style = st)
    drawArc(lc, 127f, 106f, false, Offset(94f * s - 9.15f * s, 34f * s - 9.15f * s), arcSize, style = st)
    // المرميين
    drawRect(Color(0x66FFFFFF), Offset(0f, 30.34f * s), Size(1.2f * s, 7.32f * s))
    drawRect(Color(0x66FFFFFF), Offset(w - 1.2f * s, 30.34f * s), Size(1.2f * s, 7.32f * s))
}

private fun DrawScope.drawShape(sh: Shape, w: Float, h: Float, sw: Float) {
    val a = Offset(sh.a.x * w, sh.a.y * h)
    val b = Offset(sh.b.x * w, sh.b.y * h)
    when (sh.type) {
        ShapeType.PASS -> arrow(a, b, Color(0xFFFFEB3B), false, sw)
        ShapeType.RUN -> arrow(a, b, Color(0xFF80DEEA), true, sw)
        ShapeType.CIRCLE -> {
            val r = (b - a).getDistance()
            drawCircle(Color(0xFFFF9800).copy(alpha = 0.22f), r, a)
            drawCircle(Color(0xFFFF9800), r, a, style = Stroke(sw))
        }
        ShapeType.RECT -> {
            val tl = Offset(min(a.x, b.x), min(a.y, b.y))
            val sz = Size(abs(b.x - a.x), abs(b.y - a.y))
            drawRect(Color(0xFFFF9800).copy(alpha = 0.22f), tl, sz)
            drawRect(Color(0xFFFF9800), tl, sz, style = Stroke(sw))
        }
    }
}

private fun DrawScope.arrow(a: Offset, b: Offset, color: Color, dashed: Boolean, sw: Float) {
    val v = b - a
    val len = v.getDistance()
    if (len < 2f) return
    val u = v / len
    val headLen = sw * 4.2f
    val base = b - u * (headLen * 0.7f)
    drawLine(
        color, a, base, sw, cap = StrokeCap.Round,
        pathEffect = if (dashed) PathEffect.dashPathEffect(floatArrayOf(sw * 3.5f, sw * 2.5f), 0f) else null
    )
    fun rot(o: Offset, t: Float) = Offset(o.x * cos(t) - o.y * sin(t), o.x * sin(t) + o.y * cos(t))
    val l = b - rot(u, 0.45f) * headLen
    val r = b - rot(u, -0.45f) * headLen
    val path = Path().apply {
        moveTo(b.x, b.y)
        lineTo(l.x, l.y)
        lineTo(r.x, r.y)
        close()
    }
    drawPath(path, color)
}

// ================= الحوارات =================

@Composable
fun FormationDialog(state: BoardState, onClose: () -> Unit) {
    var home by remember { mutableStateOf(true) }
    AlertDialog(
        onDismissRequest = onClose,
        confirmButton = { TextButton(onClick = onClose) { Text("تم") } },
        title = { Text("⚽ التشكيلات") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    FilterChip(selected = home, onClick = { home = true }, label = { Text("الفريق الأول") })
                    FilterChip(selected = !home, onClick = { home = false }, label = { Text("الفريق التاني") })
                }
                Formations.names.chunked(3).forEach { row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        row.forEach { n ->
                            AssistChip(onClick = { state.setFormation(home, n) }, label = { Text(n) })
                        }
                    }
                }
                Text("التشكيل بيتطبق على اللقطة الحالية بس.", fontSize = 12.sp, color = Color(0xFF90A4AE))
            }
        }
    )
}

@Composable
fun TemplatesDialog(state: BoardState, onClose: () -> Unit) {
    AlertDialog(
        onDismissRequest = onClose,
        confirmButton = { TextButton(onClick = onClose) { Text("إغلاق") } },
        title = { Text("📋 خطط جاهزة") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("اختيار خطة هيستبدل اللوحة الحالية.", fontSize = 12.sp, color = Color(0xFF90A4AE))
                Templates.all.forEach { t ->
                    OutlinedButton(
                        onClick = { state.loadFrames(t.build()); onClose() },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(Modifier.fillMaxWidth()) {
                            Text(t.title)
                            Text(t.desc, fontSize = 11.sp, color = Color(0xFF90A4AE))
                        }
                    }
                }
            }
        }
    )
}

@Composable
fun SaveDialog(state: BoardState, onClose: () -> Unit) {
    val ctx = LocalContext.current
    var name by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text("💾 حفظ اللوحة") },
        text = {
            OutlinedTextField(
                value = name, onValueChange = { name = it },
                label = { Text("اسم التحليل") }, singleLine = true
            )
        },
        confirmButton = {
            TextButton(onClick = {
                if (name.isNotBlank()) {
                    Storage.save(ctx, name.trim(), state.frames)
                    onClose()
                }
            }) { Text("حفظ") }
        },
        dismissButton = { TextButton(onClick = onClose) { Text("إلغاء") } }
    )
}

@Composable
fun LoadDialog(state: BoardState, onClose: () -> Unit) {
    val ctx = LocalContext.current
    var names by remember { mutableStateOf(Storage.names(ctx)) }
    AlertDialog(
        onDismissRequest = onClose,
        confirmButton = { TextButton(onClick = onClose) { Text("إغلاق") } },
        title = { Text("📂 فتح لوحة محفوظة") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                if (names.isEmpty()) Text("مفيش لوحات محفوظة لسه.")
                names.forEach { n ->
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        TextButton(
                            onClick = {
                                Storage.load(ctx, n)?.let { state.loadFrames(it) }
                                onClose()
                            },
                            modifier = Modifier.weight(1f)
                        ) { Text(n, modifier = Modifier.fillMaxWidth()) }
                        TextButton(onClick = {
                            Storage.delete(ctx, n)
                            names = Storage.names(ctx)
                        }) { Text("🗑️") }
                    }
                }
            }
        }
    )
}
