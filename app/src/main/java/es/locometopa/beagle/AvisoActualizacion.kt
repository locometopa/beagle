package es.locometopa.beagle

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.Button
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private sealed interface Fase {
    data object Nada : Fase
    class Hay(val version: String) : Fase
    class Descargando(val version: String, val porcentaje: Int) : Fase
    class Permiso(val version: String) : Fase
    class Fallo(val version: String?, val motivo: String) : Fase
}

/**
 * Al abrir Beagle mira si hay una versión nueva y, si la hay, ofrece actualizar (como HomeTV).
 * Tras «Actualizar ahora» se baja la APK y se abre el instalador de Android: ahí se confirma con el mando.
 */
@Composable
fun AvisoActualizacion(ajustes: Ajustes, repetir: Int = 0, modifier: Modifier = Modifier) {
    val contexto = LocalContext.current
    val alcance = rememberCoroutineScope()
    var fase by remember { mutableStateOf<Fase>(Fase.Nada) }
    var ocultado by remember { mutableStateOf<String?>(null) }
    var origen by remember { mutableStateOf(ajustes.urlActualizaciones) }

    // Se mira al abrir, cada 30 minutos, y cuando se pide a mano (Ajustes o el panel del servidor)
    val manual = BuscarActualizacion.veces
    LaunchedEffect(repetir, manual) {
        if (repetir > 0 || manual > 0) ocultado = null
        while (true) {
            // Se preguntan todos los orígenes y se queda la versión más alta: el servidor de casa puede tener una copia vieja
            var nueva: VersionNueva? = null
            var algunoResponde = false
            for (o in ajustes.origenesActualizacion()) {
                try {
                    val v = withContext(Dispatchers.IO) { Actualizador.buscar(o, ajustes.version()) }
                    algunoResponde = true
                    if (v != null && (nueva == null || Actualizador.esMayor(v.version, nueva.version))) { nueva = v; origen = o }
                } catch (e: Exception) { /* se prueba el siguiente */ }
            }
            if (nueva != null) fase = Fase.Hay(nueva.version)
            else if (manual > 0 && BuscarActualizacion.avisar) {
                BuscarActualizacion.avisar = false
                android.widget.Toast.makeText(contexto,
                    if (algunoResponde) "Ya tienes la última versión (${ajustes.version()})" else "No se ha podido comprobar: sin conexión",
                    android.widget.Toast.LENGTH_LONG).show()
            }
            kotlinx.coroutines.delay(30 * 60_000L)
        }
    }

    fun actualizar(version: String) {
        fase = Fase.Descargando(version, -1)
        alcance.launch {
            fase = try {
                val apk = withContext(Dispatchers.IO) {
                    Actualizador.descargar(contexto, origen) { p -> fase = Fase.Descargando(version, p) }
                }
                when (val r = Actualizador.instalar(contexto, apk)) {
                    null -> Fase.Hay(version)
                    Actualizador.PERMISO -> Fase.Permiso(version)
                    else -> Fase.Fallo(version, r)
                }
            } catch (e: Exception) {
                Fase.Fallo(version, e.message ?: "No se ha podido descargar")
            }
        }
    }

    val f = fase
    val version = when (f) {
        is Fase.Hay -> f.version
        is Fase.Descargando -> f.version
        is Fase.Permiso -> f.version
        is Fase.Fallo -> f.version
        Fase.Nada -> null
    }
    if (version == null || version == ocultado) return

    val pedirFoco = remember { FocusRequester() }
    // Al salir el aviso (o cambiar de paso) el foco va solo al primer botón, para poder pulsarlo con el mando
    LaunchedEffect(f::class) {
        if (f !is Fase.Descargando) {
            // La ventana tarda un instante en estar lista: se insiste un par de veces
            repeat(5) { try { pedirFoco.requestFocus(); return@LaunchedEffect } catch (e: Exception) { kotlinx.coroutines.delay(100) } }
        }
    }
    // Atrás = «Más tarde» (no mientras descarga)
    BackHandler(enabled = f !is Fase.Descargando) { ocultado = version }

    val texto = when (f) {
        is Fase.Hay -> "Tienes la ${ajustes.version()} y ya está la $version."
        is Fase.Descargando -> "Descargando la versión $version" + if (f.porcentaje >= 0) "… ${f.porcentaje} %" else "…"
        is Fase.Permiso -> "Activa «Instalar apps desconocidas» para Beagle en los ajustes de la tele y vuelve a pulsar Actualizar ahora."
        is Fase.Fallo -> "No se ha podido actualizar: ${f.motivo}"
        Fase.Nada -> ""
    }
    // Diálogo de verdad (ventana propia): así OK y las flechas son suyos y no llegan al canal que hay detrás
    androidx.compose.ui.window.Dialog(
        onDismissRequest = { if (f !is Fase.Descargando) ocultado = version },
        properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Column(
            Modifier.width(640.dp).background(Color(0xFF0F1B22), RoundedCornerShape(16.dp)).padding(32.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Text("Hay una versión nueva de Beagle", fontSize = 26.sp, color = MaterialTheme.colorScheme.onBackground)
            Text(texto, fontSize = 18.sp, color = Color(0xFF8FA5B0))
            if (f !is Fase.Descargando) {
                Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    Button(onClick = { actualizar(version) }, modifier = Modifier.focusRequester(pedirFoco)) { Text("Actualizar ahora") }
                    Button(onClick = { ocultado = version }) { Text("Más tarde") }
                }
            }
        }
    }
}

/** Para pedir desde cualquier pantalla (Ajustes) que se busque una versión nueva ahora. */
object BuscarActualizacion {
    var veces by androidx.compose.runtime.mutableIntStateOf(0)
    var avisar = false
    fun ahora() { avisar = true; veces++ }
}
