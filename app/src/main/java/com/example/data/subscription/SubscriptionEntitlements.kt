package com.example.data.subscription

/**
 * Subscription rules shared by the UI and repositories.
 *
 * A Premium entitlement is valid only when its snapshot was verified by the server.
 * Device-local dates are never sufficient to activate or extend a trial.
 */
enum class SubscriptionPlan { FREE, PREMIUM }

enum class SubscriptionStatus { FREE, TRIAL, ACTIVE, EXPIRED, PENDING }

enum class SubscriptionFeature {
    BASIC_DASHBOARD,
    CUSTOMERS,
    INVOICES,
    QUOTATIONS,
    BASIC_FINANCE,
    BASIC_REPORTS,
    MANUAL_BACKUP,
    MULTI_BUSINESS,
    INVENTORY,
    PURCHASES,
    PROJECT_COSTING,
    EMPLOYEE_AND_PAYROLL,
    ASSET_MANAGEMENT,
    ADVANCED_REPORT_EXPORTS,
    AUTOMATED_CLOUD_BACKUP,
    TEAM_ROLES,
    ADVANCED_ANALYTICS
}

data class SubscriptionSnapshot(
    val plan: SubscriptionPlan = SubscriptionPlan.FREE,
    val status: SubscriptionStatus = SubscriptionStatus.FREE,
    val trialEndsAtMillis: Long? = null,
    val premiumUntilMillis: Long? = null,
    val serverTimeMillis: Long? = null,
    val verifiedAtMillis: Long? = null,
    val trialAvailable: Boolean = false,
    val serverVerified: Boolean = false
)

data class SubscriptionAccess(
    val effectivePlan: SubscriptionPlan,
    val isTrial: Boolean,
    val canStartTrial: Boolean,
    val trialRemainingMillis: Long,
    val premiumFeaturesEnabled: Boolean
)

object SubscriptionEntitlements {
    const val LEGACY_PRODUCTION_API_URL = "https://alawala-aluminium-api.gayan86000.workers.dev"
    const val STAGING_API_URL = "https://bizflow-erp-staging-api.gayan86000.workers.dev"

    /**
     * Keep existing Alawala installations working until the production API has
     * been explicitly migrated to subscription verification. Once that API
     * returns a verified snapshot, the normal Free/Premium rules apply.
     */
    fun isLegacyCompatibilityMode(baseUrl: String, snapshot: SubscriptionSnapshot?): Boolean =
        baseUrl.trim().trimEnd('/') == LEGACY_PRODUCTION_API_URL &&
            snapshot?.serverVerified != true

    fun premiumFeaturesEnabledForClient(
        baseUrl: String,
        snapshot: SubscriptionSnapshot?
    ): Boolean {
        if (isLegacyCompatibilityMode(baseUrl, snapshot)) return true
        return snapshot?.let { resolve(it).premiumFeaturesEnabled } == true
    }

    const val PREMIUM_TRIAL_DAYS = 7
    const val PREMIUM_TRIAL_MILLIS = PREMIUM_TRIAL_DAYS * 24L * 60L * 60L * 1000L

    private val freeFeatures = setOf(
        SubscriptionFeature.BASIC_DASHBOARD,
        SubscriptionFeature.CUSTOMERS,
        SubscriptionFeature.INVOICES,
        SubscriptionFeature.QUOTATIONS,
        SubscriptionFeature.BASIC_FINANCE,
        SubscriptionFeature.BASIC_REPORTS,
        SubscriptionFeature.MANUAL_BACKUP
    )

    fun allows(
        feature: SubscriptionFeature,
        snapshot: SubscriptionSnapshot,
        trustedServerNowMillis: Long? = snapshot.serverTimeMillis
    ): Boolean {
        if (feature in freeFeatures) return true
        return resolve(snapshot, trustedServerNowMillis).premiumFeaturesEnabled
    }

    fun resolve(
        snapshot: SubscriptionSnapshot,
        trustedServerNowMillis: Long? = snapshot.serverTimeMillis
    ): SubscriptionAccess {
        // Fail closed for Premium if the server has not verified the entitlement.
        if (!snapshot.serverVerified || trustedServerNowMillis == null) {
            return SubscriptionAccess(
                effectivePlan = SubscriptionPlan.FREE,
                isTrial = false,
                canStartTrial = false,
                trialRemainingMillis = 0L,
                premiumFeaturesEnabled = false
            )
        }

        val activeTrial = snapshot.plan == SubscriptionPlan.PREMIUM &&
            snapshot.status == SubscriptionStatus.TRIAL &&
            snapshot.trialEndsAtMillis != null &&
            trustedServerNowMillis < snapshot.trialEndsAtMillis

        val paidPremium = snapshot.plan == SubscriptionPlan.PREMIUM &&
            snapshot.status == SubscriptionStatus.ACTIVE &&
            (snapshot.premiumUntilMillis == null || trustedServerNowMillis < snapshot.premiumUntilMillis)

        val premiumEnabled = activeTrial || paidPremium
        val remaining = if (activeTrial) {
            (snapshot.trialEndsAtMillis!! - trustedServerNowMillis).coerceAtLeast(0L)
        } else 0L

        return SubscriptionAccess(
            effectivePlan = if (premiumEnabled) SubscriptionPlan.PREMIUM else SubscriptionPlan.FREE,
            isTrial = activeTrial,
            canStartTrial = !premiumEnabled &&
                snapshot.status == SubscriptionStatus.FREE &&
                snapshot.trialAvailable,
            trialRemainingMillis = remaining,
            premiumFeaturesEnabled = premiumEnabled
        )
    }

    fun freeFeatures(): Set<SubscriptionFeature> = freeFeatures.toSet()

    fun premiumFeatures(): Set<SubscriptionFeature> =
        SubscriptionFeature.entries.toSet() - freeFeatures
}


/** Customer-facing launch prices. Premium bank-transfer requests are server-priced and require owner approval. */
object BizFlowPricing {
    const val FREE_PRICE_LKR = 0
    const val PREMIUM_MONTHLY_PRICE_LKR = 1_000
    const val PREMIUM_TWO_MONTH_PRICE_LKR = 2_000
    const val PREMIUM_THREE_MONTH_PRICE_LKR = 3_000
    const val PREMIUM_ANNUAL_PRICE_LKR = 10_000
}
