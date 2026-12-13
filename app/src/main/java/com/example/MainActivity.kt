package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Build
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.DirectionsCar
import androidx.compose.material.icons.outlined.Group
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Dashboard
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.FsRepository
import com.example.data.model.AppointmentStatus
import com.example.data.model.ApprovalStatus
import com.example.data.model.OrderStatus
import com.example.data.model.ServiceOrder
import com.example.data.model.UiState
import com.example.data.model.Vehicle
import com.example.ui.auth.AuthScreen
import com.example.ui.auth.signOut
import com.example.ui.components.StatusPill
import com.example.ui.screens.AppointmentsScreen
import com.example.ui.screens.ClientsScreen
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.ProfileScreen
import com.example.ui.screens.ServiceOrdersScreen
import com.example.ui.screens.VehiclesScreen
import com.example.ui.theme.FsDigitalTheme
import com.example.ui.viewmodel.FsViewModel
import com.google.firebase.Firebase
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (FirebaseApp.getApps(this).isEmpty()) {
            FirebaseApp.initializeApp(this)
        }
        enableEdgeToEdge()
        setContent {
            FsDigitalTheme {
                AppContent()
            }
        }
    }
}

private fun FirebaseAuth.authStateFlow(): Flow<FirebaseUser?> = callbackFlow {
    val listener = FirebaseAuth.AuthStateListener { auth ->
        trySend(auth.currentUser)
    }
    addAuthStateListener(listener)
    awaitClose { removeAuthStateListener(listener) }
}

@Composable
fun AppContent() {
    val auth = Firebase.auth
    val currentUser by auth.authStateFlow().collectAsStateWithLifecycle(initialValue = auth.currentUser)
    val user = currentUser

    if (user == null) {
        AuthScreen(onAuthSuccess = {})
    } else {
        key(user.uid) {
            FsMainShell(currentUser = user)
        }
    }
}

