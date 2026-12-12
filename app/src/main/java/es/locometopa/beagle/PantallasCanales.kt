package es.locometopa.beagle

import android.content.Context
import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.grid.items as itemsCuadricula
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import kotlinx.coroutines.launch
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.Button
import androidx.tv.material3.Text

/** Abre el reproductor con esta lista (para hacer zapping por ella) empezando en [indice]. */
fun abrirReproductor(contexto: Context, canales: List<Canal>, indice: Int) {
    // Si en Ajustes hay otro reproductor (VLC, Ace Player…), se abre ahí en vez de en Beagle
    canales.getOrNull(indice)?.let { if (Externos.abrirSegunAjuste(contexto, it)) return }
    Sesion.canales = canales
    Sesion.indice = indice
    canales.getOrNull(indice)?.let { Ajustes(contexto.applicationContext).verCanal(it.clave) }
    contexto.startActivity(Intent(contexto, ReproductorActivity::class.java))
}

/** Diálogo de una sola elección (categoría, estado, lista…): el mando sube y baja, OK elige. */
fun elegirDe(contexto: Context, titulo: String, opciones: List<String>, actual: Int, alElegir: (Int) -> Unit) {
    DialogoBeagle(contexto)
        .setTitle(titulo)
        .setSingleChoiceItems(opciones.toTypedArray(), actual) { d, i -> alElegir(i); d.dismiss() }
        .setNegativeButton("Cancelar", null)
        .show()
}

/** Lista de canales: OK reproduce; con ▶ se pasa a la estrella y OK marca o quita el favorito. */
@Composable
fun ListaCanales(canales: List<Canal>, cambios: Int, alFavorito: (Canal) -> Unit, modifier: Modifier = Modifier) {
    if (canales.isEmpty()) {
        Text("No hay canales aquí.", fontSize = 18.sp, color = Colores.Apagado, modifier = modifier.padding(16.dp))
        return
    }
    val contexto = LocalContext.current
    val aj = remember { Ajustes(contexto.applicationContext) }
    if (aj.cuadricula) {
        androidx.compose.foundation.lazy.grid.LazyVerticalGrid(
            (if (esMovil()) androidx.compose.foundation.lazy.grid.GridCells.Adaptive(150.dp) else androidx.compose.foundation.lazy.grid.GridCells.Fixed(5)), modifier,
            verticalArrangement = Arrangement.spacedBy(10.dp), horizontalArrangement = Arrangement.spacedBy(10.dp),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(6.dp),
        ) {
            itemsCuadricula(canales, key = { it.clave }) { c -> TarjetaCanal(canales, c, cambios, alFavorito, aj) }
        }
        return
    }
    LazyColumn(modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        items(canales, key = { it.clave }) { c -> FilaCanal(canales, c, cambios, alFavorito) }
    }
}

