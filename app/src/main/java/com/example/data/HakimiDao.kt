package com.example.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

@Dao
interface HakimiDao {

    // Reactive Flows
    @Query("SELECT * FROM seasons ORDER BY startYear DESC, label DESC")
    fun observeSeasons(): Flow<List<SeasonEntity>>

    @Query("SELECT * FROM members WHERE seasonId = :seasonId ORDER BY matricule ASC, fullName ASC")
    fun observeMembersBySeason(seasonId: String): Flow<List<MemberEntity>>

    @Query("SELECT * FROM payments WHERE seasonId = :seasonId ORDER BY date DESC, updatedAt DESC")
    fun observePaymentsBySeason(seasonId: String): Flow<List<PaymentEntity>>

    @Query("SELECT * FROM finance_entries WHERE seasonId = :seasonId ORDER BY date DESC, updatedAt DESC")
    fun observeFinancesBySeason(seasonId: String): Flow<List<FinanceEntryEntity>>

    // Snapshot queries for export / merge / calculations
    @Query("SELECT * FROM seasons ORDER BY startYear DESC, label DESC")
    suspend fun getAllSeasons(): List<SeasonEntity>

    @Query("SELECT * FROM members")
    suspend fun getAllMembers(): List<MemberEntity>

    @Query("SELECT * FROM members WHERE seasonId = :seasonId")
    suspend fun getMembersBySeason(seasonId: String): List<MemberEntity>

    @Query("SELECT * FROM payments")
    suspend fun getAllPayments(): List<PaymentEntity>

    @Query("SELECT * FROM payments WHERE memberId = :memberId")
    suspend fun getPaymentsByMember(memberId: String): List<PaymentEntity>

    @Query("SELECT * FROM finance_entries")
    suspend fun getAllFinances(): List<FinanceEntryEntity>

    @Query("SELECT * FROM deleted_records")
    suspend fun getAllTombstones(): List<DeletedRecordEntity>

    // Single record mutations
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSeason(season: SeasonEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertMember(member: MemberEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPayment(payment: PaymentEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertFinance(entry: FinanceEntryEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertTombstone(tombstone: DeletedRecordEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertTombstones(tombstones: List<DeletedRecordEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSeasons(seasons: List<SeasonEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertMembers(members: List<MemberEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPayments(payments: List<PaymentEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertFinances(entries: List<FinanceEntryEntity>)

    @Query("DELETE FROM members WHERE id = :memberId")
    suspend fun deleteMemberById(memberId: String)

    @Query("DELETE FROM payments WHERE memberId = :memberId")
    suspend fun deletePaymentsByMemberId(memberId: String)

    @Query("DELETE FROM payments WHERE id = :paymentId")
    suspend fun deletePaymentById(paymentId: String)

    @Query("DELETE FROM finance_entries WHERE id = :entryId")
    suspend fun deleteFinanceById(entryId: String)

    @Query("DELETE FROM seasons")
    suspend fun clearSeasons()

    @Query("DELETE FROM members")
    suspend fun clearMembers()

    @Query("DELETE FROM payments")
    suspend fun clearPayments()

    @Query("DELETE FROM finance_entries")
    suspend fun clearFinances()

    @Query("DELETE FROM deleted_records")
    suspend fun clearTombstones()

    @Transaction
    suspend fun replaceAllData(
        seasons: List<SeasonEntity>,
        members: List<MemberEntity>,
        payments: List<PaymentEntity>,
        finances: List<FinanceEntryEntity>,
        tombstones: List<DeletedRecordEntity>
    ) {
        clearPayments()
        clearMembers()
        clearFinances()
        clearTombstones()
        clearSeasons()
        upsertSeasons(seasons)
        upsertMembers(members)
        upsertPayments(payments)
        upsertFinances(finances)
        upsertTombstones(tombstones)
    }

    @Transaction
    suspend fun deleteMemberWithPayments(memberId: String, seasonId: String, now: Long) {
        val memberPayments = getPaymentsByMember(memberId)
        val tombstones = buildList {
            add(DeletedRecordEntity(recordId = memberId, entityType = "MEMBER", seasonId = seasonId, deletedAt = now))
            memberPayments.forEach { payment ->
                add(DeletedRecordEntity(recordId = payment.id, entityType = "PAYMENT", seasonId = seasonId, deletedAt = now))
            }
        }
        upsertTombstones(tombstones)
        deletePaymentsByMemberId(memberId)
        deleteMemberById(memberId)
    }
}
