package com.tacticboard.app

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

/** نقطة على الملعب بإحداثيات من 0 إلى 1 (x = الطول، y = العرض) */
data class Pt(val x: Float, val y: Float)

enum class ShapeType { PASS, RUN, CIRCLE, RECT }

data class Shape(val type: ShapeType, val a: Pt, val b: Pt)

/** لقطة واحدة: 22 لاعب (0..10 الأول، 11..21 التاني) + الكورة + الرسومات */
data class Frame(
    val players: List<Pt>,
    val ball: Pt,
    val shapes: List<Shape> = emptyList()
)

object Formations {
    val names = listOf("4-4-2", "4-3-3", "4-2-3-1", "3-5-2", "3-4-3", "4-1-4-1", "5-3-2", "4-5-1")

    /** الفريق الأول بيهاجم ناحية اليمين */
    fun home(name: String): List<Pt> {
        val lines = name.split("-").map { it.toInt() }
        val out = ArrayList<Pt>()
        out.add(Pt(0.06f, 0.5f))
        val n = lines.size
        lines.forEachIndexed { k, cnt ->
            val x = if (n == 1) 0.3f else 0.20f + k * (0.28f / (n - 1))
            for (i in 0 until cnt) {
                val y = if (cnt == 1) 0.5f else 0.14f + i * (0.72f / (cnt - 1))
                out.add(Pt(x, y))
            }
        }
        return out
    }

    fun away(name: String): List<Pt> = home(name).map { Pt(1f - it.x, 1f - it.y) }
}

object Templates {
    data class Template(val title: String, val desc: String, val build: () -> List<Frame>)

    fun base(home: String, away: String): Frame =
        Frame(Formations.home(home) + Formations.away(away), Pt(0.5f, 0.5f))

    fun blank(): Frame = base("4-3-3", "4-4-2")

    private fun Frame.mv(id: Int, x: Float, y: Float) =
        copy(players = players.toMutableList().also { it[id] = Pt(x, y) })

    private fun Frame.ballAt(x: Float, y: Float) = copy(ball = Pt(x, y))

    private fun Frame.draw(t: ShapeType, ax: Float, ay: Float, bx: Float, by: Float) =
        copy(shapes = shapes + Shape(t, Pt(ax, ay), Pt(bx, by)))

    private fun Frame.clear() = copy(shapes = emptyList())

    private fun counter(): List<Frame> {
        val f1 = base("4-3-3", "4-4-2").ballAt(0.34f, 0.5f)
            .draw(ShapeType.PASS, 0.34f, 0.5f, 0.52f, 0.5f)
            .draw(ShapeType.RUN, 0.48f, 0.14f, 0.74f, 0.16f)
            .draw(ShapeType.RUN, 0.48f, 0.86f, 0.74f, 0.84f)
        val f2 = f1.clear().mv(9, 0.52f, 0.5f).mv(8, 0.74f, 0.16f).mv(10, 0.74f, 0.84f)
            .mv(6, 0.45f, 0.5f).ballAt(0.52f, 0.5f)
            .draw(ShapeType.PASS, 0.52f, 0.5f, 0.74f, 0.16f)
            .draw(ShapeType.RUN, 0.52f, 0.5f, 0.84f, 0.48f)
        val f3 = f2.clear().mv(9, 0.84f, 0.48f).ballAt(0.74f, 0.16f)
            .draw(ShapeType.PASS, 0.74f, 0.16f, 0.84f, 0.48f)
            .draw(ShapeType.CIRCLE, 0.88f, 0.5f, 0.93f, 0.5f)
        val f4 = f3.clear().ballAt(0.84f, 0.48f)
            .draw(ShapeType.PASS, 0.84f, 0.48f, 0.99f, 0.5f)
        val f5 = f4.clear().ballAt(0.99f, 0.5f)
        return listOf(f1, f2, f3, f4, f5)
    }

    private fun corner(): List<Frame> {
        val f1 = base("4-3-3", "4-4-2")
            .mv(0, 0.30f, 0.5f).mv(1, 0.80f, 0.3f).mv(2, 0.88f, 0.44f).mv(3, 0.88f, 0.58f).mv(4, 0.80f, 0.7f)
            .mv(5, 0.78f, 0.2f).mv(6, 0.74f, 0.5f).mv(7, 0.78f, 0.8f)
            .mv(8, 0.94f, 0.4f).mv(9, 0.92f, 0.5f).mv(10, 0.94f, 0.62f)
            .mv(11, 0.97f, 0.5f).mv(12, 0.93f, 0.36f).mv(13, 0.93f, 0.46f).mv(14, 0.93f, 0.56f).mv(15, 0.93f, 0.66f)
            .mv(16, 0.88f, 0.3f).mv(17, 0.88f, 0.42f).mv(18, 0.88f, 0.58f).mv(19, 0.88f, 0.7f)
            .mv(20, 0.8f, 0.5f).mv(21, 0.84f, 0.2f)
            .ballAt(0.985f, 0.03f)
            .draw(ShapeType.PASS, 0.985f, 0.03f, 0.9f, 0.47f)
            .draw(ShapeType.RUN, 0.92f, 0.5f, 0.9f, 0.47f)
            .draw(ShapeType.CIRCLE, 0.91f, 0.5f, 0.97f, 0.5f)
        val f2 = f1.clear().ballAt(0.9f, 0.47f).mv(9, 0.9f, 0.47f)
            .draw(ShapeType.PASS, 0.9f, 0.47f, 0.99f, 0.5f)
        val f3 = f2.clear().ballAt(0.99f, 0.5f)
        return listOf(f1, f2, f3)
    }

