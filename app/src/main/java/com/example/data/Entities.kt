package com.example.data

import androidx.room.Entity
import androidx.room.PrimaryKey
import java.util.UUID

@Entity(tableName = "orders")
data class OrderEntity(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val buyerName: String,
    val poNumber: String,
    val stage: Int = 1, // 1 to 9
    val targetShipDate: Long,
    val totalQty: Int,
    val currency: String = "USD",
    val amount: Double,
    val productionProgress: Int = 0, // 0..100
    val qcStatus: String = "Pending", // "Pending", "Pass", "Fail"
    val qcReportUrl: String? = null,
    val blNumber: String = "",
    val vesselName: String = "",
    val etcClearance: Boolean = false,
    val isSynced: Boolean = true,
    val syncStatus: String = "synced", // "synced", "pending", "conflict"
    val localCreatedAt: Long = System.currentTimeMillis(),
    val stageChangedAt: Long = System.currentTimeMillis(),
    val plannedStartDate: Long = 0L,
    val plannedEndDate: Long = 0L,
    val snoozeAlertUntil: Long = 0L,
    val qcFailReason: String = "",
    val qcDefectPhotoUri: String? = null,
    val etdDate: Long = 0L,
    val etaDate: Long = 0L,
    val productionProgressUpdatedAt: Long = System.currentTimeMillis(),
    val productionProgressUpdatedBy: String = "System"
)

@Entity(tableName = "samples")
data class SampleEntity(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val orderId: String,
    val revision: Int = 1,
    val status: String, // "lab_dip_pending", "cutting", "sewing", "washing", "finishing", "dispatched", "buyer_received", "approved", "revision_requested"
    val dispatchedDate: Long = System.currentTimeMillis(),
    val qrCode: String,
    val photoUrls: String = "", // Comma-separated or local asset indices if mocked
    val notes: String = "",
    val shortLink: String = "",
    val isSampleRejected: Boolean = false,
    val syncStatus: String = "synced", // "synced", "pending", "conflict"
    val localCreatedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "sample_status_history")
data class SampleStatusHistoryEntity(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val sampleId: String,
    val status: String,
    val timestamp: Long = System.currentTimeMillis(),
    val photoUri: String? = null,
    val notes: String = "",
    val isSynced: Boolean = true
)

@Entity(tableName = "spec_versions")
data class SpecEntity(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val orderId: String,
    val version: Int,
    val fabricGsm: Int,
    val colorPms: String,
    val sizeMeasurements: String, // JSON or formatted text, e.g., "Chest: 104cm, Length: 72cm, Sleeve: 64cm"
    val trimDetails: String,
    val washType: String,
    val packagingDetails: String,
    val approved: Boolean = false,
    val createdBy: String,
    val createdAt: Long = System.currentTimeMillis(),
    val fabricComposition: String = "",
    val printArtworkUrl: String = "",
    val syncStatus: String = "synced", // "synced", "pending", "conflict"
    val localCreatedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "documents")
data class DocumentEntity(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val orderId: String,
    val type: String, // "PI", "LC", "Test report", "GSP certificate", "Packing list", "Bill of lading", "Insurance", etc. Or lowercase: "pi", "lc", "test_report", "gsp_certificate", "packing_list", "bill_of_lading", "insurance", "other"
    val fileUri: String? = null,
    val expiryDate: Long = 0L,
    val isRequiredCheck: Boolean = false, // True if represents check like "LC received"
    val isChecked: Boolean = false,
    val reminderSent: Boolean = false,
    
    // Headline 1 required fields
    val lcNumber: String? = null,
    val issuingBank: String? = null,
    val amount: Double? = null,
    val standard: String? = null, // "Oeko-Tex", "GOTS", etc.
    val certificateNumber: String? = null,
    val blNumber: String? = null,
    val vesselName: String? = null,
    val etd: Long? = null,
    
    // Headline 3 tracking
    val acknowledged: Boolean = false,
    val syncStatus: String = "synced", // "synced", "pending", "conflict"
    val localCreatedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "timeline_events")
data class TimelineEventEntity(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val orderId: String,
    val eventType: String, // "stage_change", "comment", "spec_update", "doc_upload", "sample_status"
    val userName: String,
    val content: String,
    val createdAt: Long = System.currentTimeMillis(),
    val audioUri: String? = null,
    val photoUri: String? = null,
    val isSynced: Boolean = true,
    val syncStatus: String = "synced", // "synced", "pending", "conflict"
    val localCreatedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "sync_queue")
data class SyncQueueEntity(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val orderId: String,
    val actionType: String, // "stage_change", "spec_update", "sample_update", "comment_add", "doc_add"
    val operationType: String = actionType,
    val payload: String,
    val timestamp: Long = System.currentTimeMillis(),
    val attempts: Int = 0
)