/** Un canal en la vista de cuadrícula: logo, nombre y su estado. */
@Composable
private fun TarjetaCanal(lista: List<Canal>, c: Canal, cambios: Int, alFavorito: (Canal) -> Unit, aj: Ajustes) {
    val contexto = LocalContext.current
    val fav = if (cambios >= 0) c.favorito else false
    val (estado, colorEstado) = estadoTexto(c)
    if (!esMovil()) {
        // Tele: tarjeta del diseño nuevo — estado arriba, nombre grande y lo que echan ahora
        TarjetaTele(Modifier.fillMaxWidth().height(96.dp),
            onClick = { if (aj.okFicha) opcionesCanal(contexto, lista, c, alFavorito) else abrirReproductor(contexto, lista, lista.indexOf(c)) },
            onLongClick = { if (aj.okLargo == "opciones") opcionesCanal(contexto, lista, c, alFavorito) else alFavorito(c) },
            onMenu = { opcionesCanal(contexto, lista, c, alFavorito) }) {
            Column(Modifier.fillMaxSize()) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    androidx.compose.foundation.layout.Box(Modifier.width(6.dp).height(6.dp).background(Color(colorEstado), RoundedCornerShape(3.dp)))
                    Text(estado, fontFamily = Figtree, fontSize = 11.sp, color = Color(colorEstado), maxLines = 1, modifier = Modifier.padding(start = 6.dp).weight(1f))
                    if (fav) Text("★", fontSize = 12.sp, color = Colores.Acento)
                }
                Text(c.titulo, fontFamily = Marcador, fontWeight = FontWeight.Bold, fontSize = 18.sp, lineHeight = 19.sp,
                    color = if (c.estado == 2) Colores.Apagado else Colores.Texto, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 4.dp))
                androidx.compose.foundation.layout.Spacer(Modifier.weight(1f))
                Text(c.ahora.ifEmpty { c.categoria }, fontFamily = Figtree, fontSize = 11.sp, color = Color(0xFFD5E0E6), maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        return
    }
    Fila(onClick = {
        if (aj.okFicha) opcionesCanal(contexto, lista, c, alFavorito) else abrirReproductor(contexto, lista, lista.indexOf(c))
    }, modifier = Modifier.fillMaxWidth(),
        onLongClick = { if (aj.okLargo == "opciones") opcionesCanal(contexto, lista, c, alFavorito) else alFavorito(c) },
        onMenu = { opcionesCanal(contexto, lista, c, alFavorito) }) {
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
            LogoCanal(c.titulo, c.categoria, if (aj.logos) c.logo else "", Modifier.width(72.dp).height(48.dp))
            Text((if (fav) "★ " else "") + c.titulo, fontSize = 14.sp, color = if (c.estado == 2) Colores.Apagado else Colores.Texto,
                fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis, textAlign = androidx.compose.ui.text.style.TextAlign.Center, modifier = Modifier.padding(top = 6.dp))
            Text(estado, fontSize = 12.sp, color = Color(colorEstado), maxLines = 1)
        }
    }
}

/** Estado del mejor enlace del canal, con las mismas palabras que HomeTV: En abierto · Vivo · N · Sin comprobar · Caído. */
private fun estadoTexto(c: Canal): Pair<String, Int> {
    val e = c.enlaces.firstOrNull() ?: return "Sin enlaces" to Estilo.colorEstado(2)
    return when {
        e.directo -> "En abierto" to Estilo.colorEstado(0)
        e.estado == "alive" -> ("Vivo" + if (e.peers > 0) " · ${e.peers}" else "") to Estilo.colorEstado(0)
        e.estado.isEmpty() -> "Sin comprobar" to Estilo.colorEstado(1)
        else -> "Caído" to Estilo.colorEstado(2)
    }
}

/** Lo que las opciones de un canal necesitan de fuera (se rellena en BeagleApp): el servidor, las categorías y cómo recargar. */
object AccionesCanal {
    var conexion: Conexion? = null
    var alcance: kotlinx.coroutines.CoroutineScope? = null
    var categorias: List<String> = emptyList()
    var recargar: () -> Unit = {}

    fun cambiar(contexto: Context, c: Canal, aviso: String, cambio: (org.json.JSONObject) -> Unit) {
        val con = conexion ?: return
        val ids = c.enlaces.map { it.id }.filter { it.isNotEmpty() }.toSet()
        alcance?.launch {
            try { con.cambiarCanal(ids, cambio); recargar(); android.widget.Toast.makeText(contexto, aviso, android.widget.Toast.LENGTH_SHORT).show() }
            catch (e: Exception) { android.widget.Toast.makeText(contexto, e.message ?: "No se ha podido cambiar", android.widget.Toast.LENGTH_LONG).show() }
        }
    }
}

