package com.htogo.app.ui.screens

import com.htogo.app.util.horaAmPm
import com.htogo.app.ui.components.DeslizarParaActualizar
import com.htogo.app.ui.components.BarraEstadoClara
import com.htogo.app.util.fechaCdmx
import com.htogo.app.util.textoCorto
import com.htogo.app.util.textoLargo

import com.htogo.app.plataforma.mostrarAviso
import com.htogo.app.util.format

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AttachMoney
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.LocalShipping
import androidx.compose.material.icons.filled.Route
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.HourglassTop
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.NotificationsOff
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material.icons.filled.Warehouse
import androidx.compose.material.icons.filled.WaterDrop
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.htogo.app.ui.components.EstadoPedido
import com.htogo.app.ui.components.EstadoPedidoChip
import com.htogo.app.ui.components.RepartidorBottomBar
import com.htogo.app.ui.components.RepartidorTab
import com.htogo.app.ui.theme.HToGoColors
import com.htogo.app.ui.theme.HToGoTheme
import androidx.lifecycle.viewmodel.compose.viewModel
import com.htogo.app.ui.RepartidorViewModel

@Composable
fun HomeRepartidorScreen(
    onInventario: () -> Unit = {},
    onIngresos: () -> Unit = {},
    onPerfil: () -> Unit = {},
    onRuta: () -> Unit = {},
    onPedidoProgramado: (idPedido: Int) -> Unit = {},
    onSwitchRol: () -> Unit = {},
    onPedidosDisponibles: () -> Unit = {},
    onHistorial: () -> Unit = {},
    onPlanRuta: () -> Unit = {},
    repartidorViewModel: RepartidorViewModel = viewModel { RepartidorViewModel() }
) {
    val sessionManager = remember { com.htogo.app.data.local.SessionManager.getInstance() }
    val nombre = remember { sessionManager.obtenerNombre()?.substringBefore(" ")?.ifBlank { "Repartidor" } ?: "Repartidor" }
    val enLinea by repartidorViewModel.enLinea.collectAsState()
    var showDesconectarDialog by remember { mutableStateOf(false) }
    var notificacionesActivas by remember { mutableStateOf(sessionManager.estanNotificacionesActivas()) }

    val livePedidosDisponibles by repartidorViewModel.pedidosDisponibles.collectAsState()
    val livePedidoEnRuta by repartidorViewModel.pedidoEnRuta.collectAsState()
    val liveVehiculo by repartidorViewModel.inventarioVehiculo.collectAsState()
    val liveBase by repartidorViewModel.inventarioBase.collectAsState()
    val liveMiNegocio by repartidorViewModel.miNegocio.collectAsState()
    val totalEntregas by repartidorViewModel.totalEntregas.collectAsState()
    val liveMisEntregas by repartidorViewModel.misEntregas.collectAsState()
    val pendienteAprobacion by repartidorViewModel.pendienteAprobacion.collectAsState()

    // Mis pedidos activos: en ruta (asignado / en camino) y programados que ya aparté (pendientes a mi nombre).
    val pedidosApartados = remember(liveMisEntregas) {
        liveMisEntregas.filter {
            it.estado.lowercase() in setOf("asignado", "en_camino", "pendiente_programado", "pendiente")
        }.sortedBy { if (it.estado.lowercase() in setOf("asignado", "en_camino")) 0 else 1 }
    }
    val pedidosEnRutaAhora = remember(pedidosApartados) {
        pedidosApartados.count { it.estado.lowercase() in setOf("asignado", "en_camino") }
    }
    var apartandoId by remember { mutableStateOf<Int?>(null) }
    var avisoApartar by remember { mutableStateOf<String?>(null) }
    // "Tu jornada de hoy": solo los pedidos del día (hora de CDMX), no todo el historial.
    // Un programado cuenta en el día para el que se programó; los cancelados no cuentan.
    val hoyCdmx = com.htogo.app.util.ahoraCdmx().date
    val pedidosDeHoy = remember(liveMisEntregas, hoyCdmx) {
        liveMisEntregas.filter {
            !it.estado.equals("cancelado", ignoreCase = true) &&
                com.htogo.app.util.fechaCdmx(it.fechaProgramada ?: it.fechaCreacion)?.date == hoyCdmx
        }
    }
    val entregasHoyCount = remember(pedidosDeHoy) {
        pedidosDeHoy.count { it.estado.equals("entregado", ignoreCase = true) }
    }
    val enRutaCount = remember(pedidosApartados, livePedidoEnRuta) {
        maxOf(pedidosEnRutaAhora, if (livePedidoEnRuta != null) 1 else 0)
    }

    val nombreNegocio = liveMiNegocio?.nombreComercial ?: sessionManager.obtenerNombreNegocio() ?: "Purificadora"
    val fechaHoy = remember {
        com.htogo.app.util.ahoraCdmx().date.textoLargo()
    }

    LaunchedEffect(Unit) {
        notificacionesActivas = sessionManager.estanNotificacionesActivas()
        repartidorViewModel.cargarPedidosDisponibles()
        repartidorViewModel.cargarInventarios()
        repartidorViewModel.cargarMiNegocio()
        repartidorViewModel.cargarMisEntregas()
        repartidorViewModel.cargarAgenda()
        var vuelta = 0
        while (true) {
            kotlinx.coroutines.delay(4_000L)
            repartidorViewModel.cargarPedidosDisponibles()
            repartidorViewModel.cargarMisEntregas()
            // Los programados de hoy se pueden tomar desde antes de su hora (cada ~12 s basta).
            if (++vuelta % 3 == 0) repartidorViewModel.cargarAgenda()
        }
    }
    val agendaHoy by repartidorViewModel.agenda.collectAsState()
    val programadosPorTomar = remember(agendaHoy) {
        agendaHoy.filter { !it.reservadoPorMi && it.estado.equals("pendiente_programado", ignoreCase = true) }
            .sortedBy { it.fechaProgramada ?: "" }
    }

    BarraEstadoClara() // el encabezado oscuro llega hasta arriba
    val refrescando by repartidorViewModel.refrescando.collectAsState()
    Scaffold(
        // Sin margen superior: el encabezado pinta su degradado detrás de la barra de estado.
        contentWindowInsets = WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom),
        containerColor = HToGoColors.Background,
        bottomBar = {
            RepartidorBottomBar(
                selected = RepartidorTab.INICIO,
                onInicio = {},
                onNegocio = onInventario,
                onIngresos = onIngresos,
                onPerfil = onPerfil
            )
        }
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            // Encabezado fijo: se queda arriba mientras el contenido se desplaza.
            Box(
                Modifier.fillMaxWidth().background(
                    Brush.verticalGradient(listOf(HToGoColors.PrimaryDark, HToGoColors.Primary))
                ).statusBarsPadding().padding(start = 20.dp, end = 20.dp, top = 4.dp, bottom = 14.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        Modifier.size(48.dp).clip(CircleShape).background(Color.White.copy(alpha = .2f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            nombre.firstOrNull()?.toString()?.uppercase() ?: "R",
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                            fontSize = 18.sp
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(
                            "Hola, $nombre",
                            color = Color.White,
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                Icons.Filled.Storefront,
                                null,
                                tint = HToGoColors.PrimarySoft,
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(
                                nombreNegocio,
                                color = HToGoColors.PrimarySoft,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Medium
                            )
                        }
                        Text(
                            fechaHoy,
                            color = HToGoColors.PrimarySoft.copy(alpha = .85f),
                            fontSize = 12.sp
                        )
                    }
                    IconButton(onClick = onHistorial) {
                        Icon(
                            Icons.Filled.History,
                            contentDescription = "Mi historial de entregas",
                            tint = Color.White
                        )
                    }
                    IconButton(onClick = {
                        val nuevoEstado = !notificacionesActivas
                        notificacionesActivas = nuevoEstado
                        sessionManager.guardarNotificacionesActivas(nuevoEstado)
                        mostrarAviso(if (nuevoEstado) "Notificaciones activadas" else "Notificaciones desactivadas")
                    }) {
                        Icon(
                            if (notificacionesActivas) Icons.Filled.Notifications else Icons.Filled.NotificationsOff,
                            contentDescription = if (notificacionesActivas) "Desactivar notificaciones" else "Activar notificaciones",
                            tint = if (notificacionesActivas) Color.White else Color.White.copy(alpha = 0.6f)
                        )
                    }
                }
            }
        // Deslizar hacia abajo para actualizar los datos de la pantalla.
        DeslizarParaActualizar(refrescando, { repartidorViewModel.refrescar() }, Modifier.weight(1f).fillMaxWidth()) {
            Column(
                Modifier.fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(bottom = 24.dp)
            ) {
                if (!pendienteAprobacion) {
                    Box(
                        Modifier.fillMaxWidth().background(HToGoColors.Primary)
                            .padding(start = 20.dp, end = 20.dp, top = 6.dp, bottom = 20.dp)
                    ) {
                        Card(
                            Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(containerColor = Color.White)
                        ) {
                            Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                                Box(
                                    Modifier.size(10.dp).clip(CircleShape)
                                        .background(if (enLinea) HToGoColors.StatusEntregado else HToGoColors.StatusPendiente)
                                )
                                Spacer(Modifier.width(8.dp))
                                Column(Modifier.weight(1f).padding(end = 8.dp)) {
                                    Text(
                                        if (enLinea) "En línea" else "Fuera de línea",
                                        fontSize = 15.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = HToGoColors.TextPrimary
                                    )
                                    Text(
                                        if (enLinea) "Recibiendo pedidos" else "Carga tu vehículo para recibir pedidos",
                                        fontSize = 12.sp,
                                        color = HToGoColors.TextSecondary
                                    )
                                }
                                if (enLinea) {
                                    TextButton(onClick = { showDesconectarDialog = true }) {
                                        Text("Terminar", color = HToGoColors.TextSecondary, fontWeight = FontWeight.SemiBold)
                                    }
                                } else {
                                    Button(
                                        onClick = onInventario,
                                        shape = RoundedCornerShape(99.dp),
                                        contentPadding = PaddingValues(horizontal = 18.dp, vertical = 10.dp),
                                        modifier = Modifier.heightIn(min = 44.dp),
                                        colors = ButtonDefaults.buttonColors(containerColor = HToGoColors.Primary)
                                    ) {
                                        Text("Iniciar jornada", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, softWrap = false)
                                    }
                                }
                            }
                        }
                    }
                }

                // Se unió a una purificadora existente: sin aprobación del dueño no ve pedidos (traen
                // datos de los clientes) ni puede iniciar jornada.
                if (pendienteAprobacion) {
                    PendienteAprobacionCard(nombreNegocio)
                } else {
                Spacer(Modifier.height(20.dp))
                Text(
                    "Tu jornada de hoy",
                    style = MaterialTheme.typography.titleMedium,
                    color = HToGoColors.TextPrimary,
                    modifier = Modifier.padding(horizontal = 20.dp)
                )
                Spacer(Modifier.height(8.dp))
                ResumenJornada(
                    listOf(
                        Metrica("Entregas", "$entregasHoyCount/${pedidosDeHoy.size}", onHistorial, Icons.Filled.CheckCircle),
                        Metrica("Garrafones en vehículo", "${liveVehiculo?.ocupado ?: 0}", onInventario, Icons.Filled.LocalShipping),
                        Metrica("Garrafones en base", "${liveBase?.lotes?.sumOf { it.cantidadActual } ?: 0}", onInventario, Icons.Filled.Warehouse),
                        Metrica("En ruta", "$enRutaCount", null, Icons.Filled.Route),
                    )
                )

                Spacer(Modifier.height(24.dp))
                if (livePedidoEnRuta != null) {
                    val pedido = livePedidoEnRuta!!
                    val cant = pedido.garrafonesTotales ?: (pedido.detalles?.sumOf { it.cantidad } ?: 1)
                    val direccionText = pedido.indicaciones?.ifBlank { null } ?: "Dirección de entrega asignada"
                    Text(
                        "Entrega en curso",
                        style = MaterialTheme.typography.titleMedium,
                        color = HToGoColors.TextPrimary,
                        modifier = Modifier.padding(horizontal = 20.dp)
                    )
                    Spacer(Modifier.height(8.dp))
                    Card(
                        onClick = onRuta,
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp),
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = Color.White),
                        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
                    ) {
                        Column(Modifier.padding(16.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(
                                    Modifier.size(44.dp).clip(CircleShape).background(HToGoColors.PrimarySoft),
                                    contentAlignment = Alignment.Center
                                ) { Icon(Icons.Filled.WaterDrop, null, tint = HToGoColors.Primary) }
                                Spacer(Modifier.width(12.dp))
                                Column(Modifier.weight(1f)) {
                                    Text(
                                        "Pedido #${pedido.id}",
                                        fontSize = 15.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = HToGoColors.TextPrimary
                                    )
                                    Text(
                                        "$cant garrafones",
                                        fontSize = 13.sp,
                                        color = HToGoColors.TextSecondary
                                    )
                                }
                                EstadoPedidoChip(EstadoPedido.EN_CAMINO)
                            }
                            Spacer(Modifier.height(10.dp))
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Filled.Map, null, tint = HToGoColors.TextSecondary, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(direccionText, fontSize = 13.sp, color = HToGoColors.TextSecondary)
                            }
                            Spacer(Modifier.height(14.dp))
                            Button(
                                onClick = onRuta,
                                modifier = Modifier.fillMaxWidth().height(48.dp),
                                shape = RoundedCornerShape(24.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = HToGoColors.Primary)
                            ) {
                                Icon(Icons.Filled.PlayArrow, null, tint = Color.White, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Ver ruta de entrega", color = Color.White, fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                    Spacer(Modifier.height(20.dp))
                }

                Text(
                    "Pedidos disponibles (${livePedidosDisponibles.size + programadosPorTomar.size})",
                    style = MaterialTheme.typography.titleMedium,
                    color = HToGoColors.TextPrimary,
                    modifier = Modifier.padding(horizontal = 20.dp)
                )
                Spacer(Modifier.height(8.dp))
                Card(
                    onClick = onPedidosDisponibles,
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = Color.White),
                    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
                ) {
                    Column(Modifier.padding(16.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                Modifier.size(44.dp).clip(CircleShape).background(HToGoColors.PrimarySoft),
                                contentAlignment = Alignment.Center
                            ) { Icon(Icons.Filled.Storefront, null, tint = HToGoColors.Primary) }
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Text(
                                    if (livePedidosDisponibles.size == 1)
                                        "1 pedido listo para entrega"
                                    else if (livePedidosDisponibles.isNotEmpty())
                                        "${livePedidosDisponibles.size} pedidos listos para entrega"
                                    else
                                        "No hay pedidos pendientes",
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = HToGoColors.TextPrimary
                                )
                                Text(
                                    "En tu zona de cobertura",
                                    fontSize = 13.sp,
                                    color = HToGoColors.TextSecondary
                                )
                            }
                        }
                        Spacer(Modifier.height(14.dp))
                        Button(
                            onClick = onPedidosDisponibles,
                            modifier = Modifier.fillMaxWidth().height(48.dp),
                            shape = RoundedCornerShape(24.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = HToGoColors.Primary)
                        ) {
                            Icon(Icons.Filled.PlayArrow, null, tint = Color.White, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Ver pedidos disponibles", color = Color.White, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }

                // Programados de hoy: se apartan desde antes de su hora y pasan a "Pedidos apartados".
                programadosPorTomar.forEach { a ->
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
                        }
                    )
                }
                LaunchedEffect(programadosPorTomar) {
                    // Al refrescarse la agenda ya no aparece como "por tomar": termina el estado de carga.
                    if (programadosPorTomar.none { it.idPedido == apartandoId }) apartandoId = null
                }
                avisoApartar?.let {
                    Text(it, fontSize = 12.sp, color = HToGoColors.StatusCancelado, modifier = Modifier.padding(horizontal = 24.dp, vertical = 4.dp))
                }

                Spacer(Modifier.height(16.dp))
                // Ruta del día: agenda de programados + orden óptimo de todas las paradas (OR-Tools).
                Card(
                    onClick = onPlanRuta,
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = HToGoColors.PrimaryDark)
                ) {
                    Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            Modifier.size(44.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.12f)),
                            contentAlignment = Alignment.Center
                        ) { Icon(Icons.Filled.Map, null, tint = Color.White) }
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text("Mi ruta del día", fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = Color.White)
                            val proximaHora = programadosPorTomar.firstOrNull()?.fechaProgramada
                                ?.let { com.htogo.app.util.fechaCdmx(it)?.horaAmPm() }
                            Text(
                                when {
                                    programadosPorTomar.isEmpty() -> "Toma programados de hoy y entrégalos en el mejor orden"
                                    programadosPorTomar.size == 1 -> "1 programado de hoy por tomar" + (proximaHora?.let { " · a las $it" } ?: "")
                                    else -> "${programadosPorTomar.size} programados de hoy por tomar" + (proximaHora?.let { " · el próximo a las $it" } ?: "")
                                },
                                fontSize = 13.sp,
                                color = if (programadosPorTomar.isEmpty()) Color.White.copy(alpha = 0.75f) else Color.White,
                                fontWeight = if (programadosPorTomar.isEmpty()) FontWeight.Normal else FontWeight.SemiBold
                            )
                        }
                        Icon(Icons.Filled.PlayArrow, null, tint = Color.White)
                    }
                }

                Spacer(Modifier.height(24.dp))
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 20.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        "Pedidos apartados aceptados (${pedidosApartados.size})",
                        style = MaterialTheme.typography.titleMedium,
                        color = HToGoColors.TextPrimary,
                        modifier = Modifier.weight(1f)
                    )
                }
                Text(
                    "Pedidos programados o asignados que te corresponden",
                    fontSize = 12.sp,
                    color = HToGoColors.TextSecondary,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 2.dp)
                )
                Spacer(Modifier.height(8.dp))

                if (pedidosApartados.isEmpty()) {
                    Card(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 4.dp),
                        shape = RoundedCornerShape(14.dp),
                        colors = CardDefaults.cardColors(containerColor = Color.White),
                        border = BorderStroke(1.dp, HToGoColors.OutlineSoft)
                    ) {
                        Column(
                            Modifier.fillMaxWidth().padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Icon(Icons.Filled.Schedule, null, tint = HToGoColors.TextTertiary, modifier = Modifier.size(36.dp))
                            Spacer(Modifier.height(8.dp))
                            Text("No tienes pedidos apartados", fontWeight = FontWeight.SemiBold, color = HToGoColors.TextPrimary, fontSize = 15.sp)
                            Spacer(Modifier.height(4.dp))
                            Text("Cuando te asignes o apartes un pedido aparecerá aquí.", fontSize = 12.sp, color = HToGoColors.TextSecondary, textAlign = TextAlign.Center)
                        }
                    }
                } else {
                    pedidosApartados.forEach { p ->
                        val chipEstado = when (p.estado.lowercase()) {
                            "pendiente_programado", "pendiente" -> EstadoPedido.APARTADO
                            "asignado" -> EstadoPedido.ASIGNADO
                            "en_camino" -> EstadoPedido.EN_CAMINO
                            "entregado" -> EstadoPedido.ENTREGADO
                            "cancelado" -> EstadoPedido.CANCELADO
                            else -> EstadoPedido.PENDIENTE
                        }
                        val formattedFecha = fechaCdmx(p.fechaProgramada ?: p.fechaCreacion)?.textoCorto()
                            ?: p.fechaCreacion?.take(10)
                            ?: "Hoy"
                        ColaItem(
                            id = "${p.id}",
                            cliente = if (p.esProgramado) "Pedido programado" else "Entrega #${p.id}",
                            colonia = formattedFecha,
                            cant = "${p.garrafonesTotales ?: 1} garrafones",
                            monto = "$${p.totalPagar?.toInt() ?: 0}",
                            estado = chipEstado,
                            onClick = { onPedidoProgramado(p.id) }
                        )
                    }
                }
                }
            }
        }
        }
    }

    if (showDesconectarDialog) {
        AlertDialog(
            onDismissRequest = { showDesconectarDialog = false },
            title = { Text("¿Finalizar jornada y desconectarte?", fontWeight = FontWeight.Bold) },
            text = {
                Text(
                    "Pasarás a Fuera de línea (Desconectado) y los garrafones no apartados de tu vehículo se devolverán al almacén base."
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showDesconectarDialog = false
                        repartidorViewModel.devolverABase(
                            onSuccess = { mostrarAviso("Jornada finalizada. Ahora estás fuera de línea.") },
                            onError = { mostrarAviso(it) }
                        )
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = HToGoColors.Primary)
                ) {
                    Text("Desconectarme", color = Color.White)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDesconectarDialog = false }) {
                    Text("Cancelar", color = HToGoColors.TextSecondary)
                }
            },
            containerColor = Color.White,
            shape = RoundedCornerShape(16.dp)
        )
    }
}

