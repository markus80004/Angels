package com.escudocall.app.data.repository

import com.escudocall.app.data.local.BlockedNumberEntity
import com.escudocall.app.data.local.ClassifiedNumberEntity
import com.escudocall.app.data.local.ContactGroupEntity
import com.escudocall.app.data.local.ContactGroupMemberEntity
import com.escudocall.app.data.local.EscudoDatabase
import com.escudocall.app.data.local.ScreenedCallEntity
import com.escudocall.app.data.local.TrackedSmsEntity
import com.escudocall.app.data.local.VipNumberEntity
import com.escudocall.app.data.preferences.ProtectionPreferences
import com.escudocall.app.data.system.CallLogReader
import com.escudocall.app.data.system.ContactsReader
import com.escudocall.app.data.system.SmsReader
import com.escudocall.app.data.system.SystemCallLogEntry
import com.escudocall.app.data.system.SystemContact
import com.escudocall.app.data.system.SystemSmsEntry
import com.escudocall.app.domain.ClassificationEngine
import com.escudocall.app.domain.ClassificationResult
import com.escudocall.app.domain.PhoneNumberNormalizer
import com.escudocall.app.domain.ScreeningDecision
import com.escudocall.app.domain.model.BlockAction
import com.escudocall.app.domain.model.CallDirectionStatus
import com.escudocall.app.domain.model.CallFilterCounts
import com.escudocall.app.domain.model.CallRecord
import com.escudocall.app.domain.model.ContactRecord
import com.escudocall.app.domain.model.DashboardSnapshot
import com.escudocall.app.domain.model.DashboardStats
import com.escudocall.app.domain.model.NumberCategory
import com.escudocall.app.domain.model.ProtectionMode
import com.escudocall.app.domain.model.ProtectionSettings
import com.escudocall.app.domain.model.SmsFilterCounts
import com.escudocall.app.domain.model.SmsRecord
import com.escudocall.app.domain.model.ThemeMode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.abs

data class IncomingCallEvaluation(
    val rawNumber: String,
    val normalizedNumber: String,
    val isSavedContact: Boolean,
    val contactName: String?,
    val decision: ScreeningDecision
)

