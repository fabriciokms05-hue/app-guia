package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.LocalGasStation
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.ApprovalStatus
import com.example.data.model.OrderStatus
import com.example.data.model.ServiceOrder
import com.example.data.model.UiState
import com.example.data.model.UserProfile
import com.example.data.model.Vehicle
import com.example.ui.components.ApprovalBadge
import com.example.ui.components.DtcChipRow
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.ErrorView
import com.example.ui.components.LoadingView
import com.example.ui.components.OrderProgressStepper
import com.example.ui.components.OrderStatusBadge
import com.example.util.PdfReportGenerator
import com.example.util.formatBrlCents
import com.example.util.formatKm
import com.example.util.formatTimestampPtBr
import com.example.util.generateOrderCode
import com.example.util.parseBrlInputToCents
import java.util.Locale

@Composable
fun ServiceOrdersScreen(
    isWorkshopMode: Boolean,
    ordersState: UiState<List<ServiceOrder>>,
    vehiclesState: UiState<List<Vehicle>>,
    customersState: UiState<List<UserProfile>>,
    selectedOrderFromOutside: ServiceOrder?,
    onClearExternalOrder: () -> Unit,
    prefillVehicleForNewOrder: Vehicle?,
    prefillComplaintForNewOrder: String,
    externalTriggerNewOrder: Boolean,
    onConsumeExternalTrigger: () -> Unit,
    onCreateOrder: (
        orderNumber: String,
        vehicle: Vehicle,
        customerPhone: String,
        complaint: String,
        dtcCodes: List<String>,
        batteryVoltage: String,
        fuelPressure: String,
        technicalFindings: String,
        recommendedServices: String,
        estimatedTotalCents: Long,
        status: OrderStatus,
        technicianName: String
    ) -> Unit,
    onUpdateOrder: (
        orderId: String,
        status: OrderStatus,
        mileageKm: Long,
        complaint: String,
        dtcCodes: List<String>,
        batteryVoltage: String,
        fuelPressure: String,
        technicalFindings: String,
        recommendedServices: String,
        estimatedTotalCents: Long,
        customerApproval: ApprovalStatus,
        technicianName: String
    ) -> Unit,
    onRespondToEstimate: (String, Boolean) -> Unit,
    onFeedback: (String) -> Unit
) {
    val context = LocalContext.current
    var searchQuery by remember { mutableStateOf("") }
    var selectedStatusFilter by remember { mutableStateOf<OrderStatus?>(null) }
    var activeDetailOrder by remember { mutableStateOf<ServiceOrder?>(null) }
    var editingOrder by remember { mutableStateOf<ServiceOrder?>(null) }
    var showCreateDialog by remember { mutableStateOf(false) }

    if (selectedOrderFromOutside != null) {
        activeDetailOrder = selectedOrderFromOutside
        onClearExternalOrder()
    }
    if (externalTriggerNewOrder) {
        editingOrder = null
        showCreateDialog = true
        onConsumeExternalTrigger()
    }

    val vehicles = (vehiclesState as? UiState.Success)?.data.orEmpty()
    val customers = (customersState as? UiState.Success)?.data.orEmpty()

    // Keep detail dialog synced with real-time snapshot updates
    val liveDetailOrder = activeDetailOrder?.let { selected ->
        (ordersState as? UiState.Success)?.data?.firstOrNull { it.id == selected.id } ?: selected
    }

    Scaffold(
        floatingActionButton = {
            if (isWorkshopMode) {
                FloatingActionButton(
                    onClick = {
                        editingOrder = null
                        showCreateDialog = true
                    },
                    modifier = Modifier.testTag("add_service_order_fab")
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = "Nova Ordem de Serviço")
                }
            }
        }
    ) { innerPadding ->
        when (ordersState) {
            is UiState.Loading -> LoadingView("Carregando ordens de serviço...")
            is UiState.Error -> ErrorView(ordersState.message)
            is UiState.Success -> {
                val filtered = remember(ordersState.data, searchQuery, selectedStatusFilter) {
                    val q = searchQuery.trim().lowercase()
                    ordersState.data.filter { order ->
                        val matchesStatus = selectedStatusFilter == null || order.parsedStatus == selectedStatusFilter
                        val matchesQuery = q.isEmpty() ||
                            order.orderNumber.lowercase().contains(q) ||
                            order.vehicleLabel.lowercase().contains(q) ||
                            order.customerName.lowercase().contains(q) ||
                            order.dtcCodes.any { it.lowercase().contains(q) }
                        matchesStatus && matchesQuery
                    }
                }

                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    item {
                        OutlinedTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            placeholder = { Text("Buscar por OS, placa, cliente ou código DTC...") },
                            leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("orders_search_input")
                        )
                    }

                    item {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            item {
                                FilterChip(
                                    selected = selectedStatusFilter == null,
                                    onClick = { selectedStatusFilter = null },
                                    label = { Text("Todas (${ordersState.data.size})") }
                                )
                            }
                            items(OrderStatus.entries) { status ->
                                FilterChip(
                                    selected = selectedStatusFilter == status,
                                    onClick = {
                                        selectedStatusFilter = if (selectedStatusFilter == status) null else status
                                    },
                                    label = { Text(status.labelPt) }
                                )
                            }
                        }
                    }

                    if (filtered.isEmpty()) {
                        item {
                            EmptyStateCard(
                                icon = Icons.Rounded.Build,
                                title = "Nenhuma ordem de serviço encontrada",
                                subtitle = if (isWorkshopMode) {
                                    "Crie uma nova OS selecionando um veículo cadastrado para registrar o diagnóstico."
                                } else {
                                    "Quando a oficina abrir uma ordem de serviço para seu veículo, ela aparecerá aqui."
                                },
                                actionLabel = if (isWorkshopMode && vehicles.isNotEmpty()) "Abrir OS" else null,
                                onAction = if (isWorkshopMode && vehicles.isNotEmpty()) {
                                    {
                                        editingOrder = null
                                        showCreateDialog = true
                                    }
                                } else null
                            )
                        }
                    } else {
                        items(filtered, key = { it.id }) { order ->
                            ServiceOrderCard(
                                order = order,
                                showCustomerName = isWorkshopMode,
                                onClick = { activeDetailOrder = order }
                            )
                        }
                    }
                }
            }
        }
    }

    if (liveDetailOrder != null) {
        BackHandler { activeDetailOrder = null }
        ServiceOrderDetailDialog(
            order = liveDetailOrder,
            isWorkshopMode = isWorkshopMode,
            onDismiss = { activeDetailOrder = null },
            onEdit = {
                editingOrder = liveDetailOrder
                activeDetailOrder = null
                showCreateDialog = true
            },
            onApproveEstimate = { approve ->
                onRespondToEstimate(liveDetailOrder.id, approve)
            },
            onExportPdf = {
                PdfReportGenerator.generateAndShareServiceOrderPdf(context, liveDetailOrder)
                    .onFailure { err ->
                        onFeedback(err.message ?: "Não foi possível gerar o PDF.")
                    }
            }
        )
    }

    if (showCreateDialog) {
        ServiceOrderFormDialog(
            vehicles = vehicles,
            customers = customers,
            existing = editingOrder,
            prefillVehicle = prefillVehicleForNewOrder,
            prefillComplaint = prefillComplaintForNewOrder,
            onDismiss = { showCreateDialog = false },
            onCreate = { orderNumber, vehicle, phone, complaint, dtcs, battery, fuel, findings, services, cents, status, tech ->
                onCreateOrder(
                    orderNumber, vehicle, phone, complaint, dtcs, battery, fuel, findings, services, cents, status, tech
                )
                showCreateDialog = false
            },
            onUpdate = { orderId, status, mileage, complaint, dtcs, battery, fuel, findings, services, cents, approval, tech ->
                onUpdateOrder(
                    orderId, status, mileage, complaint, dtcs, battery, fuel, findings, services, cents, approval, tech
                )
                showCreateDialog = false
            }
        )
    }
}

