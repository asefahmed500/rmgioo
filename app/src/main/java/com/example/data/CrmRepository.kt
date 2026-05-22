package com.example.data

import android.content.Context
import androidx.room.Room
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.Date
import java.util.UUID

class CrmRepository(context: Context) {
    private val database = AppDatabase.getDatabase(context)
    private val orderDao = database.orderDao()
    private val sampleDao = database.sampleDao()
    private val specDao = database.specDao()
    private val documentDao = database.documentDao()
    private val timelineDao = database.timelineEventDao()
    private val syncQueueDao = database.syncQueueDao()

    private val _isOnline = MutableStateFlow(true)
    val isOnline: StateFlow<Boolean> = _isOnline.asStateFlow()

    private val _showSyncToast = MutableStateFlow<String?>(null)
    val showSyncToast: StateFlow<String?> = _showSyncToast.asStateFlow()

    fun dismissSyncToast() {
        _showSyncToast.value = null
    }

    // Expose flows from room
    val allOrdersFlow: Flow<List<OrderEntity>> = orderDao.getAllOrders()

    fun getOrderById(orderId: String): Flow<OrderEntity?> = orderDao.getOrderById(orderId)

    fun getSamplesForOrder(orderId: String): Flow<List<SampleEntity>> = sampleDao.getSamplesForOrder(orderId)

    fun getSpecsForOrder(orderId: String): Flow<List<SpecEntity>> = specDao.getSpecsForOrder(orderId)

    fun getDocumentsForOrder(orderId: String): Flow<List<DocumentEntity>> = documentDao.getDocumentsForOrder(orderId)

    fun getAllDocumentsFlow(): Flow<List<DocumentEntity>> = documentDao.getAllDocumentsFlow()

    suspend fun deleteDocument(docId: String) = withContext(Dispatchers.IO) {
        documentDao.deleteDocument(docId)
    }

    fun getTimelineForOrder(orderId: String): Flow<List<TimelineEventEntity>> = timelineDao.getTimelineForOrder(orderId)

    val syncQueueFlow: Flow<List<SyncQueueEntity>> = syncQueueDao.getQueueFlow()

    suspend fun getSyncQueue(): List<SyncQueueEntity> = withContext(Dispatchers.IO) {
        syncQueueDao.getQueue()
    }

    // Methods to change online mode simulated in UI
    fun toggleOnlineMode(scope: CoroutineScope) {
        val nextMode = !_isOnline.value
        _isOnline.value = nextMode
        if (nextMode) {
            // Reconnected, execute sync!
            scope.launch {
                triggerSync()
            }
        }
    }

    suspend fun insertCustomOrder(order: OrderEntity, currentSpec: SpecEntity? = null) = withContext(Dispatchers.IO) {
        orderDao.insertOrder(order)
        if (currentSpec != null) {
            specDao.insertSpec(currentSpec)
        }
        
        // Add default document checklists
        documentDao.insertDocument(DocumentEntity(orderId = order.id, type = "PI", expiryDate = order.targetShipDate - 15 * 24 * 3600 * 1000L))
        documentDao.insertDocument(DocumentEntity(orderId = order.id, type = "LC EXPIRED CHK", isRequiredCheck = true, isChecked = false))
        documentDao.insertDocument(DocumentEntity(orderId = order.id, type = "TEST REPORT CHK", isRequiredCheck = true, isChecked = false))
        documentDao.insertDocument(DocumentEntity(orderId = order.id, type = "BL ISSUED CHK", isRequiredCheck = true, isChecked = false))

        timelineDao.insertTimelineEvent(
            TimelineEventEntity(
                orderId = order.id,
                eventType = "stage_change",
                userName = "Rashed",
                content = "Order created at stage ${getStageName(order.stage)}"
            )
        )
    }

