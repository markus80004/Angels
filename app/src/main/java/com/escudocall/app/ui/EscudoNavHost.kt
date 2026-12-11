package com.escudocall.app.ui

import android.content.Intent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.Contacts
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.Dialpad
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Sms
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.escudocall.app.ui.call.DialerActivity
import com.escudocall.app.ui.components.ManualBlockDialog
import com.escudocall.app.ui.components.openAddContactIntent
import com.escudocall.app.ui.screens.CallsScreen
import com.escudocall.app.ui.screens.ContactsScreen
import com.escudocall.app.ui.screens.HomeScreen
import com.escudocall.app.ui.screens.SettingsScreen
import com.escudocall.app.ui.screens.SmsScreen

private enum class MainTab(
    val route: String,
    val label: String,
    val icon: ImageVector
) {
    HOME("home", "Inicio", Icons.Rounded.Shield),
    CALLS("calls", "Llamadas", Icons.Rounded.Call),
    SMS("sms", "SMS", Icons.Rounded.Sms),
    CONTACTS("contacts", "Contactos", Icons.Rounded.Contacts)
}

private const val ROUTE_SETTINGS = "settings"

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EscudoNavHost(
    viewModel: EscudoViewModel,
    isDarkTheme: Boolean,
    onToggleTheme: () -> Unit,
    initialTab: String?,
    onRequestCallScreeningRole: () -> Unit,
    onRequestDialerRole: () -> Unit,
    onRequestOverlayPermission: () -> Unit,
    onRequestCorePermissions: () -> Unit
) {
    val navController = rememberNavController()
    val snackbarHostState = remember { SnackbarHostState() }
    val context = LocalContext.current

    var showManualBlockDialog by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        viewModel.snackbarMessages.collect { message ->
            snackbarHostState.showSnackbar(message)
        }
    }

    LaunchedEffect(initialTab) {
        when (initialTab) {
            "calls" -> navController.navigate(MainTab.CALLS.route) { launchSingleTop = true }
            "sms" -> navController.navigate(MainTab.SMS.route) { launchSingleTop = true }
            "contacts" -> navController.navigate(MainTab.CONTACTS.route) { launchSingleTop = true }
        }
    }

    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route ?: MainTab.HOME.route
    val isSettingsRoute = currentRoute == ROUTE_SETTINGS

    val topTitle = when (currentRoute) {
        MainTab.HOME.route -> "Angels"
        MainTab.CALLS.route -> "Llamadas entrantes"
        MainTab.SMS.route -> "Mensajes SMS"
        MainTab.CONTACTS.route -> "Contactos agendados"
        ROUTE_SETTINGS -> "Ajustes y listas"
        else -> "Angels"
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            CenterAlignedTopAppBar(
                title = { Text(topTitle) },
                colors = TopAppBarDefaults.centerAlignedTopAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                ),
                navigationIcon = {
                    if (isSettingsRoute) {
                        IconButton(onClick = { navController.popBackStack() }) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                contentDescription = "Volver"
                            )
                        }
                    }
                },
                actions = {
                    IconButton(onClick = onToggleTheme) {
                        Icon(
                            imageVector = if (isDarkTheme) Icons.Rounded.LightMode else Icons.Rounded.DarkMode,
                            contentDescription = if (isDarkTheme) "Cambiar a modo claro" else "Cambiar a modo oscuro"
                        )
                    }
                    if (!isSettingsRoute) {
                        IconButton(onClick = { viewModel.refreshAllData() }) {
                            Icon(Icons.Rounded.Refresh, contentDescription = "Actualizar")
                        }
                        IconButton(onClick = { navController.navigate(ROUTE_SETTINGS) }) {
                            Icon(Icons.Rounded.Settings, contentDescription = "Ajustes")
                        }
                    }
                }
            )
        },
        bottomBar = {
            if (!isSettingsRoute) {
                NavigationBar {
                    val currentDestination = navBackStackEntry?.destination
                    MainTab.entries.forEach { tab ->
                        val selected = currentDestination?.hierarchy?.any { it.route == tab.route } == true
                        NavigationBarItem(
                            selected = selected,
                            onClick = {
                                if (!selected) {
                                    navController.navigate(tab.route) {
                                        popUpTo(navController.graph.findStartDestination().id) {
                                            saveState = true
                                        }
                                        launchSingleTop = true
                                        restoreState = true
                                    }
                                }
                            },
                            // label below already names the tab; a description here makes TalkBack read it twice
                            icon = { Icon(tab.icon, contentDescription = null) },
                            label = { Text(tab.label) }
                        )
                    }
                }
            }
        },
        floatingActionButton = {
            when (currentRoute) {
                MainTab.HOME.route -> {
                    FloatingActionButton(onClick = { context.startActivity(Intent(context, DialerActivity::class.java)) }) {
                        Icon(Icons.Rounded.Dialpad, contentDescription = "Marcador")
                    }
                }
                MainTab.CALLS.route -> {
                    FloatingActionButton(onClick = { showManualBlockDialog = true }) {
                        Icon(Icons.Rounded.Block, contentDescription = "Bloquear número")
                    }
                }
                MainTab.CONTACTS.route -> {
                    FloatingActionButton(onClick = { openAddContactIntent(context, "") }) {
                        Icon(Icons.Rounded.PersonAdd, contentDescription = "Nuevo contacto")
                    }
                }
            }
        }
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = MainTab.HOME.route,
            modifier = Modifier.padding(innerPadding),
            enterTransition = { fadeIn(animationSpec = tween(110)) },
            exitTransition = { fadeOut(animationSpec = tween(90)) },
            popEnterTransition = { fadeIn(animationSpec = tween(110)) },
            popExitTransition = { fadeOut(animationSpec = tween(90)) }
        ) {
            composable(MainTab.HOME.route) {
                val settings by viewModel.settings.collectAsStateWithLifecycle()
                val systemStatus by viewModel.systemStatus.collectAsStateWithLifecycle()
                val snapshot by viewModel.snapshot.collectAsStateWithLifecycle()
                val blockedNumbers by viewModel.blockedNumbers.collectAsStateWithLifecycle()
                val totalBlockedScreened by viewModel.totalBlockedScreened.collectAsStateWithLifecycle()

                HomeScreen(
                    settings = settings,
                    systemStatus = systemStatus,
                    stats = snapshot.stats,
                    blockedRulesCount = blockedNumbers.size,
                    totalBlockedScreened = totalBlockedScreened,
                    onSelectMode = viewModel::setProtectionMode,
                    onRequestCallScreeningRole = onRequestCallScreeningRole,
                    onRequestOverlayPermission = onRequestOverlayPermission,
                    onRequestCorePermissions = onRequestCorePermissions,
                    onOpenManualBlock = { showManualBlockDialog = true },
                    onOpenSettings = { navController.navigate(ROUTE_SETTINGS) },
                    onSimulateCall = viewModel::simulateIncomingCall
                )
            }

            composable(MainTab.CALLS.route) {
                val snapshot by viewModel.snapshot.collectAsStateWithLifecycle()
                val systemStatus by viewModel.systemStatus.collectAsStateWithLifecycle()

                CallsScreen(
                    calls = snapshot.calls,
                    counts = snapshot.callCounts,
                    hasCallLogPermission = systemStatus.hasCallLogPermission,
                    onRequestPermissions = onRequestCorePermissions,
                    onBlockNumber = { number, note -> viewModel.blockNumber(number, note) },
                    onUnblockNumber = viewModel::unblockNumber,
                    onToggleVip = viewModel::toggleVip,
                    onChangeCategory = viewModel::setManualCategory
                )
            }

            composable(MainTab.SMS.route) {
                val snapshot by viewModel.snapshot.collectAsStateWithLifecycle()
                val systemStatus by viewModel.systemStatus.collectAsStateWithLifecycle()

                SmsScreen(
                    smsMessages = snapshot.smsMessages,
                    counts = snapshot.smsCounts,
                    hasSmsPermission = systemStatus.hasSmsPermission,
                    onRequestPermissions = onRequestCorePermissions,
                    onBlockSender = { sender, note -> viewModel.blockNumber(sender, note) },
                    onUnblockSender = viewModel::unblockNumber,
                    onChangeCategory = viewModel::setManualCategory
                )
            }

            composable(MainTab.CONTACTS.route) {
                val snapshot by viewModel.snapshot.collectAsStateWithLifecycle()
                val systemStatus by viewModel.systemStatus.collectAsStateWithLifecycle()
                val contactGroups by viewModel.contactGroups.collectAsStateWithLifecycle()
                val groupMembership by viewModel.contactGroupMembership.collectAsStateWithLifecycle()

                ContactsScreen(
                    contacts = snapshot.contacts,
                    vipCount = snapshot.vipContactsCount,
                    hasContactsPermission = systemStatus.hasContactsPermission,
                    onRequestPermissions = onRequestCorePermissions,
                    onToggleVip = viewModel::toggleVip,
                    onBlockNumber = { number, note -> viewModel.blockNumber(number, note) },
                    onUnblockNumber = viewModel::unblockNumber,
                    onChangeCategory = viewModel::setManualCategory,
                    onDeleteContact = { viewModel.deleteContact(it.contactId, it.name) },
                    groups = contactGroups,
                    membership = groupMembership,
                    onCreateGroup = viewModel::createContactGroup,
                    onRenameGroup = viewModel::renameContactGroup,
                    onDeleteGroup = { viewModel.deleteContactGroup(it.id, it.name) },
                    onSetGroupMembers = viewModel::setContactGroupMembers,
                    onSetContactInGroup = viewModel::setContactInGroup
                )
            }

            composable(ROUTE_SETTINGS) {
                val settings by viewModel.settings.collectAsStateWithLifecycle()
                val systemStatus by viewModel.systemStatus.collectAsStateWithLifecycle()
                val blockedNumbers by viewModel.blockedNumbers.collectAsStateWithLifecycle()
                val vipNumbers by viewModel.vipNumbers.collectAsStateWithLifecycle()

                SettingsScreen(
                    settings = settings,
                    systemStatus = systemStatus,
                    blockedNumbers = blockedNumbers,
                    vipNumbers = vipNumbers,
                    onRequestCallScreeningRole = onRequestCallScreeningRole,
                    onRequestDialerRole = onRequestDialerRole,
                    onRequestOverlayPermission = onRequestOverlayPermission,
                    onRequestCorePermissions = onRequestCorePermissions,
                    onSetThemeMode = viewModel::setThemeMode,
                    onSetBlockAction = viewModel::setBlockAction,
                    onSetBlockPrivate = viewModel::setBlockPrivateNumbers,
                    onSetAutoBlockSpam = viewModel::setAutoBlockKnownSpam,
                    onSetShowOverlay = viewModel::setShowOverlayDuringCall,
                    onSetShowOverlayForContacts = viewModel::setShowOverlayForContacts,
                    onSetShowPostCall = viewModel::setShowPostCallSummary,
                    onSetAllowRepeatedEmergency = viewModel::setAllowRepeatedEmergencyCalls,
                    onSetAlertSpamSms = viewModel::setAlertOnSpamSms,
                    onSetSchedule = viewModel::setSchedule,
                    onOpenAddBlocked = { showManualBlockDialog = true },
                    onRemoveBlocked = viewModel::unblockNumber,
                    onAddVip = viewModel::addVipNumber,
                    onRemoveVip = viewModel::removeVipNumber
                )
            }
        }
    }

    if (showManualBlockDialog) {
        ManualBlockDialog(
            onDismiss = { showManualBlockDialog = false },
            onConfirm = { number, note, isPrefix ->
                viewModel.blockNumber(number, note, isPrefix)
            }
        )
    }
}
