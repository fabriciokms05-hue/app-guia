package com.example.ui.screens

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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.LocalGasStation
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.FuelType
import com.example.data.model.UiState
import com.example.data.model.UserProfile
import com.example.data.model.Vehicle
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.ErrorView
import com.example.ui.components.LoadingView
import com.example.util.formatKm

@Composable
fun VehiclesScreen(
    isWorkshopMode: Boolean,
    currentUid: String,
    currentProfile: UserProfile?,
    vehiclesState: UiState<List<Vehicle>>,
    customersState: UiState<List<UserProfile>>,
    onSaveVehicle: (
        existingId: String?,
        ownerUid: String,
        ownerName: String,
        plate: String,
        brand: String,
        model: String,
        year: Long,
        fuelType: String,
        engine: String,
        mileageKm: Long,
        vin: String
    ) -> Unit,
    onDeleteVehicle: (String) -> Unit,
    externalTriggerNew: Boolean,
    onConsumeExternalTrigger: () -> Unit
) {
    var searchQuery by remember { mutableStateOf("") }
    var editingVehicle by remember { mutableStateOf<Vehicle?>(null) }
    var showFormDialog by remember { mutableStateOf(false) }
    var deletingVehicle by remember { mutableStateOf<Vehicle?>(null) }

    if (externalTriggerNew) {
        editingVehicle = null
        showFormDialog = true
        onConsumeExternalTrigger()
    }

    Scaffold(
        floatingActionButton = {
            FloatingActionButton(
                onClick = {
                    editingVehicle = null
                    showFormDialog = true
                },
                modifier = Modifier.testTag("add_vehicle_fab")
            ) {
                Icon(Icons.Rounded.Add, contentDescription = "Cadastrar veículo")
            }
        }
    ) { innerPadding ->
        when (vehiclesState) {
            is UiState.Loading -> LoadingView("Carregando veículos...")
            is UiState.Error -> ErrorView(vehiclesState.message)
            is UiState.Success -> {
                val filtered = remember(vehiclesState.data, searchQuery) {
                    val q = searchQuery.trim().lowercase()
                    if (q.isEmpty()) vehiclesState.data
                    else vehiclesState.data.filter {
                        it.plate.lowercase().contains(q) ||
                            it.brand.lowercase().contains(q) ||
                            it.model.lowercase().contains(q) ||
                            it.ownerName.lowercase().contains(q)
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
                            placeholder = { Text("Buscar por placa, modelo ou cliente...") },
                            leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("vehicle_search_input")
                        )
                    }

                    if (filtered.isEmpty()) {
                        item {
                            EmptyStateCard(
                                icon = Icons.Rounded.DirectionsCar,
                                title = "Nenhum veículo cadastrado",
                                subtitle = if (isWorkshopMode) {
                                    "Cadastre veículos de clientes para abrir ordens de serviço e acompanhar histórico."
                                } else {
                                    "Adicione seu veículo para solicitar agendamentos e acompanhar laudos."
                                },
                                actionLabel = "Cadastrar Veículo",
                                onAction = {
                                    editingVehicle = null
                                    showFormDialog = true
                                }
                            )
                        }
                    } else {
                        items(filtered, key = { it.id }) { vehicle ->
                            VehicleCard(
                                vehicle = vehicle,
                                showOwner = isWorkshopMode,
                                onEdit = {
                                    editingVehicle = vehicle
                                    showFormDialog = true
                                },
                                onDelete = { deletingVehicle = vehicle }
                            )
                        }
                    }
                }
            }
        }
    }

    if (showFormDialog) {
        val customers = (customersState as? UiState.Success)?.data.orEmpty()
        VehicleFormDialog(
            isWorkshopMode = isWorkshopMode,
            currentUid = currentUid,
            currentDisplayName = currentProfile?.displayName ?: "Cliente FS",
            customers = customers,
            existing = editingVehicle,
            onDismiss = { showFormDialog = false },
            onSubmit = { ownerUid, ownerName, plate, brand, model, year, fuelType, engine, mileageKm, vin ->
                onSaveVehicle(
                    editingVehicle?.id,
                    ownerUid,
                    ownerName,
                    plate,
                    brand,
                    model,
                    year,
                    fuelType,
                    engine,
                    mileageKm,
                    vin
                )
                showFormDialog = false
            }
        )
    }

    if (deletingVehicle != null) {
        AlertDialog(
            onDismissRequest = { deletingVehicle = null },
            title = { Text("Remover veículo?") },
            text = { Text("Deseja remover ${deletingVehicle!!.displayLabel} do cadastro?") },
            confirmButton = {
                Button(onClick = {
                    onDeleteVehicle(deletingVehicle!!.id)
                    deletingVehicle = null
                }) {
                    Text("Remover")
                }
            },
            dismissButton = {
                TextButton(onClick = { deletingVehicle = null }) {
                    Text("Cancelar")
                }
            }
        )
    }
}