@Composable
private fun PendienteAprobacionCard(nombreNegocio: String) {
    Card(
        Modifier.fillMaxWidth().padding(20.dp),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(Modifier.fillMaxWidth().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Box(
                Modifier.size(56.dp).clip(CircleShape).background(HToGoColors.PrimarySoft),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Filled.HourglassTop, null, tint = HToGoColors.Primary, modifier = Modifier.size(28.dp))
            }
            Spacer(Modifier.height(12.dp))
            Text(
                "Esperando aprobación",
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
                color = HToGoColors.TextPrimary
            )
            Spacer(Modifier.height(6.dp))
            Text(
                "El dueño de $nombreNegocio ya recibió tu solicitud. Cuando la apruebe te llegará una notificación y podrás iniciar tu jornada y tomar pedidos.",
                fontSize = 14.sp,
                color = HToGoColors.TextSecondary,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(10.dp))
            Text(
                "Desliza hacia abajo para revisar si ya te aprobó.",
                fontSize = 12.sp,
                color = HToGoColors.TextSecondary.copy(alpha = .8f),
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
private fun ColaItem(
    id: String, cliente: String, colonia: String, cant: String, monto: String,
    estado: EstadoPedido, onClick: () -> Unit
) {
    Card(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 4.dp),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        "#$id", fontSize = 13.sp, fontWeight = FontWeight.SemiBold,
                        color = HToGoColors.TextPrimary
                    )
                    Spacer(Modifier.width(8.dp)); EstadoPedidoChip(estado)
                }
                Text("$cliente · $colonia", fontSize = 12.sp, color = HToGoColors.TextSecondary)
                Text(cant, fontSize = 12.sp, color = HToGoColors.TextSecondary)
            }
            Text(monto, fontSize = 16.sp, fontWeight = FontWeight.Bold, color = HToGoColors.PrimaryDark)
        }
    }
}

