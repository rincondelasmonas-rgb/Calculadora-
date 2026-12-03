package com.luis.calculadora

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.text.Editable
import android.text.InputType
import android.text.TextWatcher
import android.view.Gravity
import android.view.View
import android.widget.*
import androidx.activity.ComponentActivity

class MainActivity : ComponentActivity() {
    private lateinit var cuerpo: FrameLayout
    private var expr = ""
    private var cursor = 0
    private var seccion = 0
    private var cientifica = false
    private val prefs by lazy { getSharedPreferences("calc", MODE_PRIVATE) }
    private val temas = listOf("Ámbar" to "#FFB547", "Azul" to "#5BC8FF", "Verde" to "#7EE081", "Rosa" to "#FF8FB1", "Lila" to "#B9A3FF")
    private fun dp(v: Int) = Ui.dp(this, v)

    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        Ui.ACENTO = Color.parseColor(temas[prefs.getInt("tema", 0)].second)
        expr = b?.getString("expr") ?: prefs.getString("expr", "")!!
        cursor = expr.length
        seccion = b?.getInt("seccion") ?: 0
        cientifica = prefs.getBoolean("cientifica", false)
        val raiz = Ui.columna(this).apply { setPadding(dp(8), dp(8), dp(8), dp(8)) }
        val nombres = listOf("Calculadora", "Conversor", "Gráfica", "Dinero", "Estadística", "Redes", "Bases", "Historial", "Tema")
        raiz.addView(Ui.chips(this, nombres, seccion) { mostrar(it) })
        cuerpo = FrameLayout(this)
        raiz.addView(cuerpo, LinearLayout.LayoutParams(-1, 0, 1f))
        setContentView(raiz)
        mostrar(seccion)
    }

    override fun onSaveInstanceState(b: Bundle) {
        super.onSaveInstanceState(b); b.putString("expr", expr); b.putInt("seccion", seccion)
    }

    override fun onPause() { super.onPause(); prefs.edit().putString("expr", expr).apply() }

    private fun mostrar(i: Int) {
        seccion = i
        cuerpo.removeAllViews()
        val v = when (i) {
            0 -> calculadora()
            1 -> conversor()
            2 -> grafica()
            3 -> dinero()
            4 -> desplazable(formulario(listOf("Números separados por espacios"), false) { Herramientas.estadistica(it[0]) })
            5 -> desplazable(formulario(listOf("IP, por ejemplo 192.168.1.10", "Prefijo, por ejemplo 24"), false) {
                Herramientas.subred(it[0], it[1].trim().toIntOrNull() ?: -1)
            })
            6 -> bases()
            7 -> historial()
            else -> tema()
        }
        cuerpo.addView(v)
        Ui.aparecer(v)
    }

    private fun desplazable(v: View) = ScrollView(this).apply { addView(v) }

    private fun texto(t: String, tam: Float, color: Int = Ui.TEXTO) = TextView(this).apply {
        text = t; textSize = tam; setTextColor(color); setPadding(dp(8), dp(4), dp(8), dp(4))
    }

    private fun avisar(t: String) = Toast.makeText(this, t, Toast.LENGTH_SHORT).show()

    private fun copiar(t: String) {
        (getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager).setPrimaryClip(ClipData.newPlainText("resultado", t))
        avisar("Copiado")
    }

    private fun campo(pista: String, numero: Boolean) = EditText(this).apply {
        hint = pista; setTextColor(Ui.TEXTO); setHintTextColor(Ui.SUAVE)
        if (numero) inputType = InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_FLAG_DECIMAL or InputType.TYPE_NUMBER_FLAG_SIGNED
    }

    private fun alCambiar(e: EditText, f: () -> Unit) = e.addTextChangedListener(object : TextWatcher {
        override fun beforeTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
        override fun onTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
        override fun afterTextChanged(s: Editable?) = f()
    })

    /** Campos de entrada con resultado en vivo; tocar el resultado lo copia. */
    private fun formulario(pistas: List<String>, numero: Boolean, calcular: (List<String>) -> String): LinearLayout {
        val col = Ui.columna(this)
        val campos = pistas.map { campo(it, numero) }
        val salida = texto("", 19f)
        campos.forEach { e ->
            col.addView(e)
            alCambiar(e) {
                salida.text = if (campos.any { it.text.isBlank() }) "" else calcular(campos.map { it.text.toString() })
            }
        }
        col.addView(salida)
        salida.setOnClickListener { if (salida.text.isNotEmpty()) copiar(salida.text.toString()) }
        return col
    }

    private fun historialLineas() = prefs.getString("hist", "")!!.lines().filter { it.isNotBlank() }

    private fun calculadora(): View {
        val col = Ui.columna(this)
        var grados = prefs.getBoolean("grados", true)
        // pantalla editable sin teclado del sistema, para mover el cursor
        val entrada = EditText(this).apply {
            textSize = 36f; setTextColor(Ui.TEXTO); gravity = Gravity.END or Gravity.BOTTOM
            background = null; showSoftInputOnFocus = false; hint = "0"; setHintTextColor(Ui.SUAVE)
            setText(expr); setSelection(cursor.coerceIn(0, expr.length)); requestFocus()
        }
        val previa = texto("", 24f, Ui.SUAVE).apply { gravity = Gravity.END }
        previa.setOnClickListener { if (previa.text.isNotEmpty()) copiar(previa.text.toString()) }

        fun valor() = Motor(expr, grados).evaluar()
        fun pintar() {
            previa.text = try { if (expr.isEmpty()) "" else Motor.formato(valor()) } catch (e: Exception) { "" }
        }
        alCambiar(entrada) { expr = entrada.text.toString(); cursor = entrada.selectionEnd; pintar() }

        fun insertar(t: String) {
            val a = entrada.selectionStart.coerceAtLeast(0)
            val b = entrada.selectionEnd.coerceAtLeast(0)
            entrada.text.replace(minOf(a, b), maxOf(a, b), t)
        }

        fun pulsar(k: String) {
            when (k) {
                "C" -> entrada.setText("")
                "⌫" -> {
                    val a = entrada.selectionStart
                    val b = entrada.selectionEnd
                    if (a != b) insertar("") else if (a > 0) entrada.text.delete(a - 1, a)
                }
                "=" -> try {
                    val abiertos = expr.count { it == '(' } - expr.count { it == ')' }
                    if (abiertos > 0) { entrada.append(")".repeat(abiertos)) }
                    val r = Motor.formato(valor())
                    if (r == "Error") avisar("Resultado no definido") else {
                        val nuevo = listOf("$expr = $r") + historialLineas()
                        prefs.edit().putString("hist", nuevo.take(200).joinToString("\n")).putString("ans", r).apply()
                        entrada.setText(r); entrada.setSelection(r.length)
                        Ui.aparecer(entrada)
                    }
                } catch (e: Exception) { avisar(e.message ?: "Error") }
                "( )" -> {
                    val antes = expr.take(entrada.selectionStart.coerceAtLeast(0))
                    val abiertos = antes.count { it == '(' } - antes.count { it == ')' }
                    val cierra = abiertos > 0 && antes.isNotEmpty() && (antes.last().isDigit() || antes.last() in ")π!%")
                    insertar(if (cierra) ")" else "(")
                }
                "Ans" -> insertar(prefs.getString("ans", "0")!!)
                "M+", "M−" -> try {
                    val m = prefs.getString("mem", "0")!!.toDouble() + if (k == "M+") valor() else -valor()
                    prefs.edit().putString("mem", Motor.formato(m)).apply()
                    avisar("Memoria: ${Motor.formato(m)}")
                } catch (e: Exception) { avisar("Nada que guardar") }
                "MR" -> insertar(prefs.getString("mem", "0")!!)
                "MC" -> { prefs.edit().remove("mem").apply(); avisar("Memoria borrada") }
                "a/b" -> try { avisar(Herramientas.fraccion(valor())); previa.text = Herramientas.fraccion(valor()) } catch (e: Exception) { avisar("Nada que convertir") }
                "x²" -> insertar("^2")
                "1/x" -> insertar("^-1")
                "∛" -> insertar("cbrt(")
                "sin", "cos", "tan", "asin", "acos", "atan", "sinh", "cosh", "tanh", "ln", "log", "abs", "comb", "perm", "mod" -> insertar("$k(")
                else -> insertar(k)
            }
        }

        fun teclado(filas: List<String>, grande: Boolean): LinearLayout {
            val t = Ui.columna(this)
            filas.forEach { f ->
                val fila = LinearLayout(this)
                f.split("|").forEach { k ->
                    val fondo = if (k == "=") Ui.ACENTO else if (grande) Ui.PANEL else Ui.FONDO
                    val color = if (k == "=") Ui.FONDO else if (k in listOf("÷", "×", "−", "+", "C", "⌫")) Ui.ACENTO else Ui.TEXTO
                    val b = Ui.boton(this, k, fondo, color, if (grande) 26f else 15f) { pulsar(k) }
                    b.setPadding(0, 0, 0, 0)
                    if (k == "⌫") b.setOnLongClickListener { entrada.setText(""); true }
                    fila.addView(b, LinearLayout.LayoutParams(0, -1, 1f).apply { setMargins(dp(2), dp(2), dp(2), dp(2)) })
                }
                t.addView(fila, LinearLayout.LayoutParams(-1, 0, 1f))
            }
            return t
        }

        col.addView(entrada, LinearLayout.LayoutParams(-1, 0, 1.4f))
        col.addView(previa)
        val avanzado = teclado(listOf(
            "sin|cos|tan|ln|log", "asin|acos|atan|√|∛", "sinh|cosh|tanh|x²|^",
            "π|e|!|1/x|abs", "comb|perm|mod|;|E", "M+|M−|MR|MC|a/b"
        ), false)
        avanzado.visibility = if (cientifica) View.VISIBLE else View.GONE

        val barra = LinearLayout(this)
        barra.addView(Ui.boton(this, "Científica", tam = 13f) {
            cientifica = !cientifica
            prefs.edit().putBoolean("cientifica", cientifica).apply()
            avanzado.visibility = if (cientifica) View.VISIBLE else View.GONE
            if (cientifica) Ui.aparecer(avanzado)
        })
        barra.addView(Ui.boton(this, if (grados) "Grados" else "Radianes", tam = 13f) {
            grados = !grados; prefs.edit().putBoolean("grados", grados).apply()
            it.text = if (grados) "Grados" else "Radianes"; pintar()
        }, LinearLayout.LayoutParams(-2, -2).apply { marginStart = dp(6) })
        barra.addView(Ui.boton(this, "Ans", tam = 13f) { pulsar("Ans") }, LinearLayout.LayoutParams(-2, -2).apply { marginStart = dp(6) })
        col.addView(barra)
        col.addView(avanzado, LinearLayout.LayoutParams(-1, 0, 2.6f))
        col.addView(teclado(listOf("C|( )|%|÷", "7|8|9|×", "4|5|6|−", "1|2|3|+", "⌫|0|.|="), true), LinearLayout.LayoutParams(-1, 0, 3.6f))
        pintar()
        return col
    }

    private fun conversor(): View {
        val grupos = linkedMapOf(
            "Longitud" to listOf("m" to 1.0, "km" to 1000.0, "cm" to 0.01, "mm" to 0.001, "pulgada" to 0.0254, "pie" to 0.3048, "yarda" to 0.9144, "milla" to 1609.344),
            "Peso" to listOf("kg" to 1.0, "g" to 0.001, "mg" to 0.000001, "libra" to 0.45359237, "onza" to 0.028349523125, "tonelada" to 1000.0),
            "Temperatura" to listOf("°C" to 1.0, "°F" to 1.0, "K" to 1.0),
            "Datos" to listOf("B" to 1.0, "KB" to 1024.0, "MB" to 1048576.0, "GB" to 1073741824.0, "TB" to 1099511627776.0, "bit" to 0.125),
            "Internet" to listOf("Mbps" to 1.0, "MB/s" to 8.0, "kbps" to 0.001, "Gbps" to 1000.0),
            "Velocidad" to listOf("m/s" to 1.0, "km/h" to 1 / 3.6, "mph" to 0.44704, "nudo" to 0.514444),
            "Área" to listOf("m²" to 1.0, "km²" to 1e6, "hectárea" to 1e4, "pie²" to 0.09290304),
            "Volumen" to listOf("L" to 1.0, "mL" to 0.001, "m³" to 1000.0, "galón" to 3.785411784),
            "Tiempo" to listOf("s" to 1.0, "min" to 60.0, "hora" to 3600.0, "día" to 86400.0, "semana" to 604800.0),
            "Frecuencia" to listOf("Hz" to 1.0, "kHz" to 1e3, "MHz" to 1e6, "GHz" to 1e9),
            "Presión" to listOf("Pa" to 1.0, "kPa" to 1000.0, "bar" to 1e5, "psi" to 6894.757, "atm" to 101325.0),
            "Energía" to listOf("J" to 1.0, "kJ" to 1000.0, "cal" to 4.184, "kcal" to 4184.0, "kWh" to 3600000.0)
        )
        val col = Ui.columna(this)
        val zona = Ui.columna(this)
        fun cargar(g: String) {
            zona.removeAllViews()
            val u = grupos[g]!!
            var origen = 0
            val valor = campo("Escribe el valor", true)
            val salida = Ui.columna(this)
            fun calcular() {
                salida.removeAllViews()
                val v = valor.text.toString().toDoubleOrNull() ?: return
                u.forEachIndexed { i, par ->
                    val r = if (g == "Temperatura") {
                        val c = when (origen) { 0 -> v; 1 -> (v - 32) / 1.8; else -> v - 273.15 }
                        when (i) { 0 -> c; 1 -> c * 1.8 + 32; else -> c + 273.15 }
                    } else v * u[origen].second / par.second
                    val t = texto("${Motor.formato(r)}  ${par.first}", 20f)
                    t.setOnClickListener { Ui.animar(t); copiar(Motor.formato(r)) }
                    salida.addView(t)
                }
            }
            zona.addView(Ui.chips(this, u.map { it.first }, 0) { origen = it; calcular() })
            zona.addView(valor)
            zona.addView(salida)
            alCambiar(valor) { calcular() }
            Ui.aparecer(zona)
        }
        val nombres = grupos.keys.toList()
        col.addView(Ui.chips(this, nombres, 0) { cargar(nombres[it]) })
        col.addView(zona)
        cargar(nombres[0])
        return desplazable(col)
    }

    private fun grafica(): View {
        val col = Ui.columna(this)
        val lienzo = Grafica(this)
        val campos = listOf("y1, por ejemplo x^2-3", "y2 (opcional), por ejemplo sin(x)", "y3 (opcional)").map { campo(it, false).apply { setSingleLine() } }
        campos[0].setText("x^2-3")
        campos.forEach { e ->
            col.addView(e)
            alCambiar(e) { lienzo.funciones = campos.map { it.text.toString() } }
        }
        col.addView(lienzo, LinearLayout.LayoutParams(-1, 0, 1f))
        return col
    }

    private fun dinero(): View {
        val col = Ui.columna(this)
        val zona = Ui.columna(this)
        fun cargar(i: Int) {
            zona.removeAllViews()
            val f = when (i) {
                0 -> formulario(listOf("Valor de la cuenta", "Propina %", "Personas"), true) { v -> numeros(v) { Herramientas.propina(it[0], it[1], it[2]) } }
                1 -> formulario(listOf("Precio", "Descuento %"), true) { v -> numeros(v) { Herramientas.descuento(it[0], it[1]) } }
                2 -> formulario(listOf("Valor", "IVA % (en Colombia el general es 19)"), true) { v -> numeros(v) { Herramientas.iva(it[0], it[1]) } }
                else -> formulario(listOf("Monto del préstamo", "Interés mensual %", "Número de meses"), true) { v -> numeros(v) { Herramientas.prestamo(it[0], it[1], it[2]) } }
            }
            zona.addView(f)
            Ui.aparecer(zona)
        }
        col.addView(Ui.chips(this, listOf("Propina", "Descuento", "IVA", "Préstamo"), 0) { cargar(it) })
        col.addView(zona)
        cargar(0)
        return desplazable(col)
    }

    private fun numeros(v: List<String>, f: (List<Double>) -> String): String {
        val n = v.mapNotNull { it.toDoubleOrNull() }
        return if (n.size == v.size) f(n) else "Revisa los números"
    }

    private fun bases(): View {
        val lista = listOf(10, 2, 8, 16)
        var base = 10
        val col = Ui.columna(this)
        val entrada = campo("Número entero", false)
        val salida = texto("", 20f)
        salida.setTextIsSelectable(true)
        fun calcular() {
            val n = entrada.text.toString().trim().toLongOrNull(base)
            salida.text = if (n == null) "Escribe un número válido para base $base" else
                "Decimal: $n\n\nBinario: ${n.toString(2)}\n\nOctal: ${n.toString(8)}\n\nHexadecimal: ${n.toString(16).uppercase()}"
        }
        col.addView(texto("Base del número que escribes", 14f, Ui.SUAVE))
        col.addView(Ui.chips(this, lista.map { "Base $it" }, 0) { base = lista[it]; calcular() })
        col.addView(entrada)
        col.addView(salida)
        alCambiar(entrada) { calcular() }
        return desplazable(col)
    }

    private fun historial(): View {
        val col = Ui.columna(this)
        val lista = Ui.columna(this)
        val buscar = campo("Buscar", false)
        fun llenar() {
            lista.removeAllViews()
            val h = historialLineas().filter { it.contains(buscar.text.toString()) }
            if (h.isEmpty()) lista.addView(texto("No hay operaciones", 16f, Ui.SUAVE))
            h.forEach { linea ->
                val t = texto(linea, 20f)
                t.setOnClickListener {
                    expr = linea.substringAfter("= "); cursor = expr.length
                    copiar(expr)
                }
                t.setOnLongClickListener {
                    expr = linea.substringBefore(" ="); cursor = expr.length
                    avisar("Operación lista en la calculadora"); true
                }
                lista.addView(t)
            }
        }
        val barra = LinearLayout(this)
        barra.addView(Ui.boton(this, "Compartir", tam = 14f) {
            val envio = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, historialLineas().joinToString("\n"))
            startActivity(Intent.createChooser(envio, "Compartir historial"))
        })
        barra.addView(Ui.boton(this, "Borrar todo", tam = 14f) {
            android.app.AlertDialog.Builder(this).setMessage("¿Borrar todo el historial?")
                .setPositiveButton("Borrar") { _, _ -> prefs.edit().remove("hist").apply(); llenar() }
                .setNegativeButton("Cancelar", null).show()
        }, LinearLayout.LayoutParams(-2, -2).apply { marginStart = dp(6) })
        col.addView(barra)
        col.addView(buscar)
        col.addView(texto("Toca: usar resultado · Mantén: usar operación", 13f, Ui.SUAVE))
        col.addView(lista)
        alCambiar(buscar) { llenar() }
        llenar()
        return desplazable(col)
    }

    private fun tema(): View {
        val col = Ui.columna(this)
        col.addView(texto("Color principal", 16f, Ui.SUAVE))
        col.addView(Ui.chips(this, temas.map { it.first }, prefs.getInt("tema", 0)) {
            prefs.edit().putInt("tema", it).apply(); recreate()
        })
        return col
    }
}
