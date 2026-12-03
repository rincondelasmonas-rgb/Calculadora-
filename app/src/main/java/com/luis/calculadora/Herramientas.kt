package com.luis.calculadora

import kotlin.math.*

/** Cálculos de las pestañas de herramientas. */
object Herramientas {
    private fun f(v: Double) = Motor.formato(Math.round(v * 100) / 100.0)

    fun propina(cuenta: Double, pct: Double, personas: Double): String {
        val total = cuenta * (1 + pct / 100)
        return "Propina: ${f(total - cuenta)}\nTotal: ${f(total)}\nPor persona: ${f(total / max(1.0, personas))}"
    }

    fun descuento(precio: Double, pct: Double) = "Ahorras: ${f(precio * pct / 100)}\nPagas: ${f(precio * (1 - pct / 100))}"

    fun iva(valor: Double, pct: Double) =
        "Sumando IVA: ${f(valor * (1 + pct / 100))}\nSi ya incluye IVA, la base es: ${f(valor / (1 + pct / 100))}"

    fun prestamo(monto: Double, tasaMensual: Double, meses: Double): String {
        if (meses < 1) return "Los meses deben ser al menos 1"
        val i = tasaMensual / 100
        val cuota = if (i == 0.0) monto / meses else monto * i / (1 - (1 + i).pow(-meses))
        return "Cuota mensual: ${f(cuota)}\nTotal pagado: ${f(cuota * meses)}\nIntereses: ${f(cuota * meses - monto)}"
    }

    fun estadistica(texto: String): String {
        val n = texto.split(Regex("[\\s;]+")).mapNotNull { it.replace(",", ".").toDoubleOrNull() }.sorted()
        if (n.isEmpty()) return "Escribe números separados por espacios"
        val media = n.average()
        val mediana = (n[(n.size - 1) / 2] + n[n.size / 2]) / 2
        val desv = sqrt(n.sumOf { (it - media).pow(2) } / max(1, n.size - 1))
        return "Cantidad: ${n.size}\nSuma: ${Motor.formato(n.sum())}\nPromedio: ${Motor.formato(media)}\n" +
            "Mediana: ${Motor.formato(mediana)}\nMínimo: ${Motor.formato(n.first())}\nMáximo: ${Motor.formato(n.last())}\n" +
            "Desviación (muestral): ${Motor.formato(desv)}"
    }

    fun subred(ip: String, prefijo: Int): String {
        val p = ip.trim().split(".").map { it.toIntOrNull() }
        if (p.size != 4 || p.any { it == null || it !in 0..255 } || prefijo !in 0..32) return "Escribe una IP y un prefijo válidos"
        val dir = p.fold(0L) { a, b -> a * 256 + b!! }
        val mascara = (0xFFFFFFFFL shl (32 - prefijo)) and 0xFFFFFFFFL
        val red = dir and mascara
        val difusion = red or (mascara xor 0xFFFFFFFFL)
        fun t(v: Long) = listOf(24, 16, 8, 0).joinToString(".") { ((v shr it) and 255).toString() }
        val hosts = if (prefijo >= 31) (1L shl (32 - prefijo)) else (1L shl (32 - prefijo)) - 2
        val rango = if (prefijo >= 31) "${t(red)} - ${t(difusion)}" else "${t(red + 1)} - ${t(difusion - 1)}"
        return "Máscara: ${t(mascara)}\nRed: ${t(red)}\nDifusión: ${t(difusion)}\nHosts útiles: $hosts\nRango: $rango"
    }

    fun fraccion(v: Double): String {
        if (v.isNaN() || abs(v) > 1e9) return "No disponible"
        var x = abs(v)
        var h0 = 0L; var h1 = 1L; var k0 = 1L; var k1 = 0L
        for (paso in 0 until 30) {
            val a = floor(x).toLong()
            val h = a * h1 + h0
            val k = a * k1 + k0
            if (k > 100000) break
            h0 = h1; h1 = h; k0 = k1; k1 = k
            if (abs(abs(v) - h.toDouble() / k) < 1e-10 || x - a < 1e-12) break
            x = 1 / (x - a)
        }
        return (if (v < 0) "-" else "") + "$h1/$k1"
    }
}
