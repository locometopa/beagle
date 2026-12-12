package es.locometopa.beagle

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.type
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.Text
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/* Diseño «A · Escaparate» para la tele: menú de iconos a la izquierda, destacado grande y filas para el mando. */

/** Letra del texto (Figtree) y de horas, marcadores y títulos (Barlow Condensed). */
val Figtree = FontFamily(
    Font(R.font.figtree_regular, FontWeight.Normal),
    Font(R.font.figtree_medium, FontWeight.Medium),
    Font(R.font.figtree_semibold, FontWeight.SemiBold),
    Font(R.font.figtree_bold, FontWeight.Bold),
)
val Marcador = FontFamily(
    Font(R.font.barlow_semibold, FontWeight.SemiBold),
    Font(R.font.barlow_bold, FontWeight.Bold),
)
val Dorado = Color(0xFFE2AE49)

private val HORA = SimpleDateFormat("HH:mm", Locale("es", "ES"))
fun horaDe(ms: Long): String = HORA.format(Date(ms))

/** Iconos de trazo (los mismos que los bocetos), dibujados a partir de su ruta SVG. */
private val RUTAS = mapOf(
    "Inicio" to "M3 11l9-7 9 7v9a1 1 0 0 1-1 1h-5v-6h-6v6H4a1 1 0 0 1-1-1z",
    "Agenda" to "M5 5h14a2 2 0 0 1 2 2v12a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2V7a2 2 0 0 1 2-2zM3 10h18M8 3v4M16 3v4",
    "Canales" to "M4 6h16a2 2 0 0 1 2 2v10a2 2 0 0 1-2 2H4a2 2 0 0 1-2-2V8a2 2 0 0 1 2-2zM8 2l4 4 4-4",
    "Vídeos" to "M7 4v16l13-8z",
    "Buscar" to "M11 4a7 7 0 1 1 0 14a7 7 0 1 1 0-14zM20 20l-4-4",
    "Listas" to "M8 6h13M8 12h13M8 18h13M3 6h.01M3 12h.01M3 18h.01",
    "Móvil" to "M7 2h10a2 2 0 0 1 2 2v16a2 2 0 0 1-2 2H7a2 2 0 0 1-2-2V4a2 2 0 0 1 2-2zM12 18h.01",
    "Ajustes" to "M12 9a3 3 0 1 1 0 6a3 3 0 1 1 0-6zM12 2v3M12 19v3M2 12h3M19 12h3M4.9 4.9l2.1 2.1M17 17l2.1 2.1M4.9 19.1L7 17M17 7l2.1-2.1",
)

private val cacheIconos = HashMap<String, ImageVector>()
fun icono(nombre: String): ImageVector = cacheIconos.getOrPut(nombre) {
    ImageVector.Builder(nombre, 24.dp, 24.dp, 24f, 24f).addPath(
        PathParser().parsePathString(RUTAS[nombre] ?: RUTAS.getValue("Inicio")).toNodes(),
        stroke = SolidColor(Color.White), strokeLineWidth = 2f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round,
    ).build()
}

@Composable
fun Icono(nombre: String, color: Color, tam: Dp = 20.dp) {
    androidx.compose.foundation.Image(rememberVectorPainter(icono(nombre)), nombre, Modifier.size(tam),
        colorFilter = androidx.compose.ui.graphics.ColorFilter.tint(color))
}

/**
 * Menú lateral de iconos. Encogido ocupa poco; al entrar con ◀ se despliega con los nombres por encima del contenido.
 * La sección elegida va en amarillo; la que tiene el foco, en blanco.
 */
