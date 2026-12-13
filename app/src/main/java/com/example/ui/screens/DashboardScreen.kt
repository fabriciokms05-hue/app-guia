package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.Engineering
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.PendingActions
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.Appointment
import com.example.data.model.AppointmentStatus
import com.example.data.model.ApprovalStatus
import com.example.data.model.OrderStatus
import com.example.data.model.ServiceOrder
import com.example.data.model.UiState
import com.example.data.model.UserProfile
import com.example.data.model.Vehicle
import com.example.ui.components.AppointmentStatusBadge
import com.example.ui.components.DiagnosticMetricCard
import com.example.ui.components.DtcChipRow
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.ErrorView
import com.example.ui.components.LoadingView
import com.example.ui.components.OrderProgressStepper
import com.example.ui.components.OrderStatusBadge
import com.example.util.formatBrlCents
import com.example.util.formatTimestampPtBr

@Composable
fun DashboardScreen(
    isWorkshopMode: Boolean,
    profile: UserProfile?,
    vehiclesState: UiState<List<Vehicle>>,
    ordersState: UiState<List<ServiceOrder>>,
    appointmentsState: UiState<List<Appointment>>,
    onOpenOrderDetail: (ServiceOrder) -> Unit,
    onCreateNewOrder: () -> Unit,
    onCreateNewVehicle: () -> Unit,
    onCreateNewAppointment: () -> Unit,
    onNavigateToOrders: () -> Unit,
    onNavigateToAppointments: () -> Unit,
    onApproveQuote: (String, Boolean) -> Unit
) {
    if (ordersState is UiState.Loading || vehiclesState is UiState.Loading || appointmentsState is UiState.Loading) {
        LoadingView()
        return
    }
    if (ordersState is UiState.Error) {
        ErrorView(ordersState.message)
        return
    }
    if (vehiclesState is UiState.Error) {
        ErrorView(vehiclesState.message)
        return
    }
    if (appointmentsState is UiState.Error) {
        ErrorView(appointmentsState.message)
        return
    }

    val vehicles = (vehiclesState as UiState.Success).data
    val orders = (ordersState as UiState.Success).data
    val appointments = (appointmentsState as UiState.Success).data

    val activeOrders = orders.filter { it.parsedStatus != OrderStatus.ENTREGUE }
    val pendingQuotes = orders.filter {
        it.parsedStatus == OrderStatus.ORCAMENTO && it.parsedApproval == ApprovalStatus.PENDENTE
    }
    val pendingAppointments = appointments.filter {
        it.parsedStatus == AppointmentStatus.SOLICITADO || it.parsedStatus == AppointmentStatus.CONFIRMADO
    }
    val newRequestsCount = appointments.count { it.parsedStatus == AppointmentStatus.SOLICITADO }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Hero Workshop / Customer Header
        item {
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.25f), RoundedCornerShape(24.dp))
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.linearGradient(
                                listOf(
                                    MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                                    MaterialTheme.colorScheme.surfaceContainer
                                )
                            )
                        )
                        .padding(20.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (isWorkshopMode) "PAINEL DA OFICINA" else "ÁREA DO CLIENTE",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Text(
                                    text = "Olá, ${profile?.displayName?.substringBefore(" ") ?: "Bem-vindo"}",
                                    style = MaterialTheme.typography.headlineMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .size(46.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(MaterialTheme.colorScheme.primary),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = if (isWorkshopMode) Icons.Rounded.Engineering else Icons.Rounded.DirectionsCar,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onPrimary,
                                    modifier = Modifier.size(26.dp)
                                )
                            }
                        }

                        Text(
                            text = if (isWorkshopMode) {
                                "Controle de bancada, diagnósticos OBD-II, laudos e agendamentos em tempo real."
                            } else {
                                "Acompanhe seus veículos, diagnósticos técnicos, orçamentos e visitas agendadas."
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        Row(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            if (isWorkshopMode) {
                                Button(
                                    onClick = onCreateNewOrder,
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("dashboard_new_os_button")
                                ) {
                                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Nova OS", maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                                FilledTonalButton(
                                    onClick = onCreateNewVehicle,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(Icons.Rounded.DirectionsCar, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Veículo", maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                            } else {
                                Button(
                                    onClick = onCreateNewAppointment,
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("dashboard_new_appointment_button")
                                ) {
                                    Icon(Icons.Rounded.CalendarMonth, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Agendar", maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                                FilledTonalButton(
                                    onClick = onCreateNewVehicle,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Novo Veículo", maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                            }
                        }
                    }
                }
            }
        }

        // New Appointment Alert Banner for Workshop
        if (isWorkshopMode && newRequestsCount > 0) {
            item {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(
                            1.dp,
                            MaterialTheme.colorScheme.secondary.copy(alpha = 0.55f),
                            RoundedCornerShape(18.dp)
                        )
                        .clickable { onNavigateToAppointments() }
                        .testTag("workshop_new_appointments_banner")
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(42.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(MaterialTheme.colorScheme.secondary),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.NotificationsActive,
                                contentDescription = "Novos agendamentos",
                                tint = MaterialTheme.colorScheme.onSecondary
                            )
                        }
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                text = if (newRequestsCount == 1) {
                                    "1 novo agendamento solicitado"
                                } else {
                                    "$newRequestsCount novos agendamentos solicitados"
                                },
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Toque para confirmar horário ou abrir OS.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        FilledTonalButton(onClick = onNavigateToAppointments) {
                            Text("Ver Agenda")
                        }
                    }
                }
            }
        }

        // Metrics Grid
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                DiagnosticMetricCard(
                    title = if (isWorkshopMode) "OS Ativas" else "Meus Serviços",
                    value = activeOrders.size.toString(),
                    icon = Icons.Rounded.Build,
                    accentColor = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.weight(1f)
                )
                DiagnosticMetricCard(
                    title = "Orçamentos",
                    value = pendingQuotes.size.toString(),
                    icon = Icons.Rounded.PendingActions,
                    accentColor = MaterialTheme.colorScheme.secondary,
                    modifier = Modifier.weight(1f)
                )
            }
        }
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                DiagnosticMetricCard(
                    title = if (isWorkshopMode) "Veículos Frota" else "Meus Veículos",
                    value = vehicles.size.toString(),
                    icon = Icons.Rounded.DirectionsCar,
                    accentColor = MaterialTheme.colorScheme.tertiary,
                    modifier = Modifier.weight(1f)
                )
                DiagnosticMetricCard(
                    title = "Agendamentos",
                    value = pendingAppointments.size.toString(),
                    icon = Icons.Rounded.CalendarMonth,
                    accentColor = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // Customer Pending Quote Approval Banner
        if (!isWorkshopMode && pendingQuotes.isNotEmpty()) {
            item {
                Text(
                    text = "Aprovação de Orçamento Pendente",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onBackground
                )
            }
            items(pendingQuotes, key = { "quote_${it.id}" }) { order ->
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.5f), RoundedCornerShape(18.dp))
                        .clickable { onOpenOrderDetail(order) }
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "${order.orderNumber} • ${order.vehicleLabel}",
                                style = MaterialTheme.typography.titleMedium,
                                modifier = Modifier.weight(1f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = formatBrlCents(order.estimatedTotalCents),
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.secondary
                            )
                        }
                        if (order.recommendedServices.isNotBlank()) {
                            Text(
                                text = order.recommendedServices,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Button(
                                onClick = { onApproveQuote(order.id, true) },
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Rounded.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Aprovar")
                            }
                            OutlinedButton(
                                onClick = { onApproveQuote(order.id, false) },
                                modifier = Modifier.weight(1f)
                            ) {
                                Text("Recusar")
                            }
                        }
                    }
                }
            }
        }

        // Active / Latest Service Orders
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (isWorkshopMode) "Ordens de Serviço Recentes" else "Acompanhamento de Diagnóstico",
                    style = MaterialTheme.typography.titleLarge
                )
                if (orders.isNotEmpty()) {
                    FilledTonalButton(onClick = onNavigateToOrders) {
                        Text("Ver todas")
                    }
                }
            }
        }

        if (activeOrders.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Rounded.Speed,
                    title = if (isWorkshopMode) "Nenhuma OS em andamento" else "Nenhum diagnóstico em aberto",
                    subtitle = if (isWorkshopMode) {
                        "Cadastre um veículo e abra a primeira ordem de serviço para iniciar o atendimento."
                    } else {
                        "Cadastre seu veículo e solicite um agendamento para avaliação na FS Diagnóstico."
                    },
                    actionLabel = if (isWorkshopMode) "Abrir OS" else "Solicitar Agendamento",
                    onAction = if (isWorkshopMode) onCreateNewOrder else onCreateNewAppointment
                )
            }
        } else {
            items(activeOrders.take(4), key = { it.id }) { order ->
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    tonalElevation = 2.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.25f), RoundedCornerShape(18.dp))
                        .clickable { onOpenOrderDetail(order) }
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = order.orderNumber,
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.primary
                            )
                            OrderStatusBadge(order.parsedStatus)
                        }
                        Text(
                            text = order.vehicleLabel,
                            style = MaterialTheme.typography.titleMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (isWorkshopMode) {
                            Text(
                                text = "Cliente: ${order.customerName}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        OrderProgressStepper(order.parsedStatus)
                        DtcChipRow(order.dtcCodes.take(4))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = formatTimestampPtBr(order.updatedAt ?: order.createdAt),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = formatBrlCents(order.estimatedTotalCents),
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }
        }

        // Upcoming Appointments Summary
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Próximos Agendamentos",
                    style = MaterialTheme.typography.titleLarge
                )
                if (appointments.isNotEmpty()) {
                    FilledTonalButton(onClick = onNavigateToAppointments) {
                        Text("Abrir agenda")
                    }
                }
            }
        }

        if (pendingAppointments.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Rounded.CalendarMonth,
                    title = "Agenda livre",
                    subtitle = "Nenhum agendamento pendente ou confirmado no momento."
                )
            }
        } else {
            items(pendingAppointments.take(3), key = { it.id }) { apt ->
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.25f), RoundedCornerShape(16.dp))
                        .clickable { onNavigateToAppointments() }
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = "${apt.preferredDate} às ${apt.preferredTime}",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = apt.vehicleLabel,
                                style = MaterialTheme.typography.titleSmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${apt.serviceType} • ${apt.customerName}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        AppointmentStatusBadge(apt.parsedStatus)
                    }
                }
            }
        }
    }
}
