package com.example.data

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import java.util.UUID

@Entity(tableName = "seasons")
data class SeasonEntity(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val label: String, // e.g., "2026/2027"
    val startYear: Int, // e.g., 2026
    val inscriptionFee: Double = 300.0,
    val assuranceFee: Double = 100.0,
    val tenueFee: Double = 100.0,
    val monthlyFee: Double = 100.0,
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "members",
    indices = [
        Index(value = ["seasonId"]),
        Index(value = ["seasonId", "matricule"])
    ]
)
data class MemberEntity(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val seasonId: String,
    val matricule: String, // e.g., "HS0001"
    val fullName: String,
    val birthDate: String = "", // ISO yyyy-MM-dd or empty
    val category: String, // AgeCategory.label
    val parentName: String = "",
    val phone: String = "",
    val insured: Boolean = false,
    val schoolCertificate: Boolean = false,
    val exempt: Boolean = false,
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "payments",
    indices = [
        Index(value = ["seasonId"]),
        Index(value = ["memberId"])
    ]
)
data class PaymentEntity(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val seasonId: String,
    val memberId: String,
    val feeKey: String, // FeeKey.code
    val amount: Double,
    val date: String, // ISO yyyy-MM-dd
    val note: String = "",
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "finance_entries",
    indices = [Index(value = ["seasonId"])]
)
data class FinanceEntryEntity(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val seasonId: String,
    val direction: String, // FinanceDirection.code ("RECETTE" or "DEPENSE")
    val category: String,
    val amount: Double,
    val date: String, // ISO yyyy-MM-dd
    val detail: String = "",
    val updatedAt: Long = System.currentTimeMillis()
)

/**
 * Tombstone records for safe multi-phone JSON merge respecting deletions.
 */
@Entity(tableName = "deleted_records")
data class DeletedRecordEntity(
    @PrimaryKey val recordId: String,
    val entityType: String, // "MEMBER", "PAYMENT", "FINANCE", "SEASON"
    val seasonId: String,
    val deletedAt: Long = System.currentTimeMillis()
)