private enum class FsTab(
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val tag: String
) {
    DASHBOARD("Painel", Icons.Rounded.Dashboard, Icons.Outlined.Dashboard, "nav_dashboard"),
    ORDERS("Ordens", Icons.Rounded.Build, Icons.Outlined.Build, "nav_orders"),
    VEHICLES("Veículos", Icons.Rounded.DirectionsCar, Icons.Outlined.DirectionsCar, "nav_vehicles"),
    APPOINTMENTS("Agenda", Icons.Rounded.CalendarMonth, Icons.Outlined.CalendarMonth, "nav_appointments"),
    CLIENTS("Clientes", Icons.Rounded.Group, Icons.Outlined.Group, "nav_clients"),
    PROFILE("Perfil", Icons.Rounded.Person, Icons.Outlined.Person, "nav_profile")
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun FsMainShell(currentUser: FirebaseUser) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val viewModel: FsViewModel = viewModel(
        key = currentUser.uid,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                FsViewModel(FsRepository(db), currentUser)
            }
        }
    )

    val profileState by viewModel.ownProfile.collectAsStateWithLifecycle()
    val hasAdminAccess by viewModel.hasAdminAccess.collectAsStateWithLifecycle()
    val isWorkshopMode by viewModel.isEffectiveWorkshopMode.collectAsStateWithLifecycle()
    val customerPreviewMode by viewModel.customerPreviewMode.collectAsStateWithLifecycle()
    val vehiclesState by viewModel.vehiclesState.collectAsStateWithLifecycle()
    val ordersState by viewModel.serviceOrdersState.collectAsStateWithLifecycle()
    val appointmentsState by viewModel.appointmentsState.collectAsStateWithLifecycle()
    val customersState by viewModel.customersState.collectAsStateWithLifecycle()
    val feedbackMessage by viewModel.feedbackMessage.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(feedbackMessage) {
        val msg = feedbackMessage
        if (msg != null) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearFeedback()
        }
    }

    val visibleTabs = remember(isWorkshopMode) {
        if (isWorkshopMode) {
            listOf(FsTab.DASHBOARD, FsTab.ORDERS, FsTab.VEHICLES, FsTab.APPOINTMENTS, FsTab.CLIENTS, FsTab.PROFILE)
        } else {
            listOf(FsTab.DASHBOARD, FsTab.ORDERS, FsTab.VEHICLES, FsTab.APPOINTMENTS, FsTab.PROFILE)
        }
    }

    var currentTab by remember { mutableStateOf(FsTab.DASHBOARD) }
    LaunchedEffect(visibleTabs) {
        if (currentTab !in visibleTabs) {
            currentTab = FsTab.DASHBOARD
        }
    }

    if (currentTab != FsTab.DASHBOARD) {
        BackHandler { currentTab = FsTab.DASHBOARD }
    }

    var externalOrderToOpen by remember { mutableStateOf<ServiceOrder?>(null) }
    var triggerNewOrder by remember { mutableStateOf(false) }
    var prefillVehicle by remember { mutableStateOf<Vehicle?>(null) }
    var prefillComplaint by remember { mutableStateOf("") }
    var triggerNewVehicle by remember { mutableStateOf(false) }
    var triggerNewAppointment by remember { mutableStateOf(false) }

    val profile = (profileState as? UiState.Success)?.data
    val requestedAppointmentsCount = (appointmentsState as? UiState.Success)?.data
        ?.count { it.parsedStatus == AppointmentStatus.SOLICITADO } ?: 0
    val pendingQuotesCount = (ordersState as? UiState.Success)?.data
        ?.count { it.parsedStatus == OrderStatus.ORCAMENTO && it.parsedApproval == ApprovalStatus.PENDENTE } ?: 0

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useNavigationRail = maxWidth >= 680.dp

        Scaffold(
            snackbarHost = { SnackbarHost(snackbarHostState) },
            contentWindowInsets = WindowInsets.navigationBars,
            topBar = {
                TopAppBar(
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.surface
                    ),
                    title = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = stringResource(R.string.app_name),
                                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
                            )
                            Text(
                                text = " • ${currentTab.label}",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    },
                    actions = {
                        StatusPill(
                            label = if (isWorkshopMode) "Oficina" else "Cliente",
                            containerColor = if (isWorkshopMode) {
                                MaterialTheme.colorScheme.primaryContainer
                            } else {
                                MaterialTheme.colorScheme.tertiaryContainer
                            },
                            contentColor = if (isWorkshopMode) {
                                MaterialTheme.colorScheme.onPrimaryContainer
                            } else {
                                MaterialTheme.colorScheme.onTertiaryContainer
                            },
                            modifier = Modifier.padding(end = 12.dp)
                        )
                    }
                )
            },
            bottomBar = {
                if (!useNavigationRail) {
                    NavigationBar(windowInsets = WindowInsets.navigationBars) {
                        visibleTabs.forEach { tab ->
                            val selected = currentTab == tab
                            val badgeCount = when (tab) {
                                FsTab.APPOINTMENTS -> if (isWorkshopMode) requestedAppointmentsCount else 0
                                FsTab.ORDERS -> if (!isWorkshopMode) pendingQuotesCount else 0
                                else -> 0
                            }
                            NavigationBarItem(
                                selected = selected,
                                onClick = { currentTab = tab },
                                icon = {
                                    BadgedBox(
                                        badge = {
                                            if (badgeCount > 0) {
                                                Badge { Text(badgeCount.toString()) }
                                            }
                                        }
                                    ) {
                                        Icon(
                                            imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                            contentDescription = tab.label
                                        )
                                    }
                                },
                                label = { Text(tab.label, maxLines = 1) },
                                modifier = Modifier.testTag(tab.tag)
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useNavigationRail) {
                    NavigationRail {
                        visibleTabs.forEach { tab ->
                            val selected = currentTab == tab
                            val badgeCount = when (tab) {
                                FsTab.APPOINTMENTS -> if (isWorkshopMode) requestedAppointmentsCount else 0
                                FsTab.ORDERS -> if (!isWorkshopMode) pendingQuotesCount else 0
                                else -> 0
                            }
                            NavigationRailItem(
                                selected = selected,
                                onClick = { currentTab = tab },
                                icon = {
                                    BadgedBox(
                                        badge = {
                                            if (badgeCount > 0) {
                                                Badge { Text(badgeCount.toString()) }
                                            }
                                        }
                                    ) {
                                        Icon(
                                            imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                            contentDescription = tab.label
                                        )
                                    }
                                },
                                label = { Text(tab.label) },
                                modifier = Modifier.testTag(tab.tag)
                            )
                        }
                    }
                }

                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.TopCenter
                ) {
                    Surface(
                        color = MaterialTheme.colorScheme.background,
                        modifier = Modifier
                            .fillMaxSize()
                            .widthIn(max = 840.dp)
                    ) {
                        when (currentTab) {
                            FsTab.DASHBOARD -> DashboardScreen(
                                isWorkshopMode = isWorkshopMode,
                                profile = profile,
                                vehiclesState = vehiclesState,
                                ordersState = ordersState,
                                appointmentsState = appointmentsState,
                                onOpenOrderDetail = { order ->
                                    externalOrderToOpen = order
                                    currentTab = FsTab.ORDERS
                                },
                                onCreateNewOrder = {
                                    prefillVehicle = null
                                    prefillComplaint = ""
                                    triggerNewOrder = true
                                    currentTab = FsTab.ORDERS
                                },
                                onCreateNewVehicle = {
                                    triggerNewVehicle = true
                                    currentTab = FsTab.VEHICLES
                                },
                                onCreateNewAppointment = {
                                    triggerNewAppointment = true
                                    currentTab = FsTab.APPOINTMENTS
                                },
                                onNavigateToOrders = { currentTab = FsTab.ORDERS },
                                onNavigateToAppointments = { currentTab = FsTab.APPOINTMENTS },
                                onApproveQuote = { orderId, approve ->
                                    viewModel.respondToEstimateAsCustomer(orderId, approve)
                                }
                            )

                            FsTab.ORDERS -> ServiceOrdersScreen(
                                isWorkshopMode = isWorkshopMode,
                                ordersState = ordersState,
                                vehiclesState = vehiclesState,
                                customersState = customersState,
                                selectedOrderFromOutside = externalOrderToOpen,
                                onClearExternalOrder = { externalOrderToOpen = null },
                                prefillVehicleForNewOrder = prefillVehicle,
                                prefillComplaintForNewOrder = prefillComplaint,
                                externalTriggerNewOrder = triggerNewOrder,
                                onConsumeExternalTrigger = { triggerNewOrder = false },
                                onCreateOrder = { orderNumber, vehicle, phone, complaint, dtcs, battery, fuel, findings, services, cents, status, tech ->
                                    viewModel.createServiceOrder(
                                        orderNumber, vehicle, phone, complaint, dtcs, battery, fuel, findings, services, cents, status, tech
                                    )
                                },
                                onUpdateOrder = { orderId, status, mileage, complaint, dtcs, battery, fuel, findings, services, cents, approval, tech ->
                                    viewModel.updateServiceOrderAsAdmin(
                                        orderId, status, mileage, complaint, dtcs, battery, fuel, findings, services, cents, approval, tech
                                    )
                                },
                                onRespondToEstimate = { orderId, approve ->
                                    viewModel.respondToEstimateAsCustomer(orderId, approve)
                                },
                                onFeedback = { msg -> viewModel.showFeedback(msg) }
                            )

                            FsTab.VEHICLES -> VehiclesScreen(
                                isWorkshopMode = isWorkshopMode,
                                currentUid = currentUser.uid,
                                currentProfile = profile,
                                vehiclesState = vehiclesState,
                                customersState = customersState,
                                onSaveVehicle = { existingId, ownerUid, ownerName, plate, brand, model, year, fuelType, engine, mileageKm, vin ->
                                    viewModel.saveVehicle(
                                        existingId, ownerUid, ownerName, plate, brand, model, year, fuelType, engine, mileageKm, vin
                                    )
                                },
                                onDeleteVehicle = { vehicleId -> viewModel.deleteVehicle(vehicleId) },
                                externalTriggerNew = triggerNewVehicle,
                                onConsumeExternalTrigger = { triggerNewVehicle = false }
                            )

                            FsTab.APPOINTMENTS -> AppointmentsScreen(
                                isWorkshopMode = isWorkshopMode,
                                profile = profile,
                                appointmentsState = appointmentsState,
                                vehiclesState = vehiclesState,
                                externalTriggerNew = triggerNewAppointment,
                                onConsumeExternalTrigger = { triggerNewAppointment = false },
                                onCreateAppointment = { vehicle, phone, date, time, serviceType, notes ->
                                    viewModel.createAppointment(vehicle, phone, date, time, serviceType, notes)
                                },
                                onUpdateAppointmentAsAdmin = { aptId, status, workshopNotes ->
                                    viewModel.updateAppointmentAsAdmin(aptId, status, workshopNotes)
                                },
                                onCancelAppointmentAsCustomer = { aptId ->
                                    viewModel.cancelAppointmentAsCustomer(aptId)
                                },
                                onConvertAppointmentToOrder = { vehicle, complaint ->
                                    prefillVehicle = vehicle
                                    prefillComplaint = complaint
                                    triggerNewOrder = true
                                    currentTab = FsTab.ORDERS
                                },
                                onNavigateToVehicles = { currentTab = FsTab.VEHICLES }
                            )

                            FsTab.CLIENTS -> ClientsScreen(
                                customersState = customersState,
                                vehiclesState = vehiclesState,
                                ordersState = ordersState,
                                onPromoteToAdmin = { targetUser -> viewModel.grantAdminAccess(targetUser) }
                            )

                            FsTab.PROFILE -> ProfileScreen(
                                profileState = profileState,
                                hasAdminAccess = hasAdminAccess,
                                isCustomerPreviewMode = customerPreviewMode,
                                userEmail = currentUser.email.orEmpty(),
                                onTogglePreviewMode = { viewModel.toggleWorkspacePreviewMode() },
                                onSaveProfile = { name, phone, doc ->
                                    viewModel.updateProfile(name, phone, doc)
                                },
                                onSignOut = {
                                    signOut(credentialManager = credentialManager, scope = scope)
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}
