package com.example.data

import android.content.Context
import android.util.Log
import com.example.R
import com.example.data.model.AdminRecord
import com.example.data.model.Appointment
import com.example.data.model.AppointmentStatus
import com.example.data.model.ApprovalStatus
import com.example.data.model.OrderStatus
import com.example.data.model.ServiceOrder
import com.example.data.model.UserProfile
import com.example.data.model.Vehicle
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import com.google.firebase.auth.auth
import com.google.firebase.Firebase
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class FsRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String {
        val uid = auth.currentUser?.uid
        if (uid.isNullOrBlank()) {
            throw IllegalStateException("Usuário precisa estar autenticado com Google.")
        }
        return uid
    }

    private fun isBootstrappedAdmin(user: FirebaseUser?): Boolean {
        if (user == null) return false
        return user.email.equals(BOOTSTRAPPED_ADMIN_EMAIL, ignoreCase = true) && user.isEmailVerified
    }

    suspend fun ensureUserProfile(user: FirebaseUser): Result<Unit> {
        val path = "users/${user.uid}"
        return try {
            val uid = requireUserId()
            check(uid == user.uid) { "Sessão alterada durante inicialização do perfil." }
            val docRef = db.collection("users").document(uid)
            val snapshot = docRef.get().await()
            if (!snapshot.exists()) {
                val safeName = (user.displayName ?: user.email?.substringBefore("@") ?: "Cliente FS")
                    .trim()
                    .take(100)
                    .ifBlank { "Cliente FS" }
                val role = if (isBootstrappedAdmin(user)) "admin" else "customer"
                val payload = mapOf(
                    "userId" to uid,
                    "displayName" to safeName,
                    "email" to (user.email ?: "").take(160),
                    "role" to role,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.set(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    fun observeOwnProfile(uid: String): Flow<UserProfile?> = flow {
        if (uid.isBlank()) {
            emit(null)
            return@flow
        }
        val path = "users/$uid"
        emitAll(
            db.collection("users").document(uid)
                .snapshots()
                .map { it.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .catch { error ->
                    val fsError = unwrapFirestoreException(error)
                    if (fsError == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(fsError ?: error, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    fun observeAdminDocExists(uid: String): Flow<Boolean> = flow {
        if (uid.isBlank()) {
            emit(false)
            return@flow
        }
        val path = "admins/$uid"
        emitAll(
            db.collection("admins").document(uid)
                .snapshots()
                .map { it.exists() }
                .catch { error ->
                    val fsError = unwrapFirestoreException(error)
                    if (fsError == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(fsError ?: error, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    fun observeVehicles(uid: String, asAdmin: Boolean): Flow<List<Vehicle>> = flow {
        if (uid.isBlank()) {
            emit(emptyList())
            return@flow
        }
        val path = "vehicles"
        val query = if (asAdmin) {
            db.collection(path)
        } else {
            db.collection(path).whereEqualTo("ownerUid", uid)
        }
        emitAll(
            query.snapshots()
                .map { snap ->
                    snap.toObjects(Vehicle::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.updatedAt ?: it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error ->
                    val fsError = unwrapFirestoreException(error)
                    if (fsError == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(fsError ?: error, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeServiceOrders(uid: String, asAdmin: Boolean): Flow<List<ServiceOrder>> = flow {
        if (uid.isBlank()) {
            emit(emptyList())
            return@flow
        }
        val path = "service_orders"
        val query = if (asAdmin) {
            db.collection(path)
        } else {
            db.collection(path).whereEqualTo("customerUid", uid)
        }
        emitAll(
            query.snapshots()
                .map { snap ->
                    snap.toObjects(ServiceOrder::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.updatedAt ?: it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error ->
                    val fsError = unwrapFirestoreException(error)
                    if (fsError == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(fsError ?: error, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeAppointments(uid: String, asAdmin: Boolean): Flow<List<Appointment>> = flow {
        if (uid.isBlank()) {
            emit(emptyList())
            return@flow
        }
        val path = "appointments"
        val query = if (asAdmin) {
            db.collection(path)
        } else {
            db.collection(path).whereEqualTo("customerUid", uid)
        }
        emitAll(
            query.snapshots()
                .map { snap ->
                    snap.toObjects(Appointment::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error ->
                    val fsError = unwrapFirestoreException(error)
                    if (fsError == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(fsError ?: error, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeAllCustomers(uid: String): Flow<List<UserProfile>> = flow {
        if (uid.isBlank()) {
            emit(emptyList())
            return@flow
        }
        val path = "users"
        emitAll(
            db.collection(path)
                .snapshots()
                .map { snap ->
                    snap.toObjects(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedBy { it.displayName.lowercase() }
                }
                .catch { error ->
                    val fsError = unwrapFirestoreException(error)
                    if (fsError == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(fsError ?: error, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun updateOwnProfile(
        displayName: String,
        phone: String,
        documentNumber: String
    ): Result<Unit> {
        var path = "users"
        return try {
            val uid = requireUserId()
            val cleanName = displayName.trim().take(100)
            require(cleanName.isNotEmpty()) { "Informe o nome completo." }
            path = "users/$uid"
            val payload = mapOf(
                "displayName" to cleanName,
                "phone" to phone.trim().take(30),
                "documentNumber" to documentNumber.trim().take(30),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            db.collection("users").document(uid).update(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun saveVehicle(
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
    ): Result<String> {
        var path = "vehicles"
        return try {
            requireUserId()
            val cleanPlate = plate.trim().uppercase().take(15)
            val cleanBrand = brand.trim().take(50)
            val cleanModel = model.trim().take(60)
            val cleanOwnerName = ownerName.trim().take(100).ifBlank { "Cliente FS" }
            require(cleanPlate.length >= 3) { "Placa deve ter ao menos 3 caracteres." }
            require(cleanBrand.isNotEmpty()) { "Informe a marca do veículo." }
            require(cleanModel.isNotEmpty()) { "Informe o modelo do veículo." }
            require(year in 1900L..2100L) { "Ano inválido (1900 a 2100)." }
            require(mileageKm in 0L..2_000_000L) { "Quilometragem inválida." }

            if (existingId.isNullOrBlank()) {
                val docRef = db.collection("vehicles").document()
                path = docRef.path
                val payload = mapOf(
                    "ownerUid" to ownerUid,
                    "ownerName" to cleanOwnerName,
                    "plate" to cleanPlate,
                    "brand" to cleanBrand,
                    "model" to cleanModel,
                    "year" to year,
                    "fuelType" to fuelType,
                    "engine" to engine.trim().take(60).ifBlank { null },
                    "mileageKm" to mileageKm,
                    "vin" to vin.trim().uppercase().take(30).ifBlank { null },
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }
                docRef.set(payload).await()
                Result.success(docRef.id)
            } else {
                val docRef = db.collection("vehicles").document(existingId)
                path = docRef.path
                val payload = mapOf(
                    "ownerName" to cleanOwnerName,
                    "plate" to cleanPlate,
                    "brand" to cleanBrand,
                    "model" to cleanModel,
                    "year" to year,
                    "fuelType" to fuelType,
                    "engine" to engine.trim().take(60),
                    "mileageKm" to mileageKm,
                    "vin" to vin.trim().uppercase().take(30),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.update(payload).await()
                Result.success(existingId)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(
                e,
                if (existingId.isNullOrBlank()) OperationType.CREATE else OperationType.UPDATE,
                path
            )
            Result.failure(e)
        }
    }

    suspend fun deleteVehicle(vehicleId: String): Result<Unit> {
        val path = "vehicles/$vehicleId"
        return try {
            requireUserId()
            require(vehicleId.isNotBlank())
            db.collection("vehicles").document(vehicleId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun createServiceOrder(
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
    ): Result<String> {
        var path = "service_orders"
        return try {
            requireUserId()
            val cleanOrderNumber = orderNumber.trim().uppercase().take(30)
            val cleanComplaint = complaint.trim().take(1000)
            require(cleanOrderNumber.length >= 3) { "Número da OS inválido." }
            require(cleanComplaint.isNotEmpty()) { "Informe a queixa ou sintoma relatado." }
            require(estimatedTotalCents in 0L..100_000_000L) { "Valor estimado fora do limite." }

            val docRef = db.collection("service_orders").document()
            path = docRef.path
            val cleanDtcs = dtcCodes.map { it.trim().uppercase() }.filter { it.isNotBlank() }.take(20)
            val payload = mapOf(
                "orderNumber" to cleanOrderNumber,
                "customerUid" to vehicle.ownerUid,
                "customerName" to vehicle.ownerName.ifBlank { "Cliente FS" }.take(100),
                "customerPhone" to customerPhone.trim().take(30).ifBlank { null },
                "vehicleId" to vehicle.id,
                "vehicleLabel" to vehicle.displayLabel.take(120),
                "mileageKm" to vehicle.mileageKm.coerceIn(0L, 2_000_000L),
                "status" to status.name,
                "complaint" to cleanComplaint,
                "dtcCodes" to cleanDtcs,
                "batteryVoltage" to batteryVoltage.trim().take(30).ifBlank { null },
                "fuelPressure" to fuelPressure.trim().take(30).ifBlank { null },
                "technicalFindings" to technicalFindings.trim().take(3000).ifBlank { null },
                "recommendedServices" to recommendedServices.trim().take(2000).ifBlank { null },
                "estimatedTotalCents" to estimatedTotalCents,
                "customerApproval" to ApprovalStatus.PENDENTE.name,
                "technicianName" to technicianName.trim().take(80).ifBlank { null },
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }
            docRef.set(payload).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateServiceOrderAsAdmin(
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
    ): Result<Unit> {
        val path = "service_orders/$orderId"
        return try {
            requireUserId()
            require(orderId.isNotBlank())
            val cleanComplaint = complaint.trim().take(1000)
            require(cleanComplaint.isNotEmpty()) { "A queixa não pode ficar vazia." }
            require(estimatedTotalCents in 0L..100_000_000L) { "Valor inválido." }
            val cleanDtcs = dtcCodes.map { it.trim().uppercase() }.filter { it.isNotBlank() }.take(20)
            val payload = mapOf(
                "status" to status.name,
                "mileageKm" to mileageKm.coerceIn(0L, 2_000_000L),
                "complaint" to cleanComplaint,
                "dtcCodes" to cleanDtcs,
                "batteryVoltage" to batteryVoltage.trim().take(30),
                "fuelPressure" to fuelPressure.trim().take(30),
                "technicalFindings" to technicalFindings.trim().take(3000),
                "recommendedServices" to recommendedServices.trim().take(2000),
                "estimatedTotalCents" to estimatedTotalCents,
                "customerApproval" to customerApproval.name,
                "technicianName" to technicianName.trim().take(80),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            db.collection("service_orders").document(orderId).update(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun respondToEstimateAsCustomer(
        orderId: String,
        approve: Boolean
    ): Result<Unit> {
        val path = "service_orders/$orderId"
        return try {
            requireUserId()
            val payload = if (approve) {
                mapOf(
                    "customerApproval" to ApprovalStatus.APROVADO.name,
                    "status" to OrderStatus.APROVADO.name,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            } else {
                mapOf(
                    "customerApproval" to ApprovalStatus.RECUSADO.name,
                    "status" to OrderStatus.ORCAMENTO.name,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            }
            db.collection("service_orders").document(orderId).update(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun createAppointment(
        vehicle: Vehicle,
        customerPhone: String,
        preferredDate: String,
        preferredTime: String,
        serviceType: String,
        notes: String
    ): Result<String> {
        var path = "appointments"
        return try {
            val uid = requireUserId()
            require(preferredDate.isNotBlank()) { "Informe a data desejada." }
            require(preferredTime.isNotBlank()) { "Informe o horário desejado." }
            require(serviceType.isNotBlank()) { "Selecione o tipo de serviço." }

            val docRef = db.collection("appointments").document()
            path = docRef.path
            val payload = mapOf(
                "customerUid" to uid,
                "customerName" to vehicle.ownerName.ifBlank { "Cliente FS" }.take(100),
                "customerPhone" to customerPhone.trim().take(30).ifBlank { null },
                "vehicleId" to vehicle.id,
                "vehicleLabel" to vehicle.displayLabel.take(120),
                "preferredDate" to preferredDate.trim().take(30),
                "preferredTime" to preferredTime.trim().take(20),
                "serviceType" to serviceType.trim().take(80),
                "notes" to notes.trim().take(1000).ifBlank { null },
                "status" to AppointmentStatus.SOLICITADO.name,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }
            docRef.set(payload).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateAppointmentStatusAsAdmin(
        appointmentId: String,
        status: AppointmentStatus,
        workshopNotes: String
    ): Result<Unit> {
        val path = "appointments/$appointmentId"
        return try {
            requireUserId()
            val payload = mapOf(
                "status" to status.name,
                "workshopNotes" to workshopNotes.trim().take(500),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            db.collection("appointments").document(appointmentId).update(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun cancelAppointmentAsCustomer(appointmentId: String): Result<Unit> {
        val path = "appointments/$appointmentId"
        return try {
            requireUserId()
            val payload = mapOf(
                "status" to AppointmentStatus.CANCELADO.name,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            db.collection("appointments").document(appointmentId).update(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun grantAdminByUid(targetUser: UserProfile): Result<Unit> {
        val path = "admins/${targetUser.userId}"
        return try {
            requireUserId()
            val payload = mapOf(
                "userId" to targetUser.userId,
                "email" to targetUser.email.take(160),
                "displayName" to targetUser.displayName.ifBlank { "Técnico FS" }.take(100),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            db.collection("admins").document(targetUser.userId).set(payload).await()
            db.collection("users").document(targetUser.userId).update(
                mapOf(
                    "role" to "admin",
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    private fun unwrapFirestoreException(error: Throwable): FirebaseFirestoreException? =
        generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()

    companion object {
        const val BOOTSTRAPPED_ADMIN_EMAIL = "fabriciokms05@gmail.com"
    }
}
