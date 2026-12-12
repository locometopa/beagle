package es.locometopa.beagle

import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.Spacer
import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import kotlinx.coroutines.launch
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.Text
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

private val FORMATO_HORA = SimpleDateFormat("HH:mm", Locale("es", "ES"))
private val FORMATO_DIA = SimpleDateFormat("EEEE d 'de' MMMM", Locale("es", "ES"))

private fun mismoDia(a: Long, b: Long): Boolean {
    val x = Calendar.getInstance().apply { timeInMillis = a }
    val y = Calendar.getInstance().apply { timeInMillis = b }
    return x.get(Calendar.YEAR) == y.get(Calendar.YEAR) && x.get(Calendar.DAY_OF_YEAR) == y.get(Calendar.DAY_OF_YEAR)
}

fun diaTexto(ms: Long): String {
    val ahora = System.currentTimeMillis()
    return when {
        mismoDia(ms, ahora) -> "Hoy"
        mismoDia(ms, ahora + 86_400_000L) -> "Mañana"
        else -> FORMATO_DIA.format(Date(ms)).replaceFirstChar { it.uppercase() }
    }
}

/** Reproduce el evento en el mejor de mis canales; con ▲▼ se pasa a los otros que lo emiten. */
fun abrirEvento(contexto: Context, cat: Catalogo, e: Evento) {
    val canales = cat.canalesDe(e)
    if (canales.isNotEmpty()) abrirReproductor(contexto, canales, 0) else buscarEnMotor(contexto, e)
}

/** Evento sin canal: a petición, se busca en el catálogo del motor de Ace Stream del servidor y se elige qué ver. */
fun buscarEnMotor(contexto: Context, e: Evento) {
    val con = AccionesCanal.conexion ?: return
    val alcance = AccionesCanal.alcance ?: return
    fun buscar(q: String) {
        if (q.isBlank()) return
        android.widget.Toast.makeText(contexto, "Buscando «$q» en el motor…", android.widget.Toast.LENGTH_SHORT).show()
        alcance.launch {
            try {
                val r = con.buscarMotor(q.trim())
                if (r.isEmpty()) { android.widget.Toast.makeText(contexto, "El motor no tiene nada para «$q»", android.widget.Toast.LENGTH_LONG).show(); return@launch }
                val items = r.take(40)
                DialogoBeagle(contexto).setTitle("«$q» en el motor (${r.size})")
                    .setItems(items.map { x ->
                        val disp = x[3].toDoubleOrNull()?.takeIf { it >= 0 }?.let { " · ${(if (it <= 1.0) it * 100 else it).toInt()}%" } ?: ""
                        x[1] + (if (x[2].isNotEmpty() && x[2] != x[1]) " (${x[2]})" else "") + disp
                    }.toTypedArray()) { _, i ->
                        val x = items[i]
                        val canal = Canal("motor|" + x[0], x[1].ifEmpty { e.titulo }, "", false, e.titulo, "",
                            listOf(Enlace(x[0], x[2].ifEmpty { x[1] }, "infohash", "", "", 0)))
                        abrirReproductor(contexto, listOf(canal), 0)
                    }.setNegativeButton("Cancelar", null).show()
            } catch (x: Exception) {
                android.widget.Toast.makeText(contexto, x.message ?: "No se ha podido buscar", android.widget.Toast.LENGTH_LONG).show()
            }
        }
    }
    fun escribir(inicial: String) {
        val campo = android.widget.EditText(contexto).apply { setText(inicial); setSingleLine() }
        DialogoBeagle(contexto).setTitle("Buscar en el motor").setView(campo)
            .setPositiveButton("Buscar") { _, _ -> buscar(campo.text.toString()) }.setNegativeButton("Cancelar", null).show()
    }
    val opciones = ArrayList<String>(); val acciones = ArrayList<() -> Unit>()
    for (c in e.canales.distinct().take(4)) { opciones.add("Buscar la cadena: $c"); acciones.add { buscar(c) } }
    opciones.add("Buscar el evento: ${e.titulo}"); acciones.add { buscar(e.titulo) }
    opciones.add("Escribir otra búsqueda…"); acciones.add { escribir(e.canales.firstOrNull() ?: e.titulo) }
    DialogoBeagle(contexto).setTitle("«${e.titulo}» no tiene canal en tus listas")
        .setItems(opciones.toTypedArray()) { _, i -> acciones[i]() }.setNegativeButton("Cerrar", null).show()
}

