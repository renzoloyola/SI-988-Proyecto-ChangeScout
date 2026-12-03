package com.app.changescout.ui.screens.product.detail

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.outlined.AttachMoney
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.QueryStats
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Sell
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.app.changescout.domain.model.DetalleMercadoEvaluacion
import com.app.changescout.domain.model.EstadoBrechaPrecioSugerido
import com.app.changescout.domain.model.EstadoEvaluacion
import com.app.changescout.domain.model.EvaluacionComercial
import com.app.changescout.domain.model.ProductoImportado
import com.app.changescout.domain.model.VeredictoComercial
import com.app.changescout.domain.rules.SimuladorEscenarioComercial
import java.util.Locale
import kotlin.math.roundToInt
import com.app.changescout.ui.screens.components.BotonPrimario
import com.app.changescout.ui.screens.components.ChipOperativo
import com.app.changescout.ui.screens.components.EncabezadoSeccion
import com.app.changescout.ui.screens.components.FondoOperativo
import com.app.changescout.ui.screens.components.MetricaResumida
import com.app.changescout.ui.screens.components.TarjetaOperativa
import com.app.changescout.ui.theme.ErrorSoft
import com.app.changescout.ui.theme.SignalGold
import com.app.changescout.ui.theme.SuccessContainer
import com.app.changescout.ui.viewmodel.EfectoDetalleProducto
import com.app.changescout.ui.viewmodel.EstadoUiDetalleProducto
import com.app.changescout.ui.viewmodel.EventoDetalleProducto
import com.app.changescout.ui.viewmodel.ViewModelDetalleProducto
import kotlin.math.absoluteValue

