package com.example.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.*
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import java.util.UUID

data class StageReminder(
    val orderId: String,
    val poNumber: String,
    val buyerName: String,
    val type: String, // "SAMPLE_SENT_DELAY", "PRODUCTION_DELAY", "UNPAID_ESC"
    val title: String,
    val message: String,
    val isCritical: Boolean
)

data class ExpiryNotification(
    val docId: String,
    val docType: String,
    val docNumber: String,
    val orderId: String,
    val poNumber: String,
    val buyerName: String,
    val daysLeft: Int,
    val warningText: String,
    val escalationEmail: String? = null,
    val type: String // "30_DAYS", "7_DAYS", "1_DAY", "EXPIRED", "ESCALATED"
)

data class ShippingReadinessChecklist(
    val hasLc: Boolean,
    val hasUnexpiredTestReport: Boolean,
    val hasPackingList: Boolean,
    val hasBillOfLading: Boolean,
    val missingItems: List<String>
) {
    val isReady: Boolean get() = missingItems.isEmpty()
}

@OptIn(ExperimentalCoroutinesApi::class)
class CrmViewModel(application: Application) : AndroidViewModel(application) {
    private val repository = CrmRepository(application)

    private val prefs = application.getSharedPreferences("crm_prefs", android.content.Context.MODE_PRIVATE)

    val isOnboardingCompleted = MutableStateFlow(prefs.getBoolean("onboarding_completed", false))
    val currentUserRole = MutableStateFlow(prefs.getString("user_role", null)) // "Admin", "SalesExec", "Merchandiser", "Supervisor", "Buyer"
    val currentUserName = MutableStateFlow(prefs.getString("user_name", null)) // e.g. "Rashed", "Sharmin", "Nadia"

    fun completeOnboarding() {
        prefs.edit().putBoolean("onboarding_completed", true).apply()
        isOnboardingCompleted.value = true
    }

    fun registerUser(userName: String, pass: String, role: String): Boolean {
        val trimmed = userName.trim()
        if (trimmed.isEmpty() || pass.isEmpty()) return false
        val key = "auth_user_${trimmed.lowercase()}"
        if (prefs.contains(key)) {
            return false // Already exists
        }
        prefs.edit()
            .putString(key, "$pass|$role|$trimmed")
            .apply()
        return true
    }

    fun loginWithCredentials(userName: String, pass: String): String? {
        val trimmed = userName.trim()
        if (trimmed.isEmpty() || pass.isEmpty()) return "Please enter both credentials."
        val key = "auth_user_${trimmed.lowercase()}"
        if (!prefs.contains(key)) {
            return "Username is not registered. Please sign up."
        }
        val data = prefs.getString(key, "") ?: ""
        val parts = data.split("|")
        if (parts.size >= 3) {
            val savedPass = parts[0]
            val role = parts[1]
            val actualName = parts[2]
            if (savedPass == pass) {
                loginAs(role, actualName)
                return null // Success
            } else {
                return "Incorrect password. Please try again."
            }
        }
        return "Internal credential mismatch."
    }

    fun loginAs(role: String, userName: String) {
        prefs.edit().putString("user_role", role).putString("user_name", userName).apply()
        currentUserRole.value = role
        currentUserName.value = userName
    }

    fun logout() {
        prefs.edit().remove("user_role").remove("user_name").apply()
        currentUserRole.value = null
        currentUserName.value = null
        selectedOrderId.value = null
        selectedSampleIdForTracking.value = null
    }

    fun resetOnboarding() {
        prefs.edit().putBoolean("onboarding_completed", false).remove("user_role").remove("user_name").apply()
        isOnboardingCompleted.value = false
        currentUserRole.value = null
        currentUserName.value = null
        selectedOrderId.value = null
        selectedSampleIdForTracking.value = null
    }

