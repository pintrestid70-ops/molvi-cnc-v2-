package com.example

import android.graphics.Color
import android.os.Bundle
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.credentials.CredentialManager
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.core.firebase.attemptAutoSignIn
import com.example.core.firebase.authStateFlow
import com.example.core.firebase.configureAppCheck
import com.example.core.firebase.signOutSafely
import com.example.core.model.PublicSettings
import com.example.core.model.UserProfile
import com.example.core.model.UserRole
import com.example.core.model.UserStatus
import com.example.core.network.ConnectivityObserver
import com.example.core.preferences.AppPreferences
import com.example.data.repository.BillingRepository
import com.example.data.repository.ModeratorRepository
import com.example.ui.auth.AuthScreen
import com.example.ui.auth.BlockedUserScreen
import com.example.ui.components.LogoutConfirmationDialog
import com.example.ui.components.MaintenanceScreen
import com.example.ui.moderator.ModeratorPortalScreen
import com.example.ui.moderator.ModeratorViewModel
import com.example.ui.theme.MolviCncTheme
import com.example.ui.user.GeneratedBillScreen
import com.example.ui.user.UserBillingViewModel
import com.example.ui.user.UserDashboardScreen
import com.example.ui.user.UserHomeScreen
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private enum class AppDestination {
    USER_HOME,
    USER_DASHBOARD,
    MODERATOR_PORTAL
}

class MainActivity : FragmentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Mandatory: Configure Firebase App Check with launch intent before UI or ViewModels
        configureAppCheck(this, intent)

        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT)
        )
        setContent {
            MolviCncTheme {
                AppContent()
            }
        }
    }
}

@Composable
fun AppContent() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val auth = remember { Firebase.auth }
    val credentialManager = remember { CredentialManager.create(context) }
    val currentUser by auth.authStateFlow().collectAsStateWithLifecycle(initialValue = auth.currentUser)

    LaunchedEffect(Unit) {
        // Wait for the initial window surface transaction to settle before triggering CredentialManager
        withFrameNanos { }
        delay(500L)
        if (auth.currentUser == null) {
            attemptAutoSignIn(
                context = context,
                credentialManager = credentialManager,
                scope = scope,
                onAuthSuccess = {},
                onUnauthenticated = {}
            )
        }
    }

    val user = currentUser
    if (user == null) {
        AuthScreen(onAuthSuccess = {})
    } else {
        key(user.uid) {
            AuthenticatedAppRoot(
                firebaseUser = user,
                credentialManager = credentialManager
            )
        }
    }
}

