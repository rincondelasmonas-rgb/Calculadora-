package com.luis.calculadora

import kotlin.math.*

/** Evaluador de expresiones matemáticas. */
class Motor(private val texto: String, private val grados: Boolean = true, private val x: Double = 0.0) {
    private var i = 0
    private val s = texto.replace("×", "*").replace("÷", "/").replace("−", "-").replace(",", ".").replace(" ", "")

    fun evaluar(): Double {
        val r = suma()
        require(i == s.length) { "Expresión incompleta" }
        return r
    }

    private fun come(c: Char): Boolean = if (i < s.length && s[i] == c) { i++; true } else false

    private fun suma(): Double {
        var v = producto()
        while (true) {
            val signo = if (come('+')) 1 else if (come('-')) -1 else return v
            val inicio = i
            var t = producto()
            // 200+10% significa 200 más el 10 % de 200
            if (i > inicio && s[i - 1] == '%') t *= v
            v += signo * t
        }
    }

    private fun producto(): Double {
        var v = unario()
        while (true) {
            v = when {
                come('*') -> v * unario()
                come('/') -> v / unario()
                i < s.length && (s[i] == '(' || s[i] == 'π' || s[i] == '√' || s[i].isLetter()) -> v * unario()
                else -> return v
            }
        }
    }

    private fun unario(): Double = if (come('-')) -unario() else if (come('+')) unario() else potencia()

    private fun potencia(): Double {
        val base = posfijo()
        return if (come('^')) base.pow(unario()) else base
    }

    private fun posfijo(): Double {
        var v = primario()
        while (true) {
            v = when {
                come('!') -> factorial(v)
                come('%') -> v / 100
                else -> return v
            }
        }
    }

    private fun factorial(n: Double): Double {
        require(n >= 0 && n == floor(n) && n <= 170) { "Factorial no válido" }
        var r = 1.0
        for (k in 2..n.toInt()) r *= k
        return r
    }

    private fun primario(): Double {
        if (come('(')) { val v = suma(); come(')'); return v }
        if (come('π')) return PI
        if (come('√')) return sqrt(potencia())
        require(i < s.length) { "Expresión incompleta" }
        if (s[i].isDigit() || s[i] == '.') {
            val ini = i
            while (i < s.length && (s[i].isDigit() || s[i] == '.')) i++
            if (i + 1 < s.length && s[i] == 'E') {
                i += 2
                while (i < s.length && s[i].isDigit()) i++
            }
            return s.substring(ini, i).toDouble()
        }
        val ini = i
        while (i < s.length && s[i].isLetter() && s[i] != 'π') i++
        val n = s.substring(ini, i)
        if (n == "e") return E
        if (n == "x") return x
        if (n == "comb" || n == "perm" || n == "mod") {
            require(come('(')) { "Falta (" }
            val p = suma()
            require(come(';')) { "Separa los dos números con ;" }
            val q = suma()
            come(')')
            if (n == "mod") return p % q
            require(q >= 0 && q <= p && p == floor(p) && q == floor(q) && p <= 1000) { "Valores no válidos" }
            var r = 1.0
            for (k in 0 until q.toInt()) r *= if (n == "perm") p - k else (p - k) / (k + 1)
            return if (r < 1e15) Math.rint(r) else r
        }
        val a = potencia()
        val rad = if (grados) a * PI / 180 else a
        fun ang(r: Double) = if (grados) r * 180 / PI else r
        return when (n) {
            "sin" -> limpio(sin(rad))
            "cos" -> limpio(cos(rad))
            "tan" -> limpio(tan(rad))
            "asin" -> ang(asin(a))
            "acos" -> ang(acos(a))
            "atan" -> ang(atan(a))
            "ln" -> ln(a)
            "log" -> log10(a)
            "abs" -> abs(a)
            "cbrt" -> Math.cbrt(a)
            "sinh" -> sinh(a)
            "cosh" -> cosh(a)
            "tanh" -> tanh(a)
            else -> throw IllegalArgumentException("No conozco $n")
        }
    }

    private fun limpio(v: Double) = if (abs(v) < 1e-12) 0.0 else v

    companion object {
        fun formato(v: Double): String {
            if (v.isNaN() || v.isInfinite()) return "Error"
            if (v == floor(v) && abs(v) < 1e15) return v.toLong().toString()
            return java.math.BigDecimal(v).round(java.math.MathContext(12)).stripTrailingZeros().toString()
                .replace("E+", "E")
        }
    }
}