class EscudoRepository(
    private val database: EscudoDatabase,
    private val preferences: ProtectionPreferences,
    private val contactsReader: ContactsReader,
    private val callLogReader: CallLogReader,
    private val smsReader: SmsReader
) {
    private val blockedDao = database.blockedNumberDao()
    private val classifiedDao = database.classifiedNumberDao()
    private val vipDao = database.vipNumberDao()
    private val screenedCallDao = database.screenedCallDao()
    private val trackedSmsDao = database.trackedSmsDao()
    private val contactGroupDao = database.contactGroupDao()

    val settingsFlow: Flow<ProtectionSettings> = preferences.settingsFlow
    val blockedNumbersFlow: Flow<List<BlockedNumberEntity>> = blockedDao.observeAll()
    val vipNumbersFlow: Flow<List<VipNumberEntity>> = vipDao.observeAll()
    val classifiedNumbersFlow: Flow<List<ClassifiedNumberEntity>> = classifiedDao.observeAll()
    val screenedCallsFlow: Flow<List<ScreenedCallEntity>> = screenedCallDao.observeRecent()
    val trackedSmsFlow: Flow<List<TrackedSmsEntity>> = trackedSmsDao.observeRecent()
    val totalBlockedCountFlow: Flow<Int> = screenedCallDao.observeTotalBlockedCount()
    val contactGroupsFlow: Flow<List<ContactGroupEntity>> = contactGroupDao.observeGroups()
    val contactGroupMembersFlow: Flow<List<ContactGroupMemberEntity>> = contactGroupDao.observeMembers()

    // Last Contacts/CallLog/SMS provider reads, reused by loadDashboardSnapshot(refreshSystemData = false).
    @Volatile
    private var cachedSystemData: Triple<List<SystemContact>, List<SystemCallLogEntry>, List<SystemSmsEntry>>? = null

    fun hasContactsPermission(): Boolean = contactsReader.hasPermission()
    fun hasCallLogPermission(): Boolean = callLogReader.hasPermission()
    fun hasSmsPermission(): Boolean = smsReader.hasPermission()

    suspend fun deleteContact(contactId: Long): Boolean =
        withContext(Dispatchers.IO) { contactsReader.deleteContact(contactId) }

    /** Returns the new category id, or null if the name is blank or already used (case-insensitive). */
    suspend fun createContactGroup(name: String): Long? = withContext(Dispatchers.IO) {
        val clean = name.trim().take(MAX_GROUP_NAME_LENGTH)
        if (clean.isEmpty() || contactGroupDao.findIdByName(clean) != null) return@withContext null
        contactGroupDao.insertGroup(ContactGroupEntity(name = clean))
    }

    suspend fun renameContactGroup(id: Long, name: String): Boolean = withContext(Dispatchers.IO) {
        val clean = name.trim().take(MAX_GROUP_NAME_LENGTH)
        val existing = if (clean.isEmpty()) null else contactGroupDao.findIdByName(clean)
        if (clean.isEmpty() || (existing != null && existing != id)) return@withContext false
        contactGroupDao.renameGroup(id, clean)
        true
    }

    suspend fun deleteContactGroup(id: Long) = withContext(Dispatchers.IO) { contactGroupDao.deleteGroup(id) }

    suspend fun setContactGroupMembers(groupId: Long, lookupKeys: Collection<String>) =
        withContext(Dispatchers.IO) { contactGroupDao.replaceMembers(groupId, lookupKeys) }

    suspend fun setContactInGroup(groupId: Long, lookupKey: String, member: Boolean) = withContext(Dispatchers.IO) {
        if (member) contactGroupDao.insertMembers(listOf(ContactGroupMemberEntity(groupId, lookupKey)))
        else contactGroupDao.removeMember(groupId, lookupKey)
    }

    suspend fun getCurrentSettings(): ProtectionSettings = preferences.getCurrentSettings()

    suspend fun setProtectionMode(mode: ProtectionMode) = preferences.setMode(mode)
    suspend fun setThemeMode(themeMode: ThemeMode) = preferences.setThemeMode(themeMode)
    suspend fun setBlockAction(action: BlockAction) = preferences.setBlockAction(action)
    suspend fun setBlockPrivateNumbers(enabled: Boolean) = preferences.setBlockPrivateNumbers(enabled)
    suspend fun setAutoBlockKnownSpam(enabled: Boolean) = preferences.setAutoBlockKnownSpam(enabled)
    suspend fun setShowOverlayDuringCall(enabled: Boolean) = preferences.setShowOverlayDuringCall(enabled)
    suspend fun setShowOverlayForContacts(enabled: Boolean) = preferences.setShowOverlayForContacts(enabled)
    suspend fun setShowPostCallSummary(enabled: Boolean) = preferences.setShowPostCallSummary(enabled)
    suspend fun setAllowRepeatedEmergencyCalls(enabled: Boolean) = preferences.setAllowRepeatedEmergencyCalls(enabled)
    suspend fun setAlertOnSpamSms(enabled: Boolean) = preferences.setAlertOnSpamSms(enabled)
    suspend fun setSchedule(
        enabled: Boolean,
        startHour: Int? = null,
        startMinute: Int? = null,
        endHour: Int? = null,
        endMinute: Int? = null
    ) = preferences.setSchedule(enabled, startHour, startMinute, endHour, endMinute)

    suspend fun blockNumber(
        rawNumber: String,
        note: String = "Bloqueado por el usuario",
        isPrefix: Boolean = false
    ) = withContext(Dispatchers.IO) {
        val normalized = PhoneNumberNormalizer.normalize(rawNumber)
        if (normalized.isEmpty()) return@withContext
        blockedDao.upsert(
            BlockedNumberEntity(
                normalizedNumber = normalized,
                displayNumber = if (isPrefix) "$rawNumber*" else PhoneNumberNormalizer.formatForDisplay(rawNumber),
                note = note.trim(),
                isPrefix = isPrefix
            )
        )
        if (!isPrefix) {
            vipDao.deleteByNumber(normalized)
            classifiedDao.upsert(
                ClassifiedNumberEntity(
                    normalizedNumber = normalized,
                    categoryName = NumberCategory.SPAM.name,
                    customLabel = note.trim()
                )
            )
        }
    }

    suspend fun unblockNumber(rawNumber: String) = withContext(Dispatchers.IO) {
        val allBlocked = blockedDao.getAll()
        val normalized = PhoneNumberNormalizer.normalize(rawNumber)
        val matches = allBlocked.filter {
            it.normalizedNumber == normalized ||
                (!it.isPrefix && PhoneNumberNormalizer.numbersMatch(it.normalizedNumber, rawNumber))
        }
        matches.forEach { blockedDao.deleteByNumber(it.normalizedNumber) }
        if (normalized.isNotEmpty()) {
            blockedDao.deleteByNumber(normalized)
        }
    }

    suspend fun addVipNumber(rawNumber: String, label: String = "") = withContext(Dispatchers.IO) {
        val normalized = PhoneNumberNormalizer.normalize(rawNumber)
        if (normalized.isEmpty()) return@withContext
        vipDao.upsert(
            VipNumberEntity(
                normalizedNumber = normalized,
                displayNumber = PhoneNumberNormalizer.formatForDisplay(rawNumber),
                label = label.trim()
            )
        )
        blockedDao.deleteByNumber(normalized)
    }

    suspend fun removeVipNumber(rawNumber: String) = withContext(Dispatchers.IO) {
        val allVip = vipDao.getAll()
        val normalized = PhoneNumberNormalizer.normalize(rawNumber)
        allVip.filter {
            it.normalizedNumber == normalized || PhoneNumberNormalizer.numbersMatch(it.normalizedNumber, rawNumber)
        }.forEach { vipDao.deleteByNumber(it.normalizedNumber) }
        if (normalized.isNotEmpty()) vipDao.deleteByNumber(normalized)
    }

    suspend fun setManualCategory(
        rawNumber: String,
        category: NumberCategory,
        customLabel: String = ""
    ) = withContext(Dispatchers.IO) {
        val normalized = PhoneNumberNormalizer.normalize(rawNumber)
        if (normalized.isEmpty()) return@withContext
        classifiedDao.upsert(
            ClassifiedNumberEntity(
                normalizedNumber = normalized,
                categoryName = category.name,
                customLabel = customLabel.trim()
            )
        )
    }

    suspend fun clearManualCategory(rawNumber: String) = withContext(Dispatchers.IO) {
        val normalized = PhoneNumberNormalizer.normalize(rawNumber)
        if (normalized.isNotEmpty()) {
            classifiedDao.deleteByNumber(normalized)
        }
    }

    /**
     * Core real-time call screening evaluation invoked by EscudoCallScreeningService.
     */
    suspend fun evaluateAndLogIncomingCall(
        rawNumber: String?,
        recordInHistory: Boolean = true
    ): IncomingCallEvaluation = withContext(Dispatchers.IO) {
        val safeRaw = rawNumber?.trim().orEmpty()
        val normalized = PhoneNumberNormalizer.normalize(safeRaw)
        // Contacts provider IPC is the slowest read on the ring path; overlap it with the local reads.
        val contactMatchDef = async { contactsReader.lookupByPhoneNumber(safeRaw) }
        val settings = preferences.getCurrentSettings()
        val blockedList = blockedDao.getAll()
        val vipList = vipDao.getAll()
        val classifiedList = classifiedDao.getAll()

        val contactMatch = contactMatchDef.await()
        val isSavedContact = contactMatch != null

        val blockRule = findMatchingBlockRule(safeRaw, blockedList)
        val isBlocked = blockRule != null
        val isVip = vipList.any { PhoneNumberNormalizer.numbersMatch(it.normalizedNumber, safeRaw) }
        val manualEntry = classifiedList.firstOrNull {
            PhoneNumberNormalizer.numbersMatch(it.normalizedNumber, safeRaw)
        }

        val threeMinutesAgo = System.currentTimeMillis() - 3 * 60 * 1000L
        val recentCalls = screenedCallDao.getCallsSince(threeMinutesAgo)
        val isRepeated = normalized.isNotEmpty() && recentCalls.any {
            PhoneNumberNormalizer.numbersMatch(it.normalizedNumber, normalized)
        }

        val classification = ClassificationEngine.classifyCall(
            rawNumber = safeRaw,
            isSavedContact = isSavedContact,
            contactName = contactMatch?.displayName,
            contactOrganization = contactMatch?.organization,
            isExplicitlyBlocked = isBlocked,
            blockNote = blockRule?.note,
            manualCategory = manualEntry?.let { NumberCategory.fromNameOrDefault(it.categoryName) },
            manualLabel = manualEntry?.customLabel?.takeIf { it.isNotBlank() }
        )

        val cal = Calendar.getInstance()
        val decision = ClassificationEngine.decideCallScreening(
            rawNumber = safeRaw,
            settings = settings,
            classification = classification,
            isSavedContact = isSavedContact,
            isVip = isVip,
            isExplicitlyBlocked = isBlocked,
            isRepeatedRecentCall = isRepeated,
            currentHour = cal.get(Calendar.HOUR_OF_DAY),
            currentMinute = cal.get(Calendar.MINUTE)
        )

        val evaluation = IncomingCallEvaluation(
            rawNumber = safeRaw,
            normalizedNumber = normalized,
            isSavedContact = isSavedContact,
            contactName = contactMatch?.displayName,
            decision = decision
        )
        if (recordInHistory) recordScreenedCall(evaluation)
        evaluation
    }

    /** Persists a screening result. The screening service calls this after respondToCall. */
    suspend fun recordScreenedCall(evaluation: IncomingCallEvaluation) {
        val decision = evaluation.decision
        screenedCallDao.insert(
            ScreenedCallEntity(
                rawNumber = evaluation.rawNumber.ifEmpty { "Número oculto" },
                normalizedNumber = evaluation.normalizedNumber,
                displayName = decision.classification.displayLabel ?: evaluation.contactName,
                categoryName = decision.classification.category.name,
                wasBlocked = decision.shouldBlock,
                decisionReason = decision.decisionReason,
                timestamp = System.currentTimeMillis()
            )
        )
    }

    suspend fun recordIncomingSms(
        sender: String,
        body: String,
        timestamp: Long = System.currentTimeMillis()
    ): ClassificationResult = withContext(Dispatchers.IO) {
        val normalized = PhoneNumberNormalizer.normalize(sender)
        val blockedList = blockedDao.getAll()
        val classifiedList = classifiedDao.getAll()
        val contactMatch = contactsReader.lookupByPhoneNumber(sender)

        val isBlocked = findMatchingBlockRule(sender, blockedList) != null
        val manualEntry = classifiedList.firstOrNull {
            PhoneNumberNormalizer.numbersMatch(it.normalizedNumber, sender)
        }

        val result = ClassificationEngine.classifySms(
            sender = sender,
            body = body,
            isSavedContact = contactMatch != null,
            contactName = contactMatch?.displayName,
            isExplicitlyBlocked = isBlocked,
            manualCategory = manualEntry?.let { NumberCategory.fromNameOrDefault(it.categoryName) },
            manualLabel = manualEntry?.customLabel?.takeIf { it.isNotBlank() }
        )

        trackedSmsDao.insert(
            TrackedSmsEntity(
                sender = sender,
                normalizedSender = normalized,
                body = body,
                categoryName = result.category.name,
                reason = result.reason,
                timestamp = timestamp
            )
        )
        result
    }

    /**
     * Loads Contacts, CallLog, SMS, and Room data in parallel ONCE, builds O(1) lookup indexes,
     * and pre-computes display strings & badge counts off the Main Thread.
     */
    suspend fun loadDashboardSnapshot(refreshSystemData: Boolean = true): DashboardSnapshot = coroutineScope {
        val cached = if (refreshSystemData) null else cachedSystemData
        val contactsDef = async(Dispatchers.IO) { cached?.first ?: contactsReader.readAllContacts() }
        val callsDef = async(Dispatchers.IO) { cached?.second ?: callLogReader.readIncomingCallLog() }
        val smsDef = async(Dispatchers.IO) { cached?.third ?: smsReader.readInboxSms() }
        val blockedDef = async(Dispatchers.IO) { blockedDao.getAll() }
        val vipDef = async(Dispatchers.IO) { vipDao.getAll() }
        val classifiedDef = async(Dispatchers.IO) { classifiedDao.getAll() }
        val screenedDef = async(Dispatchers.IO) { screenedCallDao.getCallsSince(0L) }
        val trackedSmsDef = async(Dispatchers.IO) { trackedSmsDao.getRecentOnce() }

        val sysContacts = contactsDef.await()
        val sysCalls = callsDef.await()
        val sysSms = smsDef.await()
        cachedSystemData = Triple(sysContacts, sysCalls, sysSms)
        val blockedList = blockedDef.await()
        val vipList = vipDef.await()
        val classifiedList = classifiedDef.await()
        val screenedCalls = screenedDef.await()
        val trackedSms = trackedSmsDef.await()

        withContext(Dispatchers.Default) {
            val contactIndex = FastNumberIndex(sysContacts) { it.normalizedNumber }
            val exactBlockedIndex = FastNumberIndex(blockedList.filter { !it.isPrefix }) { it.normalizedNumber }
            val prefixBlocked = blockedList.filter { it.isPrefix }
            val vipIndex = FastNumberIndex(vipList) { it.normalizedNumber }
            val classifiedIndex = FastNumberIndex(classifiedList) { it.normalizedNumber }

            fun lookupBlockRule(raw: String?): BlockedNumberEntity? {
                if (PhoneNumberNormalizer.isPrivateOrEmpty(raw)) return null
                exactBlockedIndex.find(raw)?.let { return it }
                return prefixBlocked.firstOrNull { PhoneNumberNormalizer.matchesPrefixRule(raw, it.normalizedNumber) }
            }

            // Single reused formatters & midnight cutoff for fast timestamp formatting
            val todayStart = Calendar.getInstance().apply {
                set(Calendar.HOUR_OF_DAY, 0)
                set(Calendar.MINUTE, 0)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }.timeInMillis
            val timeFmt = SimpleDateFormat("HH:mm", Locale.getDefault())
            val dateFmt = SimpleDateFormat("dd MMM · HH:mm", Locale.getDefault())

            fun fastFormatTime(ts: Long): String {
                if (ts <= 0L) return ""
                return if (ts >= todayStart) timeFmt.format(Date(ts)) else dateFmt.format(Date(ts))
            }

            // 1. Contacts
            var vipContactsCount = 0
            val contactRecords = ArrayList<ContactRecord>(sysContacts.size)
            for (c in sysContacts) {
                val isVip = vipIndex.find(c.normalizedNumber) != null
                if (isVip) vipContactsCount++
                val isBlocked = lookupBlockRule(c.normalizedNumber) != null
                contactRecords.add(
                    ContactRecord(
                        contactId = c.contactId,
                        lookupKey = c.lookupKey,
                        name = c.name,
                        phoneNumber = c.phoneNumber,
                        normalizedNumber = c.normalizedNumber,
                        formattedNumber = PhoneNumberNormalizer.formatForDisplay(c.phoneNumber),
                        avatarInitials = computeInitials(c.name),
                        organization = c.organization,
                        isVip = isVip,
                        isBlocked = isBlocked
                    )
                )
            }

            // 2. Calls (System CallLog + ScreenedCallEntity merged cleanly)
            val callRecords = ArrayList<CallRecord>(sysCalls.size + screenedCalls.size)
            val usedScreenedIds = HashSet<Long>()

            for (entry in sysCalls) {
                val normalized = PhoneNumberNormalizer.normalize(entry.number)
                // Primitive time check first: the HashSet<Long> lookup boxes the id on every call.
                val matchedScreened = screenedCalls.firstOrNull { screened ->
                    abs(screened.timestamp - entry.timestamp) <= 25_000L &&
                        screened.id !in usedScreenedIds &&
                        (
                            (normalized.isEmpty() && screened.normalizedNumber.isEmpty()) ||
                                PhoneNumberNormalizer.numbersMatch(screened.normalizedNumber, normalized)
                            )
                }
                if (matchedScreened != null) {
                    usedScreenedIds.add(matchedScreened.id)
                }

                val contact = contactIndex.find(entry.number)
                val blockRule = lookupBlockRule(entry.number)
                val isVip = vipIndex.find(entry.number) != null
                val manualEntry = classifiedIndex.find(entry.number)

                val classification = ClassificationEngine.classifyCall(
                    rawNumber = entry.number,
                    isSavedContact = contact != null,
                    contactName = contact?.name ?: entry.cachedName,
                    contactOrganization = contact?.organization,
                    isExplicitlyBlocked = blockRule != null,
                    blockNote = blockRule?.note,
                    manualCategory = manualEntry?.let { NumberCategory.fromNameOrDefault(it.categoryName) },
                    manualLabel = manualEntry?.customLabel?.takeIf { it.isNotBlank() }
                )

                val finalStatus = if (matchedScreened?.wasBlocked == true) {
                    CallDirectionStatus.BLOCKED
                } else {
                    entry.status
                }
                val formatted = PhoneNumberNormalizer.formatForDisplay(entry.number)
                val displayName = classification.displayLabel ?: contact?.name ?: entry.cachedName
                val displayTitle = displayName?.takeIf { it.isNotBlank() } ?: formatted

                callRecords.add(
                    CallRecord(
                        id = "sys_${entry.id}",
                        rawNumber = entry.number.ifBlank { "Número oculto" },
                        normalizedNumber = normalized,
                        formattedNumber = formatted,
                        displayName = displayName,
                        displayTitle = displayTitle,
                        avatarInitials = computeInitials(displayTitle),
                        formattedTime = fastFormatTime(entry.timestamp),
                        category = classification.category,
                        status = finalStatus,
                        timestamp = entry.timestamp,
                        durationSeconds = entry.durationSeconds,
                        isSavedContact = contact != null,
                        isBlockedNumber = blockRule != null,
                        isVipNumber = isVip,
                        reason = matchedScreened?.decisionReason ?: classification.reason,
                        organization = contact?.organization
                    )
                )
            }

            for (screened in screenedCalls) {
                if (screened.id in usedScreenedIds) continue
                val contact = contactIndex.find(screened.rawNumber)
                val blockRule = lookupBlockRule(screened.rawNumber)
                val isVip = vipIndex.find(screened.rawNumber) != null
                val manualEntry = classifiedIndex.find(screened.rawNumber)

                val classification = ClassificationEngine.classifyCall(
                    rawNumber = screened.rawNumber,
                    isSavedContact = contact != null,
                    contactName = contact?.name ?: screened.displayName,
                    contactOrganization = contact?.organization,
                    isExplicitlyBlocked = blockRule != null,
                    blockNote = blockRule?.note,
                    manualCategory = manualEntry?.let { NumberCategory.fromNameOrDefault(it.categoryName) },
                    manualLabel = manualEntry?.customLabel?.takeIf { it.isNotBlank() }
                )

                val formatted = PhoneNumberNormalizer.formatForDisplay(screened.rawNumber)
                val displayName = classification.displayLabel ?: contact?.name ?: screened.displayName
                val displayTitle = displayName?.takeIf { it.isNotBlank() } ?: formatted

                callRecords.add(
                    CallRecord(
                        id = "scr_${screened.id}",
                        rawNumber = screened.rawNumber,
                        normalizedNumber = screened.normalizedNumber,
                        formattedNumber = formatted,
                        displayName = displayName,
                        displayTitle = displayTitle,
                        avatarInitials = computeInitials(displayTitle),
                        formattedTime = fastFormatTime(screened.timestamp),
                        category = classification.category,
                        status = if (screened.wasBlocked) CallDirectionStatus.BLOCKED else CallDirectionStatus.INCOMING,
                        timestamp = screened.timestamp,
                        durationSeconds = 0L,
                        isSavedContact = contact != null,
                        isBlockedNumber = blockRule != null,
                        isVipNumber = isVip,
                        reason = screened.decisionReason.ifBlank { classification.reason },
                        organization = contact?.organization
                    )
                )
            }
            callRecords.sortByDescending { it.timestamp }

            // 3. SMS (System Inbox + Real-time Tracked SMS)
            val smsRecords = ArrayList<SmsRecord>(sysSms.size + trackedSms.size)
            for (sms in sysSms) {
                val normalized = PhoneNumberNormalizer.normalize(sms.address)
                val contact = contactIndex.find(sms.address)
                val isBlocked = lookupBlockRule(sms.address) != null
                val manualEntry = classifiedIndex.find(sms.address)

                val classification = ClassificationEngine.classifySms(
                    sender = sms.address,
                    body = sms.body,
                    isSavedContact = contact != null,
                    contactName = contact?.name,
                    isExplicitlyBlocked = isBlocked,
                    manualCategory = manualEntry?.let { NumberCategory.fromNameOrDefault(it.categoryName) },
                    manualLabel = manualEntry?.customLabel?.takeIf { it.isNotBlank() }
                )

                val displayName = classification.displayLabel ?: contact?.name
                val displayTitle = displayName?.takeIf { it.isNotBlank() } ?: sms.address

                smsRecords.add(
                    SmsRecord(
                        id = sms.id,
                        sender = sms.address,
                        normalizedSender = normalized,
                        displayName = displayName,
                        displayTitle = displayTitle,
                        avatarInitials = computeInitials(displayTitle),
                        formattedTime = fastFormatTime(sms.timestamp),
                        body = sms.body,
                        timestamp = sms.timestamp,
                        category = classification.category,
                        isSavedContact = contact != null,
                        isBlockedSender = isBlocked,
                        reason = classification.reason,
                        otpCode = classification.otpCode,
                        isRead = sms.isRead
                    )
                )
            }

            for (tracked in trackedSms) {
                val alreadyPresent = smsRecords.any { existing ->
                    abs(existing.timestamp - tracked.timestamp) <= 20_000L &&
                        PhoneNumberNormalizer.numbersMatch(existing.sender, tracked.sender) &&
                        existing.body == tracked.body
                }
                if (alreadyPresent) continue

                val contact = contactIndex.find(tracked.sender)
                val isBlocked = lookupBlockRule(tracked.sender) != null
                val manualEntry = classifiedIndex.find(tracked.sender)

                val classification = ClassificationEngine.classifySms(
                    sender = tracked.sender,
                    body = tracked.body,
                    isSavedContact = contact != null,
                    contactName = contact?.name,
                    isExplicitlyBlocked = isBlocked,
                    manualCategory = manualEntry?.let { NumberCategory.fromNameOrDefault(it.categoryName) },
                    manualLabel = manualEntry?.customLabel?.takeIf { it.isNotBlank() }
                )

                val displayName = classification.displayLabel ?: contact?.name
                val displayTitle = displayName?.takeIf { it.isNotBlank() } ?: tracked.sender

                smsRecords.add(
                    SmsRecord(
                        id = -tracked.id,
                        sender = tracked.sender,
                        normalizedSender = tracked.normalizedSender,
                        displayName = displayName,
                        displayTitle = displayTitle,
                        avatarInitials = computeInitials(displayTitle),
                        formattedTime = fastFormatTime(tracked.timestamp),
                        body = tracked.body,
                        timestamp = tracked.timestamp,
                        category = classification.category,
                        isSavedContact = contact != null,
                        isBlockedSender = isBlocked,
                        reason = classification.reason,
                        otpCode = classification.otpCode,
                        isRead = false
                    )
                )
            }
            smsRecords.sortByDescending { it.timestamp }

            // 4. Single-pass pre-aggregation for badge & dashboard counts
            var callSpam = 0
            var callBusiness = 0
            var callContact = 0
            var callBlocked = 0
            for (c in callRecords) {
                when (c.category) {
                    NumberCategory.SPAM -> callSpam++
                    NumberCategory.BUSINESS -> callBusiness++
                    NumberCategory.CONTACT -> callContact++
                    NumberCategory.UNKNOWN -> Unit
                }
                if (c.status == CallDirectionStatus.BLOCKED || c.status == CallDirectionStatus.REJECTED || c.isBlockedNumber) {
                    callBlocked++
                }
            }

            var smsSpam = 0
            var smsBusiness = 0
            var smsContact = 0
            var smsUnknown = 0
            for (s in smsRecords) {
                when (s.category) {
                    NumberCategory.SPAM -> smsSpam++
                    NumberCategory.BUSINESS -> smsBusiness++
                    NumberCategory.CONTACT -> smsContact++
                    NumberCategory.UNKNOWN -> smsUnknown++
                }
            }

            DashboardSnapshot(
                contacts = contactRecords,
                calls = callRecords,
                smsMessages = smsRecords,
                stats = DashboardStats(
                    blockedCalls = callBlocked,
                    spamTotal = callSpam + smsSpam,
                    businessTotal = callBusiness + smsBusiness,
                    contactsTotal = contactRecords.size
                ),
                callCounts = CallFilterCounts(
                    all = callRecords.size,
                    spam = callSpam,
                    business = callBusiness,
                    contact = callContact,
                    blocked = callBlocked
                ),
                smsCounts = SmsFilterCounts(
                    all = smsRecords.size,
                    spam = smsSpam,
                    business = smsBusiness,
                    contact = smsContact,
                    unknown = smsUnknown
                ),
                vipContactsCount = vipContactsCount
            )
        }
    }

    private fun findMatchingBlockRule(
        rawNumber: String?,
        blockedList: List<BlockedNumberEntity>
    ): BlockedNumberEntity? {
        if (PhoneNumberNormalizer.isPrivateOrEmpty(rawNumber)) return null
        return blockedList.firstOrNull { rule ->
            if (rule.isPrefix) {
                PhoneNumberNormalizer.matchesPrefixRule(rawNumber, rule.normalizedNumber)
            } else {
                PhoneNumberNormalizer.numbersMatch(rule.normalizedNumber, rawNumber)
            }
        }
    }

    private fun computeInitials(text: String): String {
        val trimmed = text.trim()
        if (trimmed.isEmpty()) return "#"
        var first: Char? = null
        var second: Char? = null
        var inWord = false
        for (ch in trimmed) {
            if (ch.isWhitespace()) {
                inWord = false
            } else if (!inWord) {
                inWord = true
                if (first == null) first = ch else if (second == null) {
                    second = ch
                    break
                }
            }
        }
        return when {
            first != null && second != null && (first.isLetter() || second.isLetter()) ->
                "${first.uppercaseChar()}${second.uppercaseChar()}"
            first != null && first.isLetter() ->
                trimmed.take(2).uppercase()
            else -> "#"
        }
    }
}