@Composable
fun PantallaDetalleProducto(
    onNavegarAtras: () -> Unit,
    onNavegarARadar: () -> Unit,
    onNavegarAHistorial: (Long) -> Unit,
    onNavegarAEditar: (ProductoImportado) -> Unit,
    detalleViewModel: ViewModelDetalleProducto = hiltViewModel()
) {
    val state by detalleViewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(detalleViewModel) {
        detalleViewModel.uiEffect.collect { effect ->
            when (effect) {
                EfectoDetalleProducto.NavegarAtrasDesdeDetalle -> onNavegarAtras()
                EfectoDetalleProducto.NavegarARadarDesdeDetalle -> onNavegarARadar()
                is EfectoDetalleProducto.NavegarAHistorialProducto -> onNavegarAHistorial(effect.productoId)
                is EfectoDetalleProducto.NavegarAEditarProducto -> onNavegarAEditar(effect.producto)
                is EfectoDetalleProducto.MostrarMensajeDetalle -> {
                    snackbarHostState.showSnackbar(effect.mensaje)
                }
            }
        }
    }

    FondoOperativo {
        ContenidoDetalleProducto(
            state = state,
            snackbarHostState = snackbarHostState,
            onEvent = detalleViewModel::onEvent
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ContenidoDetalleProducto(
    state: EstadoUiDetalleProducto,
    snackbarHostState: SnackbarHostState,
    onEvent: (EventoDetalleProducto) -> Unit
) {
    Scaffold(
        containerColor = androidx.compose.ui.graphics.Color.Transparent,
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = androidx.compose.ui.graphics.Color.Transparent
                ),
                title = {
                    Text("Producto")
                },
                navigationIcon = {
                    IconButton(onClick = {
                        onEvent(EventoDetalleProducto.RegresarDesdeDetalleSolicitado)
                    }) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Volver")
                    }
                },
                actions = {
                    IconButton(
                        onClick = { onEvent(EventoDetalleProducto.HistorialProductoSolicitado) },
                        enabled = state.producto != null
                    ) {
                        Icon(Icons.Outlined.History, contentDescription = "Historial")
                    }
                    IconButton(
                        onClick = { onEvent(EventoDetalleProducto.EditarProductoSolicitado) },
                        enabled = state.producto != null && !state.estaEliminando
                    ) {
                        Icon(Icons.Outlined.Edit, contentDescription = "Editar producto")
                    }
                    IconButton(
                        onClick = { onEvent(EventoDetalleProducto.EliminarProductoSolicitado) },
                        enabled = state.producto != null && !state.estaEliminando
                    ) {
                        Icon(Icons.Outlined.Delete, contentDescription = "Eliminar producto")
                    }
                }
            )
        }
    ) { innerPadding ->
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            val horizontal = maxWidth > maxHeight
            val contentModifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 20.dp)
            if (state.estaCargando) {
                Column(modifier = contentModifier) {
                    TarjetaOperativa {
                        EncabezadoSeccion(
                            icono = Icons.Outlined.Schedule,
                            titulo = "Cargando producto"
                        )
                    }
                }
            } else if (horizontal) {
                Row(
                    modifier = contentModifier,
                    horizontalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    Column(
                        modifier = Modifier.weight(0.85f),
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        TarjetaFichaProducto(state.producto)
                        state.producto?.let { producto ->
                            TarjetaSimuladorEscenario(
                                producto = producto,
                                evaluacion = state.evaluacion
                            )
                        }
                        MensajeErrorDetalle(state.mensajeError)
                    }
                    Column(
                        modifier = Modifier.weight(1.15f),
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        TarjetaResultadoProducto(
                            state = state,
                            onEvent = onEvent
                        )
                        state.evaluacion?.detalleMercado?.let { detalle ->
                            TarjetaComparablesYDescartes(detalle = detalle)
                        }
                    }
                }
            } else {
                Column(
                    modifier = contentModifier,
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    TarjetaFichaProducto(state.producto)
                    TarjetaResultadoProducto(state, onEvent)
                    state.evaluacion?.detalleMercado?.let { detalle ->
                        TarjetaComparablesYDescartes(detalle = detalle)
                    }
                    state.producto?.let { producto ->
                        TarjetaSimuladorEscenario(
                            producto = producto,
                            evaluacion = state.evaluacion
                        )
                    }
                    MensajeErrorDetalle(state.mensajeError)
                }
            }
        }
    }

    if (state.mostrarConfirmarEliminacion) {
        AlertDialog(
            onDismissRequest = {
                onEvent(EventoDetalleProducto.CancelarEliminacionSolicitada)
            },
            title = { Text("Eliminar producto") },
            text = {
                Text("Se quitara esta ficha y sus lecturas guardadas del dispositivo.")
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onEvent(EventoDetalleProducto.ConfirmarEliminacionSolicitada)
                    }
                ) {
                    Text("Eliminar", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        onEvent(EventoDetalleProducto.CancelarEliminacionSolicitada)
                    }
                ) {
                    Text("Cancelar")
                }
            }
        )
    }
}

@Composable
private fun TarjetaFichaProducto(producto: ProductoImportado?) {
    producto?.let { item ->
        val costos = item.componentesCosto
        val totalUsd = costos.totalUsd()
        TarjetaOperativa {
            EncabezadoSeccion(
                icono = Icons.Outlined.Inventory2,
                titulo = item.nombre
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                MetricaResumida(
                    titulo = "Total destino",
                    valor = String.format(Locale.US, "USD %.2f", totalUsd),
                    icono = Icons.Outlined.AttachMoney,
                    modifier = Modifier.weight(1f)
                )
                MetricaResumida(
                    titulo = "Stock",
                    valor = "${item.cantidadDisponible} unid.",
                    icono = Icons.Outlined.Inventory2,
                    modifier = Modifier.weight(1f)
                )
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                FilaDesgloseCosto("FOB origen", costos.precioFobUsd)
                if (costos.fleteUsd > 0.0) FilaDesgloseCosto("Envio internacional", costos.fleteUsd)
                if (costos.seguroUsd > 0.0) FilaDesgloseCosto("Seguro", costos.seguroUsd)
                if (costos.arancelesUsd > 0.0) FilaDesgloseCosto("Aranceles", costos.arancelesUsd)
                if (costos.otrosCargosUsd > 0.0) FilaDesgloseCosto("Otros cargos", costos.otrosCargosUsd)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Busqueda comparable",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = item.queryCompetencia,
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.Medium
                    )
                }
            }
            item.notas?.takeIf { it.isNotBlank() }?.let { notas ->
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = "Notas internas",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = notas,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun FilaDesgloseCosto(etiqueta: String, montoUsd: Double) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = etiqueta,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = String.format(Locale.US, "USD %.2f", montoUsd),
            style = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.Medium
        )
    }
}