/** Opciones del canal (el ⋮ de HomeTV): reproducir, favorito y ver sus enlaces. */
private fun opcionesCanal(contexto: android.content.Context, lista: List<Canal>, c: Canal, alFavorito: (Canal) -> Unit) {
    val textos = arrayOf("▶  Reproducir", if (c.favorito) "☆  Quitar de favoritos" else "★  Añadir a favoritos", "☰  Ver los enlaces (${c.enlaces.size})", "✎  Renombrar…", "▤  Cambiar de categoría…", "✕  Ocultar el canal")
    DialogoBeagle(contexto)
        .setTitle(c.titulo)
        .setItems(textos) { _, cual ->
            when (cual) {
                0 -> abrirReproductor(contexto, lista, lista.indexOf(c))
                1 -> alFavorito(c)
                3 -> {
                    val campo = android.widget.EditText(contexto).apply { setText(c.titulo); setSelectAllOnFocus(true); setSingleLine() }
                    DialogoBeagle(contexto)
                        .setTitle("Nuevo nombre").setView(campo)
                        .setPositiveButton("Guardar") { _, _ ->
                            val nombre = campo.text.toString().trim()
                            if (nombre.isNotEmpty()) AccionesCanal.cambiar(contexto, c, "Renombrado") { it.put("title", nombre) }
                        }.setNegativeButton("Cancelar", null).show()
                }
                4 -> {
                    val cats = AccionesCanal.categorias
                    val nombres = (listOf("Sin categoría") + cats).toTypedArray()
                    DialogoBeagle(contexto)
                        .setTitle("Categoría de ${c.titulo}")
                        .setItems(nombres) { _, i ->
                            AccionesCanal.cambiar(contexto, c, "Categoría cambiada") { if (i == 0) it.remove("category") else it.put("category", cats[i - 1]) }
                        }.setNegativeButton("Cancelar", null).show()
                }
                5 -> DialogoBeagle(contexto)
                    .setTitle("¿Ocultar ${c.titulo}?").setMessage("Deja de salir en Canales en todas las teles. No se borra de la lista.")
                    .setPositiveButton("Ocultar") { _, _ -> AccionesCanal.cambiar(contexto, c, "Canal oculto") { it.put("oculto", true) } }
                    .setNegativeButton("Cancelar", null).show()
                else -> {
                    val enl = c.enlaces.mapIndexed { i, e ->
                        val st = when {
                            e.directo -> "en abierto"
                            e.estado == "alive" -> "funcionaba · ${e.peers} peers"
                            e.estado.isEmpty() -> "sin comprobar"
                            else -> "caído la última vez"
                        }
                        "Enlace ${i + 1} · $st"
                    }.toTypedArray()
                    DialogoBeagle(contexto)
                        .setTitle("Enlaces de ${c.titulo}").setItems(enl, null).setNegativeButton("Cerrar", null).show()
                }
            }
        }
        .setNegativeButton("Cerrar", null).show()
}

