package com.example.data.repository

import com.example.data.local.AlawalaDatabase
import com.example.data.local.BusinessProfileEntity
import com.example.data.local.PreferencesManager
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine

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

    suspend fun switchBusiness(businessId: Int) {
        require(db.businessProfileDao().getProfileById(businessId) != null) {
            "Business not found"
        }
        preferences.setActiveBusinessId(businessId)
    }
}