    suspend fun updateOrderStage(
        orderId: String, 
        nextStage: Int, 
        userName: String,
        note: String? = null,
        trackingNo: String? = null,
        photoUri: String? = null,
        poFile: String? = null,
        blNo: String? = null,
        vessel: String? = null
    ) = withContext(Dispatchers.IO) {
        val currentOrder = allOrdersFlow.first().find { it.id == orderId } ?: return@withContext
        val oldStage = currentOrder.stage
        
        // Build updated order copy
        var updatedOrder = currentOrder.copy(
            stage = nextStage,
            isSynced = _isOnline.value,
            stageChangedAt = System.currentTimeMillis()
        )
        
        // Fulfill required actions mapping
        if (nextStage == 3) {
            // Sample Sent
            val tracking = trackingNo ?: "DHL-MOCK-9932"
            val file = photoUri ?: "local_receipt_courier.png"
            sampleDao.insertSample(
                SampleEntity(
                    orderId = orderId,
                    revision = 1,
                    status = "Dispatched",
                    qrCode = tracking,
                    photoUrls = file,
                    notes = note ?: "Sample sent to buyer"
                )
            )
            documentDao.insertDocument(
                DocumentEntity(
                    orderId = orderId,
                    type = "Courier Receipt & Tracking Document",
                    fileUri = file
                )
            )
        } else if (nextStage == 5) {
            // Order Placed / PO Recv
            val file = poFile ?: "po_verification_file.pdf"
            documentDao.insertDocument(
                DocumentEntity(
                    orderId = orderId,
                    type = "Purchase Order (PO) Document",
                    fileUri = file
                )
            )
        } else if (nextStage == 8) {
            // Shipped
            updatedOrder = updatedOrder.copy(
                blNumber = blNo ?: "BL-MOCK-12345",
                vesselName = vessel ?: "SHIPPED VESSEL OCEAN",
                etcClearance = true
            )
        }
        
        if (_isOnline.value) {
            orderDao.insertOrder(updatedOrder)
            timelineDao.insertTimelineEvent(
                TimelineEventEntity(
                    orderId = orderId,
                    eventType = "stage_change",
                    userName = userName,
                    content = "Order moved from ${getStageName(oldStage)} to ${getStageName(nextStage)} by $userName"
                )
            )
            if (!note.isNullOrBlank()) {
                timelineDao.insertTimelineEvent(
                    TimelineEventEntity(
                        orderId = orderId,
                        eventType = "comment",
                        userName = userName,
                        content = "Transition comment: \"$note\""
                    )
                )
            }
        } else {
            orderDao.insertOrder(updatedOrder.copy(isSynced = false))
            syncQueueDao.insertQueue(
                SyncQueueEntity(
                    orderId = orderId,
                    actionType = "stage_change",
                    payload = "$oldStage->$nextStage|$userName|$note|$trackingNo|$photoUri|$poFile|$blNo|$vessel"
                )
            )
            timelineDao.insertTimelineEvent(
                TimelineEventEntity(
                    orderId = orderId,
                    eventType = "stage_change",
                    userName = userName,
                    content = "(Offline) Order moved from ${getStageName(oldStage)} to ${getStageName(nextStage)} by $userName"
                )
            )
            if (!note.isNullOrBlank()) {
                timelineDao.insertTimelineEvent(
                    TimelineEventEntity(
                        orderId = orderId,
                        eventType = "comment",
                        userName = userName,
                        content = "(Offline) Comment: \"$note\" (sync pending)"
                    )
                )
            }
        }
    }

    suspend fun updateProductionProgress(orderId: String, currentProgress: Int, userName: String = "Nadia") = withContext(Dispatchers.IO) {
        val currentOrder = allOrdersFlow.first().find { it.id == orderId } ?: return@withContext
        val oldProgress = currentOrder.productionProgress
        val updatedOrder = currentOrder.copy(
            productionProgress = currentProgress,
            productionProgressUpdatedAt = System.currentTimeMillis(),
            productionProgressUpdatedBy = userName,
            isSynced = _isOnline.value
        )
        orderDao.insertOrder(updatedOrder)
        
        if (_isOnline.value) {
            timelineDao.insertTimelineEvent(
                TimelineEventEntity(
                    orderId = orderId,
                    eventType = "stage_change",
                    userName = userName,
                    content = "Production $oldProgress% → $currentProgress% by $userName"
                )
            )
        } else {
            syncQueueDao.insertQueue(
                SyncQueueEntity(
                    orderId = orderId,
                    actionType = "production_progress",
                    payload = "$oldProgress->$currentProgress|$userName"
                )
            )
            timelineDao.insertTimelineEvent(
                TimelineEventEntity(
                    orderId = orderId,
                    eventType = "stage_change",
                    userName = userName,
                    content = "(Offline) Production $oldProgress% → $currentProgress% by $userName"
                )
            )
        }
    }

    suspend fun updateQcStatus(
        orderId: String, 
        status: String, 
        reportUrl: String?, 
        userName: String, 
        failReason: String = "", 
        defectPhotoUri: String? = null
    ) = withContext(Dispatchers.IO) {
        val currentOrder = allOrdersFlow.first().find { it.id == orderId } ?: return@withContext
        val updatedOrder = currentOrder.copy(
            qcStatus = status,
            qcReportUrl = reportUrl,
            qcFailReason = failReason,
            qcDefectPhotoUri = defectPhotoUri
        )
        orderDao.insertOrder(updatedOrder)
        
        val alertMsg = if (status == "Fail") {
            "QC Check Failed! Reason: \"$failReason\". Flagged for rework."
        } else {
            "QC Check Passed successfully."
        }
        timelineDao.insertTimelineEvent(
            TimelineEventEntity(
                orderId = orderId,
                eventType = "stage_change",
                userName = userName,
                content = alertMsg
            )
        )
    }

    suspend fun snoozeOrderAlert(orderId: String) = withContext(Dispatchers.IO) {
        val currentOrder = allOrdersFlow.first().find { it.id == orderId } ?: return@withContext
        val updatedOrder = currentOrder.copy(
            snoozeAlertUntil = System.currentTimeMillis() + 24 * 3600 * 1000L
        )
        orderDao.insertOrder(updatedOrder)
    }

