package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Checkroom
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.CameraAlt
import androidx.compose.material.icons.outlined.Checkroom
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import coil.compose.AsyncImage
import com.example.ai.BlossomAiService
import com.example.data.repository.FitPassportRepository
import com.example.firebase.configureAppCheck
import com.example.firebase.signOutUser
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.ConciergeScreen
import com.example.ui.screens.PassportScreen
import com.example.ui.screens.SelfieScanScreen
import com.example.ui.screens.StudioHomeScreen
import com.example.ui.theme.BlossomTheme
import com.example.viewmodel.BlossomViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // STEP 1: Configure Firebase App Check with launch intent BEFORE any UI or ViewModels
        configureAppCheck(this, intent)

        // STEP 2: Enable Edge-to-Edge layout
        enableEdgeToEdge()

        // STEP 3: Render auth-gated Blossom Compose app
        setContent {
            BlossomTheme {
                BlossomAppContent()
            }
        }
    }
}

private enum class BlossomTab(
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String,
) {
    ATELIER(R.string.nav_atelier, Icons.Filled.Home, Icons.Outlined.Home, "nav_atelier_tab"),
    SCAN(R.string.nav_scan, Icons.Filled.CameraAlt, Icons.Outlined.CameraAlt, "nav_scan_tab"),
    PASSPORT(R.string.nav_passport, Icons.Filled.Checkroom, Icons.Outlined.Checkroom, "nav_passport_tab"),
    CONCIERGE(R.string.nav_concierge, Icons.Filled.AutoAwesome, Icons.Outlined.AutoAwesome, "nav_concierge_tab"),
}

