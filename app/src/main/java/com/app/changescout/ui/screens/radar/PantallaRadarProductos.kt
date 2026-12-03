package com.app.changescout.ui.screens.radar

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.AccountCircle
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.LocalOffer
import androidx.compose.material.icons.outlined.QueryStats
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Clear
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Sell
import androidx.compose.material.icons.outlined.SwapVert
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material.icons.outlined.Warehouse
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.TextButton
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.app.changescout.domain.model.EstadoEvaluacion
import com.app.changescout.domain.model.VeredictoComercial
import com.app.changescout.ui.screens.components.ChipOperativo
import com.app.changescout.ui.screens.components.EncabezadoSeccion
import com.app.changescout.ui.screens.components.FondoOperativo
import com.app.changescout.ui.screens.components.LogoChangeScout
import com.app.changescout.ui.screens.components.MetricaResumida
import com.app.changescout.ui.screens.components.TarjetaOperativa
import com.app.changescout.ui.theme.ErrorSoft
import com.app.changescout.ui.theme.SignalGold
import com.app.changescout.ui.theme.SignalMint
import com.app.changescout.ui.theme.SuccessContainer
import com.app.changescout.ui.viewmodel.EfectoRadarProductos
import com.app.changescout.ui.viewmodel.EstadoUiRadarProductos
import com.app.changescout.ui.viewmodel.EventoRadarProductos
import com.app.changescout.ui.viewmodel.TarjetaProductoRadarUiModel
import com.app.changescout.ui.viewmodel.ViewModelRadarProductos

