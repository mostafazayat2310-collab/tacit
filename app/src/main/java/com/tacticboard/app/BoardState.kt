package com.tacticboard.app

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min

enum class Tool(val label: String, val shapeType: ShapeType?) {
    MOVE("✋ تحريك", null),
    PASS("➡️ تمريرة", ShapeType.PASS),
    RUN("⇢ جري", ShapeType.RUN),
    CIRCLE("⭕ منطقة", ShapeType.CIRCLE),
    RECT("⬜ مربع", ShapeType.RECT),
    ERASE("🧽 مسح", null)
}

val Palette = listOf(
    Color.White, Color(0xFFE53935), Color(0xFF1E88E5), Color(0xFFFDD835),
    Color(0xFF212121), Color(0xFFFB8C00), Color(0xFF8E24AA), Color(0xFF29B6F6)
)

class BoardState {
    var frames by mutableStateOf(listOf(Templates.blank()))
    var index by mutableIntStateOf(0)
    var tool by mutableStateOf(Tool.MOVE)
    var homeColor by mutableStateOf(Color.White)
    var awayColor by mutableStateOf(Color(0xFFE53935))
    var playing by mutableStateOf(false)
    var playPos by mutableFloatStateOf(0f)
    var preview by mutableStateOf<Shape?>(null)
    private var job: Job? = null

    private fun update(f: (Frame) -> Frame) {
        frames = frames.toMutableList().also { it[index] = f(it[index]) }
    }

    private fun lerp(a: Pt, b: Pt, t: Float) = Pt(a.x + (b.x - a.x) * t, a.y + (b.y - a.y) * t)

    fun displayFrame(): Frame {
        if (!playing) return frames[index.coerceIn(0, frames.size - 1)]
        val n = frames.size
        val i = floor(playPos).toInt().coerceIn(0, n - 1)
        if (i >= n - 1) return frames[n - 1]
        val raw = (playPos - i).coerceIn(0f, 1f)
        val t = raw * raw * (3f - 2f * raw)
        val a = frames[i]
        val b = frames[i + 1]
        return Frame(
            players = a.players.zip(b.players) { p, q -> lerp(p, q, t) },
            ball = lerp(a.ball, b.ball, t),
            shapes = a.shapes
        )
    }

    // ---------- تحريك ورسم ----------
    fun hit(p: Pt, w: Float, h: Float): Int? {
        val fr = frames[index]
        fun d(q: Pt) = hypot((q.x - p.x) * w, (q.y - p.y) * h)
        if (d(fr.ball) < w * 0.03f) return -1
        var best: Int? = null
        var bd = w * 0.05f
        fr.players.forEachIndexed { i, q ->
            val dd = d(q)
            if (dd < bd) { bd = dd; best = i }
        }
        return best
    }

    fun moveItem(id: Int, p: Pt) {
        if (id == -1) update { it.copy(ball = p) }
        else update { f -> f.copy(players = f.players.toMutableList().also { it[id] = p }) }
    }

    fun commitPreview(w: Float, h: Float) {
        val s = preview
        preview = null
        if (s != null && hypot((s.b.x - s.a.x) * w, (s.b.y - s.a.y) * h) > w * 0.02f) {
            update { it.copy(shapes = it.shapes + s) }
        }
    }

    private fun segDist(p: Offset, a: Offset, b: Offset): Float {
        val ab = b - a
        val l2 = ab.x * ab.x + ab.y * ab.y
        if (l2 == 0f) return (p - a).getDistance()
        val t = (((p.x - a.x) * ab.x + (p.y - a.y) * ab.y) / l2).coerceIn(0f, 1f)
        return (p - Offset(a.x + ab.x * t, a.y + ab.y * t)).getDistance()
    }

    fun eraseNear(p: Pt, w: Float, h: Float) {
        val fr = frames[index]
        val pp = Offset(p.x * w, p.y * h)
        var best = -1
        var bd = w * 0.06f
        fr.shapes.forEachIndexed { i, s ->
            val a = Offset(s.a.x * w, s.a.y * h)
            val b = Offset(s.b.x * w, s.b.y * h)
            val d = when (s.type) {
                ShapeType.PASS, ShapeType.RUN -> segDist(pp, a, b)
                ShapeType.CIRCLE -> {
                    val r = (b - a).getDistance()
                    val dc = (pp - a).getDistance()
                    if (dc <= r) 0f else dc - r
                }
                ShapeType.RECT -> {
                    val inside = pp.x in min(a.x, b.x)..max(a.x, b.x) && pp.y in min(a.y, b.y)..max(a.y, b.y)
                    if (inside) 0f else Float.MAX_VALUE
                }
            }
            if (d < bd) { bd = d; best = i }
        }
        val target = best
        if (target >= 0) update { it.copy(shapes = it.shapes.filterIndexed { i, _ -> i != target }) }
    }

    fun undo() {
        update { if (it.shapes.isEmpty()) it else it.copy(shapes = it.shapes.dropLast(1)) }
    }

    // ---------- اللقطات ----------
    fun addFrame() {
        val c = frames[index].copy(shapes = emptyList())
        frames = frames.toMutableList().also { it.add(index + 1, c) }
        index += 1
    }

    fun deleteFrame() {
        if (frames.size <= 1) return
        frames = frames.toMutableList().also { it.removeAt(index) }
        index = index.coerceIn(0, frames.size - 1)
    }

    fun loadFrames(list: List<Frame>) {
        stop()
        frames = list
        index = 0
    }

    fun newBoard() = loadFrames(listOf(Templates.blank()))

    fun setFormation(home: Boolean, name: String) {
        val pts = if (home) Formations.home(name) else Formations.away(name)
        update { f ->
            f.copy(players = f.players.mapIndexed { i, p ->
                if (home && i < 11) pts[i] else if (!home && i >= 11) pts[i - 11] else p
            })
        }
    }

    fun cycleColor(home: Boolean) {
        val cur = if (home) homeColor else awayColor
        val other = if (home) awayColor else homeColor
        var i = Palette.indexOf(cur)
        do { i = (i + 1) % Palette.size } while (Palette[i] == other)
        if (home) homeColor = Palette[i] else awayColor = Palette[i]
    }

    // ---------- التشغيل ----------
    fun stop() {
        job?.cancel()
        playing = false
    }

    fun togglePlay(scope: CoroutineScope) {
        if (playing) { stop(); return }
        if (frames.size < 2) return
        job = scope.launch {
            val n = frames.size
            playPos = 0f
            playing = true
            try {
                Animatable(0f).animateTo(
                    (n - 1).toFloat(),
                    tween((n - 1) * 1500, easing = LinearEasing)
                ) {
                    playPos = value
                    index = floor(value).toInt().coerceIn(0, n - 1)
                }
                index = n - 1
            } finally {
                playing = false
            }
        }
    }
}