@Composable
fun BlossomAppContent() {
    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    val user = currentUser
    if (user == null) {
        AuthScreen(
            onAuthSuccess = { currentUser = Firebase.auth.currentUser }
        )
    } else {
        key(user.uid) {
            AuthenticatedBlossomShell(
                currentUserId = user.uid,
                userDisplayName = user.displayName.orEmpty(),
                userEmail = user.email.orEmpty(),
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AuthenticatedBlossomShell(
    currentUserId: String,
    userDisplayName: String,
    userEmail: String,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val viewModel: BlossomViewModel = viewModel(
        key = currentUserId,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                BlossomViewModel(
                    repository = FitPassportRepository(db),
                    aiService = BlossomAiService(),
                    currentUserId = currentUserId,
                    initialDisplayName = userDisplayName,
                )
            }
        }
    )

    val profileState by viewModel.profileState.collectAsStateWithLifecycle()
    val scansState by viewModel.scansState.collectAsStateWithLifecycle()
    val brandDiaryState by viewModel.brandDiaryState.collectAsStateWithLifecycle()
    val scanSession by viewModel.scanSession.collectAsStateWithLifecycle()
    val conciergeState by viewModel.conciergeState.collectAsStateWithLifecycle()
    val snackbarMessage by viewModel.snackbarMessage.collectAsStateWithLifecycle()

    var activeTab by remember { mutableStateOf(BlossomTab.ATELIER) }
    var showAccountDialog by remember { mutableStateOf(false) }
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(snackbarMessage) {
        val msg = snackbarMessage
        if (msg != null) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearSnackbar()
        }
    }

    // Back navigation from secondary tabs returns to Atelier home
    BackHandler(enabled = activeTab != BlossomTab.ATELIER) {
        activeTab = BlossomTab.ATELIER
    }

    val iconPreview = if (LocalInspectionMode.current) {
        painterResource(R.drawable.img_girl_fit_icon_1798728291094)
    } else null

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useNavRail = maxWidth >= 600.dp

        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(snackbarHostState) },
            topBar = {
                CenterAlignedTopAppBar(
                    colors = TopAppBarDefaults.centerAlignedTopAppBarColors(
                        containerColor = MaterialTheme.colorScheme.background,
                    ),
                    title = {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            ) {
                                AsyncImage(
                                    model = R.drawable.img_girl_fit_icon_1798728291094,
                                    contentDescription = stringResource(R.string.app_name),
                                    placeholder = iconPreview,
                                    error = iconPreview,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.size(30.dp),
                                )
                            }
                            Text(
                                text = stringResource(R.string.app_name),
                                style = MaterialTheme.typography.headlineMedium,
                            )
                        }
                    },
                    actions = {
                        IconButton(
                            onClick = { showAccountDialog = true },
                            modifier = Modifier.testTag("account_settings_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.AccountCircle,
                                contentDescription = stringResource(R.string.cd_profile_menu),
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(26.dp)
                            )
                        }
                    }
                )
            },
            bottomBar = {
                if (!useNavRail) {
                    NavigationBar(
                        containerColor = MaterialTheme.colorScheme.surface,
                    ) {
                        BlossomTab.entries.forEach { tab ->
                            val selected = activeTab == tab
                            NavigationBarItem(
                                selected = selected,
                                onClick = { activeTab = tab },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = stringResource(tab.labelRes),
                                    )
                                },
                                label = { Text(stringResource(tab.labelRes)) },
                                modifier = Modifier.testTag(tab.testTag)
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
                if (useNavRail) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surface,
                        modifier = Modifier.fillMaxHeight()
                    ) {
                        Spacer(Modifier.size(16.dp))
                        BlossomTab.entries.forEach { tab ->
                            val selected = activeTab == tab
                            NavigationRailItem(
                                selected = selected,
                                onClick = { activeTab = tab },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = stringResource(tab.labelRes),
                                    )
                                },
                                label = { Text(stringResource(tab.labelRes)) },
                                modifier = Modifier.testTag(tab.testTag)
                            )
                        }
                    }
                }

                Box(modifier = Modifier.weight(1f)) {
                    when (activeTab) {
                        BlossomTab.ATELIER -> StudioHomeScreen(
                            profileState = profileState,
                            scansState = scansState,
                            onStartSelfieScan = { activeTab = BlossomTab.SCAN },
                            onOpenPassport = { activeTab = BlossomTab.PASSPORT },
                            onOpenConcierge = { activeTab = BlossomTab.CONCIERGE },
                            onSaveCalibration = { height, unit, region, currentSize, concerns, frameAnatomy, hrtStage ->
                                viewModel.saveCalibrationProfile(
                                    heightCm = height,
                                    unitSystem = unit,
                                    preferredRegion = region,
                                    currentBraSize = currentSize,
                                    fitConcerns = concerns,
                                    frameAnatomy = frameAnatomy,
                                    hrtStage = hrtStage,
                                )
                            }
                        )

                        BlossomTab.SCAN -> SelfieScanScreen(
                            scanSession = scanSession,
                            profile = viewModel.currentProfileOrDefault(),
                            onSelectSlot = viewModel::selectCaptureSlot,
                            onBitmapCaptured = viewModel::attachCapturedBitmap,
                            onPhotoPicked = { uri, slot ->
                                viewModel.importPhotoFromPicker(context, uri, slot)
                            },
                            onClearSlot = viewModel::clearScanSlot,
                            onRunAnalysis = viewModel::runAiFitAnalysis,
                            onSaveToPassport = { viewModel.saveLatestResultToPassport(pinAsPrimary = true) },
                            onResetSession = viewModel::resetScanSession,
                            onOpenPassport = { activeTab = BlossomTab.PASSPORT },
                        )

                        BlossomTab.PASSPORT -> PassportScreen(
                            profile = viewModel.currentProfileOrDefault(),
                            scansState = scansState,
                            brandDiaryState = brandDiaryState,
                            onUpdateScanNoteAndPin = viewModel::updateScanNoteAndPin,
                            onDeleteScan = viewModel::deleteScan,
                            onAddBrandEntry = viewModel::addBrandDiaryEntry,
                            onDeleteBrandEntry = viewModel::deleteBrandDiaryEntry,
                            onStartNewScan = { activeTab = BlossomTab.SCAN },
                        )

                        BlossomTab.CONCIERGE -> ConciergeScreen(
                            conciergeState = conciergeState,
                            latestScan = viewModel.latestScanOrNull(),
                            profile = viewModel.currentProfileOrDefault(),
                            onSendMessage = viewModel::sendConciergeMessage,
                        )
                    }
                }
            }
        }
    }

    if (showAccountDialog) {
        AlertDialog(
            onDismissRequest = { showAccountDialog = false },
            title = { Text("Blossom Account") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (userDisplayName.isNotBlank()) {
                        Text(userDisplayName, style = MaterialTheme.typography.titleMedium)
                    }
                    if (userEmail.isNotBlank()) {
                        Text(
                            userEmail,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Spacer(Modifier.size(6.dp))
                    Text(
                        text = "Your Fit Passport numbers & Brand Diary sync privately to your Google account. Clothed selfies are strictly processed in memory and never saved.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showAccountDialog = false
                        signOutUser(credentialManager = credentialManager, scope = scope)
                    },
                    modifier = Modifier.testTag("sign_out_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.Logout,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(stringResource(R.string.sign_out))
                }
            },
            dismissButton = {
                TextButton(onClick = { showAccountDialog = false }) {
                    Text("Close")
                }
            }
        )
    }
}