@Composable
fun PantallaRadarProductos(
    onNavegarACuenta: () -> Unit,
    onNavegarAFormulario: () -> Unit,
    onNavegarADetalle: (Long) -> Unit,
    radarViewModel: ViewModelRadarProductos = hiltViewModel()
) {
    val state by radarViewModel.uiState.collectAsStateWithLifecycle()

    LaunchedEffect(radarViewModel) {
        radarViewModel.uiEffect.collect { effect ->
            when (effect) {
                EfectoRadarProductos.NavegarAFormularioProducto -> onNavegarAFormulario()
                is EfectoRadarProductos.NavegarADetalleProducto -> onNavegarADetalle(effect.productoId)
            }
        }
    }

    val onNuevoProductoEstable = remember<() -> Unit> {
        { radarViewModel.onEvent(EventoRadarProductos.AgregarProductoSolicitado) }
    }
    val onSeleccionarProductoEstable = remember<(Long) -> Unit> {
        { productoId -> radarViewModel.onEvent(EventoRadarProductos.ProductoSeleccionado(productoId)) }
    }
    val onRefrescarEstable = remember<() -> Unit> {
        { radarViewModel.onEvent(EventoRadarProductos.RefrescarRadarSolicitado) }
    }

    FondoOperativo {
        ContenidoRadarProductos(
            state = state,
            onNavegarACuenta = onNavegarACuenta,
            onNuevoProducto = onNuevoProductoEstable,
            onRefrescar = onRefrescarEstable,
            onSeleccionarProducto = onSeleccionarProductoEstable
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ContenidoRadarProductos(
    state: EstadoUiRadarProductos,
    onNavegarACuenta: () -> Unit,
    onNuevoProducto: () -> Unit,
    onRefrescar: () -> Unit,
    onSeleccionarProducto: (Long) -> Unit
) {
    var filtro by rememberSaveable {
        mutableStateOf(FiltroRadar.TODOS.name)
    }
    var consultaBusqueda by rememberSaveable {
        mutableStateOf("")
    }
    var orden by rememberSaveable {
        mutableStateOf(OrdenRadar.PREDETERMINADO.name)
    }
    val filtroActual = remember(filtro) {
        FiltroRadar.valueOf(filtro)
    }
    val ordenActual = remember(orden) {
        OrdenRadar.valueOf(orden)
    }
    val productosFiltrados = remember(state.productos, filtroActual, consultaBusqueda, ordenActual) {
        val termino = consultaBusqueda.trim()
        val filtrados = state.productos.filter { producto ->
            val coincideFiltro = filtroActual.acepta(producto)
            val coincideTexto = termino.isEmpty() ||
                producto.nombre.contains(termino, ignoreCase = true) ||
                producto.queryCompetencia.contains(termino, ignoreCase = true)
            coincideFiltro && coincideTexto
        }
        ordenActual.ordenar(filtrados)
    }

    Scaffold(
        containerColor = androidx.compose.ui.graphics.Color.Transparent,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = androidx.compose.ui.graphics.Color.Transparent
                ),
                title = {
                    LogoChangeScout()
                },
                actions = {
                    IconButton(onClick = onNavegarACuenta) {
                        Icon(Icons.Outlined.AccountCircle, contentDescription = "Cuenta")
                    }
                }
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = onNuevoProducto,
                shape = RoundedCornerShape(14.dp)
            ) {
                Icon(Icons.Outlined.Add, contentDescription = "Nuevo producto")
            }
        }
    ) { innerPadding ->
        PullToRefreshBox(
            isRefreshing = state.estaActualizando,
            onRefresh = onRefrescar,
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                item {
                    PrioridadRadar(
                        productos = state.productos,
                        onNuevoProducto = onNuevoProducto,
                        onFiltroSeleccionado = { filtro = it.name }
                    )
                }

                state.mensajeError?.let { mensaje ->
                    item {
                        TarjetaOperativa(acento = MaterialTheme.colorScheme.error) {
                            EncabezadoSeccion(
                                icono = Icons.Outlined.WarningAmber,
                                titulo = "No se pudo cargar el radar"
                            )
                            Text(
                                text = mensaje,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                if (!state.estaCargando && state.productos.isNotEmpty()) {
                    item {
                        BuscadorRadar(
                            consulta = consultaBusqueda,
                            onConsultaCambiada = { consultaBusqueda = it }
                        )
                    }
                    item {
                        FiltrosRadar(
                            filtroActual = filtroActual,
                            onFiltroSeleccionado = { filtro = it.name }
                        )
                    }
                    item {
                        OrdenesRadar(
                            ordenActual = ordenActual,
                            onOrdenSeleccionado = { orden = it.name }
                        )
                    }
                }

                if (state.estaCargando) {
                    item {
                        TarjetaOperativa {
                            EncabezadoSeccion(
                                icono = Icons.Outlined.Schedule,
                                titulo = "Cargando productos"
                            )
                        }
                    }
                } else if (state.productos.isEmpty()) {
                    item {
                        TarjetaOperativa {
                            EncabezadoSeccion(
                                icono = Icons.Outlined.Inventory2,
                                titulo = "Sin productos"
                            )
                        }
                    }
                } else if (productosFiltrados.isEmpty()) {
                    item {
                        TarjetaOperativa {
                            EncabezadoSeccion(
                                icono = Icons.Outlined.Inventory2,
                                titulo = if (consultaBusqueda.isNotBlank()) {
                                    "Sin coincidencias"
                                } else {
                                    "Sin productos en este filtro"
                                }
                            )
                            if (consultaBusqueda.isNotBlank()) {
                                TextButton(onClick = { consultaBusqueda = "" }) {
                                    Text("Limpiar busqueda")
                                }
                            }
                        }
                    }
                } else {
                    items(productosFiltrados, key = { it.productoId }) { producto ->
                        val onClick = remember(producto.productoId) {
                            { onSeleccionarProducto(producto.productoId) }
                        }
                        TarjetaProductoRadar(
                            producto = producto,
                            onClick = onClick
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun FiltrosRadar(
    filtroActual: FiltroRadar,
    onFiltroSeleccionado: (FiltroRadar) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        FiltroRadar.entries.forEach { filtro ->
            FilterChip(
                selected = filtro == filtroActual,
                onClick = { onFiltroSeleccionado(filtro) },
                label = { Text(filtro.etiqueta) }
            )
        }
    }
}

@Composable
private fun PrioridadRadar(
    productos: List<TarjetaProductoRadarUiModel>,
    onNuevoProducto: () -> Unit,
    onFiltroSeleccionado: (FiltroRadar) -> Unit
) {
    val enRiesgo = productos.count { FiltroRadar.EN_RIESGO.acepta(it) }
    val sinLectura = productos.count { FiltroRadar.SIN_LECTURA.acepta(it) }
    val caducadas = productos.count { FiltroRadar.CADUCADAS.acepta(it) }
    val prioridad = when {
        productos.isEmpty() -> PrioridadUi(
            accion = "Nuevo producto",
            acento = MaterialTheme.colorScheme.primary,
            onClick = onNuevoProducto
        )
        enRiesgo > 0 -> PrioridadUi(
            accion = "Ver en riesgo",
            acento = SignalGold,
            onClick = { onFiltroSeleccionado(FiltroRadar.EN_RIESGO) }
        )
        sinLectura > 0 -> PrioridadUi(
            accion = "Ver sin lectura",
            acento = MaterialTheme.colorScheme.primary,
            onClick = { onFiltroSeleccionado(FiltroRadar.SIN_LECTURA) }
        )
        caducadas > 0 -> PrioridadUi(
            accion = "Ver por actualizar",
            acento = SignalGold,
            onClick = { onFiltroSeleccionado(FiltroRadar.CADUCADAS) }
        )
        else -> PrioridadUi(
            accion = "Agregar producto",
            acento = SignalMint,
            onClick = onNuevoProducto
        )
    }

    TarjetaOperativa(acento = prioridad.acento) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = Icons.Outlined.Info,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(20.dp)
            )
            Text(
                text = "Status general",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            MetricaResumida(
                titulo = "Productos",
                valor = productos.size.toString(),
                icono = Icons.Outlined.Warehouse,
                modifier = Modifier.weight(1f)
            )
            MetricaResumida(
                titulo = "En riesgo",
                valor = enRiesgo.toString(),
                icono = Icons.Outlined.WarningAmber,
                acento = SignalGold,
                modifier = Modifier.weight(1f)
            )
            MetricaResumida(
                titulo = "Sin lectura",
                valor = sinLectura.toString(),
                icono = Icons.Outlined.Schedule,
                modifier = Modifier.weight(1f)
            )
        }
        Button(
            onClick = prioridad.onClick,
            shape = RoundedCornerShape(12.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = prioridad.acento,
                contentColor = MaterialTheme.colorScheme.background
            ),
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(prioridad.accion)
        }
    }
}

private data class PrioridadUi(
    val accion: String,
    val acento: androidx.compose.ui.graphics.Color,
    val onClick: () -> Unit
)

@Composable
private fun TarjetaProductoRadar(
    producto: TarjetaProductoRadarUiModel,
    onClick: () -> Unit
) {
    TarjetaOperativa(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        acento = producto.veredicto.colorAcento()
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Top
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Inventory2,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = producto.nombre,
                        style = MaterialTheme.typography.titleLarge,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                ChipOperativo(
                    texto = if (producto.estadoEvaluacion == EstadoEvaluacion.OBSOLETO) "Requiere actualizar" else producto.evaluadoEn ?: "Sin lectura comercial",
                    icono = Icons.Outlined.Schedule,
                    contenedor = if (producto.evaluadoEn == null) {
                        MaterialTheme.colorScheme.surfaceVariant
                    } else {
                        MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)
                    }
                )
            }

            producto.veredicto?.let { veredicto ->
                ChipOperativo(
                    texto = veredicto.etiqueta(),
                    icono = Icons.Outlined.Sell,
                    contenedor = veredicto.colorContenedor()
                )
            } ?: ChipOperativo(
                texto = "Pendiente",
                icono = Icons.Outlined.Schedule,
                contenedor = MaterialTheme.colorScheme.surfaceVariant
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            MetricaResumida(
                titulo = "Stock",
                valor = producto.cantidadDisponible.toString(),
                icono = Icons.Outlined.Warehouse,
                modifier = Modifier.weight(1f)
            )
            MetricaResumida(
                titulo = "Margen",
                valor = producto.margenNetoPct?.let { "${"%.1f".format(it)}%" } ?: "--",
                icono = Icons.Outlined.QueryStats,
                modifier = Modifier.weight(1f)
            )
            MetricaResumida(
                titulo = "Sugerido",
                valor = producto.precioVentaSugeridoPen?.let { "S/ ${"%.2f".format(it)}" } ?: "--",
                icono = Icons.Outlined.LocalOffer,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun BuscadorRadar(
    consulta: String,
    onConsultaCambiada: (String) -> Unit
) {
    OutlinedTextField(
        value = consulta,
        onValueChange = onConsultaCambiada,
        modifier = Modifier.fillMaxWidth(),
        singleLine = true,
        placeholder = { Text("Buscar por producto o palabra clave") },
        leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
        trailingIcon = {
            if (consulta.isNotEmpty()) {
                IconButton(onClick = { onConsultaCambiada("") }) {
                    Icon(Icons.Outlined.Clear, contentDescription = "Limpiar busqueda")
                }
            }
        },
        shape = RoundedCornerShape(10.dp),
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = MaterialTheme.colorScheme.primary,
            unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
            focusedContainerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.85f),
            unfocusedContainerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.65f)
        )
    )
}

@Composable
private fun OrdenesRadar(
    ordenActual: OrdenRadar,
    onOrdenSeleccionado: (OrdenRadar) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = Icons.Outlined.SwapVert,
            contentDescription = "Ordenar por",
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(18.dp)
        )
        OrdenRadar.entries.forEach { orden ->
            FilterChip(
                selected = orden == ordenActual,
                onClick = { onOrdenSeleccionado(orden) },
                label = { Text(orden.etiqueta) }
            )
        }
    }
}

private enum class OrdenRadar(val etiqueta: String) {
    PREDETERMINADO("Reciente"),
    MENOR_MARGEN("Menor margen"),
    MAYOR_CAPITAL("Mayor capital"),
    NOMBRE("A-Z");

    fun ordenar(productos: List<TarjetaProductoRadarUiModel>): List<TarjetaProductoRadarUiModel> {
        return when (this) {
            PREDETERMINADO -> productos
            MENOR_MARGEN -> productos.sortedWith(
                compareBy<TarjetaProductoRadarUiModel> { it.margenNetoPct ?: Double.POSITIVE_INFINITY }
                    .thenBy { it.nombre.lowercase() }
            )
            MAYOR_CAPITAL -> productos.sortedByDescending { it.capitalLoteUsd }
            NOMBRE -> productos.sortedBy { it.nombre.lowercase() }
        }
    }
}

private enum class FiltroRadar(
    val etiqueta: String
) {
    TODOS("Todos"),
    SALUDABLES("Saludables"),
    EN_RIESGO("En riesgo"),
    SIN_LECTURA("Sin lectura"),
    CADUCADAS("Por actualizar");

    fun acepta(producto: TarjetaProductoRadarUiModel): Boolean {
        return when (this) {
            TODOS -> true
            CADUCADAS -> producto.estadoEvaluacion == EstadoEvaluacion.OBSOLETO
            SALUDABLES -> producto.veredicto == VeredictoComercial.SALUDABLE
            EN_RIESGO -> producto.veredicto == VeredictoComercial.PRECAUCION ||
                producto.veredicto == VeredictoComercial.ALERTA_TEMPRANA_QUIEBRE ||
                producto.veredicto == VeredictoComercial.LIQUIDACION
            SIN_LECTURA -> producto.veredicto == null ||
                producto.veredicto == VeredictoComercial.INCONCLUSO
        }
    }
}

private fun VeredictoComercial.etiqueta(): String {
    return when (this) {
        VeredictoComercial.SALUDABLE -> "Saludable"
        VeredictoComercial.PRECAUCION -> "Precaucion"
        VeredictoComercial.ALERTA_TEMPRANA_QUIEBRE -> "Margen en riesgo"
        VeredictoComercial.LIQUIDACION -> "Liquidar stock"
        VeredictoComercial.INCONCLUSO -> "Sin datos"
    }
}

@Composable
private fun VeredictoComercial.colorContenedor() = when (this) {
    VeredictoComercial.SALUDABLE -> SuccessContainer
    VeredictoComercial.PRECAUCION -> SignalGold.copy(alpha = 0.18f)
    VeredictoComercial.ALERTA_TEMPRANA_QUIEBRE -> ErrorSoft
    VeredictoComercial.LIQUIDACION -> ErrorSoft
    VeredictoComercial.INCONCLUSO -> MaterialTheme.colorScheme.surfaceVariant
}

@Composable
private fun VeredictoComercial?.colorAcento() = when (this) {
    VeredictoComercial.SALUDABLE -> SignalMint
    VeredictoComercial.PRECAUCION -> SignalGold
    VeredictoComercial.ALERTA_TEMPRANA_QUIEBRE -> MaterialTheme.colorScheme.error
    VeredictoComercial.LIQUIDACION -> MaterialTheme.colorScheme.error
    VeredictoComercial.INCONCLUSO -> MaterialTheme.colorScheme.primary
    null -> MaterialTheme.colorScheme.primary
}