/** Una fila de canal como la de HomeTV: punto, nombre y categoría, estado a la derecha y ⋮ para las opciones. */
@Composable
fun FilaCanal(lista: List<Canal>, c: Canal, cambios: Int, alFavorito: (Canal) -> Unit) {
    val contexto = LocalContext.current
    // «cambios» sube al marcar un favorito para que la fila se vuelva a dibujar
    val fav = if (cambios >= 0) c.favorito else false
    val (estado, colorEstado) = estadoTexto(c)
    val ajustesFila = remember { Ajustes(contexto.applicationContext) }
    val usarLogos = ajustesFila.logos
    val okFicha = ajustesFila.okFicha
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Fila(onClick = { if (okFicha) opcionesCanal(contexto, lista, c, alFavorito) else abrirReproductor(contexto, lista, lista.indexOf(c)) },
            modifier = Modifier.weight(1f),
            onLongClick = { if (ajustesFila.okLargo == "opciones") opcionesCanal(contexto, lista, c, alFavorito) else alFavorito(c) },
            onMenu = { opcionesCanal(contexto, lista, c, alFavorito) }) {
            Box(Modifier.width(12.dp).height(12.dp).background(Color(colorEstado), RoundedCornerShape(6.dp)))
            if (usarLogos) LogoCanal(c.titulo, c.categoria, c.logo, Modifier.padding(start = 12.dp).width(46.dp).height(32.dp))
            Column(Modifier.padding(start = 14.dp).weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (fav) Text("★ ", fontSize = 19.sp, color = Colores.Acento)
                    Text(c.titulo, fontSize = 20.sp, color = if (c.estado == 2) Colores.Apagado else Colores.Texto, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
                    if (c.enlaces.size > 1) Text("  ${c.enlaces.size} enlaces", fontSize = 13.sp, color = Colores.Apagado)
                }
                Text(c.categoria.ifEmpty { "Sin categoría" }, fontSize = 14.sp, color = Colores.Apagado, maxLines = 1)
            }
            if (c.ahora.isNotEmpty() && !esMovil()) Column(Modifier.width(220.dp).padding(end = 12.dp)) {
                Text(c.ahora, fontSize = 14.sp, color = Colores.Texto, maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (c.luego.isNotEmpty()) Text("Luego: " + c.luego, fontSize = 12.sp, color = Colores.Apagado, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Text(estado, fontSize = 16.sp, color = Color(colorEstado), fontWeight = FontWeight.SemiBold, modifier = Modifier.width(if (esMovil()) 70.dp else 130.dp), textAlign = androidx.compose.ui.text.style.TextAlign.End, maxLines = 1)
        }
        Fila(onClick = { opcionesCanal(contexto, lista, c, alFavorito) }) {
            Text("⋮", fontSize = 24.sp, color = Colores.Apagado)
        }
    }
}


/** Inicio: lo que se emite ahora, lo que viene, lo último que viste y tus favoritos. */
@Composable
fun PantallaInicio(datos: Datos, ajustes: Ajustes, irAAjustes: () -> Unit) {
    val cat = datos.catalogo
    Column(Modifier.fillMaxSize().padding(horizontal = if (esMovil()) 10.dp else 20.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        when {
            datos.servidorVacio -> {
                Text("Todavía no has puesto la dirección del servidor de casa.", fontSize = 20.sp, color = Colores.Texto)
                Button(onClick = irAAjustes) { Text("Ir a Ajustes") }
            }
            cat == null && datos.cargando -> Text("Cargando canales…", fontSize = 20.sp, color = Colores.Aviso)
            cat == null -> {
                Text(datos.error ?: "No se han podido cargar los canales", fontSize = 20.sp, color = Colores.Mal)
                Button(onClick = datos.recargar) { Text("Reintentar") }
            }
            else -> {
                val estado = when {
                    datos.cargando -> "Actualizando…"
                    datos.error != null -> "Sin conexión con el servidor: se usan los canales guardados"
                    else -> "${cat.canales.size} canales"
                }
                Text(estado, fontSize = 16.sp, color = if (datos.error != null) Colores.Aviso else Colores.Apagado)
                ContenidoPortada(datos, cat, ajustes)
            }
        }
    }
}

@Composable
private fun Titulo(texto: String) {
    Text(texto, fontSize = 22.sp, color = Colores.Texto, modifier = Modifier.padding(top = 12.dp, bottom = 4.dp, start = 16.dp))
}


/** Canales en filas: arriba las categorías, debajo los filtros y el orden, y luego la lista a todo el ancho. */
@Composable
fun PantallaCanales(datos: Datos, conexion: Conexion, ajustes: Ajustes) {
    val cat = datos.catalogo
    var elegida by remember { mutableStateOf("Todos") }
    var filtro by remember { mutableStateOf(0) }
    var orden by remember { mutableStateOf(ajustes.orden) }
    var listaElegida by remember { mutableStateOf<String?>(null) }
    var versionListas by remember { mutableStateOf(0) }
    val listasServidor = remember(datos.catalogo, versionListas) { conexion.listas() }
    val alcance = androidx.compose.runtime.rememberCoroutineScope()
    var prog by remember { mutableStateOf<Comprobacion?>(null) }
    // Al abrir Canales se refresca lo compartido (así el estado de las listas es el del servidor)
    LaunchedEffect(datos.servidorVacio) {
        if (!datos.servidorVacio) { conexion.sincronizar(); versionListas++ }
    }
    // Comprobación de canales del servidor: se mira al abrir (cada 3 s mientras corre) y al acabar se recargan los canales
    LaunchedEffect(datos.servidorVacio) {
        var antes = false
        while (!datos.servidorVacio) {
            try {
                val p = conexion.comprobacion()
                if (antes && !p.activa) datos.recargar()
                antes = p.activa
                prog = p
            } catch (e: Exception) { /* sin respuesta: se vuelve a mirar */ }
            kotlinx.coroutines.delay(if (antes) 3_000 else 20_000)
        }
    }
    Column(Modifier.fillMaxSize().padding(horizontal = if (esMovil()) 10.dp else 20.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (cat == null) {
            Text(if (datos.cargando) "Cargando canales…" else datos.error ?: "Sin canales", fontSize = 20.sp, color = Colores.Apagado)
            return@Column
        }
        val ocultas = remember(datos.catalogo) { conexion.catOcultas() }
        val categorias = listOf("Todos", "★ Favoritos") + cat.categorias.filter { Modelo.sinTildes(it) !in ocultas }
        val directo = cat.eventos.filter { it.vivo && !it.aplazado && cat.canalesDe(it).isNotEmpty() }.take(8)
        val contexto = LocalContext.current
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Canales", fontSize = 28.sp, color = Colores.Texto, fontWeight = FontWeight.SemiBold)
            Text("  ${cat.canales.size}", fontSize = 18.sp, color = Colores.Apagado)
            Spacer(Modifier.weight(1f))
            val p = prog
            val activa = p?.activa == true
            Chip(
                if (activa) "Comprobando ${p?.hechos}/${p?.total} · ${p?.vivos} vivos · parar" else "Comprobar canales",
                activa, tam = 15, onClick =
                {
                    val empezar = !activa
                    prog = Comprobacion(empezar, 0, p?.total ?: 0, 0, "")
                    alcance.launch { try { conexion.comprobar(empezar) } catch (e: Exception) { prog = null } }
                },
            )
        }
        if (directo.isNotEmpty()) {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                item { Text("EN DIRECTO", fontSize = 14.sp, color = Colores.Acento, fontWeight = FontWeight.Bold, modifier = Modifier.padding(end = 4.dp, top = 12.dp)) }
                items(directo, key = { "d-${it.id}" }) { e ->
                    Fila(onClick = { abrirEvento(contexto, cat, e) }) {
                        Text(e.titulo, fontSize = 15.sp, color = Colores.Texto, maxLines = 1)
                    }
                }
            }
        }
        val nombresFiltro = listOf("Todos", "Solo vivos", "Sin caídos", "Solo caídos")
        val nombresOrden = listOf("Mejores primero", "Con partido primero", "Por categoría", "A-Z", "Más peers")
        val nombreLista = listaElegida?.let { id -> listasServidor.firstOrNull { it.id == id }?.nombre } ?: "Todas"
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            item {
                Selector("Categoría", elegida, elegida != "Todos", {
                    elegirDe(contexto, "Categoría", categorias, categorias.indexOf(elegida)) { elegida = categorias[it] }
                })
            }
            item {
                Selector("Estado", nombresFiltro[filtro], filtro != 0, {
                    elegirDe(contexto, "Estado de los canales", nombresFiltro, filtro) { filtro = it }
                })
            }
            if (listasServidor.size > 1) item {
                Selector("Lista", nombreLista, listaElegida != null, {
                    val ops = listOf("Todas las listas") + listasServidor.map { it.nombre + " · ${it.canales}" + if (it.encendida) "" else " (apagada)" }
                    val act = listaElegida?.let { id -> listasServidor.indexOfFirst { it.id == id } + 1 } ?: 0
                    elegirDe(contexto, "Lista de canales", ops, act) { listaElegida = if (it == 0) null else listasServidor[it - 1].id }
                })
            }
            item {
                Selector("Orden", nombresOrden[orden], orden != 0, {
                    elegirDe(contexto, "Orden", nombresOrden, orden) { orden = it; ajustes.orden = it }
                })
            }
        }
        val apagadas = listasServidor.count { !it.encendida }
        if (apagadas > 0) Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            Text("$apagadas de ${listasServidor.size} listas apagadas: de ellas solo ves los favoritos.", fontSize = 14.sp, color = Colores.Aviso, modifier = Modifier.weight(1f).padding(start = 6.dp))
            Chip("Encender o apagar listas…", false, {
                val marcadas = BooleanArray(listasServidor.size) { listasServidor[it].encendida }
                DialogoBeagle(contexto)
                    .setTitle("Listas de canales (marcadas = encendidas)")
                    .setMultiChoiceItems(listasServidor.map { it.nombre + " · ${it.canales}" }.toTypedArray(), marcadas) { _, i, v -> marcadas[i] = v }
                    .setPositiveButton("Guardar") { _, _ ->
                        alcance.launch {
                            try {
                                for ((i, l) in listasServidor.withIndex()) if (marcadas[i] != l.encendida) conexion.modificarLista(l.id) { it.put("enabled", marcadas[i]) }
                                datos.recargar()
                            } catch (e: Exception) {
                                android.widget.Toast.makeText(contexto, e.message ?: "No se ha podido", android.widget.Toast.LENGTH_LONG).show()
                            }
                            versionListas++
                        }
                    }.setNegativeButton("Cancelar", null).show()
            }, tam = 14)
        }
        val idsLista = remember(listaElegida, datos.catalogo) { listaElegida?.let { conexion.idsDeLista(it) } }
        val lista = when (elegida) {
            "Todos" -> cat.canales.filter { (!ajustes.ocultarCaidos || it.estado < 2) && Modelo.sinTildes(it.categoria) !in ocultas }
            "★ Favoritos" -> cat.canales.filter { it.favorito }
            else -> cat.canales.filter { it.categoria == elegida }
        }
        val filtrada = (if (idsLista == null) lista else lista.filter { c -> c.enlaces.any { it.id in idsLista } }).let { base -> when (filtro) {
            1 -> base.filter { it.estado == 0 }
            2 -> base.filter { it.estado < 2 }
            3 -> base.filter { it.estado == 2 }
            else -> base
        } }.let { l -> when (orden) {
            1 -> l.sortedWith(compareBy({ if (it.ahora.isNotEmpty()) 0 else 1 }, { it.estado }))
            2 -> l.sortedWith(compareBy({ it.categoria.isEmpty() }, { Modelo.sinTildes(it.categoria) }, { it.estado }))
            3 -> l.sortedBy { it.buscable }
            4 -> l.sortedWith(compareBy({ -it.peers }, { it.estado }))
            else -> l.sortedBy { it.estado }
        } }
        ListaCanales(filtrada, datos.cambios, datos.alFavorito, Modifier.weight(1f).fillMaxWidth())
    }
}

