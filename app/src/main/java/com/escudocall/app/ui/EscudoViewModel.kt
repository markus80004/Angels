package com.escudocall.app.ui

import android.Manifest
import android.app.Application
import android.app.role.RoleManager
import android.content.pm.PackageManager
import android.os.Build
import android.os.SystemClock
import android.provider.Settings
import androidx.compose.runtime.Immutable
import androidx.core.content.ContextCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.escudocall.app.EscudoCallApp
import com.escudocall.app.data.local.BlockedNumberEntity
import com.escudocall.app.data.local.ContactGroupEntity
import com.escudocall.app.data.local.VipNumberEntity
import com.escudocall.app.domain.model.BlockAction
import com.escudocall.app.domain.model.DashboardSnapshot
import com.escudocall.app.domain.model.NumberCategory
import com.escudocall.app.domain.model.ProtectionMode
import com.escudocall.app.domain.model.ProtectionSettings
import com.escudocall.app.domain.model.ThemeMode
import com.escudocall.app.service.OverlayCallerInfo
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@Immutable
data class SystemStatusState(
    val isDefaultCallScreener: Boolean = false,
    val isDefaultDialer: Boolean = false,
    val isCallScreeningRoleAvailable: Boolean = true,
    val hasOverlayPermission: Boolean = false,
    val hasContactsPermission: Boolean = false,
    val hasCallLogPermission: Boolean = false,
    val hasPhoneStatePermission: Boolean = false,
    val hasAnswerCallsPermission: Boolean = false,
    val hasSmsPermission: Boolean = false,
    val hasNotificationPermission: Boolean = true
) {
    val allCoreReady: Boolean
        get() = isDefaultCallScreener && hasContactsPermission && hasCallLogPermission && hasOverlayPermission
}

@OptIn(FlowPreview::class)
class EscudoViewModel(application: Application) : AndroidViewModel(application) {

    private val app = application as EscudoCallApp
    private val repository = app.container.repository
    private val overlayManager = app.container.overlayManager
    private val notificationHelper = app.container.notificationHelper