    suspend fun insertTimelineNote(orderId: String, content: String, userName: String = "Sharmin") = withContext(Dispatchers.IO) {
        timelineDao.insertTimelineEvent(
            TimelineEventEntity(
                orderId = orderId,
                eventType = "comment",
                userName = userName,
                content = content
            )
        )
    }

    suspend fun updateShipmentDetails(
        orderId: String, 
        bl: String, 
        vessel: String, 
        customs: Boolean,
        etd: Long = 0L,
        eta: Long = 0L
    ) = withContext(Dispatchers.IO) {
        val currentOrder = allOrdersFlow.first().find { it.id == orderId } ?: return@withContext
        val updatedOrder = currentOrder.copy(
            blNumber = bl,
            vesselName = vessel,
            etcClearance = customs,
            etdDate = etd,
            etaDate = eta
        )
        orderDao.insertOrder(updatedOrder)
        
        val etdStr = if (etd > 0) SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(Date(etd)) else "N/A"
        val etaStr = if (eta > 0) SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(Date(eta)) else "N/A"
        
        timelineDao.insertTimelineEvent(
            TimelineEventEntity(
                orderId = orderId,
                eventType = "stage_change",
                userName = "Sharmin",
                content = "Shipping details updated: BL #$bl, Vessel/Container: $vessel, ETD: $etdStr, ETA: $etaStr, Customs clearance: $customs"
            )
        )
    }

    fun getSampleByIdFlow(sampleId: String): Flow<SampleEntity?> = sampleDao.getSampleByIdFlow(sampleId)
    fun getStatusHistoryForSample(sampleId: String): Flow<List<SampleStatusHistoryEntity>> = sampleDao.getStatusHistoryForSample(sampleId)
    fun getAllSamplesFlow(): Flow<List<SampleEntity>> = sampleDao.getAllSamplesFlow()

    suspend fun insertSample(sample: SampleEntity, userName: String, photoUri: String? = null, notes: String = "") = withContext(Dispatchers.IO) {
        val finalSample = if (sample.shortLink.isBlank()) {
            sample.copy(shortLink = "https://bit.ly/ST-${sample.id.take(6).uppercase()}")
        } else sample
        
        sampleDao.insertSample(finalSample)
        
        sampleDao.insertStatusHistory(
            SampleStatusHistoryEntity(
                sampleId = finalSample.id,
                status = finalSample.status,
                timestamp = System.currentTimeMillis(),
                photoUri = photoUri,
                notes = notes,
                isSynced = _isOnline.value
            )
        )
        
        timelineDao.insertTimelineEvent(
            TimelineEventEntity(
                orderId = finalSample.orderId,
                eventType = "sample_status",
                userName = userName,
                content = "New sample requested: '${getSampleStatusLabel(finalSample.status)}' (Revision v${finalSample.revision})."
            )
        )
    }

    suspend fun updateSampleStatus(
        sampleId: String,
        newStatus: String,
        photoUri: String?,
        notes: String,
        userName: String
    ) = withContext(Dispatchers.IO) {
        val sample = sampleDao.getSampleById(sampleId) ?: return@withContext
        val updatedSample = sample.copy(
            status = newStatus, 
            notes = notes, 
            dispatchedDate = System.currentTimeMillis(),
            photoUrls = if (photoUri != null) {
                if (sample.photoUrls.isBlank()) photoUri else "${sample.photoUrls},$photoUri"
            } else sample.photoUrls
        )

        sampleDao.insertSample(updatedSample)
        
        sampleDao.insertStatusHistory(
            SampleStatusHistoryEntity(
                sampleId = sampleId,
                status = newStatus,
                timestamp = System.currentTimeMillis(),
                photoUri = photoUri,
                notes = notes,
                isSynced = _isOnline.value
            )
        )

        if (_isOnline.value) {
            timelineDao.insertTimelineEvent(
                TimelineEventEntity(
                    orderId = sample.orderId,
                    eventType = "sample_status",
                    userName = userName,
                    content = "Sample status transitioned to '${getSampleStatusLabel(newStatus)}' (Revision v${sample.revision}). Notes: \"$notes\""
                )
            )
        } else {
            syncQueueDao.insertQueue(
                SyncQueueEntity(
                    orderId = sample.orderId,
                    actionType = "sample_update",
                    payload = "$sampleId|$newStatus|$photoUri|$notes|$userName|${System.currentTimeMillis()}"
                )
            )
            timelineDao.insertTimelineEvent(
                TimelineEventEntity(
                    orderId = sample.orderId,
                    eventType = "sample_status",
                    userName = userName,
                    content = "(Offline) Sample status updated to '${getSampleStatusLabel(newStatus)}' (sync pending)"
                )
            )
        }
    }

