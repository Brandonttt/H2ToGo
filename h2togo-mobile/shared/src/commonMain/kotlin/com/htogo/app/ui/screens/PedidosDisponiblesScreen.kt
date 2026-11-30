package com.htogo.app.ui.screens

import com.htogo.app.ui.components.DeslizarParaActualizar
import com.htogo.app.plataforma.mostrarAviso
import com.htogo.app.util.format

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.PriceCheck
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Warehouse
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.filled.WaterDrop
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.htogo.app.data.dto.CargaItemDto
import com.htogo.app.data.dto.DetalleResponse
import com.htogo.app.data.dto.InventarioBaseResponse
import com.htogo.app.data.dto.InventarioVehiculoResponse
import com.htogo.app.data.dto.PedidoDisponibleResponse
import com.htogo.app.ui.RepartidorViewModel
import com.htogo.app.ui.theme.HToGoColors
import com.htogo.app.ui.theme.HToGoTheme

//enum class TipoPedido { DIRECTO, ABIERTO }

data class PedidoDisponible(
    val id: String,
    val cliente: String,
    val direccion: String,
    val colonia: String,
    val productos: String,
    val total: Double,
    val precioMaximo: Double? = null,
    val distanciaKm: Double,
    val tiempoEstimadoMin: Int,
    val tipo: TipoPedido = TipoPedido.DIRECTO,
    val detalles: List<DetalleResponse> = emptyList(),
    val garrafonesTotales: Int = 1,
    val esPrioritario: Boolean = false,
    val telefono: String? = null,
    val latEntrega: Double? = null,
    val lonEntrega: Double? = null,
    val rawResponse: PedidoDisponibleResponse? = null
)

enum class StockStatus { SUFICIENTE_VEHICULO, REQUIERE_BASE, INSUFICIENTE }

data class StockInfo(
    val status: StockStatus,
    val titulo: String,
    val descripcion: String,
    val faltantesParaCargar: List<CargaItemDto> = emptyList()
)