/**
 * O(1) lookup table for phone numbers and alphanumeric senders,
 * supporting both exact normalized match and trailing-8-digits match for country codes.
 */
private class FastNumberIndex<T>(
    items: List<T>,
    keyExtractor: (T) -> String
) {
    private val exactMap = HashMap<String, T>(items.size * 2)
    private val tail8Map = HashMap<String, T>(items.size * 2)

    init {
        for (item in items) {
            val normalized = PhoneNumberNormalizer.normalize(keyExtractor(item))
            if (normalized.isEmpty()) continue
            exactMap.putIfAbsent(normalized, item)
            if (!PhoneNumberNormalizer.isAlphanumericSender(normalized)) {
                val digits = PhoneNumberNormalizer.digitsOnly(normalized)
                if (digits.length >= 8) {
                    tail8Map.putIfAbsent(digits.takeLast(8), item)
                }
            }
        }
    }

    fun find(rawNumber: String?): T? {
        val normalized = PhoneNumberNormalizer.normalize(rawNumber)
        if (normalized.isEmpty()) return null
        exactMap[normalized]?.let { return it }
        if (!PhoneNumberNormalizer.isAlphanumericSender(normalized)) {
            val digits = PhoneNumberNormalizer.digitsOnly(normalized)
            if (digits.length >= 8) {
                tail8Map[digits.takeLast(8)]?.let { return it }
            }
        }
        return null
    }
}

const val MAX_GROUP_NAME_LENGTH = 30