/** Programado de hoy que nadie ha tomado: se aparta con un toque y queda en "Pedidos apartados". */
@Composable
private fun ProgramadoPorApartar(
    pedido: com.htogo.app.data.dto.AgendaPedidoDto,
    apartando: Boolean,
    onApartar: () -> Unit
) {
    val ambar = Color(0xFFB45309)
    val hora = fechaCdmx(pedido.fechaProgramada)?.horaAmPm()
    val monto = pedido.totalEstimado?.let { " · $" + it.toInt() } ?: ""
    Card(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 4.dp),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        border = BorderStroke(1.dp, ambar.copy(alpha = 0.35f)),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("#" + pedido.idPedido, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = HToGoColors.TextPrimary)
                    Spacer(Modifier.width(8.dp))
                    Box(
                        Modifier.clip(RoundedCornerShape(99.dp)).background(ambar.copy(alpha = 0.12f))
                            .padding(horizontal = 10.dp, vertical = 4.dp)
                    ) {
                        Text(
                            "Programado" + (hora?.let { " · " + it } ?: ""),
                            color = ambar, fontSize = 12.sp, fontWeight = FontWeight.SemiBold
                        )
                    }
                }
                Text(
                    pedido.colonia ?: pedido.direccion ?: "Benito Juárez",
                    fontSize = 12.sp, color = HToGoColors.TextSecondary, maxLines = 1
                )
                Text(
                    pedido.garrafonesTotales.toString() + " garrafones" + monto,
                    fontSize = 12.sp, color = HToGoColors.TextSecondary
                )
            }
            Button(
                onClick = onApartar,
                enabled = apartando.not(),
                shape = RoundedCornerShape(20.dp),
                colors = ButtonDefaults.buttonColors(containerColor = ambar),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp)
            ) {
                if (apartando) {
                    CircularProgressIndicator(Modifier.size(16.dp), color = Color.White, strokeWidth = 2.dp)
                } else {
                    Text("Apartar", color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                }
            }
        }
    }
}

private class Metrica(val etiqueta: String, val valor: String, val onClick: (() -> Unit)?, val icono: ImageVector)

/** Resumen compacto de la jornada: una sola tarjeta con las cifras del día en fila. */
@Composable
private fun ResumenJornada(metricas: List<Metrica>) {
    Card(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min).padding(vertical = 12.dp)) {
            metricas.forEachIndexed { i, m ->
                if (i > 0) {
                    Box(Modifier.width(1.dp).fillMaxHeight().background(HToGoColors.OutlineSoft))
                }
                Column(
                    Modifier
                        .weight(1f)
                        .then(if (m.onClick != null) Modifier.clickable(onClick = m.onClick) else Modifier)
                        .padding(vertical = 4.dp, horizontal = 4.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Icon(m.icono, null, tint = HToGoColors.Primary, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.height(4.dp))
                    Text(m.valor, fontSize = 20.sp, fontWeight = FontWeight.Bold, color = HToGoColors.TextPrimary)
                    Text(
                        m.etiqueta, fontSize = 11.sp, lineHeight = 13.sp, color = HToGoColors.TextSecondary,
                        textAlign = TextAlign.Center, maxLines = 2
                    )
                }
            }
        }
    }
}