private fun evaluarStockPedido(
    pedido: PedidoDisponible,
    vehiculo: InventarioVehiculoResponse?,
    base: InventarioBaseResponse?
): StockInfo {
    if (pedido.detalles.isNotEmpty()) {
        var todosCubiertosEnVehiculo = true
        var todosCubiertosConBase = true
        val faltantes = mutableListOf<CargaItemDto>()
        val detallesDesglose = mutableListOf<String>()

        for (d in pedido.detalles) {
            val cantRequerida = d.cantidad
            val idMarca = d.idMarca
            val nombreMarca = d.nombreMarca ?: "Garrafón 20 L"

            val dispVeh = vehiculo?.lotes
                ?.filter { it.idMarca == idMarca }
                ?.sumOf { it.cantidadActual - (it.cantidadApartada ?: 0) } ?: 0

            val dispBase = base?.lotes
                ?.filter { it.idMarca == idMarca }
                ?.sumOf { it.cantidadActual } ?: 0

            if (dispVeh < cantRequerida) {
                todosCubiertosEnVehiculo = false
                val falta = cantRequerida - dispVeh
                if (dispVeh + dispBase < cantRequerida) {
                    todosCubiertosConBase = false
                } else {
                    faltantes.add(CargaItemDto(idMarca = idMarca, cantidad = falta))
                }
                detallesDesglose.add("$nombreMarca: $dispVeh en vehículo, $dispBase en base (se requieren $cantRequerida)")
            } else {
                detallesDesglose.add("$nombreMarca: $dispVeh en vehículo (suficiente)")
            }
        }

        return when {
            todosCubiertosEnVehiculo -> StockInfo(
                status = StockStatus.SUFICIENTE_VEHICULO,
                titulo = "Stock disponible",
                descripcion = "Cuentas con garrafones suficientes en tu vehículo: ${detallesDesglose.joinToString("; ")}"
            )
            todosCubiertosConBase -> StockInfo(
                status = StockStatus.REQUIERE_BASE,
                titulo = "Carga adicional requerida",
                descripcion = "Faltan unidades en tu vehículo pero hay stock en base: ${detallesDesglose.joinToString("; ")}. Puedes cargar y aceptar directamente.",
                faltantesParaCargar = faltantes
            )
            else -> StockInfo(
                status = StockStatus.INSUFICIENTE,
                titulo = "Sin stock suficiente",
                descripcion = "No hay stock suficiente entre tu vehículo y la base: ${detallesDesglose.joinToString("; ")}"
            )
        }
    } else {
        val totalRequerido = maxOf(1, pedido.garrafonesTotales)
        val dispVeh = vehiculo?.lotes?.sumOf { it.cantidadActual - (it.cantidadApartada ?: 0) }
            ?: (vehiculo?.ocupado ?: 0)
        val dispBase = base?.lotes?.sumOf { it.cantidadActual } ?: 0

        return when {
            dispVeh >= totalRequerido -> StockInfo(
                status = StockStatus.SUFICIENTE_VEHICULO,
                titulo = "Stock disponible",
                descripcion = "Tienes $dispVeh garrafones disponibles en tu vehículo (requeridos: $totalRequerido)."
            )
            (dispVeh + dispBase) >= totalRequerido -> {
                val falta = totalRequerido - dispVeh
                val primerLoteBase = base?.lotes?.firstOrNull { it.cantidadActual > 0 }
                val listaFalta = if (primerLoteBase != null) {
                    listOf(CargaItemDto(idMarca = primerLoteBase.idMarca, cantidad = falta))
                } else emptyList()

                StockInfo(
                    status = StockStatus.REQUIERE_BASE,
                    titulo = "Carga adicional requerida",
                    descripcion = "Tienes $dispVeh en vehículo y $dispBase en base. Carga $falta garrafones adicionales de la base.",
                    faltantesParaCargar = listaFalta
                )
            }
            else -> StockInfo(
                status = StockStatus.INSUFICIENTE,
                titulo = "Sin stock suficiente",
                descripcion = "Tienes $dispVeh en vehículo y $dispBase en base. No es suficiente para los $totalRequerido solicitados."
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PedidosDisponiblesScreen(
    onBack: () -> Unit = {},
    onAceptar: () -> Unit = {},
    repartidorViewModel: RepartidorViewModel = viewModel { RepartidorViewModel() }
) {
    val liveDisponibles by repartidorViewModel.pedidosDisponibles.collectAsState()
    val liveVehiculo by repartidorViewModel.inventarioVehiculo.collectAsState()
    val liveBase by repartidorViewModel.inventarioBase.collectAsState()
    val liveMiNegocio by repartidorViewModel.miNegocio.collectAsState()
    val isLoading by repartidorViewModel.isLoading.collectAsState()
    val errorMsg by repartidorViewModel.errorMessage.collectAsState()

    LaunchedEffect(Unit) {
        repartidorViewModel.cargarPedidosDisponibles()
        repartidorViewModel.cargarInventarios()
        repartidorViewModel.cargarAgenda()
        if (liveMiNegocio == null) repartidorViewModel.cargarMiNegocio()
        var vuelta = 0
        while (true) {
            kotlinx.coroutines.delay(4_000L)
            repartidorViewModel.cargarPedidosDisponibles()
            if (++vuelta % 3 == 0) repartidorViewModel.cargarAgenda()
        }
    }

    // Programados de hoy que nadie ha apartado: se muestran aquí con su etiqueta y se apartan antes de su hora.
    val agendaHoy by repartidorViewModel.agenda.collectAsState()
    val programados = remember(agendaHoy) {
        agendaHoy.filter { !it.reservadoPorMi && it.estado.equals("pendiente_programado", ignoreCase = true) }
            .sortedBy { it.fechaProgramada ?: "" }
    }
    var apartandoId by remember { mutableStateOf<Int?>(null) }
    var avisoApartar by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(programados) {
        // Al refrescarse la agenda el apartado ya no aparece aquí: termina el estado de carga.
        if (programados.none { it.idPedido == apartandoId }) apartandoId = null
    }

    val pedidos = remember(liveDisponibles, liveMiNegocio) {
        val catalogo = liveMiNegocio?.productos.orEmpty().associateBy { it.idMarca }
        if (liveDisponibles.isNotEmpty()) {
            liveDisponibles.map { p ->
                val esAbierto = p.tipoSolicitud?.equals("abierta", ignoreCase = true) == true
                val detallesActualizados = if (esAbierto && !p.detalles.isNullOrEmpty() && catalogo.isNotEmpty()) {
                    p.detalles.map { d ->
                        val prod = catalogo[d.idMarca]
                        if (prod != null) {
                            d.copy(
                                precioUnitario = prod.precio,
                                precioEnvaseUnitario = if (d.tieneEnvase) null else prod.precioEnvase
                            )
                        } else d
                    }
                } else {
                    p.detalles ?: emptyList()
                }
                val totalCalculado = if (esAbierto && detallesActualizados.isNotEmpty() && catalogo.isNotEmpty()) {
                    detallesActualizados.sumOf { d ->
                        val prod = catalogo[d.idMarca]
                        val pAgua = prod?.precio ?: d.precioUnitario ?: 0.0
                        val pEnvase = if (d.tieneEnvase) 0.0 else (prod?.precioEnvase ?: d.precioEnvaseUnitario ?: 0.0)
                        d.cantidad * (pAgua + pEnvase)
                    }.takeIf { it > 0.0 } ?: p.totalEstimado ?: 45.0
                } else {
                    p.totalEstimado ?: 45.0
                }

                val productosTexto = if (detallesActualizados.isNotEmpty()) {
                    detallesActualizados.joinToString(", ") { d ->
                        "${d.cantidad} × ${d.nombreMarca ?: "Garrafón 20 L"}"
                    }
                } else {
                    "${p.garrafonesTotales} × Garrafón 20 L"
                }

                PedidoDisponible(
                    id = p.id.toString(),
                    cliente = p.nombreCliente?.takeIf { it.isNotBlank() } ?: "Cliente",
                    direccion = p.direccionResumen,
                    colonia = p.colonia ?: "Zona Cobertura",
                    productos = productosTexto,
                    total = totalCalculado,
                    distanciaKm = p.distanciaKm,
                    tiempoEstimadoMin = p.tiempoEstimadoMinutos ?: maxOf(5, (p.distanciaKm * 5).toInt()),
                    tipo = if (esAbierto) TipoPedido.ABIERTO else TipoPedido.DIRECTO,
                    detalles = detallesActualizados,
                    garrafonesTotales = p.garrafonesTotales,
                    esPrioritario = false,
                    telefono = p.telefonoCliente,
                    latEntrega = p.latEntrega,
                    lonEntrega = p.lonEntrega,
                    rawResponse = p.copy(totalEstimado = totalCalculado, detalles = detallesActualizados)
                )
            }
        } else {
            emptyList()
        }
    }

    var pedidoSeleccionado by remember { mutableStateOf<PedidoDisponible?>(null) }
    var isAceptando by remember { mutableStateOf(false) }

    val refrescando by repartidorViewModel.refrescando.collectAsState()
    Scaffold(
        containerColor = HToGoColors.Background,
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            "Pedidos disponibles",
                            fontSize = 16.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            "${pedidos.size + programados.size} disponibles",
                            fontSize = 12.sp,
                            color = Color.White.copy(alpha = .8f)
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, "Volver")
                    }
                },
                actions = {
                    IconButton(onClick = { repartidorViewModel.cargarPedidosDisponibles() }) {
                        Icon(Icons.Filled.FilterList, "Refrescar")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = HToGoColors.PrimaryDark,
                    titleContentColor = Color.White,
                    navigationIconContentColor = Color.White,
                    actionIconContentColor = Color.White
                )
            )
        }
    ) { padding ->
        // Deslizar hacia abajo para actualizar los datos de la pantalla.
        DeslizarParaActualizar(refrescando, { repartidorViewModel.refrescar() }, Modifier.fillMaxSize()) {
            Column(
                modifier = Modifier
                    .padding(padding)
                    .fillMaxSize()
            ) {
                if (errorMsg != null) {
                    Surface(
                        color = MaterialTheme.colorScheme.errorContainer,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)
                    ) {
                        Text(
                            errorMsg!!,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            fontSize = 13.sp,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }

                avisoApartar?.let {
                    Text(
                        it, fontSize = 13.sp, color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
                    )
                }

                if (isLoading && pedidos.isEmpty() && programados.isEmpty()) {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = HToGoColors.Primary)
                    }
                } else if (pedidos.isEmpty() && programados.isEmpty()) {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(
                                Icons.Filled.Warehouse,
                                null,
                                tint = HToGoColors.TextTertiary,
                                modifier = Modifier.size(56.dp)
                            )
                            Spacer(Modifier.height(12.dp))
                            Text(
                                "No hay pedidos disponibles en este momento",
                                color = HToGoColors.TextSecondary,
                                fontWeight = FontWeight.Medium
                            )
                            Spacer(Modifier.height(8.dp))
                            OutlinedButton(onClick = { repartidorViewModel.cargarPedidosDisponibles() }) {
                                Text("Actualizar")
                            }
                        }
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        contentPadding = PaddingValues(16.dp)
                    ) {
                        items(programados, key = { "prog-" + it.idPedido }) { a ->
                            ProgramadoPorApartar(
                                pedido = a,
                                apartando = apartandoId == a.idPedido,
                                onApartar = {
                                    apartandoId = a.idPedido
                                    avisoApartar = null
                                    repartidorViewModel.reservar(a.idPedido) { err ->
                                        avisoApartar = err
                                        apartandoId = null
                                    }
                                },
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                        items(pedidos) { pedido ->
                            PedidoDisponibleCard(
                                pedido = pedido,
                                onClick = { pedidoSeleccionado = pedido }
                            )
                        }
                    }
                }
            }
        }
    }

    pedidoSeleccionado?.let { pedido ->
        val stockInfo = remember(pedido, liveVehiculo, liveBase) {
            evaluarStockPedido(pedido, liveVehiculo, liveBase)
        }
        AceptarPedidoDialog(
            pedido = pedido,
            stockInfo = stockInfo,
            isAceptando = isAceptando,
            onDismiss = {
                if (!isAceptando) pedidoSeleccionado = null
            },
            onConfirm = {
                val pedidoIdInt = pedido.id.toIntOrNull()
                if (pedidoIdInt != null) {
                    isAceptando = true
                    if (stockInfo.status == StockStatus.REQUIERE_BASE && stockInfo.faltantesParaCargar.isNotEmpty()) {
                        repartidorViewModel.cargarVehiculo(
                            cargas = stockInfo.faltantesParaCargar,
                            onSuccess = {
                                repartidorViewModel.aceptarPedido(
                                    id = pedidoIdInt,
                                    pedidoDisponible = pedido.rawResponse,
                                    onSuccess = { resp ->
                                        isAceptando = false
                                        mostrarAviso("Se cargaron garrafones y se aceptó el pedido #${resp.id}")
                                        pedidoSeleccionado = null
                                        onAceptar()
                                    },
                                    onError = { err ->
                                        isAceptando = false
                                        mostrarAviso(err, largo = true)
                                    }
                                )
                            },
                            onError = { err ->
                                isAceptando = false
                                mostrarAviso("Error al cargar de base: $err", largo = true)
                            }
                        )
                    } else {
                        repartidorViewModel.aceptarPedido(
                            id = pedidoIdInt,
                            pedidoDisponible = pedido.rawResponse,
                            onSuccess = { resp ->
                                isAceptando = false
                                mostrarAviso("Pedido #${resp.id} aceptado correctamente")
                                pedidoSeleccionado = null
                                onAceptar()
                            },
                            onError = { err ->
                                isAceptando = false
                                mostrarAviso(err, largo = true)
                            }
                        )
                    }
                } else {
                    pedidoSeleccionado = null
                    onAceptar()
                }
            }
        )
    }
}