    suspend fun createSampleRevision(sampleId: String, notes: String, userName: String) = withContext(Dispatchers.IO) {
        val oldSample = sampleDao.getSampleById(sampleId) ?: return@withContext
        
        val rejectedOldSample = oldSample.copy(isSampleRejected = true, status = "revision_requested")
        sampleDao.insertSample(rejectedOldSample)
        
        val newRev = oldSample.revision + 1
        val newUuid = java.util.UUID.randomUUID().toString()
        val newSample = SampleEntity(
            id = newUuid,
            orderId = oldSample.orderId,
            revision = newRev,
            status = "lab_dip_pending",
            qrCode = "https://track.stitchcrm.com/s/$newUuid",
            shortLink = "https://bit.ly/ST-${newUuid.take(6).uppercase()}",
            notes = notes,
            isSampleRejected = false
        )
        sampleDao.insertSample(newSample)
        
        sampleDao.insertStatusHistory(
            SampleStatusHistoryEntity(
                sampleId = newUuid,
                status = "lab_dip_pending",
                timestamp = System.currentTimeMillis(),
                photoUri = null,
                notes = "Revision v$newRev initiated following feedback: \"$notes\"",
                isSynced = _isOnline.value
            )
        )
        
        timelineDao.insertTimelineEvent(
            TimelineEventEntity(
                orderId = oldSample.orderId,
                eventType = "sample_status",
                userName = userName,
                content = "Sample dynamic revision: v${oldSample.revision} (rejected) ➔ v$newRev (in progress) launched on factory floor."
            )
        )
    }

    fun getSampleStatusLabel(status: String): String {
        return when (status.lowercase().replace(" ", "_")) {
            "lab_dip_pending" -> "Lab Dip Pending"
            "cutting" -> "Cutting"
            "sewing" -> "Sewing"
            "washing" -> "Washing"
            "finishing" -> "Finishing"
            "dispatched" -> "Dispatched"
            "buyer_received" -> "Buyer Received"
            "approved" -> "Approved"
            "revision_requested", "revision_needed" -> "Revision Requested"
            else -> status
        }
    }

    suspend fun insertSpec(spec: SpecEntity, userName: String, specDetail: String = "") = withContext(Dispatchers.IO) {
        if (_isOnline.value) {
            specDao.insertSpec(spec)
            timelineDao.insertTimelineEvent(
                TimelineEventEntity(
                    orderId = spec.orderId,
                    eventType = "spec_update",
                    userName = userName,
                    content = "Spec v${spec.version} saved: ${specDetail.ifBlank { "Fabric ${spec.fabricGsm} GSM, Color ${spec.colorPms}" }} by $userName"
                )
            )
        } else {
            specDao.insertSpec(spec) // save locally anyway
            // Save to offline queue
            syncQueueDao.insertQueue(
                SyncQueueEntity(
                    orderId = spec.orderId,
                    actionType = "spec_update",
                    payload = "${spec.version}|${spec.fabricGsm}|${spec.colorPms}|${spec.sizeMeasurements}|${spec.trimDetails}|${spec.washType}|${spec.packagingDetails}|$userName|${spec.fabricComposition}|${spec.printArtworkUrl}|$specDetail"
                )
            )
            timelineDao.insertTimelineEvent(
                TimelineEventEntity(
                    orderId = spec.orderId,
                    eventType = "spec_update",
                    userName = userName,
                    content = "(Offline) Spec v${spec.version} saved: ${specDetail.ifBlank { "Fabric ${spec.fabricGsm} GSM, Color ${spec.colorPms}" }} by $userName"
                )
            )
        }
    }

    suspend fun setOrderSyncStatus(orderId: String, status: String) = withContext(Dispatchers.IO) {
        val orders = orderDao.getAllOrders().first()
        val order = orders.find { it.id == orderId }
        if (order != null) {
            orderDao.insertOrder(order.copy(syncStatus = status))
        }
    }

    suspend fun resolveOrderConflict(orderId: String, keepLocal: Boolean) = withContext(Dispatchers.IO) {
        val orders = orderDao.getAllOrders().first()
        val order = orders.find { it.id == orderId } ?: return@withContext
        if (keepLocal) {
            orderDao.insertOrder(order.copy(syncStatus = "synced", isSynced = true))
            timelineDao.insertTimelineEvent(
                TimelineEventEntity(
                    orderId = orderId,
                    eventType = "stage_change",
                    userName = "Cloud Sync Engine",
                    content = "Conflict resolved manually: Kept Offline Local version of Order stage and details."
                )
            )
        } else {
            orderDao.insertOrder(order.copy(
                stage = 1,
                productionProgress = 0,
                syncStatus = "synced",
                isSynced = true
            ))
            timelineDao.insertTimelineEvent(
                TimelineEventEntity(
                    orderId = orderId,
                    eventType = "stage_change",
                    userName = "Cloud Sync Engine",
                    content = "Conflict resolved manually: Rolled back to Remote Cloud state (Stage 1 Inquiry, Progress 0%)."
                )
            )
        }
    }

