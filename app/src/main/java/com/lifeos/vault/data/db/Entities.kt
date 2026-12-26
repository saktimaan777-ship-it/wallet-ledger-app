package com.lifeos.vault.data.db

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Fts4
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "records",
    indices = [
        Index(value = ["moduleType"]),
        Index(value = ["status"]),
        Index(value = ["timestamp"]),
        Index(value = ["expiryOrDueTimestamp"]),
        Index(value = ["merchantOrPerson"])
    ]
)
data class RecordEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val moduleType: String, // EXPENSE, INCOME, BILL, UDHAR, MEDICINE, FUEL, ATTENDANCE, UTILITY, VOUCHER, EMI, GULLAK, ID_CARD
    val title: String,
    val merchantOrPerson: String,
    val amount: Double,
    val currency: String = "INR",
    val paymentMode: String = "UPI", // UPI, BANK, CASH, CARD
    val status: String = "SETTLED", // SETTLED, PENDING_UDHAR, PENDING_REFUND, REFUNDED, QUARANTINED
    val timestamp: Long = System.currentTimeMillis(),
    val expiryOrDueTimestamp: Long? = null,
    val encryptedFilePath: String? = null,
    val encryptedThumbPath: String? = null,
    val encryptedVoiceProofPath: String? = null,
    val isTaxDeductible: Boolean = false,
    val isDecoyVisible: Boolean = false,
    val metadataJson: String = "{}"
)

@Entity(
    tableName = "order_items",
    foreignKeys = [
        ForeignKey(
            entity = RecordEntity::class,
            parentColumns = ["id"],
            childColumns = ["parentRecordId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index(value = ["parentRecordId"]),
        Index(value = ["unitPrice"]),
        Index(value = ["itemStatus"])
    ]
)
data class OrderItemEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val parentRecordId: Long,
    val itemName: String,
    val unitPrice: Double,
    val quantity: Int = 1,
    val itemStatus: String = "ACTIVE", // ACTIVE, RETURN_INITIATED, REFUNDED
    val orderIdRef: String? = null
)

@Entity(tableName = "monthly_summary")
data class MonthlySummaryEntity(
    @PrimaryKey val yearMonth: String, // e.g., "2026-12"
    val totalSpend: Double = 0.0,
    val totalIncome: Double = 0.0,
    val cashBalance: Double = 0.0,
    val pendingUdhar: Double = 0.0,
    val pendingRefunds: Double = 0.0
)

@Fts4(contentEntity = RecordEntity::class)
@Entity(tableName = "records_fts")
data class RecordFtsEntity(
    val title: String,
    val merchantOrPerson: String,
    val metadataJson: String
)
