package com.example.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        SeasonEntity::class,
        MemberEntity::class,
        PaymentEntity::class,
        FinanceEntryEntity::class,
        DeletedRecordEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class HakimiDatabase : RoomDatabase() {
    abstract fun hakimiDao(): HakimiDao

    companion object {
        @Volatile
        private var INSTANCE: HakimiDatabase? = null

        fun getInstance(context: Context): HakimiDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    HakimiDatabase::class.java,
                    "hakimi_soccer.db"
                ).build().also { INSTANCE = it }
            }
        }
    }
}