/** Un evento: hora (o «EN DIRECTO»), título, competición y cuántos de mis canales lo dan. */
@Composable
fun FilaEvento(e: Evento, cat: Catalogo, aviso: Boolean = false, onLongClick: (() -> Unit)? = null, onMenu: (() -> Unit)? = null, onClick: () -> Unit) {
    val mios = cat.canalesDe(e)
    val (txtCanal, colorCanal) = when {
        mios.isNotEmpty() -> (if (mios.size == 1) mios[0].titulo else "${mios[0].titulo} +${mios.size - 1}") to Colores.Bien
        e.posible -> "posible canal" to Colores.Aviso
        e.apagada -> "en una lista apagada" to Colores.Aviso
        e.enAbierto -> "en abierto" to Colores.Apagado
        else -> "sin canal" to Colores.Apagado
    }
    if (esMovil()) {
        // Móvil: arriba la hora y el canal, debajo el título a todo el ancho
        Fila(onClick = onClick, modifier = Modifier.fillMaxWidth(), onLongClick = onLongClick, onMenu = onMenu) {
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                    val hora = FORMATO_HORA.format(Date(e.inicio))
                    when {
                        e.aplazado -> Text("Aplazado", fontSize = 13.sp, color = Colores.Aviso, fontWeight = FontWeight.Bold)
                        e.vivo -> Text("● DIRECTO · desde $hora", fontSize = 13.sp, color = Colores.Directo, fontWeight = FontWeight.Bold)
                        else -> Text(hora, fontSize = 15.sp, color = Colores.Acento, fontWeight = FontWeight.Bold)
                    }
                    Spacer(Modifier.weight(1f))
                    Text(txtCanal, fontSize = 13.sp, color = colorCanal, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                        modifier = Modifier.padding(start = 8.dp).widthIn(max = 170.dp))
                }
                Text((if (aviso) "🔔 " else "") + e.titulo, fontSize = 17.sp, color = Colores.Texto, fontWeight = FontWeight.SemiBold, maxLines = 2,
                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis, modifier = Modifier.padding(top = 2.dp))
                val sub = listOf(e.deporte, e.competicion).filter { it.isNotEmpty() && it != e.titulo }.joinToString(" · ")
                if (sub.isNotEmpty()) Text(sub, fontSize = 13.sp, color = Colores.Apagado, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
            }
        }
        return
    }
    Fila(onClick = onClick, modifier = Modifier.fillMaxWidth(), onLongClick = onLongClick, onMenu = onMenu) {
        Box(Modifier.width(110.dp)) {
            when {
                e.aplazado -> Text("Aplazado", fontSize = 16.sp, color = Colores.Aviso)
                e.vivo -> Column {
                    Text("EN DIRECTO", fontSize = 16.sp, color = Colores.Directo, fontWeight = FontWeight.Bold)
                    Text("desde las " + FORMATO_HORA.format(Date(e.inicio)), fontSize = 14.sp, color = Colores.Apagado)
                }
                else -> Text(FORMATO_HORA.format(Date(e.inicio)), fontSize = 22.sp, color = Colores.Texto)
            }
        }
        Column(Modifier.weight(1f)) {
            Text((if (aviso) "🔔 " else "") + e.titulo, fontSize = 20.sp, color = Colores.Texto)
            val sub = listOf(e.deporte, e.competicion).filter { it.isNotEmpty() && it != e.titulo }.joinToString(" · ")
            if (sub.isNotEmpty()) Text(sub, fontSize = 14.sp, color = Colores.Apagado)
        }
        val (txt, color) = when {
            mios.isNotEmpty() -> (if (mios.size == 1) mios[0].titulo else "${mios[0].titulo} +${mios.size - 1}") to Colores.Bien
            e.posible -> "posible canal" to Colores.Aviso
            e.apagada -> "en una lista apagada" to Colores.Aviso
            e.enAbierto -> "en abierto" to Colores.Apagado
            else -> "sin canal" to Colores.Apagado
        }
        Text(txt, fontSize = 15.sp, color = color)
    }
}

