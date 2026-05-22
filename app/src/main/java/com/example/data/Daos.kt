package com.example.data

import androidx.room.*
import kotlinx.coroutines.flow.Flow

@Dao
interface OrderDao {
    @Query("SELECT * FROM orders ORDER BY targetShipDate ASC")
    fun getAllOrders(): Flow<List<OrderEntity>>

    @Query("SELECT * FROM orders WHERE id = :orderId")
    fun getOrderById(orderId: String): Flow<OrderEntity?>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertOrder(order: OrderEntity)

    @Query("UPDATE orders SET stage = :stage WHERE id = :orderId")
    suspend fun updateStage(orderId: String, stage: Int)

    @Query("UPDATE orders SET productionProgress = :progress WHERE id = :orderId")
    suspend fun updateProductionProgress(orderId: String, progress: Int)

    @Query("UPDATE orders SET qcStatus = :status, qcReportUrl = :reportUrl WHERE id = :orderId")
    suspend fun updateQcStatus(orderId: String, status: String, reportUrl: String?)

    @Query("UPDATE orders SET blNumber = :blNumber, vesselName = :vesselName, etcClearance = :customs WHERE id = :orderId")
    suspend fun updateShipmentDetails(orderId: String, blNumber: String, vesselName: String, customs: Boolean)

    @Query("DELETE FROM orders WHERE id = :orderId")
    suspend fun deleteOrderById(orderId: String)
}

@Dao
interface SampleDao {
    @Query("SELECT * FROM samples WHERE orderId = :orderId ORDER BY revision DESC")
    fun getSamplesForOrder(orderId: String): Flow<List<SampleEntity>>

    @Query("SELECT * FROM samples WHERE id = :sampleId")
    suspend fun getSampleById(sampleId: String): SampleEntity?

    @Query("SELECT * FROM samples")
    fun getAllSamplesFlow(): Flow<List<SampleEntity>>

    @Query("SELECT * FROM samples WHERE id = :id")
    fun getSampleByIdFlow(id: String): Flow<SampleEntity?>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSample(sample: SampleEntity)

    @Query("SELECT * FROM sample_status_history WHERE sampleId = :sampleId ORDER BY timestamp DESC")
    fun getStatusHistoryForSample(sampleId: String): Flow<List<SampleStatusHistoryEntity>>

    @Query("SELECT * FROM sample_status_history WHERE sampleId = :sampleId ORDER BY timestamp DESC")
    suspend fun getStatusHistoryForSampleList(sampleId: String): List<SampleStatusHistoryEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertStatusHistory(history: SampleStatusHistoryEntity)
}

@Dao
interface SpecDao {
    @Query("SELECT * FROM spec_versions WHERE orderId = :orderId ORDER BY version DESC")
    fun getSpecsForOrder(orderId: String): Flow<List<SpecEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSpec(spec: SpecEntity)
}

@Dao
interface DocumentDao {
    @Query("SELECT * FROM documents WHERE orderId = :orderId")
    fun getDocumentsForOrder(orderId: String): Flow<List<DocumentEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertDocument(document: DocumentEntity)

    @Query("UPDATE documents SET isChecked = :isChecked WHERE id = :docId")
    suspend fun updateDocumentCheck(docId: String, isChecked: Boolean)

    @Query("SELECT * FROM documents")
    suspend fun getAllDocuments(): List<DocumentEntity>

    @Query("SELECT * FROM documents")
    fun getAllDocumentsFlow(): Flow<List<DocumentEntity>>

    @Query("DELETE FROM documents WHERE id = :docId")
    suspend fun deleteDocument(docId: String)
}

@Dao
interface TimelineEventDao {
    @Query("SELECT * FROM timeline_events WHERE orderId = :orderId ORDER BY createdAt DESC")
    fun getTimelineForOrder(orderId: String): Flow<List<TimelineEventEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTimelineEvent(event: TimelineEventEntity)

    @Query("SELECT * FROM timeline_events WHERE id = :eventId")
    suspend fun getEventById(eventId: String): TimelineEventEntity?
}

@Dao
interface SyncQueueDao {
    @Query("SELECT * FROM sync_queue ORDER BY timestamp ASC")
    suspend fun getQueue(): List<SyncQueueEntity>

    @Query("SELECT * FROM sync_queue ORDER BY timestamp ASC")
    fun getQueueFlow(): Flow<List<SyncQueueEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertQueue(item: SyncQueueEntity)

    @Query("DELETE FROM sync_queue WHERE id = :id")
    suspend fun deleteQueue(id: Int)
}