/** Buscar: canales, eventos de la agenda y canales de listas apagadas con esas palabras. */
@Composable
fun PantallaBuscar(datos: Datos, conexion: Conexion) {
    var texto by remember { mutableStateOf("") }
    val contexto = LocalContext.current
    var apagados by remember { mutableStateOf<List<Pair<String, String>>>(emptyList()) }
    LaunchedEffect(texto) {
        apagados = emptyList()
        if (texto.trim().length < 3 || datos.servidorVacio) return@LaunchedEffect
        kotlinx.coroutines.delay(700)
        apagados = try { conexion.buscarApagados(texto.trim()) } catch (e: Exception) { emptyList() }
    }
    Column(Modifier.fillMaxSize().padding(horizontal = if (esMovil()) 10.dp else 20.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        CampoTexto(texto, { texto = it }, "Buscar: pulsa OK y escribe un canal o un partido", Modifier.fillMaxWidth())
        val cat = datos.catalogo
        if (cat != null && texto.isNotBlank()) {
            val canales = Modelo.buscar(cat.canales, texto)
            val q = Modelo.sinTildes(texto)
            val eventos = cat.eventos.filter { !it.aplazado && Modelo.sinTildes(it.titulo + " " + it.competicion).contains(q) }.take(12)
            LazyColumn(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (eventos.isNotEmpty()) {
                    item(key = "t-ev") { Text("Agenda", fontSize = 20.sp, color = Colores.Acento, modifier = Modifier.padding(start = 8.dp, top = 4.dp)) }
                    items(eventos, key = { "ev-${it.id}" }) { e -> FilaEvento(e, cat) { abrirEvento(contexto, cat, e) } }
                }
                if (canales.isNotEmpty()) {
                    item(key = "t-ca") { Text("Canales", fontSize = 20.sp, color = Colores.Acento, modifier = Modifier.padding(start = 8.dp, top = 8.dp)) }
                    items(canales, key = { "ca-${it.clave}" }) { c -> FilaCanal(canales, c, datos.cambios, datos.alFavorito) }
                }
                if (apagados.isNotEmpty()) {
                    item(key = "t-ap") { Text("En listas apagadas (actívalas en Ajustes › Listas)", fontSize = 20.sp, color = Colores.Aviso, modifier = Modifier.padding(start = 8.dp, top = 8.dp)) }
                    items(apagados.size, key = { "ap-$it" }) { i ->
                        Column(Modifier.padding(start = 16.dp, top = 2.dp)) {
                            Text(apagados[i].first, fontSize = 18.sp, color = Colores.Texto)
                            Text(apagados[i].second, fontSize = 13.sp, color = Colores.Apagado)
                        }
                    }
                }
            }
        }
    }
}