    val isOnline = repository.isOnline
    val syncToast = repository.showSyncToast
    val pendingSyncQueueList = repository.syncQueueFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    // Search and filter states
    val searchQuery = MutableStateFlow("")
    val stageFilter = MutableStateFlow<Int?>(null) // null = show all
    val overdueOnlyFilter = MutableStateFlow(false)

    // Document Hub Search and Filter States
    val documentSearchQuery = MutableStateFlow("")
    val documentFilterType = MutableStateFlow("all")
    val documentFilterExpiryStatus = MutableStateFlow("all")

    // Selection
    val selectedOrderId = MutableStateFlow<String?>(null)
    val selectedSampleIdForTracking = MutableStateFlow<String?>(null)

    init {
        viewModelScope.launch {
            repository.seedMockDataIfEmpty()
        }
    }

    // Orders Flow with Search and Filters applied
    val ordersList: StateFlow<List<OrderEntity>> = combine(
        repository.allOrdersFlow,
        searchQuery,
        stageFilter,
        overdueOnlyFilter
    ) { orders, query, stage, overdueOnly ->
        var list = orders
        if (query.isNotEmpty()) {
            list = list.filter {
                it.buyerName.contains(query, ignoreCase = true) ||
                        it.poNumber.contains(query, ignoreCase = true)
            }
        }
        if (stage != null) {
            list = list.filter { it.stage == stage }
        }
        if (overdueOnly) {
            val today = System.currentTimeMillis()
            list = list.filter {
                it.targetShipDate < today && it.stage < 8 // Past finish date and not shipped yet
            }
        }
        list
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    // Current selected Order Flow
    val selectedOrder: StateFlow<OrderEntity?> = selectedOrderId
        .flatMapLatest { id ->
            if (id == null) flowOf(null) else repository.getOrderById(id)
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = null
        )

    // Selected Order related flows
    val selectedOrderSamples: StateFlow<List<SampleEntity>> = selectedOrderId
        .flatMapLatest { id ->
            if (id == null) flowOf(emptyList()) else repository.getSamplesForOrder(id)
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    val selectedOrderSpecs: StateFlow<List<SpecEntity>> = selectedOrderId
        .flatMapLatest { id ->
            if (id == null) flowOf(emptyList()) else repository.getSpecsForOrder(id)
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    val selectedOrderDocs: StateFlow<List<DocumentEntity>> = selectedOrderId
        .flatMapLatest { id ->
            if (id == null) flowOf(emptyList()) else repository.getDocumentsForOrder(id)
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    val selectedOrderTimeline: StateFlow<List<TimelineEventEntity>> = selectedOrderId
        .flatMapLatest { id ->
            if (id == null) flowOf(emptyList()) else repository.getTimelineForOrder(id)
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    // Combined critical document alerts (across ALL orders for Dashboard calendar component)
    private val _criticalDocumentAlerts = MutableStateFlow<List<Pair<OrderEntity, DocumentEntity>>>(emptyList())
    val criticalDocumentAlerts: StateFlow<List<Pair<OrderEntity, DocumentEntity>>> = _criticalDocumentAlerts.asStateFlow()

    fun getProgrammaticType(type: String): String {
        val t = type.lowercase().trim()
        return when {
            t.contains("lc") || t == "lc" || t.contains("credit") -> "lc"
            t.contains("pi") || t == "pi" || t.contains("proforma") -> "pi"
            t.contains("test") || t.contains("gots") || t.contains("oeko") || t == "test_report" || t.contains("report") -> "test_report"
            t.contains("gsp") || t == "gsp_certificate" -> "gsp_certificate"
            t.contains("packing") || t == "packing_list" -> "packing_list"
            t.contains("bl") || t.contains("lading") || t == "bill_of_lading" -> "bill_of_lading"
            t.contains("insurance") || t == "insurance" -> "insurance"
            else -> "other"
        }
    }

    val allDocuments: StateFlow<List<DocumentEntity>> = repository.getAllDocumentsFlow().stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    // Derived filtered documents state for search and filter:
    val filteredDocuments: StateFlow<List<DocumentEntity>> = combine(
        allDocuments,
        documentSearchQuery,
        documentFilterType,
        documentFilterExpiryStatus
    ) { docs, query, filterType, filterExpiry ->
        val today = System.currentTimeMillis()
        docs.filter { doc ->
            // Search match across numbers (lcNumber, blNumber, certificateNumber, doc.type)
            val matchQuery = if (query.isEmpty()) true else {
                (doc.lcNumber?.contains(query, ignoreCase = true) == true) ||
                (doc.blNumber?.contains(query, ignoreCase = true) == true) ||
                (doc.certificateNumber?.contains(query, ignoreCase = true) == true) ||
                (doc.type.contains(query, ignoreCase = true)) ||
                (doc.issuingBank?.contains(query, ignoreCase = true) == true) ||
                (doc.standard?.contains(query, ignoreCase = true) == true)
            }

            // Exclude checklist placeholders (display uploaded docs only)
            val isDocFile = !doc.isRequiredCheck

            // Filter type
            val matchType = if (filterType == "all") true else {
                getProgrammaticType(doc.type) == filterType
            }

            // Filter expiry status
            val matchExpiry = when (filterExpiry) {
                "all" -> true
                "expired" -> doc.expiryDate in 1 until today
                "expiring_7" -> doc.expiryDate in today..(today + 7 * 24 * 3600 * 1000L)
                "exps_30" -> doc.expiryDate in today..(today + 30 * 24 * 3600 * 1000L)
                "valid" -> doc.expiryDate > today + 7 * 24 * 3600 * 1000L || doc.expiryDate == 0L
                else -> true
            }

            matchQuery && isDocFile && matchType && matchExpiry
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    // Expiry Reminder Engine results (Simulating at 9 AM daily)
    val expiryBanners: StateFlow<List<ExpiryNotification>> = combine(
        allDocuments,
        repository.allOrdersFlow
    ) { docs, orders ->
        val list = mutableListOf<ExpiryNotification>()
        val today = System.currentTimeMillis()
        val oneDayMs = 24 * 3600 * 1000L
        
        docs.forEach { doc ->
            // Skip checks (flags) and already acknowledged ones!
            if (!doc.isRequiredCheck && doc.expiryDate > 0L && !doc.acknowledged) {
                val order = orders.find { it.id == doc.orderId }
                if (order != null) {
                    val daysLeft = ((doc.expiryDate - today) / oneDayMs).toInt()
                    
                    val docNo = doc.lcNumber ?: doc.blNumber ?: doc.certificateNumber ?: "N/A"
                    val docName = doc.type
                    
                    when {
                        // Escalated (passed and > 7 days passed)
                        daysLeft < -7 -> {
                            list.add(
                                ExpiryNotification(
                                    docId = doc.id,
                                    docType = docName,
                                    docNumber = docNo,
                                    orderId = order.id,
                                    poNumber = order.poNumber,
                                    buyerName = order.buyerName,
                                    daysLeft = daysLeft,
                                    warningText = "Escalated to Admin: '${docName}' (${docNo}) expired ${-daysLeft} days ago!",
                                    escalationEmail = "manager@rashedstitch.com",
                                    type = "ESCALATED"
                                )
                            )
                        }
                        // Expired (passed, within 7 days)
                        daysLeft in -7..-1 -> {
                            list.add(
                                ExpiryNotification(
                                    docId = doc.id,
                                    docType = docName,
                                    docNumber = docNo,
                                    orderId = order.id,
                                    poNumber = order.poNumber,
                                    buyerName = order.buyerName,
                                    daysLeft = daysLeft,
                                    warningText = "EXPIRED: '${docName}' (${docNo}) has expired! Please upload a new doc within ${7 + daysLeft} days before Admin Escalation.",
                                    type = "EXPIRED"
                                )
                            )
                        }
                        // 1 day before
                        daysLeft in 0..1 -> {
                            list.add(
                                ExpiryNotification(
                                    docId = doc.id,
                                    docType = docName,
                                    docNumber = docNo,
                                    orderId = order.id,
                                    poNumber = order.poNumber,
                                    buyerName = order.buyerName,
                                    daysLeft = daysLeft,
                                    warningText = "URGENT COMPLIANCE: '${docName}' (${docNo}) expires in ${daysLeft} days!",
                                    type = "1_DAY"
                                )
                            )
                        }
                        // 7 days before
                        daysLeft in 2..7 -> {
                            list.add(
                                ExpiryNotification(
                                    docId = doc.id,
                                    docType = docName,
                                    docNumber = docNo,
                                    orderId = order.id,
                                    poNumber = order.poNumber,
                                    buyerName = order.buyerName,
                                    daysLeft = daysLeft,
                                    warningText = "COMPLIANCE REMINDER: '${docName}' (${docNo}) expires in ${daysLeft} days.",
                                    type = "7_DAYS"
                                )
                            )
                        }
                        // 30 days or less (e.g. 8 to 30 days)
                        daysLeft in 8..30 -> {
                            list.add(
                                ExpiryNotification(
                                    docId = doc.id,
                                    docType = docName,
                                    docNumber = docNo,
                                    orderId = order.id,
                                    poNumber = order.poNumber,
                                    buyerName = order.buyerName,
                                    daysLeft = daysLeft,
                                    warningText = "UPCOMING EXPIRY: '${docName}' (${docNo}) expires in ${daysLeft} days.",
                                    type = "30_DAYS"
                                )
                            )
                        }
                    }
                }
            }
        }
        // Group or sort so escalated / expired / urgent show up first!
        list.sortedWith(compareBy({ it.type == "ESCALATED" }, { it.type == "1_DAY" }, { it.type == "EXPIRED" }, { it.daysLeft }))
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    fun checkShippingReadiness(orderId: String, docs: List<DocumentEntity>): ShippingReadinessChecklist {
        val today = System.currentTimeMillis()
        var hasLc = false
        var hasUnexpiredTestReport = false
        var hasPackingList = false
        var hasBillOfLading = false
        val missing = mutableListOf<String>()

        docs.forEach { doc ->
            if (!doc.isRequiredCheck) {
                val progType = getProgrammaticType(doc.type)
                when (progType) {
                    "lc" -> hasLc = true
                    "test_report" -> {
                        if (doc.expiryDate == 0L || doc.expiryDate >= today) {
                            hasUnexpiredTestReport = true
                        }
                    }
                    "packing_list" -> hasPackingList = true
                    "bill_of_lading" -> hasBillOfLading = true
                }
            }
        }

        if (!hasLc) missing.add("Letter of Credit (LC)")
        if (!hasUnexpiredTestReport) missing.add("Valid / Unexpired Test Report")
        if (!hasPackingList) missing.add("Packing List")
        if (!hasBillOfLading) missing.add("Bill of Lading")

        return ShippingReadinessChecklist(
            hasLc = hasLc,
            hasUnexpiredTestReport = hasUnexpiredTestReport,
            hasPackingList = hasPackingList,
            hasBillOfLading = hasBillOfLading,
            missingItems = missing
        )
    }

    // 9 RMG Stages Automatic Elapsed-Time Alerts Rule Engine
    val stageReminders: StateFlow<List<StageReminder>> = repository.allOrdersFlow
        .map { orders ->
            val today = System.currentTimeMillis()
            val list = mutableListOf<StageReminder>()
            orders.forEach { order ->
                val elapsedMs = today - order.stageChangedAt
                
                // Rule 1: Sample Sent (3) > 7 days elapsed -> reminder
                if (order.stage == 3) {
                    val daysElapsed = elapsedMs / (24 * 3600 * 1000L)
                    if (daysElapsed >= 7) {
                        list.add(
                            StageReminder(
                                orderId = order.id,
                                poNumber = order.poNumber,
                                buyerName = order.buyerName,
                                type = "SAMPLE_SENT_DELAY",
                                title = "Sample Approval Overdue",
                                message = "DHL sample dispatched $daysElapsed days ago for PO ${order.poNumber} but status is still pending buyer approval.",
                                isCritical = true
                            )
                        )
                    }
                }
                
                // Rule 2: In Production (6), today > planned finish date but % complete < 90% (Standard)
                if (order.stage == 6 && today > order.targetShipDate && order.productionProgress < 90) {
                    list.add(
                        StageReminder(
                            orderId = order.id,
                            poNumber = order.poNumber,
                            buyerName = order.buyerName,
                            type = "PRODUCTION_DELAY",
                            title = "Critical Production Delay",
                            message = "PO ${order.poNumber} is behind schedule. Target ship date has passed, but completion is only ${order.productionProgress}%.",
                            isCritical = true
                        )
                    )
                }
                
                // Rule 3: Shipped (8) but no Paid (9) within 30 days
                if (order.stage == 8) {
                    val daysElapsed = elapsedMs / (24 * 3600 * 1000L)
                    if (daysElapsed >= 30) {
                        list.add(
                            StageReminder(
                                orderId = order.id,
                                poNumber = order.poNumber,
                                buyerName = order.buyerName,
                                type = "UNPAID_ESC",
                                title = "Payment Escalate to Finance",
                                message = "PO ${order.poNumber} shipped $daysElapsed days ago. Escalated to finance department for immediate balance payment.",
                                isCritical = true
                            )
                        )
                    }
                }

                // Module D - Headline 2: Planned vs actual alert engine
                if (order.plannedEndDate > 0L && today > order.plannedEndDate && order.productionProgress < 90) {
                    val isSnoozed = today < order.snoozeAlertUntil
                    if (!isSnoozed) {
                        list.add(
                            StageReminder(
                                orderId = order.id,
                                poNumber = order.poNumber,
                                buyerName = order.buyerName,
                                type = "PLANNED_VS_ACTUAL_DELAY",
                                title = "Planned Production Target Overdue",
                                message = "Planned end date (${java.text.SimpleDateFormat("MMM dd, yyyy", java.util.Locale.getDefault()).format(java.util.Date(order.plannedEndDate))}) exceeded, but completion is only ${order.productionProgress}%!",
                                isCritical = true
                            )
                        )
                    }
                }

                // Module D - Headline 3: QC Check Failed Escalation
                if (order.qcStatus == "Fail") {
                    list.add(
                        StageReminder(
                            orderId = order.id,
                            poNumber = order.poNumber,
                            buyerName = order.buyerName,
                            type = "QC_FAILED_ALERT",
                            title = "High-Priority QC Rejection",
                            message = "Quality Check Failed: \"${order.qcFailReason}\". Blocked stage progression. Defect photo attached.",
                            isCritical = true
                        )
                    )
                }

                // Module D - Headline 4: Shipping timeline with ETA reminders
                if (order.etdDate > 0L) {
                    val sevenDaysMs = 7 * 24 * 3600 * 1000L
                    val etaThreeDaysMs = 3 * 24 * 3600 * 1000L
                    
                    // Reminder 1: 7 days before ETD -> Prepare BL, test reports, packing list
                    if (today >= order.etdDate - sevenDaysMs && today < order.etdDate && order.stage < 8) {
                        list.add(
                            StageReminder(
                                orderId = order.id,
                                poNumber = order.poNumber,
                                buyerName = order.buyerName,
                                type = "ETD_REMINDER_7_DAYS",
                                title = "Pre-Shipment Warning (7d to ETD)",
                                message = "Prepare BL, test reports, packing list for PO ${order.poNumber}.",
                                isCritical = false
                            )
                        )
                    }
                    
                    // Reminder 2: On ETD date -> Vessel departed? Update BL number
                    val isSameDayETD = today >= order.etdDate && today < order.etdDate + (24 * 3600 * 1000L)
                    if (isSameDayETD && order.stage < 8 && order.blNumber.isEmpty()) {
                        list.add(
                            StageReminder(
                                orderId = order.id,
                                poNumber = order.poNumber,
                                buyerName = order.buyerName,
                                type = "ETD_REMINDER_TODAY",
                                title = "ETD Check: Vessel Departed?",
                                message = "Today is estimated ETD. Vessel departed? Please update BL number.",
                                isCritical = true
                            )
                        )
                    }
                    
                    // Reminder 3: 3 days before ETA -> Notify buyer's customs agent
                    if (order.etaDate > 0L && today >= order.etaDate - etaThreeDaysMs && today < order.etaDate && order.stage < 9) {
                        list.add(
                            StageReminder(
                                orderId = order.id,
                                poNumber = order.poNumber,
                                buyerName = order.buyerName,
                                type = "ETA_REMINDER_3_DAYS",
                                title = "Arrival Warning: 3rd Day to ETA",
                                message = "Vessel arrival in 3 days. Notify buyer’s customs agent.",
                                isCritical = false
                            )
                        )
                    }
                }
            }
            list
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    fun refreshDashboardAlerts() {
        viewModelScope.launch {
            _criticalDocumentAlerts.value = repository.getCritialDocumentAlerts()
        }
    }

    // Actions
    fun dismissToast() {
        repository.dismissSyncToast()
    }

    fun toggleNetworkSim() {
        repository.toggleOnlineMode(viewModelScope)
    }

    fun triggerManualSync() {
        viewModelScope.launch {
            repository.triggerSync()
        }
    }

    fun selectOrder(orderId: String?) {
        selectedOrderId.value = orderId
    }

    fun resolveSyncConflict(orderId: String, keepLocal: Boolean) {
        viewModelScope.launch {
            repository.resolveOrderConflict(orderId, keepLocal)
        }
    }

    fun simulateConflictOnFirstOrder() {
        viewModelScope.launch {
            val orders = ordersList.value
            if (orders.isNotEmpty()) {
                val targetId = orders.first().id
                repository.setOrderSyncStatus(targetId, "conflict")
            }
        }
    }

    fun createOrder(
        buyerName: String,
        poNumber: String,
        targetShipDate: Long,
        totalQty: Int,
        amount: Double,
        fabricGsm: Int,
        colorPms: String,
        sizeSpecs: String,
        trims: String,
        wash: String,
        packaging: String,
        creator: String
    ) {
        viewModelScope.launch {
            val orderId = UUID.randomUUID().toString()
            val order = OrderEntity(
                id = orderId,
                buyerName = buyerName,
                poNumber = poNumber,
                stage = 1, // Inquiry
                targetShipDate = targetShipDate,
                totalQty = totalQty,
                amount = amount
            )
            val spec = SpecEntity(
                orderId = orderId,
                version = 1,
                fabricGsm = fabricGsm,
                colorPms = colorPms,
                sizeMeasurements = sizeSpecs,
                trimDetails = trims,
                washType = wash,
                packagingDetails = packaging,
                approved = false,
                createdBy = creator
            )
            repository.insertCustomOrder(order, spec)
        }
    }

    fun updateStage(
        orderId: String, 
        nextStage: Int, 
        userName: String,
        note: String? = null,
        trackingNo: String? = null,
        photoUri: String? = null,
        poFile: String? = null,
        blNo: String? = null,
        vessel: String? = null
    ) {
        viewModelScope.launch {
            repository.updateOrderStage(orderId, nextStage, userName, note, trackingNo, photoUri, poFile, blNo, vessel)
        }
    }

    fun updateProgress(orderId: String, progress: Int, userName: String = "Nadia") {
        viewModelScope.launch {
            repository.updateProductionProgress(orderId, progress, userName)
        }
    }

    fun snoozeOrderAlert(orderId: String) {
        viewModelScope.launch {
            repository.snoozeOrderAlert(orderId)
        }
    }

    fun insertTimelineNote(orderId: String, content: String, userName: String = "Sharmin") {
        viewModelScope.launch {
            repository.insertTimelineNote(orderId, content, userName)
        }
    }

    fun updateQcState(
        orderId: String, 
        status: String, 
        reportUrl: String?, 
        userName: String, 
        failReason: String = "", 
        defectPhotoUri: String? = null
    ) {
        viewModelScope.launch {
            repository.updateQcStatus(orderId, status, reportUrl, userName, failReason, defectPhotoUri)
        }
    }

    fun updateShipment(
        orderId: String, 
        bl: String, 
        vessel: String, 
        customs: Boolean,
        etdDate: Long = 0L,
        etaDate: Long = 0L
    ) {
        viewModelScope.launch {
            repository.updateShipmentDetails(orderId, bl, vessel, customs, etdDate, etaDate)
        }
    }

    fun addSampleStatus(orderId: String, status: String, newRevision: Boolean, revisionNum: Int, notes: String, userName: String) {
        viewModelScope.launch {
            val nextRev = if (newRevision) revisionNum + 1 else revisionNum
            val uuid = UUID.randomUUID().toString()
            val sample = SampleEntity(
                id = uuid,
                orderId = orderId,
                revision = nextRev,
                status = status,
                qrCode = "https://track.stitchcrm.com/s/$uuid",
                shortLink = "https://bit.ly/ST-${uuid.take(6).uppercase()}",
                notes = notes
            )
            repository.insertSample(sample, userName, notes = notes)
        }
    }

    fun updateSampleStatus(sampleId: String, newStatus: String, photoUri: String?, notes: String, userName: String) {
        viewModelScope.launch {
            repository.updateSampleStatus(sampleId, newStatus, photoUri, notes, userName)
        }
    }

    fun createSampleRevision(sampleId: String, notes: String, userName: String) {
        viewModelScope.launch {
            repository.createSampleRevision(sampleId, notes, userName)
        }
    }

    fun getSampleStatusLabel(status: String): String {
        return repository.getSampleStatusLabel(status)
    }

    fun getStatusHistoryForSample(sampleId: String): Flow<List<SampleStatusHistoryEntity>> {
        return repository.getStatusHistoryForSample(sampleId)
    }

    fun getSampleByIdFlow(sampleId: String): Flow<SampleEntity?> {
        return repository.getSampleByIdFlow(sampleId)
    }

    fun createSpecRevision(spec: SpecEntity, userName: String) {
        viewModelScope.launch {
            repository.insertSpec(spec, userName)
        }
    }

    fun markSpecAsFinal(spec: SpecEntity, userName: String) {
        viewModelScope.launch {
            val updated = spec.copy(approved = true)
            repository.insertSpec(updated, userName)
            repository.addTimelineEvent(
                orderId = spec.orderId,
                eventType = "spec_update",
                content = "📣 Spec v${spec.version} final – ready for production",
                userName = userName
            )
        }
    }

    fun createSpecRevisionWithTimeline(
        oldSpec: SpecEntity?,
        newSpec: SpecEntity,
        changeReason: String,
        userName: String
    ) {
        viewModelScope.launch {
            repository.insertSpec(newSpec, userName)
            
            val diffs = mutableListOf<String>()
            if (oldSpec != null) {
                if (oldSpec.fabricGsm != newSpec.fabricGsm) {
                    diffs.add("Fabric weight changed from ${oldSpec.fabricGsm} to ${newSpec.fabricGsm} GSM")
                }
                if (oldSpec.fabricComposition != newSpec.fabricComposition) {
                    diffs.add("Composition changed from '${oldSpec.fabricComposition}' to '${newSpec.fabricComposition}'")
                }
                if (oldSpec.colorPms != newSpec.colorPms) {
                    diffs.add("Color changed from '${oldSpec.colorPms}' to '${newSpec.colorPms}'")
                }
                if (oldSpec.washType != newSpec.washType) {
                    diffs.add("Wash type changed from '${oldSpec.washType}' to '${newSpec.washType}'")
                }
                if (oldSpec.sizeMeasurements != newSpec.sizeMeasurements) {
                    diffs.add("Sizing measurements updated")
                }
                if (oldSpec.trimDetails != newSpec.trimDetails) {
                    diffs.add("Trims updated")
                }
                if (oldSpec.printArtworkUrl != newSpec.printArtworkUrl) {
                    diffs.add("Artwork URL changed")
                }
                if (oldSpec.packagingDetails != newSpec.packagingDetails) {
                    diffs.add("Packaging changed")
                }
            } else {
                diffs.add("Initial specifications setup")
            }
            
            val diffSummary = if (diffs.isEmpty()) "No major spec fields changed" else diffs.joinToString(", ")
            val updateText = "✏️ Spec updated to Version v${newSpec.version} by $userName. Detail changes: $diffSummary. Reason/Comments: \"${changeReason.ifBlank { "Routine updates" }}\""
            
            repository.addTimelineEvent(
                orderId = newSpec.orderId,
                eventType = "spec_update",
                content = updateText,
                userName = userName
            )
        }
    }

    fun addTimelineComment(orderId: String, content: String, userName: String, audioUri: String? = null, photoUri: String? = null) {
        viewModelScope.launch {
            repository.addComment(orderId, content, userName, audioUri, photoUri)
        }
    }

    fun addDocumentExpiry(orderId: String, type: String, expiryDate: Long, userName: String) {
        viewModelScope.launch {
            val doc = DocumentEntity(
                orderId = orderId,
                type = type,
                expiryDate = expiryDate,
                isRequiredCheck = false,
                isChecked = false
            )
            repository.uploadDoc(doc, userName)
            refreshDashboardAlerts()
        }
    }

    fun addDetailedDocument(
        orderId: String,
        type: String, // lowercase or label
        expiryDate: Long,
        lcNumber: String? = null,
        issuingBank: String? = null,
        amount: Double? = null,
        standard: String? = null,
        certificateNumber: String? = null,
        blNumber: String? = null,
        vesselName: String? = null,
        etd: Long? = null,
        fileUri: String? = null,
        userName: String = "Sharmin"
    ) {
        viewModelScope.launch {
            val timestamp = System.currentTimeMillis()
            val progType = getProgrammaticType(type)
            val mockCloudStorageUri = "orders/$orderId/docs/${progType}_$timestamp"
            
            val doc = DocumentEntity(
                orderId = orderId,
                type = type,
                fileUri = mockCloudStorageUri,
                expiryDate = expiryDate,
                lcNumber = lcNumber,
                issuingBank = issuingBank,
                amount = amount,
                standard = standard,
                certificateNumber = certificateNumber,
                blNumber = blNumber,
                vesselName = vesselName,
                etd = etd,
                isRequiredCheck = false,
                isChecked = true,
                acknowledged = false
            )
            repository.uploadDoc(doc, userName)
            refreshDashboardAlerts()
        }
    }

    fun acknowledgeDocument(docId: String) {
        viewModelScope.launch {
            val doc = allDocuments.value.find { it.id == docId }
            if (doc != null) {
                repository.uploadDoc(doc.copy(acknowledged = true), "Sharmin")
                refreshDashboardAlerts()
            }
        }
    }

    fun deleteDocument(docId: String) {
        viewModelScope.launch {
            repository.deleteDocument(docId)
            refreshDashboardAlerts()
        }
    }

    fun updateStageWithOverride(orderId: String, stage: Int, reason: String, userName: String) {
        viewModelScope.launch {
            repository.updateOrderStage(orderId, stage, userName, note = "Compliance Check Override: $reason")
            refreshDashboardAlerts()
        }
    }

    fun toggleDocumentCheck(docId: String, isChecked: Boolean, orderId: String, docType: String, userName: String) {
        viewModelScope.launch {
            repository.updateDocumentCheck(docId, isChecked, orderId, docType, userName)
        }
    }
}
