package com.example.ui.screens

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.Appointment
import com.example.data.model.AppointmentStatus
import com.example.data.model.UiState
import com.example.data.model.UserProfile
import com.example.data.model.Vehicle
import com.example.ui.components.AppointmentStatusBadge
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.ErrorView
import com.example.ui.components.LoadingView

private val SERVICE_CATEGORIES = listOf(
    "Diagnóstico Eletrônico OBD-II",
    "Osciloscópio Avançado",
    "Injeção Eletrônica",
    "Sistema Elétrico / Bateria",
    "Revisão Preventiva"
)

private val TIME_SLOTS = listOf("08:30", "10:00", "13:30", "15:00", "16:30")

@Composable
fun AppointmentsScreen(
    isWorkshopMode: Boolean,
    profile: UserProfile?,
    appointmentsState: UiState<List<Appointment>>,
    vehiclesState: UiState<List<Vehicle>>,
    externalTriggerNew: Boolean,
    onConsumeExternalTrigger: () -> Unit,
    onCreateAppointment: (
        vehicle: Vehicle,
        customerPhone: String,
        preferredDate: String,
        preferredTime: String,
        serviceType: String,
        notes: String
    ) -> Unit,
    onUpdateAppointmentAsAdmin: (String, AppointmentStatus, String) -> Unit,
    onCancelAppointmentAsCustomer: (String) -> Unit,
    onConvertAppointmentToOrder: (Vehicle, String) -> Unit,
    onNavigateToVehicles: () -> Unit
) {
    var showCreateDialog by remember { mutableStateOf(false) }
    var managingAppointment by remember { mutableStateOf<Appointment?>(null) }

    if (externalTriggerNew) {
        showCreateDialog = true
        onConsumeExternalTrigger()
    }

    val vehicles = (vehiclesState as? UiState.Success)?.data.orEmpty()

    Scaffold(
        floatingActionButton = {
            if (!isWorkshopMode || vehicles.isNotEmpty()) {
                FloatingActionButton(
                    onClick = { showCreateDialog = true },
                    modifier = Modifier.testTag("add_appointment_fab")
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = "Novo Agendamento")
                }
            }
        }
    ) { innerPadding ->
        when (appointmentsState) {
            is UiState.Loading -> LoadingView("Carregando agendamentos...")
            is UiState.Error -> ErrorView(appointmentsState.message)
            is UiState.Success -> {
                val list = appointmentsState.data
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    if (list.isEmpty()) {
                        item {
                            EmptyStateCard(
                                icon = Icons.Rounded.CalendarMonth,
                                title = "Nenhum agendamento registrado",
                                subtitle = if (vehicles.isEmpty()) {
                                    "Cadastre primeiro um veículo na aba Veículos para solicitar um diagnóstico."
                                } else {
                                    "Solicite um horário para diagnóstico eletrônico ou revisão na FS Diagnóstico."
                                },
                                actionLabel = if (vehicles.isEmpty()) "Cadastrar Veículo" else "Novo Agendamento",
                                onAction = {
                                    if (vehicles.isEmpty()) onNavigateToVehicles()
                                    else showCreateDialog = true
                                }
                            )
                        }
                    } else {
                        items(list, key = { it.id }) { apt ->
                            AppointmentCard(
                                appointment = apt,
                                isWorkshopMode = isWorkshopMode,
                                onManageAsAdmin = { managingAppointment = apt },
                                onCancelAsCustomer = { onCancelAppointmentAsCustomer(apt.id) },
                                onConvertToOrder = {
                                    val matchedVehicle = vehicles.firstOrNull { it.id == apt.vehicleId }
                                    if (matchedVehicle != null) {
                                        onConvertAppointmentToOrder(
                                            matchedVehicle,
                                            apt.notes.ifBlank { apt.serviceType }
                                        )
                                    }
                                }
                            )
                        }
                    }
                }
            }
        }
    }

    if (showCreateDialog) {
        NewAppointmentDialog(
            vehicles = vehicles,
            defaultPhone = profile?.phone.orEmpty(),
            onDismiss = { showCreateDialog = false },
            onGoToVehicles = {
                showCreateDialog = false
                onNavigateToVehicles()
            },
            onSubmit = { vehicle, phone, date, time, serviceType, notes ->
                onCreateAppointment(vehicle, phone, date, time, serviceType, notes)
                showCreateDialog = false
            }
        )
    }

    if (managingAppointment != null) {
        AdminAppointmentDialog(
            appointment = managingAppointment!!,
            onDismiss = { managingAppointment = null },
            onSave = { status, workshopNotes ->
                onUpdateAppointmentAsAdmin(managingAppointment!!.id, status, workshopNotes)
                managingAppointment = null
            }
        )
    }
}