@Composable
private fun PedidoDisponibleCard(
    pedido: PedidoDisponible,
    onClick: () -> Unit
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = Color.White),
        border = BorderStroke(
            if (pedido.esPrioritario) 2.dp else 1.dp,
            if (pedido.esPrioritario) HToGoColors.AccentAmber else HToGoColors.OutlineSoft
        ),
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier.fillMaxWidth().clickable { onClick() }
    ) {
        Column(Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (pedido.esPrioritario) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .clip(RoundedCornerShape(99.dp))
                            .background(HToGoColors.AccentAmber.copy(alpha = .15f))
                            .padding(horizontal = 8.dp, vertical = 3.dp)
                    ) {
                        Icon(
                            Icons.Filled.Bolt, null,
                            tint = HToGoColors.AccentAmber,
                            modifier = Modifier.size(12.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            "PRIORITARIO",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = HToGoColors.AccentAmber
                        )
                    }
                    Spacer(Modifier.width(6.dp))
                }
                if (pedido.tipo == TipoPedido.ABIERTO && pedido.precioMaximo != null) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .clip(RoundedCornerShape(99.dp))
                            .background(HToGoColors.AccentAmber.copy(alpha = .18f))
                            .padding(horizontal = 8.dp, vertical = 3.dp)
                    ) {
                        Icon(
                            Icons.Filled.PriceCheck, null,
                            tint = HToGoColors.AccentAmber,
                            modifier = Modifier.size(12.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            "Precio máx $${pedido.precioMaximo.toInt()}",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = HToGoColors.AccentAmber
                        )
                    }
                }
            }
            if (pedido.esPrioritario || pedido.tipo == TipoPedido.ABIERTO) {
                Spacer(Modifier.height(8.dp))
            }
            Row(verticalAlignment = Alignment.Top) {
                Column(Modifier.weight(1f)) {
                    Text("#${pedido.id}", fontSize = 11.sp, color = HToGoColors.TextSecondary)
                    Text(
                        "Cliente: ${pedido.cliente}",
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 15.sp,
                        color = HToGoColors.TextPrimary
                    )
                    Text(
                        "${pedido.direccion} · ${pedido.colonia}",
                        fontSize = 12.sp,
                        color = HToGoColors.TextSecondary,
                        modifier = Modifier.padding(top = 1.dp)
                    )
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        "$%.0f".format(pedido.total),
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        color = HToGoColors.StatusEntregado
                    )
                    if (pedido.tipo == TipoPedido.ABIERTO) {
                        Text(
                            "Abierto · Tu precio",
                            fontSize = 11.sp,
                            color = HToGoColors.AccentAmber,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }

            Spacer(Modifier.height(10.dp))
            Box(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(Color(0xFFF1F5F9))
                    .padding(10.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        Icons.Filled.WaterDrop, null,
                        tint = HToGoColors.Primary,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        pedido.productos,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                        color = HToGoColors.TextPrimary
                    )
                }
            }

            Spacer(Modifier.height(10.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    Icons.Filled.LocationOn, null,
                    tint = HToGoColors.Primary,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(Modifier.width(4.dp))
                Text(
                    com.htogo.app.data.location.formatearDistanciaCorta(pedido.distanciaKm),
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                    color = HToGoColors.TextPrimary
                )
                Spacer(Modifier.width(12.dp))
                Icon(
                    Icons.Filled.Schedule, null,
                    tint = HToGoColors.Primary,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(Modifier.width(4.dp))
                val textoTiempoEstimado = if (pedido.rawResponse?.tiempoEstimadoMinutos != null && pedido.tiempoEstimadoMin > 0) {
                    "~${com.htogo.app.data.location.formatearDuracionMinutos(pedido.tiempoEstimadoMin.toLong())}"
                } else {
                    "~${com.htogo.app.data.location.formatearDuracionRuta(pedido.distanciaKm)}"
                }
                Text(
                    textoTiempoEstimado,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                    color = HToGoColors.TextPrimary
                )
            }

            Spacer(Modifier.height(12.dp))
            Button(
                onClick = onClick,
                modifier = Modifier.fillMaxWidth().height(46.dp),
                shape = RoundedCornerShape(23.dp),
                colors = ButtonDefaults.buttonColors(containerColor = HToGoColors.Primary)
            ) {
                Icon(Icons.Filled.Check, null)
                Spacer(Modifier.width(6.dp))
                Text("Aceptar pedido", fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

@Composable
private fun AceptarPedidoDialog(
    pedido: PedidoDisponible,
    stockInfo: StockInfo,
    isAceptando: Boolean,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit
) {
    AlertDialog(
        onDismissRequest = { if (!isAceptando) onDismiss() },
        title = {
            Text("¿Aceptar este pedido?", fontWeight = FontWeight.SemiBold)
        },
        text = {
            Column {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = HToGoColors.PrimaryWash,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(Modifier.padding(12.dp)) {
                        Text(
                            "#${pedido.id} · Cliente: ${pedido.cliente}",
                            fontSize = 12.sp,
                            color = HToGoColors.TextSecondary
                        )
                        Text(
                            pedido.productos,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = HToGoColors.TextPrimary
                        )
                        Text(
                            "Total a cobrar: $%.0f MXN".format(pedido.total),
                            fontSize = 12.sp,
                            color = HToGoColors.StatusEntregado,
                            fontWeight = FontWeight.SemiBold
                        )
                        if (pedido.tipo == TipoPedido.ABIERTO) {
                            Text(
                                "Modalidad abierta · Precio de tu purificadora",
                                fontSize = 11.sp,
                                color = HToGoColors.AccentAmber,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }
                }
                if (pedido.detalles.isNotEmpty()) {
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "Desglose por línea de pedido:",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = HToGoColors.TextPrimary
                    )
                    Spacer(Modifier.height(4.dp))
                    pedido.detalles.forEach { d ->
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = Color(0xFFF8FAFC),
                            border = BorderStroke(1.dp, Color(0xFFE2E8F0)),
                            modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(Modifier.weight(1f)) {
                                    Text(
                                        "${d.cantidad} × ${d.nombreMarca ?: "Garrafón 20 L"}",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = HToGoColors.TextPrimary
                                    )
                                    Text(
                                        if (d.tieneEnvase) "Envase retornado (propio del cliente)"
                                        else "Requiere envase nuevo (sin envase)",
                                        fontSize = 11.sp,
                                        color = if (d.tieneEnvase) HToGoColors.StatusEntregado else HToGoColors.AccentAmber
                                    )
                                }
                            }
                        }
                    }
                }
                Spacer(Modifier.height(10.dp))
                StockNotice(stockInfo)
            }
        },
        confirmButton = {
            Button(
                onClick = onConfirm,
                enabled = stockInfo.status != StockStatus.INSUFICIENTE && !isAceptando,
                colors = ButtonDefaults.buttonColors(
                    containerColor = HToGoColors.Primary,
                    disabledContainerColor = HToGoColors.OutlineSoft,
                    disabledContentColor = HToGoColors.TextTertiary
                )
            ) {
                if (isAceptando) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(16.dp),
                        color = Color.White,
                        strokeWidth = 2.dp
                    )
                    Spacer(Modifier.width(6.dp))
                    Text("Procesando...", fontSize = 13.sp)
                } else {
                    Icon(Icons.Filled.Check, null)
                    Spacer(Modifier.width(4.dp))
                    Text(
                        if (stockInfo.status == StockStatus.REQUIERE_BASE) "Cargar de base y aceptar"
                        else "Aceptar pedido"
                    )
                }
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                enabled = !isAceptando
            ) { Text("Cancelar") }
        }
    )
}

@Composable
private fun StockNotice(stockInfo: StockInfo) {
    val (bgColor, accent, icon) = when (stockInfo.status) {
        StockStatus.SUFICIENTE_VEHICULO -> Triple(
            HToGoColors.StatusEntregado.copy(alpha = .10f),
            HToGoColors.StatusEntregado,
            Icons.Filled.CheckCircle
        )
        StockStatus.REQUIERE_BASE -> Triple(
            HToGoColors.AccentAmber.copy(alpha = .12f),
            HToGoColors.AccentAmber,
            Icons.Filled.Warning
        )
        StockStatus.INSUFICIENTE -> Triple(
            HToGoColors.AccentRose.copy(alpha = .12f),
            HToGoColors.AccentRose,
            Icons.Filled.Cancel
        )
    }
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = bgColor,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.Top) {
            Icon(icon, null, tint = accent, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(10.dp))
            Column {
                Text(
                    stockInfo.titulo,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = accent
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    stockInfo.descripcion,
                    fontSize = 12.sp,
                    color = HToGoColors.TextPrimary
                )
                Spacer(Modifier.height(6.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        Icons.Filled.DirectionsCar, null,
                        tint = HToGoColors.TextSecondary,
                        modifier = Modifier.size(13.dp)
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        "Vehículo",
                        fontSize = 11.sp,
                        color = HToGoColors.TextSecondary
                    )
                    Spacer(Modifier.width(10.dp))
                    Icon(
                        Icons.Filled.Warehouse, null,
                        tint = HToGoColors.TextSecondary,
                        modifier = Modifier.size(13.dp)
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        "Base",
                        fontSize = 11.sp,
                        color = HToGoColors.TextSecondary
                    )
                }
            }
        }
    }
}

private data class Quintuple<A, B, C, D, E>(
    val a: A, val b: B, val c: C, val d: D, val e: E
)
