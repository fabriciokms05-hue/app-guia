package com.example.ui.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.FsRepository
import com.example.data.model.Appointment
import com.example.data.model.AppointmentStatus
import com.example.data.model.ApprovalStatus
import com.example.data.model.OrderStatus
import com.example.data.model.ServiceOrder
import com.example.data.model.UiState
import com.example.data.model.UserProfile
import com.example.data.model.Vehicle
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@OptIn(ExperimentalCoroutinesApi::class)
class FsViewModel(
    private val repository: FsRepository,
    private val currentUser: FirebaseUser
) : ViewModel() {

    private val uid: String = currentUser.uid

    private val isBootstrappedAdmin: Boolean =
        currentUser.email.equals(FsRepository.BOOTSTRAPPED_ADMIN_EMAIL, ignoreCase = true) &&
            currentUser.isEmailVerified

    private val _customerPreviewMode = MutableStateFlow(false)
    val customerPreviewMode: StateFlow<Boolean> = _customerPreviewMode.asStateFlow()

    private val _feedbackMessage = MutableStateFlow<String?>(null)
    val feedbackMessage: StateFlow<String?> = _feedbackMessage.asStateFlow()

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    init {
        viewModelScope.launch {
            repository.ensureUserProfile(currentUser).onFailure { err ->
                Log.w(TAG, "Profile bootstrap failed: ${err.message}")
            }
        }
    }

    val ownProfile: StateFlow<UiState<UserProfile?>> = repository.observeOwnProfile(uid)
        .map<UserProfile?, UiState<UserProfile?>> { UiState.Success(it) }
        .catch { error ->
            val fsError = unwrapFirestoreError(error)
            if (fsError == null && error is CancellationException) throw error
            val root = fsError ?: error
            Log.w(TAG, "Error observing profile", root)
            emit(UiState.Error(root.message ?: "Erro ao carregar perfil"))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading
        )

    val hasAdminAccess: StateFlow<Boolean> = repository.observeAdminDocExists(uid)
        .map { adminDocExists -> isBootstrappedAdmin || adminDocExists }
        .catch { error ->
            val fsError = unwrapFirestoreError(error)
            if (fsError == null && error is CancellationException) throw error
            emit(isBootstrappedAdmin)
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = isBootstrappedAdmin
        )

    val isEffectiveWorkshopMode: StateFlow<Boolean> =
        combine(hasAdminAccess, _customerPreviewMode) { isAdmin, previewCustomer ->
            isAdmin && !previewCustomer
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = isBootstrappedAdmin
        )

    val vehiclesState: StateFlow<UiState<List<Vehicle>>> = isEffectiveWorkshopMode
        .flatMapLatest { asAdmin ->
            repository.observeVehicles(uid, asAdmin)
                .map<List<Vehicle>, UiState<List<Vehicle>>> { UiState.Success(it) }
                .catch { error ->
                    val fsError = unwrapFirestoreError(error)
                    if (fsError == null && error is CancellationException) throw error
                    val root = fsError ?: error
                    Log.w(TAG, "Error observing vehicles", root)
                    emit(UiState.Error(root.message ?: "Erro ao carregar veículos"))
                }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading
        )

    val serviceOrdersState: StateFlow<UiState<List<ServiceOrder>>> = isEffectiveWorkshopMode
        .flatMapLatest { asAdmin ->
            repository.observeServiceOrders(uid, asAdmin)
                .map<List<ServiceOrder>, UiState<List<ServiceOrder>>> { UiState.Success(it) }
                .catch { error ->
                    val fsError = unwrapFirestoreError(error)
                    if (fsError == null && error is CancellationException) throw error
                    val root = fsError ?: error
                    Log.w(TAG, "Error observing service orders", root)
                    emit(UiState.Error(root.message ?: "Erro ao carregar ordens de serviço"))
                }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading
        )

    val appointmentsState: StateFlow<UiState<List<Appointment>>> = isEffectiveWorkshopMode
        .flatMapLatest { asAdmin ->
            repository.observeAppointments(uid, asAdmin)
                .map<List<Appointment>, UiState<List<Appointment>>> { UiState.Success(it) }
                .catch { error ->
                    val fsError = unwrapFirestoreError(error)
                    if (fsError == null && error is CancellationException) throw error
                    val root = fsError ?: error
                    Log.w(TAG, "Error observing appointments", root)
                    emit(UiState.Error(root.message ?: "Erro ao carregar agendamentos"))
                }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading
        )

    val customersState: StateFlow<UiState<List<UserProfile>>> = isEffectiveWorkshopMode
        .flatMapLatest { asAdmin ->
            if (!asAdmin) {
                flowOf(UiState.Success(emptyList()))
            } else {
                repository.observeAllCustomers(uid)
                    .map<List<UserProfile>, UiState<List<UserProfile>>> { UiState.Success(it) }
                    .catch { error ->
                        val fsError = unwrapFirestoreError(error)
                        if (fsError == null && error is CancellationException) throw error
                        val root = fsError ?: error
                        Log.w(TAG, "Error observing customers", root)
                        emit(UiState.Error(root.message ?: "Erro ao carregar clientes"))
                    }
            }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading
        )

    fun toggleWorkspacePreviewMode() {
        if (hasAdminAccess.value) {
            _customerPreviewMode.value = !_customerPreviewMode.value
        }
    }

    fun clearFeedback() {
        _feedbackMessage.value = null
    }

    fun showFeedback(message: String) {
        _feedbackMessage.value = message
    }

    fun updateProfile(displayName: String, phone: String, documentNumber: String, onDone: () -> Unit = {}) {
        viewModelScope.launch {
            _isBusy.value = true
            repository.updateOwnProfile(displayName, phone, documentNumber)
                .onSuccess {
                    _feedbackMessage.value = "Perfil atualizado com sucesso."
                    onDone()
                }
                .onFailure { err ->
                    _feedbackMessage.value = err.message ?: "Erro ao atualizar perfil."
                }
            _isBusy.value = false
        }
    }

    fun saveVehicle(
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
        vin: String,
        onDone: () -> Unit = {}
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            repository.saveVehicle(
                existingId = existingId,
                ownerUid = ownerUid,
                ownerName = ownerName,
                plate = plate,
                brand = brand,
                model = model,
                year = year,
                fuelType = fuelType,
                engine = engine,
                mileageKm = mileageKm,
                vin = vin
            ).onSuccess {
                _feedbackMessage.value = if (existingId == null) "Veículo cadastrado." else "Veículo atualizado."
                onDone()
            }.onFailure { err ->
                _feedbackMessage.value = err.message ?: "Erro ao salvar veículo."
            }
            _isBusy.value = false
        }
    }

    fun deleteVehicle(vehicleId: String) {
        viewModelScope.launch {
            _isBusy.value = true
            repository.deleteVehicle(vehicleId)
                .onSuccess { _feedbackMessage.value = "Veículo removido." }
                .onFailure { err -> _feedbackMessage.value = err.message ?: "Erro ao remover veículo." }
            _isBusy.value = false
        }
    }

    fun createServiceOrder(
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
        technicianName: String,
        onDone: () -> Unit = {}
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            repository.createServiceOrder(
                orderNumber = orderNumber,
                vehicle = vehicle,
                customerPhone = customerPhone,
                complaint = complaint,
                dtcCodes = dtcCodes,
                batteryVoltage = batteryVoltage,
                fuelPressure = fuelPressure,
                technicalFindings = technicalFindings,
                recommendedServices = recommendedServices,
                estimatedTotalCents = estimatedTotalCents,
                status = status,
                technicianName = technicianName
            ).onSuccess {
                _feedbackMessage.value = "Ordem de serviço $orderNumber criada."
                onDone()
            }.onFailure { err ->
                _feedbackMessage.value = err.message ?: "Erro ao criar ordem de serviço."
            }
            _isBusy.value = false
        }
    }

    fun updateServiceOrderAsAdmin(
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
        technicianName: String,
        onDone: () -> Unit = {}
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            repository.updateServiceOrderAsAdmin(
                orderId = orderId,
                status = status,
                mileageKm = mileageKm,
                complaint = complaint,
                dtcCodes = dtcCodes,
                batteryVoltage = batteryVoltage,
                fuelPressure = fuelPressure,
                technicalFindings = technicalFindings,
                recommendedServices = recommendedServices,
                estimatedTotalCents = estimatedTotalCents,
                customerApproval = customerApproval,
                technicianName = technicianName
            ).onSuccess {
                _feedbackMessage.value = "Ordem de serviço atualizada."
                onDone()
            }.onFailure { err ->
                _feedbackMessage.value = err.message ?: "Erro ao atualizar OS."
            }
            _isBusy.value = false
        }
    }

    fun respondToEstimateAsCustomer(orderId: String, approve: Boolean) {
        viewModelScope.launch {
            _isBusy.value = true
            repository.respondToEstimateAsCustomer(orderId, approve)
                .onSuccess {
                    _feedbackMessage.value = if (approve) {
                        "Orçamento aprovado! A oficina foi notificada."
                    } else {
                        "Orçamento recusado."
                    }
                }
                .onFailure { err ->
                    _feedbackMessage.value = err.message ?: "Erro ao responder orçamento."
                }
            _isBusy.value = false
        }
    }

    fun createAppointment(
        vehicle: Vehicle,
        customerPhone: String,
        preferredDate: String,
        preferredTime: String,
        serviceType: String,
        notes: String,
        onDone: () -> Unit = {}
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            repository.createAppointment(
                vehicle = vehicle,
                customerPhone = customerPhone,
                preferredDate = preferredDate,
                preferredTime = preferredTime,
                serviceType = serviceType,
                notes = notes
            ).onSuccess {
                _feedbackMessage.value = "Agendamento solicitado com sucesso."
                onDone()
            }.onFailure { err ->
                _feedbackMessage.value = err.message ?: "Erro ao agendar."
            }
            _isBusy.value = false
        }
    }

    fun updateAppointmentAsAdmin(
        appointmentId: String,
        status: AppointmentStatus,
        workshopNotes: String,
        onDone: () -> Unit = {}
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            repository.updateAppointmentStatusAsAdmin(appointmentId, status, workshopNotes)
                .onSuccess {
                    _feedbackMessage.value = "Agendamento atualizado."
                    onDone()
                }
                .onFailure { err ->
                    _feedbackMessage.value = err.message ?: "Erro ao atualizar agendamento."
                }
            _isBusy.value = false
        }
    }

    fun cancelAppointmentAsCustomer(appointmentId: String) {
        viewModelScope.launch {
            _isBusy.value = true
            repository.cancelAppointmentAsCustomer(appointmentId)
                .onSuccess { _feedbackMessage.value = "Agendamento cancelado." }
                .onFailure { err -> _feedbackMessage.value = err.message ?: "Erro ao cancelar." }
            _isBusy.value = false
        }
    }

    fun grantAdminAccess(targetUser: UserProfile) {
        viewModelScope.launch {
            _isBusy.value = true
            repository.grantAdminByUid(targetUser)
                .onSuccess { _feedbackMessage.value = "${targetUser.displayName} promovido a técnico/admin." }
                .onFailure { err -> _feedbackMessage.value = err.message ?: "Erro ao conceder acesso admin." }
            _isBusy.value = false
        }
    }

    private fun unwrapFirestoreError(error: Throwable): FirebaseFirestoreException? =
        generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()

    private companion object {
        const val TAG = "FsViewModel"
        const val STOP_TIMEOUT_MILLIS = 5000L
    }
}