@Composable
private fun ServiceOrderCard(
    order: ServiceOrder,
    showCustomerName: Boolean,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        tonalElevation = 2.dp,
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.25f), RoundedCornerShape(18.dp))
            .clickable(onClick = onClick)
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

            if (showCustomerName) {
                Text(
                    text = "Cliente: ${order.customerName} • ${formatKm(order.mileageKm)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Text(
                text = order.complaint,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )

            DtcChipRow(order.dtcCodes)

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                ApprovalBadge(order.parsedApproval)
                Text(
                    text = formatBrlCents(order.estimatedTotalCents),
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        }
    }
}

@Composable
private fun ServiceOrderDetailDialog(
    order: ServiceOrder,
    isWorkshopMode: Boolean,
    onDismiss: () -> Unit,
    onEdit: () -> Unit,
    onApproveEstimate: (Boolean) -> Unit,
    onExportPdf: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "${order.orderNumber} • Laudo Técnico",
                    style = MaterialTheme.typography.titleLarge
                )
                Text(
                    text = order.vehicleLabel,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OrderProgressStepper(order.parsedStatus)

                HorizontalDivider()

                DetailField("Cliente", "${order.customerName} ${if (order.customerPhone.isNotBlank()) "(${order.customerPhone})" else ""}")
                DetailField("Hodômetro / Atualização", "${formatKm(order.mileageKm)} • ${formatTimestampPtBr(order.updatedAt ?: order.createdAt)}")

                // Telemetry Mini Row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        modifier = Modifier.weight(1f)
                    ) {
                        Column(Modifier.padding(10.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                Icon(Icons.Rounded.BatteryChargingFull, null, Modifier.size(16.dp), tint = MaterialTheme.colorScheme.primary)
                                Text("Bateria", style = MaterialTheme.typography.labelSmall)
                            }
                            Text(
                                text = order.batteryVoltage.ifBlank { "—" },
                                style = MaterialTheme.typography.titleSmall
                            )
                        }
                    }
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        modifier = Modifier.weight(1f)
                    ) {
                        Column(Modifier.padding(10.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                Icon(Icons.Rounded.LocalGasStation, null, Modifier.size(16.dp), tint = MaterialTheme.colorScheme.secondary)
                                Text("Combustível", style = MaterialTheme.typography.labelSmall)
                            }
                            Text(
                                text = order.fuelPressure.ifBlank { "—" },
                                style = MaterialTheme.typography.titleSmall
                            )
                        }
                    }
                }

                if (order.dtcCodes.isNotEmpty()) {
                    Text("Códigos DTC (OBD-II)", style = MaterialTheme.typography.labelLarge)
                    DtcChipRow(order.dtcCodes)
                }

                DetailField("Queixa Relatada", order.complaint)
                if (order.technicalFindings.isNotBlank()) {
                    DetailField("Achados Técnicos", order.technicalFindings)
                }
                if (order.recommendedServices.isNotBlank()) {
                    DetailField("Serviços Recomendados", order.recommendedServices)
                }

                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text("Orçamento Estimado", style = MaterialTheme.typography.labelSmall)
                            Text(
                                text = formatBrlCents(order.estimatedTotalCents),
                                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
                            )
                        }
                        ApprovalBadge(order.parsedApproval)
                    }
                }

                if (!isWorkshopMode && order.parsedStatus == OrderStatus.ORCAMENTO && order.parsedApproval == ApprovalStatus.PENDENTE) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = { onApproveEstimate(true) },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("approve_quote_button")
                        ) {
                            Icon(Icons.Rounded.CheckCircle, null, Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Aprovar")
                        }
                        OutlinedButton(
                            onClick = { onApproveEstimate(false) },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Rounded.Close, null, Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Recusar")
                        }
                    }
                }

                FilledTonalButton(
                    onClick = onExportPdf,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("export_pdf_button")
                ) {
                    Icon(Icons.Rounded.PictureAsPdf, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Gerar e Compartilhar Laudo PDF")
                }
            }
        },
        confirmButton = {
            if (isWorkshopMode) {
                Button(onClick = onEdit, modifier = Modifier.testTag("edit_os_button")) {
                    Icon(Icons.Rounded.Edit, null, Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Atualizar OS")
                }
            } else {
                Button(onClick = onDismiss) {
                    Text("Fechar")
                }
            }
        },
        dismissButton = {
            if (isWorkshopMode) {
                TextButton(onClick = onDismiss) {
                    Text("Fechar")
                }
            }
        }
    )
}

