package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

@Database(
    entities = [
        BusinessProfileEntity::class,
        CustomerEntity::class,
        InvoiceEntity::class,
        InvoiceItemEntity::class,
        InvoicePaymentEntity::class,
        QuotationEntity::class,
        QuotationItemEntity::class,
        EmployeeEntity::class,
        AttendanceEntity::class,
        FinanceTransactionEntity::class,
        FinancialPositionItemEntity::class
    ],
    version = 2,
    exportSchema = false
)
abstract class AlawalaDatabase : RoomDatabase() {
    abstract fun businessProfileDao(): BusinessProfileDao
    abstract fun customerDao(): CustomerDao
    abstract fun invoiceDao(): InvoiceDao
    abstract fun quotationDao(): QuotationDao
    abstract fun employeeDao(): EmployeeDao
    abstract fun attendanceDao(): AttendanceDao
    abstract fun financeDao(): FinanceDao
    abstract fun financialPositionDao(): FinancialPositionDao

    companion object {
        const val DATABASE_NAME = "alawala_aluminium.db"

        private val MIGRATION_1_2 = object : androidx.room.migration.Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("CREATE TABLE IF NOT EXISTS financial_position_items (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, type TEXT NOT NULL, name TEXT NOT NULL, amount REAL NOT NULL, asOfDateMillis INTEGER NOT NULL, notes TEXT NOT NULL, updatedAt INTEGER NOT NULL)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_financial_position_items_type_asOfDateMillis ON financial_position_items(type, asOfDateMillis)")
            }
        }

        fun create(context: Context): AlawalaDatabase {
            lateinit var instance: AlawalaDatabase
            instance = Room.databaseBuilder(
                context.applicationContext,
                AlawalaDatabase::class.java,
                DATABASE_NAME
            )
                .addCallback(object : Callback() {
                    override fun onCreate(db: SupportSQLiteDatabase) {
                        super.onCreate(db)
                        CoroutineScope(Dispatchers.IO).launch {
                            instance.businessProfileDao().upsertProfile(BusinessProfileEntity())
                        }
                    }
                })
                .addMigrations(MIGRATION_1_2)
                .fallbackToDestructiveMigration(dropAllTables = false)
                .build()
            return instance
        }
    }
}