@Composable
private fun VehicleCard(
    vehicle: Vehicle,
    showOwner: Boolean,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        tonalElevation = 2.dp,
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.25f), RoundedCornerShape(18.dp))
            .clickable(onClick = onEdit)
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
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = MaterialTheme.colorScheme.primaryContainer
                ) {
                    Text(
                        text = vehicle.plate.uppercase(),
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                    )
                }
                Row {
                    IconButton(onClick = onEdit) {
                        Icon(Icons.Rounded.Edit, contentDescription = "Editar veículo")
                    }
                    IconButton(onClick = onDelete) {
                        Icon(
                            Icons.Rounded.DeleteOutline,
                            contentDescription = "Excluir veículo",
                            tint = MaterialTheme.colorScheme.error
                        )
                    }
                }
            }

            Text(
                text = "${vehicle.brand} ${vehicle.model} (${vehicle.year})",
                style = MaterialTheme.typography.titleMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            if (showOwner) {
                Text(
                    text = "Proprietário: ${vehicle.ownerName}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary
                )
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        Icons.Rounded.LocalGasStation,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = vehicle.fuelType + if (vehicle.engine.isNotBlank()) " • ${vehicle.engine}" else "",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        Icons.Rounded.Speed,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = formatKm(vehicle.mileageKm),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun VehicleFormDialog(
    isWorkshopMode: Boolean,
    currentUid: String,
    currentDisplayName: String,
    customers: List<UserProfile>,
    existing: Vehicle?,
    onDismiss: () -> Unit,
    onSubmit: (
        ownerUid: String,
        ownerName: String,
        plate: String,
        brand: String,
        model: String,
        year: Long,
        fuelType: String,
        engine: String,
        mileageKm: Long,
        vin: String
    ) -> Unit
) {
    var selectedOwnerUid by remember { mutableStateOf(existing?.ownerUid ?: currentUid) }
    var selectedOwnerName by remember { mutableStateOf(existing?.ownerName ?: currentDisplayName) }
    var ownerMenuExpanded by remember { mutableStateOf(false) }

    var plate by remember { mutableStateOf(existing?.plate ?: "") }
    var brand by remember { mutableStateOf(existing?.brand ?: "") }
    var model by remember { mutableStateOf(existing?.model ?: "") }
    var yearText by remember { mutableStateOf((existing?.year ?: 2022L).toString()) }
    var fuelType by remember { mutableStateOf(existing?.fuelType ?: FuelType.FLEX.labelPt) }
    var engine by remember { mutableStateOf(existing?.engine ?: "") }
    var mileageText by remember { mutableStateOf((existing?.mileageKm ?: 0L).toString()) }
    var vin by remember { mutableStateOf(existing?.vin ?: "") }
    var validationError by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(if (existing == null) "Cadastrar Veículo" else "Editar Veículo")
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (isWorkshopMode && existing == null && customers.isNotEmpty()) {
                    ExposedDropdownMenuBox(
                        expanded = ownerMenuExpanded,
                        onExpandedChange = { ownerMenuExpanded = !ownerMenuExpanded }
                    ) {
                        OutlinedTextField(
                            value = selectedOwnerName,
                            onValueChange = {},
                            readOnly = true,
                            label = { Text("Cliente Proprietário") },
                            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = ownerMenuExpanded) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .menuAnchor()
                        )
                        ExposedDropdownMenu(
                            expanded = ownerMenuExpanded,
                            onDismissRequest = { ownerMenuExpanded = false }
                        ) {
                            customers.forEach { customer ->
                                DropdownMenuItem(
                                    text = { Text("${customer.displayName} (${customer.email})") },
                                    onClick = {
                                        selectedOwnerUid = customer.userId
                                        selectedOwnerName = customer.displayName
                                        ownerMenuExpanded = false
                                    }
                                )
                            }
                        }
                    }
                }

                OutlinedTextField(
                    value = plate,
                    onValueChange = { plate = it.uppercase().take(15) },
                    label = { Text("Placa *") },
                    placeholder = { Text("ABC1D23") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("vehicle_plate_input")
                )

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = brand,
                        onValueChange = { brand = it.take(50) },
                        label = { Text("Marca *") },
                        placeholder = { Text("VW") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = model,
                        onValueChange = { model = it.take(60) },
                        label = { Text("Modelo *") },
                        placeholder = { Text("Golf TSI") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = yearText,
                        onValueChange = { yearText = it.filter(Char::isDigit).take(4) },
                        label = { Text("Ano *") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = mileageText,
                        onValueChange = { mileageText = it.filter(Char::isDigit).take(7) },
                        label = { Text("Km Atual *") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f)
                    )
                }

                Text(
                    text = "Combustível",
                    style = MaterialTheme.typography.labelLarge
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    FuelType.entries.forEach { fuel ->
                        FilterChip(
                            selected = fuelType == fuel.labelPt,
                            onClick = { fuelType = fuel.labelPt },
                            label = { Text(fuel.labelPt) }
                        )
                    }
                }

                OutlinedTextField(
                    value = engine,
                    onValueChange = { engine = it.take(60) },
                    label = { Text("Motorização (opcional)") },
                    placeholder = { Text("1.4 TSI / 2.0 Aspirado") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = vin,
                    onValueChange = { vin = it.uppercase().take(30) },
                    label = { Text("Chassi / VIN (opcional)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters),
                    modifier = Modifier.fillMaxWidth()
                )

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
                    val parsedYear = yearText.toLongOrNull() ?: 0L
                    val parsedKm = mileageText.toLongOrNull() ?: -1L
                    when {
                        plate.trim().length < 3 -> validationError = "Informe uma placa válida."
                        brand.trim().isEmpty() -> validationError = "Informe a marca."
                        model.trim().isEmpty() -> validationError = "Informe o modelo."
                        parsedYear !in 1900L..2100L -> validationError = "Ano deve estar entre 1900 e 2100."
                        parsedKm < 0L -> validationError = "Informe uma quilometragem válida."
                        else -> onSubmit(
                            selectedOwnerUid,
                            selectedOwnerName,
                            plate.trim(),
                            brand.trim(),
                            model.trim(),
                            parsedYear,
                            fuelType,
                            engine.trim(),
                            parsedKm,
                            vin.trim()
                        )
                    }
                },
                modifier = Modifier.testTag("save_vehicle_button")
            ) {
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