@Composable
private fun AppointmentCard(
    appointment: Appointment,
    isWorkshopMode: Boolean,
    onManageAsAdmin: () -> Unit,
    onCancelAsCustomer: () -> Unit,
    onConvertToOrder: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        tonalElevation = 2.dp,
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.25f), RoundedCornerShape(18.dp))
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
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        Icons.Rounded.Schedule,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = "${appointment.preferredDate} • ${appointment.preferredTime}",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                AppointmentStatusBadge(appointment.parsedStatus)
            }

            Text(
                text = appointment.vehicleLabel,
                style = MaterialTheme.typography.titleMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            Text(
                text = appointment.serviceType + if (isWorkshopMode) " • ${appointment.customerName}" else "",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            if (appointment.notes.isNotBlank()) {
                Text(
                    text = "Relato: ${appointment.notes}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            if (appointment.workshopNotes.isNotBlank()) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Oficina: ${appointment.workshopNotes}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(10.dp)
                    )
                }
            }

            if (isWorkshopMode) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilledTonalButton(
                        onClick = onManageAsAdmin,
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Rounded.CheckCircle, null, Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Atualizar Status")
                    }
                    OutlinedButton(
                        onClick = onConvertToOrder,
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Rounded.Build, null, Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Abrir OS")
                    }
                }
            } else if (appointment.parsedStatus == AppointmentStatus.SOLICITADO ||
                appointment.parsedStatus == AppointmentStatus.CONFIRMADO
            ) {
                OutlinedButton(
                    onClick = onCancelAsCustomer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Rounded.Close, null, Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Cancelar Agendamento")
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun NewAppointmentDialog(
    vehicles: List<Vehicle>,
    defaultPhone: String,
    onDismiss: () -> Unit,
    onGoToVehicles: () -> Unit,
    onSubmit: (
        vehicle: Vehicle,
        customerPhone: String,
        preferredDate: String,
        preferredTime: String,
        serviceType: String,
        notes: String
    ) -> Unit
) {
    var selectedVehicle by remember { mutableStateOf(vehicles.firstOrNull()) }
    var vehicleMenuExpanded by remember { mutableStateOf(false) }
    var preferredDate by remember { mutableStateOf("15/12/2026") }
    var preferredTime by remember { mutableStateOf(TIME_SLOTS.first()) }
    var serviceType by remember { mutableStateOf(SERVICE_CATEGORIES.first()) }
    var phone by remember { mutableStateOf(defaultPhone) }
    var notes by remember { mutableStateOf("") }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Solicitar Agendamento") },
        text = {
            if (vehicles.isEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Você ainda não possui nenhum veículo cadastrado. Cadastre seu carro primeiro para agendar o diagnóstico.",
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    ExposedDropdownMenuBox(
                        expanded = vehicleMenuExpanded,
                        onExpandedChange = { vehicleMenuExpanded = !vehicleMenuExpanded }
                    ) {
                        OutlinedTextField(
                            value = selectedVehicle?.displayLabel ?: "Selecione o veículo",
                            onValueChange = {},
                            readOnly = true,
                            label = { Text("Veículo *") },
                            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(vehicleMenuExpanded) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .menuAnchor()
                        )
                        ExposedDropdownMenu(
                            expanded = vehicleMenuExpanded,
                            onDismissRequest = { vehicleMenuExpanded = false }
                        ) {
                            vehicles.forEach { vehicle ->
                                DropdownMenuItem(
                                    text = { Text(vehicle.displayLabel) },
                                    onClick = {
                                        selectedVehicle = vehicle
                                        vehicleMenuExpanded = false
                                    }
                                )
                            }
                        }
                    }

                    OutlinedTextField(
                        value = preferredDate,
                        onValueChange = { preferredDate = it.take(30) },
                        label = { Text("Data desejada *") },
                        placeholder = { Text("DD/MM/AAAA") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    Text("Horário preferido", style = MaterialTheme.typography.labelLarge)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        TIME_SLOTS.forEach { slot ->
                            FilterChip(
                                selected = preferredTime == slot,
                                onClick = { preferredTime = slot },
                                label = { Text(slot) }
                            )
                        }
                    }

                    Text("Tipo de Serviço", style = MaterialTheme.typography.labelLarge)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        SERVICE_CATEGORIES.forEach { cat ->
                            FilterChip(
                                selected = serviceType == cat,
                                onClick = { serviceType = cat },
                                label = { Text(cat) }
                            )
                        }
                    }

                    OutlinedTextField(
                        value = phone,
                        onValueChange = { phone = it.take(30) },
                        label = { Text("WhatsApp / Telefone") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    OutlinedTextField(
                        value = notes,
                        onValueChange = { notes = it.take(1000) },
                        label = { Text("Sintomas ou observações") },
                        minLines = 2,
                        modifier = Modifier.fillMaxWidth()
                    )

                    if (errorMsg != null) {
                        Text(errorMsg!!, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        },
        confirmButton = {
            if (vehicles.isEmpty()) {
                Button(onClick = onGoToVehicles) {
                    Text("Ir para Veículos")
                }
            } else {
                Button(
                    onClick = {
                        val v = selectedVehicle
                        when {
                            v == null -> errorMsg = "Selecione um veículo."
                            preferredDate.trim().isEmpty() -> errorMsg = "Informe a data."
                            else -> onSubmit(v, phone.trim(), preferredDate.trim(), preferredTime, serviceType, notes.trim())
                        }
                    },
                    modifier = Modifier.testTag("confirm_appointment_button")
                ) {
                    Text("Enviar Solicitação")
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancelar")
            }
        }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AdminAppointmentDialog(
    appointment: Appointment,
    onDismiss: () -> Unit,
    onSave: (AppointmentStatus, String) -> Unit
) {
    var status by remember { mutableStateOf(appointment.parsedStatus) }
    var workshopNotes by remember { mutableStateOf(appointment.workshopNotes) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Gerenciar Agendamento") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "${appointment.vehicleLabel} • ${appointment.preferredDate} às ${appointment.preferredTime}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.primary
                )
                Text("Novo Status", style = MaterialTheme.typography.labelLarge)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    AppointmentStatus.entries.forEach { st ->
                        FilterChip(
                            selected = status == st,
                            onClick = { status = st },
                            label = { Text(st.labelPt) }
                        )
                    }
                }
                OutlinedTextField(
                    value = workshopNotes,
                    onValueChange = { workshopNotes = it.take(500) },
                    label = { Text("Observação da Oficina (box, retorno, orientação)") },
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(onClick = { onSave(status, workshopNotes.trim()) }) {
                Text("Salvar")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancelar")
            }
        }
    )
}
