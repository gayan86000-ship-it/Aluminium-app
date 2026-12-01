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
        FinanceTransactionEntity::class
    ],
    version = 1,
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

    companion object {
        const val DATABASE_NAME = "alawala_aluminium.db"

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
                // Future schema migrations should be added via addMigrations(...) to protect owner records.
                .fallbackToDestructiveMigration(dropAllTables = false)
                .build()
            return instance
        }
    }
}