    private fun press(): List<Frame> {
        val b0 = base("4-3-3", "4-4-2")
        val shifted = b0.copy(players = b0.players.mapIndexed { i, p ->
            when {
                i == 0 -> Pt(0.36f, 0.5f)
                i in 1..10 -> Pt(p.x + 0.2f, p.y)
                else -> p
            }
        })
        val f1 = shifted.ballAt(0.94f, 0.5f)
            .draw(ShapeType.RUN, 0.68f, 0.5f, 0.86f, 0.5f)
            .draw(ShapeType.RUN, 0.68f, 0.14f, 0.82f, 0.3f)
            .draw(ShapeType.RUN, 0.68f, 0.86f, 0.82f, 0.7f)
            .draw(ShapeType.CIRCLE, 0.94f, 0.5f, 0.84f, 0.5f)
        val f2 = f1.clear().mv(9, 0.86f, 0.5f).mv(8, 0.82f, 0.3f).mv(10, 0.82f, 0.7f)
            .ballAt(0.8f, 0.62f)
            .draw(ShapeType.RUN, 0.82f, 0.7f, 0.8f, 0.64f)
            .draw(ShapeType.CIRCLE, 0.8f, 0.62f, 0.86f, 0.62f)
        val f3 = f2.clear().mv(10, 0.81f, 0.64f).ballAt(0.81f, 0.64f)
            .draw(ShapeType.PASS, 0.81f, 0.64f, 0.9f, 0.5f)
        val f4 = f3.clear().mv(9, 0.9f, 0.5f).ballAt(0.9f, 0.5f)
            .draw(ShapeType.PASS, 0.9f, 0.5f, 0.99f, 0.5f)
        val f5 = f4.clear().ballAt(0.99f, 0.5f)
        return listOf(f1, f2, f3, f4, f5)
    }

    val all = listOf(
        Template("⚡ هجمة مرتدة", "تمريرة للمهاجم، جري الأجنحة، عرضية وتسديدة (5 لقطات)") { counter() },
        Template("🚩 ركنية", "تنفيذ ركنية ورأسية داخل المنطقة (3 لقطات)") { corner() },
        Template("🔥 ضغط عالي", "ضغط على حارس الخصم واسترجاع الكورة ثم هدف (5 لقطات)") { press() }
    )
}

object Storage {
    private fun prefs(c: Context) = c.getSharedPreferences("boards", Context.MODE_PRIVATE)

    fun names(c: Context): List<String> = prefs(c).all.keys.sorted()

    fun save(c: Context, name: String, frames: List<Frame>) {
        prefs(c).edit().putString(name, toJson(frames)).apply()
    }

    fun load(c: Context, name: String): List<Frame>? =
        prefs(c).getString(name, null)?.let { runCatching { fromJson(it) }.getOrNull() }

    fun delete(c: Context, name: String) {
        prefs(c).edit().remove(name).apply()
    }

    private fun pt(a: JSONArray, i: Int) = Pt(a.getDouble(i).toFloat(), a.getDouble(i + 1).toFloat())

    fun toJson(frames: List<Frame>): String {
        val arr = JSONArray()
        frames.forEach { f ->
            val o = JSONObject()
            val p = JSONArray()
            f.players.forEach { p.put(it.x.toDouble()); p.put(it.y.toDouble()) }
            o.put("p", p)
            o.put("b", JSONArray().put(f.ball.x.toDouble()).put(f.ball.y.toDouble()))
            val s = JSONArray()
            f.shapes.forEach { sh ->
                s.put(
                    JSONObject()
                        .put("t", sh.type.name)
                        .put("a", JSONArray().put(sh.a.x.toDouble()).put(sh.a.y.toDouble()))
                        .put("b", JSONArray().put(sh.b.x.toDouble()).put(sh.b.y.toDouble()))
                )
            }
            o.put("s", s)
            arr.put(o)
        }
        return arr.toString()
    }

    fun fromJson(text: String): List<Frame> {
        val arr = JSONArray(text)
        val out = ArrayList<Frame>()
        for (i in 0 until arr.length()) {
            val o = arr.getJSONObject(i)
            val p = o.getJSONArray("p")
            require(p.length() == 44)
            val players = (0 until 22).map { pt(p, it * 2) }
            val b = o.getJSONArray("b")
            val s = o.optJSONArray("s") ?: JSONArray()
            val shapes = (0 until s.length()).map {
                val so = s.getJSONObject(it)
                Shape(
                    ShapeType.valueOf(so.getString("t")),
                    pt(so.getJSONArray("a"), 0),
                    pt(so.getJSONArray("b"), 0)
                )
            }
            out.add(Frame(players, pt(b, 0), shapes))
        }
        require(out.isNotEmpty())
        return out
    }
}