@Composable
private fun TarjetaComparablesYDescartes(detalle: DetalleMercadoEvaluacion) {
    val uriHandler = LocalUriHandler.current
    TarjetaOperativa {
        EncabezadoSeccion(
            icono = Icons.Outlined.Search,
            titulo = "Comparables detectados"
        )
        detalle.puntajeConfianza?.let { confianza ->
            ChipOperativo(
                texto = "Confianza del filtro ${(confianza * 100.0).roundToInt()}%",
                icono = Icons.Outlined.Shield,
                contenedor = MaterialTheme.colorScheme.surfaceVariant
            )
        }
        if (detalle.ofertasValidas.isEmpty()) {
            Text(
                text = "No quedaron publicaciones validas en esta consulta.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                detalle.ofertasValidas.forEach { oferta ->
                    val enlaceSeguro = oferta.permalink?.takeIf { url ->
                        url.startsWith("https://", ignoreCase = true) ||
                            url.startsWith("http://", ignoreCase = true)
                    }
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .then(
                                if (enlaceSeguro != null) {
                                    Modifier.clickable { runCatching { uriHandler.openUri(enlaceSeguro) } }
                                } else {
                                    Modifier
                                }
                            )
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = oferta.titulo,
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(end = 8.dp)
                            )
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = String.format(Locale.US, "S/ %.2f", oferta.precioPen),
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                if (enlaceSeguro != null) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Outlined.OpenInNew,
                                        contentDescription = "Abrir publicacion",
                                        modifier = Modifier.size(16.dp),
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        if (detalle.cantidadDescartadas > 0 || detalle.razonesDescarte.isNotEmpty()) {
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Text(
                text = "Descartadas por el filtro (${detalle.cantidadDescartadas})",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            detalle.razonesDescarte.forEach { razon ->
                Text(
                    text = "- $razon",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun TarjetaSimuladorEscenario(
    producto: ProductoImportado,
    evaluacion: EvaluacionComercial?
) {
    val costoTotalUsd = producto.componentesCosto.totalUsd()
    val tcInicial = (evaluacion?.tipoCambioVentaUsdPen ?: 3.75).toFloat().coerceIn(2.5f, 5.5f)
    val precioBase = (evaluacion?.precioPromedioRealPen
        ?: evaluacion?.precioVentaSugeridoPen
        ?: (costoTotalUsd * tcInicial * (1.0 / (1.0 - producto.margenObjetivoPct / 100.0)))).toFloat()
        .coerceAtLeast(1f)

    var expandido by remember(producto.id) { mutableStateOf(false) }
    var tcSimulado by remember(producto.id, evaluacion?.evaluacionId) { mutableFloatStateOf(tcInicial) }
    var precioSimulado by remember(producto.id, evaluacion?.evaluacionId) { mutableFloatStateOf(precioBase) }

    val tcMin = maxOf(2.0f, tcInicial - 0.8f)
    val tcMax = tcInicial + 0.8f
    val costoRefPen = (costoTotalUsd * tcSimulado).toFloat().coerceAtLeast(1f)
    val precioMin = maxOf(1f, costoRefPen * 0.6f)
    val precioMax = maxOf(precioMin + 20f, maxOf(precioBase, costoRefPen) * 1.8f)
    val precioAjustado = precioSimulado.coerceIn(precioMin, precioMax)

    TarjetaOperativa {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable { expandido = !expandido },
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            androidx.compose.foundation.layout.Box(modifier = Modifier.weight(1f)) {
                EncabezadoSeccion(
                    icono = Icons.Outlined.Tune,
                    titulo = "Simular escenario"
                )
            }
            Icon(
                imageVector = if (expandido) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore,
                contentDescription = if (expandido) "Contraer simulador" else "Expandir simulador",
                tint = MaterialTheme.colorScheme.primary
            )
        }
        if (!expandido) {
            Text(
                text = "Ajusta tipo de cambio y precio de venta local para probar margenes sin consultar la red.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        } else {
            val resultado = SimuladorEscenarioComercial.simular(
                costoTotalUsd = costoTotalUsd,
                tipoCambioUsdPen = tcSimulado.toDouble(),
                precioVentaPen = precioAjustado.toDouble(),
                cantidadDisponible = producto.cantidadDisponible,
                margenObjetivoPct = producto.margenObjetivoPct
            )
            Text(
                text = String.format(Locale.US, "Tipo de cambio simulado: S/ %.3f por USD", tcSimulado),
                style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.Medium
            )
            Slider(
                value = tcSimulado.coerceIn(tcMin, tcMax),
                onValueChange = { tcSimulado = it },
                valueRange = tcMin..tcMax
            )
            Text(
                text = String.format(Locale.US, "Precio de venta simulado: S/ %.2f", precioAjustado),
                style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.Medium
            )
            Slider(
                value = precioAjustado,
                onValueChange = { precioSimulado = it },
                valueRange = precioMin..precioMax
            )
            resultado?.let { sim ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    MetricaResumida(
                        titulo = "Costo destino",
                        valor = String.format(Locale.US, "S/ %.2f", sim.costoUnitarioPen),
                        icono = Icons.Outlined.AttachMoney,
                        modifier = Modifier.weight(1f)
                    )
                    MetricaResumida(
                        titulo = "Margen sim.",
                        valor = String.format(Locale.US, "%.1f%%", sim.margenNetoPct),
                        icono = Icons.Outlined.Sell,
                        modifier = Modifier.weight(1f)
                    )
                }
                MetricaResumida(
                    titulo = "Ganancia lote simulada",
                    valor = String.format(Locale.US, "S/ %.2f", sim.gananciaLotePen),
                    icono = Icons.Outlined.QueryStats,
                    modifier = Modifier.fillMaxWidth()
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                TextButton(onClick = {
                    tcSimulado = tcInicial
                    precioSimulado = precioBase
                }) {
                    Text("Restaurar base")
                }
            }
        }
    }
}

@Composable
private fun TarjetaResultadoProducto(
    state: EstadoUiDetalleProducto,
    onEvent: (EventoDetalleProducto) -> Unit,
    modifier: Modifier = Modifier
) {
    TarjetaOperativa(modifier = modifier) {
        EncabezadoSeccion(
            icono = Icons.Outlined.QueryStats,
            titulo = "Resultado comercial"
        )

        if (state.evaluacion == null) {
            ChipOperativo(
                texto = "Sin lectura cargada",
                icono = Icons.Outlined.Schedule,
                contenedor = MaterialTheme.colorScheme.surfaceVariant
            )
            Text(
                text = "Actualiza la ficha para comparar costo en destino contra precios reales del mercado.",
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        } else {
            state.evaluacion.evaluacionResumen(state.producto)
        }

        if (state.estaEvaluando) {
            ChipOperativo(
                texto = "Consultando mercado en vivo",
                icono = Icons.Outlined.Search,
                modifier = Modifier.fillMaxWidth(),
                contenedor = SignalGold.copy(alpha = 0.18f)
            )
        }

        BotonPrimario(
            texto = if (state.estaEvaluando) "Consultando..." else "Actualizar lectura",
            icono = Icons.Outlined.QueryStats,
            onClick = {
                onEvent(EventoDetalleProducto.EvaluarProductoActualSolicitado)
            },
            enabled = !state.estaEvaluando && state.producto != null,
            modifier = Modifier.fillMaxWidth(),
            cargando = state.estaEvaluando
        )
    }
}

@Composable
private fun MensajeErrorDetalle(mensaje: String?) {
    mensaje?.let {
        TarjetaOperativa {
            ChipOperativo(
                texto = "Revision requerida",
                icono = Icons.Outlined.WarningAmber,
                contenedor = ErrorSoft
            )
            Text(
                text = it,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.error,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}

@Composable
private fun EvaluacionComercial.evaluacionResumen(producto: ProductoImportado?) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        ChipOperativo(
            texto = veredicto?.etiqueta() ?: "Sin clasificar",
            icono = Icons.Outlined.Sell,
            contenedor = veredicto.colorContenedor()
        )
        Text(
            text = veredicto.descripcionUsuario(motivoEvidenciaInsuficiente),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        ChipOperativo(
            texto = "Evaluado ${evaluadoEn.aTextoRelativo()}",
            icono = Icons.Outlined.Schedule,
            contenedor = MaterialTheme.colorScheme.surfaceVariant
        )
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        MetricaResumida(
            titulo = "Precio ref.",
            valor = precioPromedioRealPen?.let { "S/ ${"%.2f".format(it)}" } ?: "--",
            icono = Icons.Outlined.AttachMoney,
            modifier = Modifier.weight(1f)
        )
        MetricaResumida(
            titulo = "Costo destino",
            valor = costoTotalPen?.let { "S/ ${"%.2f".format(it)}" } ?: "--",
            icono = Icons.Outlined.Inventory2,
            modifier = Modifier.weight(1f)
        )
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        MetricaResumida(
            titulo = "Precio sugerido",
            valor = precioVentaSugeridoPen?.let { "S/ ${"%.2f".format(it)}" } ?: "--",
            icono = Icons.Outlined.Sell,
            modifier = Modifier.weight(1f)
        )
        MetricaResumida(
            titulo = "Margen objetivo",
            valor = margenObjetivoPct?.let { "${"%.0f".format(it)}%" } ?: "--",
            icono = Icons.Outlined.QueryStats,
            modifier = Modifier.weight(1f)
        )
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        MetricaResumida(
            titulo = "Margen",
            valor = margenNetoPct?.let { "${"%.1f".format(it)}%" } ?: "--",
            icono = Icons.Outlined.Sell,
            modifier = Modifier.weight(1f)
        )
        MetricaResumida(
            titulo = "Validas",
            valor = competidoresValidos.toString(),
            icono = Icons.Outlined.Shield,
            modifier = Modifier.weight(1f)
        )
    }

    gananciaEstimadaLotePen(producto)?.let { ganancia ->
        MetricaResumida(
            titulo = "Ganancia lote",
            valor = "S/ ${"%.2f".format(ganancia)}",
            icono = Icons.Outlined.AttachMoney,
            modifier = Modifier.fillMaxWidth()
        )
    }

    if (precioVentaSugeridoPen != null) {
        Text(
            text = descripcionPrecioSugerido(),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }

    if (estadoEvaluacion == EstadoEvaluacion.OBSOLETO) {
        Text(
            text = "Esta lectura necesita actualizarse: los datos pueden haber caducado, proceder de una fuente anterior o corresponder a otra version de la ficha.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.error
        )
    }

    tipoCambioVentaUsdPen?.let { tasa ->
        ChipOperativo(
            texto = "TC venta ${"%.3f".format(tasa)}",
            icono = Icons.Outlined.AttachMoney,
            contenedor = MaterialTheme.colorScheme.surfaceVariant
        )
    }

}

private fun VeredictoComercial?.etiqueta(): String {
    return when (this) {
        VeredictoComercial.SALUDABLE -> "Saludable"
        VeredictoComercial.PRECAUCION -> "Precaucion"
        VeredictoComercial.ALERTA_TEMPRANA_QUIEBRE -> "Margen en riesgo"
        VeredictoComercial.LIQUIDACION -> "Conviene liquidar stock"
        VeredictoComercial.INCONCLUSO -> "Sin datos suficientes"
        null -> "Sin lectura"
    }
}

private fun VeredictoComercial?.descripcionUsuario(motivoEvidencia: String?): String {
    return when (this) {
        VeredictoComercial.SALUDABLE -> "El margen sigue por encima del rango de riesgo y las senales de mercado no presionan la ficha."
        VeredictoComercial.PRECAUCION -> "El producto todavia puede ser viable, pero conviene revisar precio, stock y nueva compra."
        VeredictoComercial.ALERTA_TEMPRANA_QUIEBRE -> "El margen esta cerca del punto de equilibrio. Una baja de precio o alza del dolar puede dejarlo sin ganancia."
        VeredictoComercial.LIQUIDACION -> "La lectura sugiere priorizar salida de stock antes de seguir comprando este producto."
        VeredictoComercial.INCONCLUSO -> motivoEvidencia ?: "No hay datos de mercado suficientes para recomendar una accion."
        null -> "Solicita una lectura para estimar margen, competencia y deterioro del mercado."
    }
}

private fun EvaluacionComercial.descripcionPrecioSugerido(): String {
    val margen = margenObjetivoPct?.let { "${"%.0f".format(it)}%" } ?: "objetivo"
    val brecha = brechaPrecioSugeridoMercadoPct ?: return "Para lograr $margen de margen, usa el precio sugerido como referencia antes de reponer stock."

    return when (estadoBrechaPrecioSugerido()) {
        EstadoBrechaPrecioSugerido.SOBRE_OBJETIVO -> {
            "El mercado esta ${brecha.formatearAbs()} por encima del precio sugerido. El margen objetivo parece viable."
        }
        EstadoBrechaPrecioSugerido.BAJO_OBJETIVO_CON_MARGEN -> {
            val comparacion = margenNetoPct?.let { " (${it.formatearPct()} vs $margen)" }.orEmpty()
            "El mercado esta ${brecha.formatearAbs()} por debajo del precio sugerido. Queda bajo el objetivo$comparacion, pero aun deja margen."
        }
        EstadoBrechaPrecioSugerido.SIN_MARGEN -> {
            "El mercado esta ${brecha.formatearAbs()} por debajo del precio sugerido. El precio actual queda en punto de equilibrio o por debajo."
        }
        null -> {
            "Para lograr $margen de margen, usa el precio sugerido como referencia antes de reponer stock."
        }
    }
}

private fun EvaluacionComercial.gananciaEstimadaLotePen(producto: ProductoImportado?): Double? {
    if (!esConclusivo() || estadoEvaluacion != EstadoEvaluacion.VIGENTE) return null
    val precio = precioPromedioRealPen ?: return null
    val costo = costoTotalPen ?: return null
    val cantidad = producto?.cantidadDisponible?.takeIf { it > 0 } ?: return null
    return (precio - costo) * cantidad
}

@Composable
private fun VeredictoComercial?.colorContenedor() = when (this) {
    VeredictoComercial.SALUDABLE -> SuccessContainer
    VeredictoComercial.PRECAUCION -> SignalGold.copy(alpha = 0.18f)
    VeredictoComercial.ALERTA_TEMPRANA_QUIEBRE -> ErrorSoft
    VeredictoComercial.LIQUIDACION -> ErrorSoft
    VeredictoComercial.INCONCLUSO -> MaterialTheme.colorScheme.surfaceVariant
    null -> MaterialTheme.colorScheme.surfaceVariant
}

private fun java.time.Instant.aTextoRelativo(): String {
    val segundos = ((System.currentTimeMillis() - toEpochMilli()) / 1000).coerceAtLeast(0)
    return when {
        segundos < 60 -> "hace menos de un minuto"
        segundos < 3_600 -> "hace ${segundos / 60} min"
        segundos < 86_400 -> "hace ${segundos / 3_600} h"
        else -> "hace ${segundos / 86_400} dias"
    }
}

private fun Double.formatearAbs(): String = "${"%.1f".format(absoluteValue)}%"

private fun Double.formatearPct(): String = "${"%.1f".format(this)}%"