@Composable
private fun AuthenticatedAppRoot(
    firebaseUser: FirebaseUser,
    credentialManager: CredentialManager
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val uid = firebaseUser.uid

    val billingViewModel: UserBillingViewModel = viewModel(
        key = uid,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY])
                val db = BillingRepository.createConfiguredFirestore(app)
                UserBillingViewModel(
                    repository = BillingRepository(db),
                    connectivityObserver = ConnectivityObserver(app),
                    appPreferences = AppPreferences(app),
                    currentUserId = uid
                )
            }
        }
    )

    LaunchedEffect(uid) {
        billingViewModel.ensureUserProfile(firebaseUser)
    }

    val userProfile by billingViewModel.userProfile.collectAsStateWithLifecycle()
    val settings by billingViewModel.publicSettings.collectAsStateWithLifecycle()
    val syncStatus by billingViewModel.syncStatus.collectAsStateWithLifecycle()
    val formState by billingViewModel.formState.collectAsStateWithLifecycle()
    val myInvoicesState by billingViewModel.myInvoicesState.collectAsStateWithLifecycle()

    var destination by remember(uid) { mutableStateOf(AppDestination.USER_HOME) }
    var showLogoutDialog by remember { mutableStateOf(false) }
    var isSigningOut by remember { mutableStateOf(false) }

    val isOwnerByEmail = firebaseUser.email.orEmpty().equals(BuildConfig.OWNER_EMAIL, ignoreCase = true) &&
        firebaseUser.isEmailVerified
    val effectiveProfile = userProfile ?: UserProfile(
        id = uid,
        uid = uid,
        email = firebaseUser.email.orEmpty().lowercase(),
        displayName = firebaseUser.displayName.orEmpty(),
        role = if (isOwnerByEmail) UserRole.OWNER.name else UserRole.USER.name,
        status = UserStatus.ACTIVE.name
    )

    val canOpenModerator = (isOwnerByEmail ||
        (effectiveProfile.parsedRole().isModeratorRole() && effectiveProfile.parsedStatus() == UserStatus.ACTIVE))

    fun performLogout(forceOffline: Boolean) {
        scope.launch {
            isSigningOut = true
            if (forceOffline) {
                billingViewModel.clearLocalDataForce()
            } else {
                billingViewModel.syncAndPrepareLogout()
            }
            signOutSafely(credentialManager)
            isSigningOut = false
            showLogoutDialog = false
        }
    }

    MolviCncTheme(
        primaryHex = settings.primaryColorHex,
        accentHex = settings.accentColorHex,
        headerHex = settings.headerColorHex
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            when {
                effectiveProfile.parsedStatus() == UserStatus.BLOCKED && !isOwnerByEmail -> {
                    BlockedUserScreen(
                        email = effectiveProfile.email,
                        onLogout = { showLogoutDialog = true }
                    )
                }

                settings.maintenanceEnabled && !canOpenModerator -> {
                    MaintenanceScreen(
                        message = settings.maintenanceMessage,
                        canOpenModerator = false,
                        onOpenModerator = {},
                        onLogout = { showLogoutDialog = true }
                    )
                }

                settings.maintenanceEnabled && destination != AppDestination.MODERATOR_PORTAL -> {
                    MaintenanceScreen(
                        message = settings.maintenanceMessage,
                        canOpenModerator = true,
                        onOpenModerator = { destination = AppDestination.MODERATOR_PORTAL },
                        onLogout = { showLogoutDialog = true }
                    )
                }

                destination == AppDestination.MODERATOR_PORTAL && canOpenModerator -> {
                    val moderatorViewModel: ModeratorViewModel = viewModel(
                        key = "mod_$uid",
                        factory = viewModelFactory {
                            initializer {
                                val app = checkNotNull(this[APPLICATION_KEY])
                                val db = BillingRepository.createConfiguredFirestore(app)
                                ModeratorViewModel(
                                    moderatorRepository = ModeratorRepository(db),
                                    billingRepository = BillingRepository(db),
                                    appPreferences = AppPreferences(app),
                                    currentUserId = uid
                                )
                            }
                        }
                    )
                    val allInvoices by moderatorViewModel.allInvoicesState.collectAsStateWithLifecycle()
                    val allUsers by moderatorViewModel.allUsersState.collectAsStateWithLifecycle()
                    val auditLogs by moderatorViewModel.auditLogsState.collectAsStateWithLifecycle()
                    val biometricEnabled by moderatorViewModel.biometricLockEnabled.collectAsStateWithLifecycle()
                    val actionMsg by moderatorViewModel.actionMessage.collectAsStateWithLifecycle()

                    ModeratorPortalScreen(
                        actor = effectiveProfile,
                        viewModel = moderatorViewModel,
                        allInvoicesState = allInvoices,
                        allUsersState = allUsers,
                        auditLogsState = auditLogs,
                        settings = settings,
                        biometricEnabled = biometricEnabled,
                        actionMessage = actionMsg,
                        onBackToUserApp = { destination = AppDestination.USER_HOME },
                        onEditInvoiceInUserForm = { inv ->
                            billingViewModel.openInvoiceForEdit(inv) {
                                destination = AppDestination.USER_HOME
                            }
                        }
                    )
                }

                formState.generatedBill != null -> {
                    val (inv, items) = formState.generatedBill!!
                    GeneratedBillScreen(
                        invoice = inv,
                        items = items,
                        settings = settings,
                        onNewBill = {
                            billingViewModel.startNewBill()
                            destination = AppDestination.USER_HOME
                        },
                        onBackToEdit = {
                            billingViewModel.closeGeneratedBill()
                        }
                    )
                }

                destination == AppDestination.USER_DASHBOARD -> {
                    UserDashboardScreen(
                        invoicesState = myInvoicesState,
                        settings = settings,
                        onBack = { destination = AppDestination.USER_HOME },
                        onEditInvoice = { inv ->
                            billingViewModel.openInvoiceForEdit(inv) {
                                destination = AppDestination.USER_HOME
                            }
                        },
                        onReprintInvoice = { inv ->
                            billingViewModel.openInvoiceForReprint(inv)
                        },
                        onDeleteInvoice = { inv ->
                            billingViewModel.deleteInvoice(inv)
                        }
                    )
                }

                else -> {
                    UserHomeScreen(
                        formState = formState,
                        settings = settings,
                        userProfile = effectiveProfile,
                        syncStatus = syncStatus,
                        canOpenModerator = canOpenModerator,
                        onOpenDashboard = { destination = AppDestination.USER_DASHBOARD },
                        onOpenModerator = { destination = AppDestination.MODERATOR_PORTAL },
                        onLogoutClick = { showLogoutDialog = true },
                        onRequestStaffAccess = { billingViewModel.requestStaffAccess() },
                        onCustomerNameChange = billingViewModel::updateCustomerName,
                        onCustomerMobileChange = billingViewModel::updateCustomerMobile,
                        onBillDateChange = billingViewModel::updateBillDate,
                        onAdvanceChange = billingViewModel::updateAdvanceText,
                        onUpdateItemField = billingViewModel::updateItemField,
                        onAddItem = billingViewModel::addItem,
                        onCopyItem = billingViewModel::copyItem,
                        onRemoveItem = billingViewModel::removeItem,
                        onRemoveItemPhoto = billingViewModel::removeItemPhoto,
                        onPhotosSelected = billingViewModel::handlePhotosSelected,
                        onGenerateBill = billingViewModel::generateBill
                    )
                }
            }
        }

        if (showLogoutDialog) {
            val hasOffline = billingViewModel.hasPendingOfflineData()
            LogoutConfirmationDialog(
                hasOfflinePending = hasOffline,
                isSyncing = isSigningOut,
                onConfirmLogout = { performLogout(forceOffline = !billingViewModel.isOnline.value) },
                onDismiss = { if (!isSigningOut) showLogoutDialog = false }
            )
        }
    }
}