    suspend fun addComment(
        orderId: String,
        comment: String,
        userName: String,
        audioUri: String? = null,
        photoUri: String? = null
    ) = withContext(Dispatchers.IO) {
        val isOnlineMode = _isOnline.value
        val event = TimelineEventEntity(
            orderId = orderId,
            eventType = "comment",
            userName = userName,
            content = comment,
            audioUri = audioUri,
            photoUri = photoUri,
            isSynced = isOnlineMode
        )
        timelineDao.insertTimelineEvent(event)
        
        if (!isOnlineMode) {
            val audioStr = audioUri ?: ""
            val photoStr = photoUri ?: ""
            syncQueueDao.insertQueue(
                SyncQueueEntity(
                    orderId = orderId,
                    actionType = "comment_add",
                    payload = "$comment|$userName|$audioStr|$photoStr|${event.id}"
                )
            )
        }
    }

    suspend fun uploadDoc(doc: DocumentEntity, userName: String) = withContext(Dispatchers.IO) {
        documentDao.insertDocument(doc)
        val docText = if (doc.type.uppercase().contains("LC") && !doc.lcNumber.isNullOrBlank()) {
            "LC #${doc.lcNumber}"
        } else {
            doc.type
        }
        timelineDao.insertTimelineEvent(
            TimelineEventEntity(
                orderId = doc.orderId,
                eventType = "doc_upload",
                userName = userName,
                content = "$docText uploaded by $userName"
            )
        )
    }

    suspend fun updateDocumentCheck(docId: String, checked: Boolean, orderId: String, docType: String, userName: String) = withContext(Dispatchers.IO) {
        documentDao.updateDocumentCheck(docId, checked)
        timelineDao.insertTimelineEvent(
            TimelineEventEntity(
                orderId = orderId,
                eventType = "doc_upload",
                userName = userName,
                content = "Marked requirement '${docType}' as ${if (checked) "COMLETED" else "INCOMPLETE"}"
            )
        )
    }

    suspend fun addTimelineEvent(orderId: String, eventType: String, content: String, userName: String) = withContext(Dispatchers.IO) {
        timelineDao.insertTimelineEvent(
            TimelineEventEntity(
                orderId = orderId,
                eventType = eventType,
                userName = userName,
                content = content
            )
        )
    }

    // Trigger sync & conflict resolution (Module G)
    suspend fun triggerSync() = withContext(Dispatchers.IO) {
        val queue = syncQueueDao.getQueue()
        if (queue.isEmpty()) return@withContext

        var successCount = 0
        for (item in queue) {
            val order = orderDao.getAllOrders().first().find { it.id == item.orderId }
            if (order != null) {
                // Mark order back as synced on remote server
                orderDao.insertOrder(order.copy(isSynced = true))
                
                // Add timeline logs of successfully syncing
                val syncDetails = when (item.actionType) {
                    "stage_change" -> {
                        val parts = item.payload.split("|")
                        val stages = parts[0].split("->")
                        val user = parts.getOrNull(1) ?: "System"
                        val oldVal = stages.getOrNull(0)?.toIntOrNull() ?: 1
                        val newVal = stages.getOrNull(1)?.toIntOrNull() ?: 1
                        "Successfully synced Stage Change back to servers (from ${getStageName(oldVal)} to ${getStageName(newVal)} by $user)"
                    }
                    "production_progress" -> {
                        val p = item.payload.toIntOrNull() ?: 0
                        "Synced Production Progress: $p% validated with factory systems."
                    }
                    "spec_update" -> {
                        val parts = item.payload.split("|")
                        val v = parts.getOrNull(0) ?: "vX"
                        val user = parts.getOrNull(7) ?: "Merchandiser"
                        "Synced Style Spec updates (Version $v) committed by $user."
                    }
                    "comment_add" -> {
                        val parts = item.payload.split("|")
                        val comment = parts.getOrNull(0) ?: ""
                        val eventId = parts.getOrNull(4) ?: ""
                        if (eventId.isNotBlank()) {
                            val event = timelineDao.getEventById(eventId)
                            if (event != null) {
                                timelineDao.insertTimelineEvent(event.copy(isSynced = true))
                            }
                        }
                        "Synced offline comment into conversation timeline: \"$comment\"."
                    }
                    "sample_update" -> {
                        val parts = item.payload.split("|")
                        val sampleId = parts.getOrNull(0) ?: ""
                        val newStatus = parts.getOrNull(1) ?: ""
                        val photoUri = parts.getOrNull(2)
                        val notes = parts.getOrNull(3) ?: ""
                        val user = parts.getOrNull(4) ?: "Factory Staff"
                        val timestamp = parts.getOrNull(5)?.toLongOrNull() ?: System.currentTimeMillis()
                        
                        val onlineSample = sampleDao.getSampleById(sampleId)
                        if (onlineSample != null && timestamp >= onlineSample.dispatchedDate) {
                            val updatedWithRemote = onlineSample.copy(
                                status = newStatus,
                                notes = notes,
                                dispatchedDate = timestamp,
                                photoUrls = if (photoUri != null) {
                                    if (onlineSample.photoUrls.isBlank()) photoUri else "${onlineSample.photoUrls},$photoUri"
                                } else onlineSample.photoUrls
                            )
                            sampleDao.insertSample(updatedWithRemote)
                        }
                        "Synced offline sample status transition on server to '${getSampleStatusLabel(newStatus)}' by $user."
                    }
                    else -> "Synced offline activity details."
                }

                timelineDao.insertTimelineEvent(
                    TimelineEventEntity(
                        orderId = item.orderId,
                        eventType = "stage_change",
                        userName = "Cloud Sync Engine",
                        content = syncDetails
                    )
                )
                successCount++
            }
            syncQueueDao.deleteQueue(item.id)
        }

        _showSyncToast.value = "Device Reconnected! Successfully synced $successCount queued workspace changes with the Cloud database server."
    }