@OptIn(androidx.compose.ui.ExperimentalComposeUiApi::class)
@Composable
fun MenuLateral(secciones: List<Pair<String, String>>, actual: String, alElegir: (String) -> Unit, pie: @Composable () -> Unit) {
    var abierto by remember { mutableStateOf(false) }
    val ancho by animateDpAsState(if (abierto) 230.dp else 64.dp, label = "menu")
    val pedirActual = remember { FocusRequester() }
    Column(
        Modifier.width(ancho).fillMaxHeight().background(Colores.Lateral)
            .onFocusChanged { abierto = it.hasFocus }
            .androidxFocusEnter(pedirActual)
            .padding(horizontal = 8.dp, vertical = 18.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Text(if (abierto) "Beagle TV" else "B", fontFamily = Marcador, fontWeight = FontWeight.Bold, fontSize = 18.sp, color = Dorado,
            modifier = Modifier.padding(start = 12.dp, bottom = 14.dp), maxLines = 1)
        for ((id, nombre) in secciones) {
            if (id == "Ajustes") Spacer(Modifier.weight(1f))
            val fuente = remember { MutableInteractionSource() }
            val foco by fuente.collectIsFocusedAsState()
            val elegida = id == actual
            val fondo = if (foco) Color.White else if (elegida) Colores.Acento else Color.Transparent
            val tinta = if (foco || elegida) Colores.Fondo else Colores.Apagado
            Row(
                Modifier.fillMaxWidth().height(40.dp).clip(RoundedCornerShape(12.dp)).background(fondo)
                    .then(if (elegida) Modifier.focusRequester(pedirActual) else Modifier)
                    .clickable(interactionSource = fuente, indication = null) { alElegir(id) }
                    .padding(horizontal = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icono(nombre, tinta, 18.dp)
                if (abierto) Text(nombre, fontFamily = Figtree, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = tinta,
                    modifier = Modifier.padding(start = 14.dp), maxLines = 1)
            }
        }
        if (abierto) pie()
    }
}

/** Al entrar en el menú desde el contenido, el foco va a la sección en la que estás, no a la primera. */
@OptIn(androidx.compose.ui.ExperimentalComposeUiApi::class)
private fun Modifier.androidxFocusEnter(destino: FocusRequester): Modifier =
    this.focusProperties { enter = { destino } }.focusGroup()

/** Cabecera de cada pantalla: título a la izquierda; estado del motor y reloj a la derecha. */
@Composable
fun CabeceraTele(titulo: String, dorado: Boolean, estado: Pair<String, Color>, vpn: Pair<String, Color>?) {
    var hora by remember { mutableStateOf(horaDe(System.currentTimeMillis())) }
    LaunchedEffect(Unit) { while (true) { hora = horaDe(System.currentTimeMillis()); kotlinx.coroutines.delay(15_000) } }
    Row(Modifier.fillMaxWidth().padding(start = 32.dp, end = 36.dp, top = 20.dp, bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(titulo, fontFamily = Marcador, fontWeight = FontWeight.Bold, fontSize = if (dorado) 20.sp else 28.sp, color = if (dorado) Dorado else Colores.Texto)
        Spacer(Modifier.weight(1f))
        for (p in listOfNotNull(estado, vpn)) {
            Box(Modifier.size(7.dp).clip(RoundedCornerShape(50)).background(p.second))
            Text(p.first, fontFamily = Figtree, fontSize = 12.sp, color = Colores.Apagado, modifier = Modifier.padding(start = 7.dp, end = 18.dp))
        }
        Text(hora, fontFamily = Marcador, fontWeight = FontWeight.SemiBold, fontSize = 22.sp, color = Colores.Texto)
    }
}

/** Botón en píldora para la tele: amarillo el principal; con el foco, blanco y algo más grande. */
@Composable
fun BotonTele(texto: String, onClick: () -> Unit, principal: Boolean = false, modifier: Modifier = Modifier, icono: String? = null) {
    val fuente = remember { MutableInteractionSource() }
    val foco by fuente.collectIsFocusedAsState()
    val escala by animateFloatAsState(if (foco) 1.06f else 1f, label = "boton")
    val fondo = if (foco) Color.White else if (principal) Colores.Acento else Colores.Panel
    Row(
        modifier.graphicsLayer { scaleX = escala; scaleY = escala }.height(36.dp).clip(RoundedCornerShape(50))
            .background(fondo).border(1.dp, if (foco || principal) Color.Transparent else Colores.Linea, RoundedCornerShape(50))
            .clickable(interactionSource = fuente, indication = null, onClick = onClick).padding(horizontal = 18.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icono != null) { Icono(icono, if (foco || principal) Colores.Fondo else Colores.Texto, 14.dp); Spacer(Modifier.width(8.dp)) }
        Text(texto, fontFamily = Figtree, fontSize = 14.sp, fontWeight = if (principal) FontWeight.Bold else FontWeight.SemiBold,
            color = if (foco || principal) Colores.Fondo else Colores.Texto, maxLines = 1)
    }
}

/** Tarjeta con foco claro para el mando: fondo más claro, borde amarillo y un pelín más grande. */
@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
fun TarjetaTele(
    modifier: Modifier = Modifier, onClick: () -> Unit, onLongClick: (() -> Unit)? = null, alFoco: (() -> Unit)? = null, onMenu: (() -> Unit)? = null,
    contenido: @Composable () -> Unit,
) {
    val fuente = remember { MutableInteractionSource() }
    val foco by fuente.collectIsFocusedAsState()
    LaunchedEffect(foco) { if (foco) alFoco?.invoke() }
    val escala by animateFloatAsState(if (foco) 1.05f else 1f, label = "tarjeta")
    val forma = RoundedCornerShape(12.dp)
    Box(
        modifier.graphicsLayer { scaleX = escala; scaleY = escala }.clip(forma)
            .background(if (foco) Colores.PanelFoco else Colores.Panel)
            .border(2.dp, if (foco) Colores.Acento else Color.Transparent, forma)
            .onKeyEvent { k ->
                // Tecla ≡ del mando: opciones
                if (onMenu != null && k.key == androidx.compose.ui.input.key.Key.Menu) {
                    if (k.type == androidx.compose.ui.input.key.KeyEventType.KeyUp) onMenu(); true
                } else false
            }
            .combinedClickable(interactionSource = fuente, indication = null, onClick = onClick, onLongClick = onLongClick)
            .padding(horizontal = 12.dp, vertical = 10.dp),
    ) { contenido() }
}


@Composable
fun TituloFilaTele(texto: String) {
    Text(texto, fontFamily = Figtree, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = Colores.Texto,
        modifier = Modifier.padding(start = 2.dp, top = 14.dp, bottom = 8.dp))
}

/** Lo que pone en una tarjeta de evento: «min 63» si va en directo, si no la hora. */
fun marcaEvento(e: Evento): String {
    if (!e.vivo) return horaDe(e.inicio)
    val min = ((System.currentTimeMillis() - e.inicio) / 60_000).toInt()
    return if (min in 0..130) "min $min" else "en directo"
}

/** Portada de la tele: el destacado arriba (cambia con el evento que tenga el foco) y filas para moverse con ◀▶. */
@Composable
fun PortadaTele(datos: Datos, cat: Catalogo, ajustes: Ajustes, conexion: Conexion, verAgenda: () -> Unit) {
    val contexto = LocalContext.current
    val alcance = androidx.compose.runtime.rememberCoroutineScope()
    val ahora = System.currentTimeMillis()
    // Todo se calcula una vez por catálogo: moverse con el mando solo cambia el destacado, sin rehacer listas
    val conCanal = remember(cat) { cat.eventos.filter { !it.aplazado && !it.posible && !it.apagada && cat.canalesDe(it).isNotEmpty() } }
    val enDirecto = remember(conCanal) { conCanal.filter { it.vivo } }
    val luego = remember(conCanal) { conCanal.filter { !it.vivo && it.inicio < ahora + 12 * 3600_000L } }
    val vistos = remember(cat) { val porClave = cat.canales.associateBy { it.clave }; ajustes.vistos.mapNotNull { porClave[it] }.take(10) }
    val favoritos = remember(cat, datos.cambios) { cat.canales.filter { it.favorito } }
    val porCategoria = remember(cat) {
        val ocultas = datos.ocultas
        cat.canales.filter { it.categoria.isNotEmpty() && Modelo.sinTildes(it.categoria) !in ocultas }.groupBy { it.categoria }
            .let { m -> cat.categorias.filter { it in m }.take(14).map { it to m.getValue(it).sortedBy { c -> c.estado }.take(14) } }
    }
    var destacado by remember(cat) { mutableStateOf((enDirecto + luego).firstOrNull()) }
    val pedirVer = remember { FocusRequester() }
    LaunchedEffect(cat) { try { pedirVer.requestFocus() } catch (_: Exception) {} }
    val avisos = remember { androidx.compose.runtime.mutableStateListOf<String>().also { l -> conexion.avisos().forEach { l.add(it.id) } } }

    LazyColumn(Modifier.fillMaxWidth().padding(start = 32.dp, end = 36.dp)) {
        item(key = "destacado") {
            val e = destacado
            Row(Modifier.fillMaxWidth().padding(top = 4.dp, bottom = 6.dp)) {
                Column(Modifier.weight(1f).padding(end = 24.dp)) {
                    if (e == null) {
                        Text("Hoy no hay partidos con tus canales", fontFamily = Marcador, fontWeight = FontWeight.Bold, fontSize = 34.sp, color = Colores.Texto)
                        Spacer(Modifier.height(12.dp))
                        BotonTele("Ver la agenda", verAgenda, principal = true, modifier = Modifier.focusRequester(pedirVer))
                    } else {
                        val mios = cat.canalesDe(e)
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            if (e.vivo) Box(Modifier.size(7.dp).clip(RoundedCornerShape(50)).background(Colores.Directo))
                            Text(if (e.vivo) "En directo desde las ${horaDe(e.inicio)}" else "Hoy a las ${horaDe(e.inicio)}",
                                fontFamily = Figtree, fontWeight = FontWeight.Bold, fontSize = 13.sp,
                                color = if (e.vivo) Colores.Directo else Colores.Acento, modifier = Modifier.padding(start = if (e.vivo) 8.dp else 0.dp))
                        }
                        Text(e.titulo, fontFamily = Marcador, fontWeight = FontWeight.Bold, fontSize = 42.sp, lineHeight = 42.sp,
                            color = Colores.Texto, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 6.dp))
                        Text(listOf(e.competicion, mios.firstOrNull()?.titulo?.let { "en $it" }).filter { !it.isNullOrEmpty() }.joinToString(" · "),
                            fontFamily = Figtree, fontSize = 14.sp, color = Color(0xFFD5E0E6), maxLines = 1, modifier = Modifier.padding(top = 6.dp))
                        if (e.vivo) {
                            val f = ((ahora - e.inicio) / (110f * 60_000)).coerceIn(0.02f, 1f)
                            Row(Modifier.padding(top = 10.dp).width(320.dp), verticalAlignment = Alignment.CenterVertically) {
                                Box(Modifier.weight(1f).height(3.dp).clip(RoundedCornerShape(2.dp)).background(Colores.Linea)) {
                                    Box(Modifier.fillMaxWidth(f).height(3.dp).background(Colores.Directo))
                                }
                                Text(marcaEvento(e), fontFamily = Marcador, fontWeight = FontWeight.SemiBold, fontSize = 15.sp, color = Colores.Texto, modifier = Modifier.padding(start = 10.dp))
                            }
                        }
                        Row(Modifier.padding(top = 14.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            BotonTele(if (mios.isNotEmpty()) "Ver en ${mios[0].titulo.take(22)}" else "Buscar canal", { abrirEvento(contexto, cat, e) },
                                principal = true, icono = "Vídeos", modifier = Modifier.focusRequester(pedirVer))
                            if (mios.size > 1) BotonTele("Otros canales (${mios.size - 1})", {
                                DialogoBeagle(contexto).setTitle(e.titulo).setItems(mios.map { it.titulo }.toTypedArray()) { _, i ->
                                    abrirReproductor(contexto, mios, i)
                                }.setNegativeButton("Cerrar", null).show()
                            })
                            if (!e.vivo) BotonTele(if (e.id in avisos) "Quitar aviso" else "Avisarme", {
                                alcance.launch {
                                    try { if (conexion.alternarAviso(e)) avisos.add(e.id) else avisos.remove(e.id) } catch (_: Exception) {}
                                }
                            })
                        }
                    }
                }
                // Lo que viene esta noche, a la derecha
                Column(Modifier.width(260.dp).clip(RoundedCornerShape(14.dp)).background(Colores.Panel).padding(16.dp)) {
                    Text("A continuación", fontFamily = Figtree, fontSize = 12.sp, color = Colores.Apagado)
                    for (x in luego.take(4)) Row(Modifier.padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(horaDe(x.inicio), fontFamily = Marcador, fontWeight = FontWeight.SemiBold, fontSize = 17.sp, color = Colores.Acento, modifier = Modifier.width(48.dp))
                        Text(x.titulo, fontFamily = Figtree, fontSize = 13.sp, color = Colores.Texto, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    if (luego.isEmpty()) Text("Nada más con tus canales en las próximas horas.", fontFamily = Figtree, fontSize = 13.sp, color = Colores.Apagado, modifier = Modifier.padding(top = 8.dp))
                    Spacer(Modifier.height(10.dp))
                    BotonTele("Toda la agenda", verAgenda)
                }
            }
        }
        if (enDirecto.isNotEmpty()) {
            item(key = "t-vivo") { TituloFilaTele("En directo ahora") }
            item(key = "r-vivo") { FilaEventosTele(enDirecto, cat) { destacado = it } }
        }
        if (luego.isNotEmpty()) {
            item(key = "t-luego") { TituloFilaTele("Hoy más tarde") }
            item(key = "r-luego") { FilaEventosTele(luego, cat) { destacado = it } }
        }
        if (favoritos.isNotEmpty()) {
            item(key = "t-fav") { TituloFilaTele("Tus canales") }
            item(key = "r-fav") { FilaCanalesTele(favoritos, datos) }
        }
        if (vistos.isNotEmpty()) {
            item(key = "t-vistos") { TituloFilaTele("Vistos hace poco") }
            item(key = "r-vistos") { FilaCanalesTele(vistos, datos) }
        }
        if (ajustes.filasCategorias) {
            for ((nombre, lista) in porCategoria) {
                item(key = "t-cat-$nombre") { TituloFilaTele(nombre) }
                item(key = "r-cat-$nombre") { FilaCanalesTele(lista, datos) }
            }
        }
        item(key = "fin") { Spacer(Modifier.height(30.dp)) }
    }
}

@Composable
private fun FilaEventosTele(eventos: List<Evento>, cat: Catalogo, alFoco: (Evento) -> Unit) {
    val contexto = LocalContext.current
    LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp), contentPadding = androidx.compose.foundation.layout.PaddingValues(vertical = 6.dp, horizontal = 4.dp)) {
        items(eventos, key = { it.id }) { e ->
            TarjetaTele(Modifier.width(190.dp).height(88.dp), onClick = { abrirEvento(contexto, cat, e) }, alFoco = { alFoco(e) }) {
                Column {
                    Text((if (e.vivo) "● " else "") + marcaEvento(e), fontFamily = Figtree, fontWeight = FontWeight.Bold, fontSize = 11.sp,
                        color = if (e.vivo) Colores.Directo else Colores.Acento)
                    Text(e.titulo, fontFamily = Figtree, fontWeight = FontWeight.Bold, fontSize = 14.sp, color = Colores.Texto, maxLines = 2,
                        overflow = TextOverflow.Ellipsis, lineHeight = 16.sp, modifier = Modifier.padding(top = 2.dp))
                    Spacer(Modifier.weight(1f))
                    Text(cat.canalesDe(e).firstOrNull()?.titulo ?: "", fontFamily = Figtree, fontSize = 11.sp, color = Colores.Apagado, maxLines = 1)
                }
            }
        }
    }
}

@Composable
private fun FilaCanalesTele(canales: List<Canal>, datos: Datos) {
    val contexto = LocalContext.current
    LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp), contentPadding = androidx.compose.foundation.layout.PaddingValues(vertical = 6.dp, horizontal = 4.dp)) {
        items(canales.size, key = { canales[it].clave }) { i ->
            val c = canales[i]
            TarjetaTele(Modifier.width(120.dp).height(60.dp), onClick = { abrirReproductor(contexto, canales, i) }, onLongClick = { datos.alFavorito(c) }) {
                Column {
                    Box(Modifier.size(6.dp).clip(RoundedCornerShape(50)).background(Color(Estilo.colorEstado(c.estado))))
                    Spacer(Modifier.weight(1f))
                    Text(c.titulo, fontFamily = Marcador, fontWeight = FontWeight.SemiBold, fontSize = 15.sp, lineHeight = 16.sp,
                        color = if (c.estado == 2) Colores.Apagado else Colores.Texto, maxLines = 2, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
}

/** Detalle del evento elegido en la Agenda (a la derecha): dónde verlo, con el canal oficial primero. */
@Composable
fun DetalleEventoTele(e: Evento?, cat: Catalogo, aviso: Boolean, alternarAviso: (Evento) -> Unit, menu: (Evento) -> Unit) {
    val contexto = LocalContext.current
    Column(Modifier.width(250.dp).fillMaxHeight().clip(RoundedCornerShape(14.dp)).background(Colores.Panel).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (e == null) { Text("Elige un evento", fontFamily = Figtree, fontSize = 14.sp, color = Colores.Apagado); return@Column }
        Text(if (e.vivo) "● En directo · ${marcaEvento(e)}" else "${diaTexto(e.inicio)} · ${horaDe(e.inicio)}", fontFamily = Figtree, fontWeight = FontWeight.Bold,
            fontSize = 12.sp, color = if (e.vivo) Colores.Directo else Colores.Acento)
        Text(e.titulo, fontFamily = Marcador, fontWeight = FontWeight.Bold, fontSize = 28.sp, lineHeight = 29.sp, color = Colores.Texto, maxLines = 3, overflow = TextOverflow.Ellipsis)
        Text(listOf(e.deporte, e.competicion).filter { it.isNotEmpty() }.distinct().joinToString(" · "), fontFamily = Figtree, fontSize = 12.sp, color = Colores.Apagado)
        val mios = cat.canalesDe(e)
        Text("Dónde verlo", fontFamily = Figtree, fontSize = 12.sp, color = Colores.Apagado, modifier = Modifier.padding(top = 4.dp))
        if (mios.isEmpty()) BotonTele("Buscar en el motor", { buscarEnMotor(contexto, e) }, principal = true)
        for ((i, c) in mios.take(4).withIndex()) {
            BotonTele(if (i == 0) "${c.titulo.take(24)} · oficial" else c.titulo.take(30), { abrirReproductor(contexto, mios, i) }, principal = i == 0)
        }
        Spacer(Modifier.weight(1f))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (!e.vivo) BotonTele(if (aviso) "Quitar aviso" else "Avisarme", { alternarAviso(e) })
            BotonTele("Más", { menu(e) })
        }
    }
}
