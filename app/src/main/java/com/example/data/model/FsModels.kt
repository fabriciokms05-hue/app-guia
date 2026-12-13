package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

enum class UserRole(val raw: String, val labelPt: String) {
    CUSTOMER("customer", "Cliente"),
    ADMIN("admin", "Oficina (Admin)");

    companion object {
        fun fromRaw(raw: String): UserRole =
            entries.firstOrNull { it.raw == raw } ?: CUSTOMER
    }
}

enum class FuelType(val labelPt: String) {
    FLEX("Flex"),
    GASOLINA("Gasolina"),
    ETANOL("Etanol"),
    DIESEL("Diesel"),
    HIBRIDO("Híbrido"),
    ELETRICO("Elétrico");

    companion object {
        fun fromRaw(raw: String): FuelType =
            entries.firstOrNull { it.labelPt == raw } ?: FLEX
    }
}

enum class OrderStatus(val labelPt: String, val stepIndex: Int) {
    AGUARDANDO("Aguardando Análise", 0),
    DIAGNOSTICO("Em Diagnóstico", 1),
    ORCAMENTO("Orçamento Enviado", 2),
    APROVADO("Orçamento Aprovado", 3),
    EXECUCAO("Em Execução", 4),
    CONCLUIDO("Diagnóstico Concluído", 5),
    ENTREGUE("Veículo Entregue", 6);

    companion object {
        fun fromRaw(raw: String): OrderStatus =
            entries.firstOrNull { it.name == raw } ?: AGUARDANDO
    }
}

enum class ApprovalStatus(val labelPt: String) {
    PENDENTE("Aguardando Aprovação"),
    APROVADO("Aprovado pelo Cliente"),
    RECUSADO("Orçamento Recusado");

    companion object {
        fun fromRaw(raw: String): ApprovalStatus =
            entries.firstOrNull { it.name == raw } ?: PENDENTE
    }
}

enum class AppointmentStatus(val labelPt: String) {
    SOLICITADO("Solicitado"),
    CONFIRMADO("Confirmado"),
    CONCLUIDO("Concluído"),
    CANCELADO("Cancelado");

    companion object {
        fun fromRaw(raw: String): AppointmentStatus =
            entries.firstOrNull { it.name == raw } ?: SOLICITADO
    }
}

@Keep
@IgnoreExtraProperties
data class AdminRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val email: String = "",
    val displayName: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val email: String = "",
    val phone: String = "",
    val documentNumber: String = "",
    val role: String = "customer",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val parsedRole: UserRole get() = UserRole.fromRaw(role)
}

@Keep
@IgnoreExtraProperties
data class Vehicle(
    @DocumentId val id: String = "",
    val ownerUid: String = "",
    val ownerName: String = "",
    val plate: String = "",
    val brand: String = "",
    val model: String = "",
    val year: Long = 2020L,
    val fuelType: String = "Flex",
    val engine: String = "",
    val mileageKm: Long = 0L,
    val vin: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val displayLabel: String
        get() = "${plate.uppercase()} • $brand $model $year"
}

@Keep
@IgnoreExtraProperties
data class ServiceOrder(
    @DocumentId val id: String = "",
    val orderNumber: String = "",
    val customerUid: String = "",
    val customerName: String = "",
    val customerPhone: String = "",
    val vehicleId: String = "",
    val vehicleLabel: String = "",
    val mileageKm: Long = 0L,
    val status: String = "AGUARDANDO",
    val complaint: String = "",
    val dtcCodes: List<String> = emptyList(),
    val batteryVoltage: String = "",
    val fuelPressure: String = "",
    val technicalFindings: String = "",
    val recommendedServices: String = "",
    val estimatedTotalCents: Long = 0L,
    val customerApproval: String = "PENDENTE",
    val technicianName: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val parsedStatus: OrderStatus get() = OrderStatus.fromRaw(status)
    val parsedApproval: ApprovalStatus get() = ApprovalStatus.fromRaw(customerApproval)
}

@Keep
@IgnoreExtraProperties
data class Appointment(
    @DocumentId val id: String = "",
    val customerUid: String = "",
    val customerName: String = "",
    val customerPhone: String = "",
    val vehicleId: String = "",
    val vehicleLabel: String = "",
    val preferredDate: String = "",
    val preferredTime: String = "",
    val serviceType: String = "",
    val notes: String = "",
    val status: String = "SOLICITADO",
    val workshopNotes: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val parsedStatus: AppointmentStatus get() = AppointmentStatus.fromRaw(status)
}