/** Agenda deportiva que da el servidor (ya cruzada con mis canales): filtros en una fila arriba y los eventos en lista, como HomeTV. */
@Composable
fun PantallaAgenda(datos: Datos, conexion: Conexion) {
    val contexto = LocalContext.current
    val cat = datos.catalogo
    var filtro by remember { mutableStateOf("Todos") }
    val alcance = androidx.compose.runtime.rememberCoroutineScope()
    val avisos = remember { androidx.compose.runtime.mutableStateListOf<String>().also { l -> conexion.avisos().forEach { l.add(it.id) } } }
    fun alternarAviso(e: Evento) {
        alcance.launch {
            try {
                val puesto = conexion.alternarAviso(e)
                if (puesto) avisos.add(e.id) else avisos.remove(e.id)
                android.widget.Toast.makeText(contexto, if (puesto) "Te avisaré 2 minutos antes de «${e.titulo}» (con Beagle abierta)" else "Aviso quitado", android.widget.Toast.LENGTH_LONG).show()
            } catch (x: Exception) { android.widget.Toast.makeText(contexto, x.message ?: "No se ha podido", android.widget.Toast.LENGTH_LONG).show() }
        }
    }
    fun menuEvento(e: Evento) {
        val textos = ArrayList<String>()
        val acciones = ArrayList<() -> Unit>()
        textos.add(if (e.id in avisos) "🔕  Quitar el aviso" else "🔔  Avisarme cuando vaya a empezar")
        acciones.add { alternarAviso(e) }
        textos.add("🔎  Buscar canal en el motor del servidor…"); acciones.add { buscarEnMotor(contexto, e) }
        if (e.canales.isNotEmpty()) { textos.add("✎  Elegir qué canal es el de la agenda…"); acciones.add { asignarCanal(contexto, datos, conexion, e) } }
        DialogoBeagle(contexto).setTitle(e.titulo).setItems(textos.toTypedArray()) { _, i -> acciones[i]() }.setNegativeButton("Cerrar", null).show()
    }
    Column(Modifier.fillMaxSize().padding(horizontal = if (esMovil()) 10.dp else 20.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (esMovil()) Text("Agenda", fontSize = 28.sp, color = Colores.Texto, fontWeight = FontWeight.SemiBold)
        if (cat == null) {
            Text(if (datos.cargando) "Cargando…" else datos.error ?: "Sin datos", fontSize = 20.sp, color = Colores.Apagado)
            return@Column
        }
        if (cat.eventos.isEmpty()) {
            Text("El servidor no tiene agenda ahora mismo.", fontSize = 20.sp, color = Colores.Apagado)
            return@Column
        }
        // Se calcula una vez por agenda y filtro (no en cada movimiento del mando: así no da tirones)
        val filtros = remember(cat) { listOf("Todos", "En directo", "En abierto", "Con mis canales") + cat.eventos.map { it.deporte }.filter { it.isNotEmpty() }.distinct().sorted() }
        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            items(filtros, key = { it }) { f -> Chip(f, f == filtro, { filtro = f }) }
        }
        val lista = remember(cat, filtro) { cat.eventos.filter {
            when (filtro) {
                "Todos" -> true
                "En directo" -> it.vivo
                "En abierto" -> it.enAbierto
                "Con mis canales" -> !it.posible && !it.apagada && cat.canalesDe(it).isNotEmpty()
                else -> it.deporte == filtro
            }
        } }
        // Cabeceras de día entre los eventos («Hoy», «Mañana»…)
        val filas = remember(lista) {
            val l = ArrayList<Any>()
            var ultimoDia = 0L
            for (e in lista) {
                if (ultimoDia == 0L || !mismoDia(ultimoDia, e.inicio)) { l.add(diaTexto(e.inicio)); ultimoDia = e.inicio }
                l.add(e)
            }
            l
        }
        var elegido by remember(filtro) { mutableStateOf(lista.firstOrNull()) }
        if (filas.isEmpty()) Text("No hay eventos con este filtro.", fontSize = 18.sp, color = Colores.Apagado)
        else Row(Modifier.weight(1f).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(20.dp)) {
        LazyColumn(Modifier.weight(1f).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items(filas, key = { if (it is Evento) "e-${it.id}" else "d-$it" }) { f ->
                if (f is Evento) Row(Modifier.fillMaxWidth().onFocusChanged { if (it.hasFocus) elegido = f }, verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                    Box(Modifier.weight(1f)) {
                        FilaEvento(f, cat, aviso = f.id in avisos, onLongClick = { alternarAviso(f) }, onMenu = { menuEvento(f) }) { abrirEvento(contexto, cat, f) }
                    }
                    Fila(onClick = { menuEvento(f) }, modifier = Modifier.padding(start = 8.dp)) { Text("⋮", fontSize = 24.sp, color = Colores.Apagado) }
                }
                else Text((f as String).uppercase(), fontSize = 15.sp, color = Colores.Acento, fontWeight = FontWeight.SemiBold, letterSpacing = 1.sp, modifier = Modifier.padding(top = 12.dp, bottom = 2.dp, start = 6.dp))
            }
        }
        if (!esMovil()) elegido?.let { e -> DetalleEventoTele(e, cat, e.id in avisos, { alternarAviso(it) }, { menuEvento(it) }) }
        }
    }
}

