package com.example.data.repository

import com.example.data.local.AlawalaDatabase
import com.example.data.local.BusinessProfileEntity
import com.example.data.local.PreferencesManager
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first

/**
 * Multi-business profile management.
 *
 * This repository deliberately does not change the existing single-business
 * repository paths. New UI must use the business-scoped DAO methods and the
 * selected business ID for every operation.
 */
class BusinessManagementRepository(
    private val db: AlawalaDatabase,
    private val preferences: PreferencesManager
) {
    fun observeBusinesses(): Flow<List<BusinessProfileEntity>> =
        db.businessProfileDao().observeAllProfiles()

    fun observeActiveBusiness(): Flow<BusinessProfileEntity?> =
        combine(
            preferences.preferencesFlow,
            db.businessProfileDao().observeAllProfiles()
        ) { settings, businesses ->
            businesses.firstOrNull { it.id == settings.activeBusinessId }
                ?: businesses.firstOrNull { it.id == 1 }
        }

    suspend fun createBusiness(
        businessName: String,
        phone: String = "",
        whatsapp: String = phone,
        email: String = "",
        address: String = ""
    ): BusinessProfileEntity {
        val cleanName = businessName.trim()
        require(cleanName.isNotEmpty()) { "Business name is required" }
        val id = db.businessProfileDao().nextProfileId()
        val profile = BusinessProfileEntity(
            id = id,
            businessName = cleanName,
            phone = phone.trim(),
            whatsapp = whatsapp.trim(),
            email = email.trim(),
            registrationNumber = "",
            address = address.trim(),
            services = "",
            logoPath = null
        )
        db.businessProfileDao().upsertProfile(profile)
        return profile
    }

    suspend fun updateBusiness(profile: BusinessProfileEntity) {
        require(profile.id > 0) { "Invalid business ID" }
        require(profile.businessName.isNotBlank()) { "Business name is required" }
        require(db.businessProfileDao().getProfileById(profile.id) != null) {
            "Business not found"
        }
        db.businessProfileDao().upsertProfile(profile.copy(updatedAt = System.currentTimeMillis()))
    }

    /**
     * Permanently removes one non-primary business and only rows owned by that business.
     * Business ID 1 is the protected Alawala Aluminium profile and can never be deleted.
     */
    suspend fun deleteBusiness(businessId: Int) {
        require(businessId > 1) { "The primary Alawala Aluminium business cannot be deleted" }
        require(db.businessProfileDao().getProfileById(businessId) != null) {
            "Business not found"
        }
        val primaryBusiness = db.businessProfileDao().getProfileById(1)
            ?: error("The protected primary business profile is missing; deletion was cancelled")
        val activeBusinessId = preferences.preferencesFlow.first().activeBusinessId
        if (activeBusinessId == businessId) {
            preferences.setActiveBusinessId(primaryBusiness.id)
        }

        // All tenant tables are deleted inside one SQLite transaction. Child tables are
        // listed before their parent tables; every statement is constrained by businessId.
        val tenantTables = listOf(
            "invoice_items",
            "invoice_payments",
            "quotation_items",
            "attendance",
            "project_costs",
            "purchase_items",
            "purchase_order_items",
            "goods_receipt_items",
            "supplier_return_items",
            "bank_reconciliations",
            "bank_statement_lines",
            "bank_ledger_transactions",
            "invoice_items",
            "customers",
            "invoices",
            "quotations",
            "employees",
            "finance_transactions",
            "financial_position_items",
            "suppliers",
            "inventory_movements",
            "inventory_items",
            "projects",
            "purchases",
            "purchase_orders",
            "goods_receipts",
            "supplier_returns",
            "business_reminders",
            "business_assets",
            "bank_accounts"
        ).distinct()

        db.runInTransaction {
            val sqlDb = db.openHelper.writableDatabase
            tenantTables.forEach { table ->
                sqlDb.execSQL("DELETE FROM $table WHERE businessId = ?", arrayOf<Any>(businessId))
            }
            sqlDb.execSQL(
                "DELETE FROM business_profile WHERE id = ? AND id != 1",
                arrayOf<Any>(businessId)
            )
        }
    }

    suspend fun switchBusiness(businessId: Int) {
        require(db.businessProfileDao().getProfileById(businessId) != null) {
            "Business not found"
        }
        preferences.setActiveBusinessId(businessId)
    }
}
