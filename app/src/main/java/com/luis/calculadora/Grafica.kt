package com.luis.calculadora

import android.content.Context
import android.graphics.*
import android.view.*

/** Plano con hasta tres funciones; se arrastra, se hace zoom y se toca para leer valores. */
class Grafica(c: Context) : View(c) {
    var funciones = listOf("x^2-3")
        set(v) { field = v; invalidate() }
    private var cx = 0.0
    private var cy = 0.0
    private var escala = 50f
    private var marca: Float? = null
    private val colores = intArrayOf(Ui.ACENTO, Color.parseColor("#5BC8FF"), Color.parseColor("#7EE081"))
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)

    private val zoom = ScaleGestureDetector(c, object : ScaleGestureDetector.SimpleOnScaleGestureListener() {
        override fun onScale(d: ScaleGestureDetector): Boolean {
            escala = (escala * d.scaleFactor).coerceIn(2f, 2000f); invalidate(); return true
        }
    })
    private val gestos = GestureDetector(c, object : GestureDetector.SimpleOnGestureListener() {
        override fun onDown(e: MotionEvent) = true
        override fun onScroll(a: MotionEvent?, b: MotionEvent, dx: Float, dy: Float): Boolean {
            if (!zoom.isInProgress) { cx += dx / escala; cy -= dy / escala; invalidate() }
            return true
        }
        override fun onSingleTapUp(e: MotionEvent): Boolean { marca = e.x; invalidate(); return true }
        override fun onDoubleTap(e: MotionEvent): Boolean { cx = 0.0; cy = 0.0; escala = 50f; marca = null; invalidate(); return true }
    })

    override fun onTouchEvent(e: MotionEvent): Boolean {
        parent.requestDisallowInterceptTouchEvent(true)
        zoom.onTouchEvent(e)
        gestos.onTouchEvent(e)
        return true
    }

    private fun y(f: String, x: Double) = try { Motor(f, false, x).evaluar() } catch (e: Exception) { Double.NaN }

    override fun onDraw(c: Canvas) {
        val w = width.toFloat()
        val h = height.toFloat()
        fun px(x: Double) = w / 2 + ((x - cx) * escala).toFloat()
        fun py(v: Double) = h / 2 - ((v - cy) * escala).toFloat()
        var paso = 1.0
        while (paso * escala < 40) paso *= if (paso.toString().contains('2')) 2.5 else 2.0
        while (paso * escala > 120) paso /= 2
        p.style = Paint.Style.STROKE; p.strokeWidth = 2f; p.color = Ui.PANEL
        var gx = Math.floor((cx - w / 2 / escala) / paso) * paso
        while (px(gx) <= w) { c.drawLine(px(gx), 0f, px(gx), h, p); gx += paso }
        var gy = Math.floor((cy - h / 2 / escala) / paso) * paso
        while (py(gy) >= 0) { c.drawLine(0f, py(gy), w, py(gy), p); gy += paso }
        p.color = Ui.SUAVE
        c.drawLine(px(0.0), 0f, px(0.0), h, p); c.drawLine(0f, py(0.0), w, py(0.0), p)

        funciones.forEachIndexed { n, f ->
            p.color = colores[n % 3]; p.strokeWidth = 5f
            val camino = Path()
            var dibujando = false
            var antes = 0f
            for (i in 0..width step 2) {
                val v = py(y(f, cx + (i - w / 2) / escala))
                if (v.isNaN() || v < -h || v > 2 * h || (dibujando && Math.abs(v - antes) > h)) dibujando = false
                else if (!dibujando) { camino.moveTo(i.toFloat(), v); dibujando = true }
                else camino.lineTo(i.toFloat(), v)
                antes = v
            }
            c.drawPath(camino, p)
        }

        p.style = Paint.Style.FILL; p.textSize = Ui.dp(context, 13).toFloat()
        var linea = p.textSize + 8
        marca?.let { m ->
            val x = cx + (m - w / 2) / escala
            p.color = Ui.SUAVE; c.drawRect(m - 1, 0f, m + 1, h, p)
            c.drawText("x = %.4f".format(x), 12f, linea, p)
            funciones.forEachIndexed { n, f ->
                val v = y(f, x)
                linea += p.textSize + 8
                p.color = colores[n % 3]
                c.drawText("y${n + 1} = %.4f".format(v), 12f, linea, p)
                if (!v.isNaN()) c.drawCircle(m, py(v), 9f, p)
            }
        }
        p.color = Ui.SUAVE
        c.drawText("Arrastra · pellizca · toca · doble toque reinicia", 12f, h - 12f, p)
    }
}