@Composable
private fun DetailField(label: String, value: String) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.primary
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ServiceOrderFormDialog(
    vehicles: List<Vehicle>,
    customers: List<UserProfile>,
    existing: ServiceOrder?,
    prefillVehicle: Vehicle?,
    prefillComplaint: String,
    onDismiss: () -> Unit,
    onCreate: (
        orderNumber: String,
        vehicle: Vehicle,
        customerPhone: String,
        complaint: String,
        dtcCodes: List<String>,
        batteryVoltage: String,
        fuelPressure: String,
        technicalFindings: String,
        recommendedServices: String,
        estimatedTotalCents: Long,
        status: OrderStatus,
        technicianName: String
    ) -> Unit,
    onUpdate: (
        orderId: String,
        status: OrderStatus,
        mileageKm: Long,
        complaint: String,
        dtcCodes: List<String>,
        batteryVoltage: String,
        fuelPressure: String,
        technicalFindings: String,
        recommendedServices: String,
        estimatedTotalCents: Long,
        customerApproval: ApprovalStatus,
        technicianName: String
    ) -> Unit
) {
    var selectedVehicle by remember {
        mutableStateOf(prefillVehicle ?: vehicles.firstOrNull())
    }
    var vehicleExpanded by remember { mutableStateOf(false) }

    var orderNumber by remember { mutableStateOf(existing?.orderNumber ?: generateOrderCode()) }
    var status by remember { mutableStateOf(existing?.parsedStatus ?: OrderStatus.DIAGNOSTICO) }
    var approval by remember { mutableStateOf(existing?.parsedApproval ?: ApprovalStatus.PENDENTE) }
    var mileageText by remember {
        mutableStateOf((existing?.mileageKm ?: selectedVehicle?.mileageKm ?: 0L).toString())
    }
    var complaint by remember { mutableStateOf(existing?.complaint ?: prefillComplaint) }
    var dtcText by remember { mutableStateOf(existing?.dtcCodes?.joinToString(", ") ?: "") }
    var batteryVoltage by remember { mutableStateOf(existing?.batteryVoltage ?: "") }
    var fuelPressure by remember { mutableStateOf(existing?.fuelPressure ?: "") }
    var technicalFindings by remember { mutableStateOf(existing?.technicalFindings ?: "") }
    var recommendedServices by remember { mutableStateOf(existing?.recommendedServices ?: "") }
    var estimateText by remember {
        mutableStateOf(
            if (existing != null && existing.estimatedTotalCents > 0) {
                String.format(Locale("pt", "BR"), "%.2f", existing.estimatedTotalCents / 100.0)
            } else ""
        )
    }
    var technicianName by remember { mutableStateOf(existing?.technicianName ?: "Equipe FS Diagnóstico") }
    var validationError by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(if (existing == null) "Nova Ordem de Serviço" else "Atualizar ${existing.orderNumber}")
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (existing == null) {
                    if (vehicles.isEmpty()) {
                        Text(
                            text = "Cadastre primeiro um veículo na aba Veículos para abrir uma OS.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.error
                        )
                    } else {
                        ExposedDropdownMenuBox(
                            expanded = vehicleExpanded,
                            onExpandedChange = { vehicleExpanded = !vehicleExpanded }
                        ) {
                            OutlinedTextField(
                                value = selectedVehicle?.displayLabel ?: "Selecione o veículo",
                                onValueChange = {},
                                readOnly = true,
                                label = { Text("Veículo *") },
                                trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(vehicleExpanded) },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .menuAnchor()
                            )
                            ExposedDropdownMenu(
                                expanded = vehicleExpanded,
                                onDismissRequest = { vehicleExpanded = false }
                            ) {
                                vehicles.forEach { vehicle ->
                                    DropdownMenuItem(
                                        text = { Text("${vehicle.displayLabel} (${vehicle.ownerName})") },
                                        onClick = {
                                            selectedVehicle = vehicle
                                            mileageText = vehicle.mileageKm.toString()
                                            vehicleExpanded = false
                                        }
                                    )
                                }
                            }
                        }
                    }

                    OutlinedTextField(
                        value = orderNumber,
                        onValueChange = { orderNumber = it.uppercase().take(30) },
                        label = { Text("Código da OS *") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                Text("Status do Atendimento", style = MaterialTheme.typography.labelLarge)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    OrderStatus.entries.forEach { st ->
                        FilterChip(
                            selected = status == st,
                            onClick = { status = st },
                            label = { Text(st.labelPt) }
                        )
                    }
                }

                if (existing != null) {
                    OutlinedTextField(
                        value = mileageText,
                        onValueChange = { mileageText = it.filter(Char::isDigit).take(7) },
                        label = { Text("Hodômetro (km)") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                OutlinedTextField(
                    value = complaint,
                    onValueChange = { complaint = it.take(1000) },
                    label = { Text("Queixa / Sintoma Relatado *") },
                    minLines = 2,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("os_complaint_input")
                )

                OutlinedTextField(
                    value = dtcText,
                    onValueChange = { dtcText = it.uppercase() },
                    label = { Text("Códigos DTC OBD-II (separados por vírgula)") },
                    placeholder = { Text("P0300, P0171, U0100") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters),
                    modifier = Modifier.fillMaxWidth()
                )

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = batteryVoltage,
                        onValueChange = { batteryVoltage = it.take(30) },
                        label = { Text("Tensão Bateria") },
                        placeholder = { Text("12.6 V") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = fuelPressure,
                        onValueChange = { fuelPressure = it.take(30) },
                        label = { Text("Pressão Comb.") },
                        placeholder = { Text("3.8 bar") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }

                OutlinedTextField(
                    value = technicalFindings,
                    onValueChange = { technicalFindings = it.take(3000) },
                    label = { Text("Achados do Diagnóstico / Osciloscópio") },
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = recommendedServices,
                    onValueChange = { recommendedServices = it.take(2000) },
                    label = { Text("Serviços e Peças Recomendadas") },
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = estimateText,
                        onValueChange = { estimateText = it },
                        label = { Text("Valor Estimado (R$)") },
                        placeholder = { Text("450,00") },
                        supportingText = {
                            Text("Para o cliente aprovar, selecione status 'Orçamento Enviado'.")
                        },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = technicianName,
                        onValueChange = { technicianName = it.take(80) },
                        label = { Text("Técnico") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }

                if (existing != null) {
                    Text("Aprovação do Orçamento", style = MaterialTheme.typography.labelLarge)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        ApprovalStatus.entries.forEach { ap ->
                            FilterChip(
                                selected = approval == ap,
                                onClick = { approval = ap },
                                label = { Text(ap.labelPt) }
                            )
                        }
                    }
                }

                if (validationError != null) {
                    Text(
                        text = validationError!!,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val dtcList = dtcText.split(",")
                        .map { it.trim().uppercase() }
                        .filter { it.isNotBlank() }
                        .take(20)
                    val cents = parseBrlInputToCents(estimateText)

                    if (existing == null) {
                        val v = selectedVehicle
                        when {
                            v == null -> validationError = "Selecione um veículo válido."
                            orderNumber.trim().length < 3 -> validationError = "Informe um código de OS válido."
                            complaint.trim().isEmpty() -> validationError = "Descreva a queixa ou sintoma."
                            else -> {
                                val customerPhone = customers.firstOrNull { it.userId == v.ownerUid }?.phone.orEmpty()
                                onCreate(
                                    orderNumber.trim(),
                                    v,
                                    customerPhone,
                                    complaint.trim(),
                                    dtcList,
                                    batteryVoltage.trim(),
                                    fuelPressure.trim(),
                                    technicalFindings.trim(),
                                    recommendedServices.trim(),
                                    cents,
                                    status,
                                    technicianName.trim()
                                )
                            }
                        }
                    } else {
                        if (complaint.trim().isEmpty()) {
                            validationError = "A queixa não pode ficar vazia."
                        } else {
                            onUpdate(
                                existing.id,
                                status,
                                mileageText.toLongOrNull() ?: existing.mileageKm,
                                complaint.trim(),
                                dtcList,
                                batteryVoltage.trim(),
                                fuelPressure.trim(),
                                technicalFindings.trim(),
                                recommendedServices.trim(),
                                cents,
                                approval,
                                technicianName.trim()
                            )
                        }
                    }
                },
                enabled = existing != null || vehicles.isNotEmpty(),
                modifier = Modifier.testTag("save_os_button")
            ) {
                Text(if (existing == null) "Criar OS" else "Salvar OS")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancelar")
            }
        }
    )
}