    // Checking alerts for Dashboard & notification system
    suspend fun getCritialDocumentAlerts(): List<Pair<OrderEntity, DocumentEntity>> = withContext(Dispatchers.IO) {
        val allDocs = documentDao.getAllDocuments()
        val allOrders = orderDao.getAllOrders().first()
        val alerts = mutableListOf<Pair<OrderEntity, DocumentEntity>>()
        val today = System.currentTimeMillis()
        val sevenDaysMs = 7 * 24 * 3600 * 1000L

        for (doc in allDocs) {
            if (doc.expiryDate in 1..today + sevenDaysMs) {
                val order = allOrders.find { it.id == doc.orderId }
                if (order != null) {
                    alerts.add(Pair(order, doc))
                }
            }
        }
        alerts
    }

    // Seed realistic RMG CRM data in StitchCRM
    suspend fun seedMockDataIfEmpty() = withContext(Dispatchers.IO) {
        val orders = orderDao.getAllOrders().first()
        if (orders.isNotEmpty()) return@withContext // already seeded

        // 1. Order: H&M Jackets
        val order1Id = "order_1_hm_jacket"
        val order1 = OrderEntity(
            id = order1Id,
            buyerName = "H&M (Sweden)",
            poNumber = "PO-HM-9021",
            stage = 6, // In Production
            targetShipDate = System.currentTimeMillis() + 24 * 24 * 3600 * 1000L, // 24 days away
            totalQty = 15000,
            amount = 127500.0,
            productionProgress = 45,
            qcStatus = "Pass",
            blNumber = "BL-55291",
            vesselName = "EVER GLIVEN V-20",
            etcClearance = false,
            plannedStartDate = System.currentTimeMillis() - 15 * 24 * 3600 * 1000L,
            plannedEndDate = System.currentTimeMillis() + 20 * 24 * 3600 * 1000L,
            etdDate = System.currentTimeMillis() + 23 * 24 * 3600 * 1000L,
            etaDate = System.currentTimeMillis() + 38 * 24 * 3600 * 1000L
        )
        orderDao.insertOrder(order1)

        // Spec 1
        specDao.insertSpec(
            SpecEntity(
                id = "spec_1_v1",
                orderId = order1Id,
                version = 1,
                fabricGsm = 240,
                colorPms = "19-4052 Classic Blue",
                sizeMeasurements = "Chest: 100cm, Length: 70cm, Sleeve: 62cm",
                trimDetails = "YKK plastic zippers, 4-hole metal rivets, woven brand stamp",
                washType = "Acid Enzyme Wash",
                packagingDetails = "Single polybag, 24 units/carton (60x40x30cm)",
                approved = true,
                createdBy = "Sharmin"
            )
        )
        specDao.insertSpec(
            SpecEntity(
                id = "spec_1_v2",
                orderId = order1Id,
                version = 2,
                fabricGsm = 280, // Request heavier fabric
                colorPms = "19-4052 Classic Blue",
                sizeMeasurements = "Chest: 102cm, Length: 71cm, Sleeve: 63cm",
                trimDetails = "YKK heavy-duty metal zippers, custom bronze snaps, woven tag",
                washType = "Acid Enzyme Wash",
                packagingDetails = "Single polybag, 24 units/carton (60x40x30cm)",
                approved = true,
                createdBy = "Nadia"
            )
        )

        // Samples 1
        sampleDao.insertSample(
            SampleEntity(
                id = "sample_1_s1",
                orderId = order1Id,
                revision = 1,
                status = "Approved",
                dispatchedDate = System.currentTimeMillis() - 10 * 24 * 3600 * 1000L,
                qrCode = "https://stitchcrm.com/track/sample_1",
                notes = "Sample confirmed and signed off by buyer merchandiser. Swatch card attached."
            )
        )

        // Documents 1
        val doc1Expiry = System.currentTimeMillis() + 3 * 24 * 3600 * 1000L // 3 days away (CRITICAL!)
        documentDao.insertDocument(DocumentEntity(id = "doc_1_lc", orderId = order1Id, type = "Letter of Credit (LC)", expiryDate = doc1Expiry))
        documentDao.insertDocument(DocumentEntity(id = "doc_1_pi", orderId = order1Id, type = "Proforma Invoice (PI)", expiryDate = System.currentTimeMillis() + 60 * 24 * 3600 * 1000L))
        documentDao.insertDocument(DocumentEntity(id = "doc_1_gots", orderId = order1Id, type = "GOTS Certificate", expiryDate = System.currentTimeMillis() + 120 * 24 * 3600 * 1000L))
        documentDao.insertDocument(DocumentEntity(id = "doc_1_chk_lc", orderId = order1Id, type = "LC Terms Approved", isRequiredCheck = true, isChecked = true))
        documentDao.insertDocument(DocumentEntity(id = "doc_1_chk_tr", orderId = order1Id, type = "Oeko-Tex Report Uploaded", isRequiredCheck = true, isChecked = true))
        documentDao.insertDocument(DocumentEntity(id = "doc_1_chk_bl", orderId = order1Id, type = "Bill of Lading Drafted", isRequiredCheck = true, isChecked = false))

        // Actions 1
        timelineDao.insertTimelineEvent(TimelineEventEntity(orderId = order1Id, eventType = "stage_change", userName = "Rashed", content = "Order created at phase Inquiry", createdAt = System.currentTimeMillis() - 15 * 24 * 3600 * 1000L))
        timelineDao.insertTimelineEvent(TimelineEventEntity(orderId = order1Id, eventType = "comment", userName = "Sharmin", content = "Sample received check completed. Sewing setup is ready on Line 4.", createdAt = System.currentTimeMillis() - 12 * 24 * 3600 * 1000L))
        timelineDao.insertTimelineEvent(TimelineEventEntity(orderId = order1Id, eventType = "spec_update", userName = "Nadia", content = "Heavyweight fabric sample revised to 280 GSM based on Sweden fit feedback.", createdAt = System.currentTimeMillis() - 8 * 24 * 3600 * 1000L))
        timelineDao.insertTimelineEvent(TimelineEventEntity(orderId = order1Id, eventType = "stage_change", userName = "Cloud Sync Engine", content = "Moved production to In Production (45%).", createdAt = System.currentTimeMillis() - 2 * 24 * 3600 * 1000L))


        // 2. Order: Zara Polos
        val order2Id = "order_2_zara_polo"
        val order2 = OrderEntity(
            id = order2Id,
            buyerName = "Zara (Inditex)",
            poNumber = "PO-ZR-5014",
            stage = 3, // Sample Sent
            targetShipDate = System.currentTimeMillis() + 35 * 24 * 3600 * 1000L,
            totalQty = 20000,
            amount = 64000.0,
            productionProgress = 0,
            qcStatus = "Pending",
            stageChangedAt = System.currentTimeMillis() - 10 * 24 * 3600 * 1000L, // 10 days ago
            plannedStartDate = System.currentTimeMillis() - 5 * 24 * 3600 * 1000L,
            plannedEndDate = System.currentTimeMillis() + 25 * 24 * 3600 * 1000L,
            etdDate = System.currentTimeMillis() + 30 * 24 * 3600 * 1000L,
            etaDate = System.currentTimeMillis() + 45 * 24 * 3600 * 1000L
        )
        orderDao.insertOrder(order2)

        specDao.insertSpec(
            SpecEntity(
                id = "spec_2_v1",
                orderId = order2Id,
                version = 1,
                fabricGsm = 220,
                colorPms = "13-0858 Amber Yellow",
                sizeMeasurements = "Chest: 98cm, Length: 68cm, Sleeve: 20cm",
                trimDetails = "Self-fabric collar, 3 pearl-imitation buttons, printed care label",
                washType = "Silicon Wash for high-softness",
                packagingDetails = "Collar folding, single polybag with hanger, carton packing",
                approved = false,
                createdBy = "Sharmin"
            )
        )

        sampleDao.insertSample(
            SampleEntity(
                id = "sample_2_s1",
                orderId = order2Id,
                revision = 1,
                status = "Dispatched",
                dispatchedDate = System.currentTimeMillis() - 2 * 24 * 3600 * 1000L,
                qrCode = "https://stitchcrm.com/track/sample_2",
                notes = "Sample sent via DHL courier tracking #9948212. Expecting buyer receipt in 24 hours."
            )
        )

        documentDao.insertDocument(DocumentEntity(id = "doc_2_pi", orderId = order2Id, type = "Proforma Invoice (PI)", expiryDate = System.currentTimeMillis() + 45 * 24 * 3600 * 1000L))
        documentDao.insertDocument(DocumentEntity(id = "doc_2_chk_lc", orderId = order2Id, type = "LC Received", isRequiredCheck = true, isChecked = false))
        documentDao.insertDocument(DocumentEntity(id = "doc_2_chk_bl", orderId = order2Id, type = "Draft BL Loaded", isRequiredCheck = true, isChecked = false))


        // 3. Order: Levi's Jeans (LATE ALERT)
        val order3Id = "order_3_levis_casual"
        val order3 = OrderEntity(
            id = order3Id,
            buyerName = "Levi Strauss",
            poNumber = "PO-LV-3049",
            stage = 6, // In Production
            targetShipDate = System.currentTimeMillis() - 4 * 24 * 3600 * 1000L, // 4 days ago! (LATE ALERT!)
            totalQty = 8000,
            amount = 88000.0,
            productionProgress = 75, // < 90% and past ship date! triggers critical late alert red
            qcStatus = "Pending",
            plannedStartDate = System.currentTimeMillis() - 30 * 24 * 3600 * 1000L,
            plannedEndDate = System.currentTimeMillis() - 2 * 24 * 3600 * 1000L, // Past end date! (LATE ALERT triggers)
            etdDate = System.currentTimeMillis() + 3 * 24 * 3600 * 1000L,
            etaDate = System.currentTimeMillis() + 18 * 24 * 3600 * 1000L
        )
        orderDao.insertOrder(order3)

        specDao.insertSpec(
            SpecEntity(
                id = "spec_3_v1",
                orderId = order3Id,
                version = 1,
                fabricGsm = 380,
                colorPms = "Indigo Heavy Denim",
                sizeMeasurements = "Waist: 32inch, Inseam: 32inch, LegOpening: 8inch",
                trimDetails = "Levi's classic red tab, copper rivets, leather backpatch",
                washType = "Heavy Stonewash + Whisker effect",
                packagingDetails = "Flat bundle pack, 12 units/box",
                approved = true,
                createdBy = "Nadia"
            )
        )

        sampleDao.insertSample(
            SampleEntity(
                id = "sample_3_s1",
                orderId = order3Id,
                revision = 1,
                status = "Approved",
                dispatchedDate = System.currentTimeMillis() - 25 * 24 * 3600 * 1000L,
                qrCode = "https://stitchcrm.com/track/sample_3",
                notes = "Pre-production sample completed, approved by San Francisco main design center"
            )
        )

        timelineDao.insertTimelineEvent(TimelineEventEntity(orderId = order3Id, eventType = "stage_change", userName = "Factory Supervisor", content = "Dyeing bath delayed due to water filtration outage. Sewing schedule shifted by 4 days.", createdAt = System.currentTimeMillis() - 5 * 24 * 3600 * 1000L))


        // 4. Order: Uniqlo Windbreaker (QC FAIL ALERT)
        val order4Id = "order_4_uniqlo"
        val order4 = OrderEntity(
            id = order4Id,
            buyerName = "Uniqlo (Japan)",
            poNumber = "PO-UQ-8844",
            stage = 8, // Shipped
            targetShipDate = System.currentTimeMillis() - 10 * 24 * 3600 * 1000L,
            totalQty = 10000,
            amount = 140000.0,
            productionProgress = 100,
            qcStatus = "Pass",
            qcReportUrl = "https://reportservice.org/report/9924",
            blNumber = "BL-UQ-982741",
            vesselName = "COSCO ASIA V-09",
            etcClearance = true,
            stageChangedAt = System.currentTimeMillis() - 32 * 24 * 3600 * 1000L, // 32 days ago (overdue finance escalations)
            plannedStartDate = System.currentTimeMillis() - 40 * 24 * 3600 * 1000L,
            plannedEndDate = System.currentTimeMillis() - 15 * 24 * 3600 * 1000L,
            etdDate = System.currentTimeMillis() - 12 * 24 * 3600 * 1000L,
            etaDate = System.currentTimeMillis() + 10 * 24 * 3600 * 1000L // Arriving soon!
        )
        orderDao.insertOrder(order4)

        specDao.insertSpec(
            SpecEntity(
                id = "spec_4_v1",
                orderId = order4Id,
                version = 1,
                fabricGsm = 110,
                colorPms = "Black Heather NY-20",
                sizeMeasurements = "Standard Uniqlo Slim-Fit specs",
                trimDetails = "Waterproof zippers, elastic cord lock, rubber cuffs",
                washType = "Water Repellent Coat",
                packagingDetails = "Individually packaged with pouch, carton bulk",
                approved = true,
                createdBy = "Sharmin"
            )
        )

        timelineDao.insertTimelineEvent(TimelineEventEntity(orderId = order4Id, eventType = "stage_change", userName = "QC Analyst Nadia", content = "CRITICAL ALERT: Out of 50 samples tested from Carton Series B, 8 failed rainproof standard. Seams not taped properly.", createdAt = System.currentTimeMillis() - 1 * 24 * 3600 * 1000L))
    }

    private fun getStageName(stage: Int): String {
        return when (stage) {
            1 -> "Inquiry"
            2 -> "Quoted"
            3 -> "Sample Sent"
            4 -> "Sample Approved"
            5 -> "Order Placed"
            6 -> "In Production"
            7 -> "QC Passed"
            8 -> "Shipped"
            9 -> "Paid"
            else -> "Unknown"
        }
    }

    private fun formatDateStr(time: Long): String {
        val sdf = java.text.SimpleDateFormat("MMM dd, yyyy", java.util.Locale.getDefault())
        return sdf.format(java.util.Date(time))
    }
}