    val settings: StateFlow<ProtectionSettings> = repository.settingsFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = ProtectionSettings()
    )

    val blockedNumbers: StateFlow<List<BlockedNumberEntity>> = repository.blockedNumbersFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = emptyList()
    )

    val vipNumbers: StateFlow<List<VipNumberEntity>> = repository.vipNumbersFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = emptyList()
    )

    val totalBlockedScreened: StateFlow<Int> = repository.totalBlockedCountFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = 0
    )

    val contactGroups: StateFlow<List<ContactGroupEntity>> = repository.contactGroupsFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = emptyList()
    )

    /** Contact lookupKey -> ids of the categories it belongs to. */
    val contactGroupMembership: StateFlow<Map<String, Set<Long>>> = repository.contactGroupMembersFlow
        .map { rows -> rows.groupBy({ it.lookupKey }, { it.groupId }).mapValues { it.value.toSet() } }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = emptyMap()
        )

    private val _systemStatus = MutableStateFlow(SystemStatusState())
    val systemStatus: StateFlow<SystemStatusState> = _systemStatus.asStateFlow()

    private val _snapshot = MutableStateFlow(DashboardSnapshot())
    val snapshot: StateFlow<DashboardSnapshot> = _snapshot.asStateFlow()

    private val _snackbarMessages = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val snackbarMessages = _snackbarMessages.asSharedFlow()

    private val reloadTriggers = MutableSharedFlow<Unit>(replay = 0, extraBufferCapacity = 1)
    // Room-only changes: contacts/call log/SMS are reused from the repository cache.
    private val roomChangeTriggers = MutableSharedFlow<Unit>(replay = 0, extraBufferCapacity = 1)
    // The initial load starts at construction; onActivityResumed's 3s throttle relies on this.
    private var lastReloadElapsedMs: Long = SystemClock.elapsedRealtime()
    // Bumped by every reloadTriggers emission; a reload re-reads providers unless it already served this gen.
    private var systemDataRequestGen = 0
    private var systemDataLoadedGen = -1

    init {
        refreshSystemStatus()

        // Single-flight debounced reload worker: cancels stale work and coalesces bursts.
        // onStart runs the initial load immediately (no debounce) inside the same worker.
        viewModelScope.launch {
            merge(reloadTriggers.onEach { systemDataRequestGen++ }, roomChangeTriggers)
                .debounce(100L)
                .onStart { emit(Unit) }
                .collectLatest {
                    val gen = systemDataRequestGen
                    lastReloadElapsedMs = SystemClock.elapsedRealtime()
                    _snapshot.value = repository.loadDashboardSnapshot(
                        refreshSystemData = gen != systemDataLoadedGen
                    )
                    systemDataLoadedGen = gen
                }
        }

        // Only reload when Room tables actually change AFTER initial emission
        viewModelScope.launch {
            combine(
                repository.blockedNumbersFlow,
                repository.vipNumbersFlow,
                repository.classifiedNumbersFlow,
                repository.screenedCallsFlow,
                repository.trackedSmsFlow
            ) { _, _, _, _, _ -> Unit }
                .drop(1)
                .collect {
                    roomChangeTriggers.tryEmit(Unit)
                }
        }
    }

    fun onActivityResumed() {
        val previous = _systemStatus.value
        val updated = computeSystemStatus()
        _systemStatus.value = updated
        val elapsed = SystemClock.elapsedRealtime() - lastReloadElapsedMs
        if (updated != previous || elapsed > 3_000L) {
            reloadTriggers.tryEmit(Unit)
        }
    }

    fun refreshSystemStatus() {
        _systemStatus.value = computeSystemStatus()
    }

    fun refreshAllData() {
        refreshSystemStatus()
        reloadTriggers.tryEmit(Unit)
    }

    private fun computeSystemStatus(): SystemStatusState {
        val ctx = getApplication<Application>()
        val roleManager = ctx.getSystemService(RoleManager::class.java)
        val roleAvailable = roleManager?.isRoleAvailable(RoleManager.ROLE_CALL_SCREENING) == true
        val roleHeld = roleAvailable && roleManager?.isRoleHeld(RoleManager.ROLE_CALL_SCREENING) == true

        val hasOverlay = Settings.canDrawOverlays(ctx)
        val hasContacts = hasPerm(Manifest.permission.READ_CONTACTS)
        val hasCallLog = hasPerm(Manifest.permission.READ_CALL_LOG)
        val hasPhoneState = hasPerm(Manifest.permission.READ_PHONE_STATE)
        val hasAnswerCalls = hasPerm(Manifest.permission.ANSWER_PHONE_CALLS)
        val hasSms = hasPerm(Manifest.permission.READ_SMS) && hasPerm(Manifest.permission.RECEIVE_SMS)
        val hasNotif = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            hasPerm(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            true
        }

        return SystemStatusState(
            isDefaultCallScreener = roleHeld,
            isDefaultDialer = roleManager?.isRoleHeld(RoleManager.ROLE_DIALER) == true,
            isCallScreeningRoleAvailable = roleAvailable,
            hasOverlayPermission = hasOverlay,
            hasContactsPermission = hasContacts,
            hasCallLogPermission = hasCallLog,
            hasPhoneStatePermission = hasPhoneState,
            hasAnswerCallsPermission = hasAnswerCalls,
            hasSmsPermission = hasSms,
            hasNotificationPermission = hasNotif
        )
    }

    fun setProtectionMode(mode: ProtectionMode) {
        viewModelScope.launch {
            repository.setProtectionMode(mode)
            _snackbarMessages.tryEmit("Modo activado: ${mode.title}")
        }
    }

    fun setThemeMode(themeMode: ThemeMode) {
        viewModelScope.launch {
            repository.setThemeMode(themeMode)
        }
    }

    fun toggleLightDarkTheme(isCurrentlyDark: Boolean) {
        val next = if (isCurrentlyDark) ThemeMode.LIGHT else ThemeMode.DARK
        viewModelScope.launch {
            repository.setThemeMode(next)
        }
    }

    fun setBlockAction(action: BlockAction) {
        viewModelScope.launch { repository.setBlockAction(action) }
    }

    fun setBlockPrivateNumbers(enabled: Boolean) {
        viewModelScope.launch { repository.setBlockPrivateNumbers(enabled) }
    }

    fun setAutoBlockKnownSpam(enabled: Boolean) {
        viewModelScope.launch { repository.setAutoBlockKnownSpam(enabled) }
    }

    fun setShowOverlayDuringCall(enabled: Boolean) {
        viewModelScope.launch { repository.setShowOverlayDuringCall(enabled) }
    }

    fun setShowOverlayForContacts(enabled: Boolean) {
        viewModelScope.launch { repository.setShowOverlayForContacts(enabled) }
    }

    fun setShowPostCallSummary(enabled: Boolean) {
        viewModelScope.launch { repository.setShowPostCallSummary(enabled) }
    }

    fun setAllowRepeatedEmergencyCalls(enabled: Boolean) {
        viewModelScope.launch { repository.setAllowRepeatedEmergencyCalls(enabled) }
    }

    fun setAlertOnSpamSms(enabled: Boolean) {
        viewModelScope.launch { repository.setAlertOnSpamSms(enabled) }
    }

    fun setSchedule(
        enabled: Boolean,
        startHour: Int? = null,
        startMinute: Int? = null,
        endHour: Int? = null,
        endMinute: Int? = null
    ) {
        viewModelScope.launch {
            repository.setSchedule(enabled, startHour, startMinute, endHour, endMinute)
        }
    }

    fun blockNumber(rawNumber: String, note: String = "Bloqueado por el usuario", isPrefix: Boolean = false) {
        viewModelScope.launch {
            repository.blockNumber(rawNumber, note, isPrefix)
            _snackbarMessages.tryEmit(
                if (isPrefix) "Prefijo bloqueado: $rawNumber*" else "Número bloqueado: $rawNumber"
            )
        }
    }

    fun unblockNumber(rawNumber: String) {
        viewModelScope.launch {
            repository.unblockNumber(rawNumber)
            _snackbarMessages.tryEmit("Número desbloqueado: $rawNumber")
        }
    }

    fun toggleVip(rawNumber: String, label: String, currentlyVip: Boolean) {
        viewModelScope.launch {
            if (currentlyVip) {
                repository.removeVipNumber(rawNumber)
                _snackbarMessages.tryEmit("Quitado de lista VIP")
            } else {
                repository.addVipNumber(rawNumber, label)
                _snackbarMessages.tryEmit("Agregado a lista VIP (siempre permitido)")
            }
        }
    }

    fun addVipNumber(rawNumber: String, label: String) {
        viewModelScope.launch {
            repository.addVipNumber(rawNumber, label)
            _snackbarMessages.tryEmit("Agregado a lista VIP: $rawNumber")
        }
    }

    fun removeVipNumber(rawNumber: String) {
        viewModelScope.launch {
            repository.removeVipNumber(rawNumber)
            _snackbarMessages.tryEmit("Eliminado de lista VIP")
        }
    }

    fun deleteContact(contactId: Long, name: String) {
        viewModelScope.launch {
            val deleted = repository.deleteContact(contactId)
            _snackbarMessages.tryEmit(if (deleted) "Contacto eliminado: $name" else "No se pudo eliminar el contacto")
            // Contacts live outside Room, so no table flow fires: reload explicitly
            if (deleted) reloadTriggers.tryEmit(Unit)
        }
    }

    fun createContactGroup(name: String, onCreated: (Long) -> Unit = {}) {
        viewModelScope.launch {
            val id = repository.createContactGroup(name)
            if (id == null) {
                _snackbarMessages.tryEmit("Ya existe una categoría con ese nombre")
            } else {
                _snackbarMessages.tryEmit("Categoría creada: ${name.trim()}")
                onCreated(id)
            }
        }
    }

    fun renameContactGroup(id: Long, name: String) {
        viewModelScope.launch {
            if (!repository.renameContactGroup(id, name)) {
                _snackbarMessages.tryEmit("Ya existe una categoría con ese nombre")
            }
        }
    }

    fun deleteContactGroup(id: Long, name: String) {
        viewModelScope.launch {
            repository.deleteContactGroup(id)
            _snackbarMessages.tryEmit("Categoría eliminada: $name")
        }
    }

    fun setContactGroupMembers(groupId: Long, lookupKeys: Set<String>) {
        viewModelScope.launch { repository.setContactGroupMembers(groupId, lookupKeys) }
    }

    fun setContactInGroup(groupId: Long, lookupKey: String, member: Boolean) {
        viewModelScope.launch { repository.setContactInGroup(groupId, lookupKey, member) }
    }

    fun setManualCategory(rawNumber: String, category: NumberCategory, customLabel: String = "") {
        viewModelScope.launch {
            repository.setManualCategory(rawNumber, category, customLabel)
            _snackbarMessages.tryEmit("Clasificado como ${category.label}")
        }
    }

    fun simulateIncomingCall(sampleNumber: String, sampleLabel: String?, sampleCategory: NumberCategory) {
        viewModelScope.launch {
            val evaluation = repository.evaluateAndLogIncomingCall(
                rawNumber = sampleNumber,
                recordInHistory = true
            )
            val decision = evaluation.decision

            if (decision.shouldBlock) {
                notificationHelper.showBlockedCallNotification(
                    rawNumber = sampleNumber,
                    displayName = sampleLabel ?: decision.classification.displayLabel,
                    reason = decision.decisionReason
                )
                _snackbarMessages.tryEmit(
                    "Simulación bloqueada (${decision.effectiveMode.shortTitle}): ${decision.decisionReason}"
                )
            } else {
                val effectiveCat = if (decision.classification.category == NumberCategory.UNKNOWN) {
                    sampleCategory
                } else {
                    decision.classification.category
                }
                val overlayShown = overlayManager.showIncomingCall(
                    OverlayCallerInfo(
                        rawNumber = sampleNumber,
                        displayName = sampleLabel ?: decision.classification.displayLabel,
                        category = effectiveCat,
                        reason = decision.classification.reason,
                        isSavedContact = evaluation.isSavedContact,
                        isSimulated = true
                    )
                )
                if (overlayShown) {
                    _snackbarMessages.tryEmit("Mostrando tarjeta flotante de identificador")
                } else {
                    notificationHelper.showCallerIdNotification(
                        rawNumber = sampleNumber,
                        displayName = sampleLabel ?: decision.classification.displayLabel,
                        category = effectiveCat,
                        reason = decision.classification.reason,
                        isSavedContact = evaluation.isSavedContact
                    )
                    _snackbarMessages.tryEmit(
                        "Activa 'Mostrar sobre otras apps' para ver la tarjeta flotante (se envió notificación)"
                    )
                }
            }
        }
    }

    private fun hasPerm(permission: String): Boolean {
        return ContextCompat.checkSelfPermission(
            getApplication(),
            permission
        ) == PackageManager.PERMISSION_GRANTED
    }
}