/** «Asignar canal» a mano: cuando el nombre de la cadena de la agenda no cuadra con mis canales, se elige cuál es. */
private fun asignarCanal(contexto: Context, datos: Datos, conexion: Conexion, e: Evento) {
    val cat = datos.catalogo ?: return
    fun buscar(nombre: String) {
        val campo = android.widget.EditText(contexto).apply { hint = "Escribe parte del nombre de tu canal"; setSingleLine() }
        DialogoBeagle(contexto)
            .setTitle("¿Qué canal es «$nombre»?").setView(campo)
            .setPositiveButton("Buscar") { _, _ ->
                val encontrados = Modelo.buscar(cat.canales, campo.text.toString()).take(30)
                if (encontrados.isEmpty()) { android.widget.Toast.makeText(contexto, "Ninguno se llama así", android.widget.Toast.LENGTH_SHORT).show(); return@setPositiveButton }
                DialogoBeagle(contexto)
                    .setTitle("Elige el canal para «$nombre»")
                    .setItems(encontrados.map { it.titulo }.toTypedArray()) { _, i ->
                        val ids = encontrados[i].enlaces.map { it.id }.filter { it.isNotEmpty() }
                        AccionesCanal.alcance?.launch {
                            try { conexion.asignarAgenda(nombre, ids); datos.recargar(); android.widget.Toast.makeText(contexto, "Hecho: «$nombre» es ${encontrados[i].titulo}", android.widget.Toast.LENGTH_LONG).show() }
                            catch (x: Exception) { android.widget.Toast.makeText(contexto, x.message ?: "No se ha podido", android.widget.Toast.LENGTH_LONG).show() }
                        }
                    }.setNegativeButton("Cancelar", null).show()
            }.setNegativeButton("Cancelar", null).show()
    }
    if (e.canales.size == 1) buscar(e.canales[0])
    else DialogoBeagle(contexto)
        .setTitle("Asignar canal: ¿de qué cadena?").setItems(e.canales.toTypedArray()) { _, i -> buscar(e.canales[i]) }
        .setNegativeButton("Cancelar", null).show()
}
