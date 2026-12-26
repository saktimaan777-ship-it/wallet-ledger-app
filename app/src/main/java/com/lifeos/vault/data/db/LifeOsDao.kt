package com.lifeos.vault.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

@Dao
interface LifeOsDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertRecord(record: RecordEntity): Long

    @Update
    suspend fun updateRecord(record: RecordEntity)

    @Query("DELETE FROM records WHERE id = :recordId")
    suspend fun deleteRecordById(recordId: Long)

    @Query("SELECT * FROM records ORDER BY timestamp DESC LIMIT 1")
    suspend fun getLatestRecord(): RecordEntity?

    @Query("SELECT * FROM records WHERE status != 'QUARANTINED' ORDER BY timestamp DESC LIMIT :limit")
    fun observeRecentRecords(limit: Int = 100): Flow<List<RecordEntity>>

    @Query("SELECT * FROM records WHERE isDecoyVisible = 1 AND status != 'QUARANTINED' ORDER BY timestamp DESC LIMIT :limit")
    fun observeDecoyRecords(limit: Int = 50): Flow<List<RecordEntity>>

    @Query("SELECT * FROM records WHERE status = 'QUARANTINED' ORDER BY timestamp DESC")
    fun observeQuarantinedRecords(): Flow<List<RecordEntity>>

    @Query("SELECT * FROM records WHERE moduleType = :moduleType AND status != 'QUARANTINED' ORDER BY timestamp DESC")
    fun observeByModule(moduleType: String): Flow<List<RecordEntity>>

    @Query("SELECT * FROM records WHERE expiryOrDueTimestamp IS NOT NULL AND expiryOrDueTimestamp <= :thresholdMillis AND status != 'QUARANTINED' ORDER BY expiryOrDueTimestamp ASC")
    fun observeExpiringSoon(thresholdMillis: Long): Flow<List<RecordEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertOrderItems(items: List<OrderItemEntity>)

    @Query("SELECT * FROM order_items WHERE itemStatus = 'ACTIVE' AND ABS(unitPrice - :refundAmount) <= 1.0")
    suspend fun findMatchingOrderItemsForRefund(refundAmount: Double): List<OrderItemEntity>

    @Query("UPDATE order_items SET itemStatus = :newStatus WHERE id = :itemId")
    suspend fun updateOrderItemStatus(itemId: Long, newStatus: String)

    @Query("SELECT * FROM monthly_summary WHERE yearMonth = :yearMonth LIMIT 1")
    fun observeMonthlySummary(yearMonth: String): Flow<MonthlySummaryEntity?>

    @Query("SELECT * FROM monthly_summary WHERE yearMonth = :yearMonth LIMIT 1")
    suspend fun getMonthlySummarySync(yearMonth: String): MonthlySummaryEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertMonthlySummary(summary: MonthlySummaryEntity)

    @Query("""
        SELECT records.* FROM records
        JOIN records_fts ON records.id = records_fts.rowid
        WHERE records_fts MATCH :ftsQuery AND records.status != 'QUARANTINED'
        ORDER BY records.timestamp DESC
        LIMIT 50
    """)
    suspend fun searchRecordsFts(ftsQuery: String): List<RecordEntity>

    @Query("SELECT COUNT(*) FROM records WHERE metadataJson LIKE :invoiceHashPattern")
    suspend fun countDuplicateInvoice(invoiceHashPattern: String): Int

    @Transaction
    suspend fun insertRecordWithAtomicSummary(
        record: RecordEntity,
        items: List<OrderItemEntity> = emptyList()
    ): Long {
        val insertedId = insertRecord(record)
        if (items.isNotEmpty()) {
            insertOrderItems(items.map { it.copy(parentRecordId = insertedId) })
        }

        if (record.status == "QUARANTINED") return insertedId

        val ym = Instant.ofEpochMilli(record.timestamp)
            .atZone(ZoneId.systemDefault())
            .format(DateTimeFormatter.ofPattern("yyyy-MM"))

        val current = getMonthlySummarySync(ym) ?: MonthlySummaryEntity(yearMonth = ym)
        var spendDelta = 0.0
        var incomeDelta = 0.0
        var cashDelta = 0.0
        var udharDelta = 0.0
        var refundDelta = 0.0

        when (record.moduleType) {
            "EXPENSE", "BILL", "MEDICINE", "FUEL", "UTILITY", "EMI" -> {
                spendDelta += record.amount
                if (record.paymentMode == "CASH") cashDelta -= record.amount
                if (record.status == "PENDING_REFUND") refundDelta += record.amount
            }
            "INCOME" -> {
                incomeDelta += record.amount
                if (record.paymentMode == "CASH") cashDelta += record.amount
            }
            "UDHAR" -> {
                if (record.status == "PENDING_UDHAR") udharDelta += record.amount
                if (record.paymentMode == "CASH") cashDelta -= record.amount
            }
        }

        upsertMonthlySummary(
            current.copy(
                totalSpend = current.totalSpend + spendDelta,
                totalIncome = current.totalIncome + incomeDelta,
                cashBalance = current.cashBalance + cashDelta,
                pendingUdhar = current.pendingUdhar + udharDelta,
                pendingRefunds = current.pendingRefunds + refundDelta
            )
        )
        return insertedId
    }
}
