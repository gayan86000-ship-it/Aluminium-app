package com.example

import com.example.data.subscription.BizFlowPricing
import com.example.data.subscription.SubscriptionEntitlements
import com.example.data.subscription.SubscriptionFeature
import com.example.data.subscription.SubscriptionPlan
import com.example.data.subscription.SubscriptionSnapshot
import com.example.data.subscription.SubscriptionStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SubscriptionEntitlementsTest {
    private val now = 1_800_000_000_000L

    @Test
    fun `BizFlow launch pricing matches approved customer offer`() {
        assertEquals(0, BizFlowPricing.FREE_PRICE_LKR)
        assertEquals(1_000, BizFlowPricing.PREMIUM_MONTHLY_PRICE_LKR)
        assertEquals(2_000, BizFlowPricing.PREMIUM_TWO_MONTH_PRICE_LKR)
        assertEquals(3_000, BizFlowPricing.PREMIUM_THREE_MONTH_PRICE_LKR)
        assertEquals(10_000, BizFlowPricing.PREMIUM_ANNUAL_PRICE_LKR)
    }

    @Test
    fun `legacy production API keeps existing features until subscription rollout`() {
        assertTrue(
            SubscriptionEntitlements.premiumFeaturesEnabledForClient(
                SubscriptionEntitlements.LEGACY_PRODUCTION_API_URL,
                null
            )
        )
        assertFalse(
            SubscriptionEntitlements.isLegacyCompatibilityMode(
                SubscriptionEntitlements.STAGING_API_URL,
                null
            )
        )
    }

    @Test
    fun `verified Free snapshot disables Premium even on legacy production URL`() {
        val free = SubscriptionSnapshot(
            status = SubscriptionStatus.FREE,
            serverTimeMillis = now,
            trialAvailable = false,
            serverVerified = true
        )
        assertFalse(
            SubscriptionEntitlements.premiumFeaturesEnabledForClient(
                SubscriptionEntitlements.LEGACY_PRODUCTION_API_URL,
                free
            )
        )
    }

    @Test
    fun `free plan always retains core business features`() {
        val snapshot = SubscriptionSnapshot(serverVerified = true, serverTimeMillis = now)
        assertTrue(SubscriptionEntitlements.allows(SubscriptionFeature.INVOICES, snapshot))
        assertTrue(SubscriptionEntitlements.allows(SubscriptionFeature.CUSTOMERS, snapshot))
        assertTrue(SubscriptionEntitlements.allows(SubscriptionFeature.MANUAL_BACKUP, snapshot))
        assertFalse(SubscriptionEntitlements.allows(SubscriptionFeature.MULTI_BUSINESS, snapshot))
    }

    @Test
    fun `premium trial unlocks features only until server expiry`() {
        val end = now + SubscriptionEntitlements.PREMIUM_TRIAL_MILLIS
        val snapshot = SubscriptionSnapshot(
            plan = SubscriptionPlan.PREMIUM,
            status = SubscriptionStatus.TRIAL,
            trialEndsAtMillis = end,
            serverTimeMillis = now,
            serverVerified = true
        )
        val access = SubscriptionEntitlements.resolve(snapshot)
        assertTrue(access.premiumFeaturesEnabled)
        assertTrue(access.isTrial)
        assertEquals(SubscriptionEntitlements.PREMIUM_TRIAL_MILLIS, access.trialRemainingMillis)
        assertTrue(SubscriptionEntitlements.allows(SubscriptionFeature.ASSET_MANAGEMENT, snapshot))

        val expired = SubscriptionEntitlements.resolve(snapshot, end)
        assertEquals(SubscriptionPlan.FREE, expired.effectivePlan)
        assertFalse(expired.premiumFeaturesEnabled)
        assertFalse(SubscriptionEntitlements.allows(SubscriptionFeature.ASSET_MANAGEMENT, snapshot, end))
        assertTrue(SubscriptionEntitlements.allows(SubscriptionFeature.INVOICES, snapshot, end))
    }

    @Test
    fun `device only or unverified subscription cannot unlock premium`() {
        val localOnly = SubscriptionSnapshot(
            plan = SubscriptionPlan.PREMIUM,
            status = SubscriptionStatus.TRIAL,
            trialEndsAtMillis = now + SubscriptionEntitlements.PREMIUM_TRIAL_MILLIS,
            serverTimeMillis = now,
            serverVerified = false
        )
        assertFalse(SubscriptionEntitlements.resolve(localOnly).premiumFeaturesEnabled)
        assertFalse(SubscriptionEntitlements.allows(SubscriptionFeature.MULTI_BUSINESS, localOnly))
        assertTrue(SubscriptionEntitlements.allows(SubscriptionFeature.INVOICES, localOnly))
    }

    @Test
    fun `verified active premium plan unlocks premium features`() {
        val snapshot = SubscriptionSnapshot(
            plan = SubscriptionPlan.PREMIUM,
            status = SubscriptionStatus.ACTIVE,
            serverTimeMillis = now,
            serverVerified = true
        )
        assertEquals(SubscriptionPlan.PREMIUM, SubscriptionEntitlements.resolve(snapshot).effectivePlan)
        assertTrue(SubscriptionEntitlements.allows(SubscriptionFeature.ADVANCED_ANALYTICS, snapshot))
    }

    @Test
    fun `paid Premium expires at the server-provided date`() {
        val expiry = now + 30L * 24L * 60L * 60L * 1000L
        val snapshot = SubscriptionSnapshot(
            plan = SubscriptionPlan.PREMIUM,
            status = SubscriptionStatus.ACTIVE,
            premiumUntilMillis = expiry,
            serverTimeMillis = now,
            serverVerified = true
        )
        assertTrue(SubscriptionEntitlements.resolve(snapshot).premiumFeaturesEnabled)
        val expired = SubscriptionEntitlements.resolve(snapshot, expiry)
        assertEquals(SubscriptionPlan.FREE, expired.effectivePlan)
        assertFalse(expired.premiumFeaturesEnabled)
    }

    @Test
    fun `pending subscription cannot start a trial`() {
        val pending = SubscriptionSnapshot(
            status = SubscriptionStatus.PENDING,
            serverTimeMillis = now,
            trialAvailable = true,
            serverVerified = true
        )
        assertFalse(SubscriptionEntitlements.resolve(pending).canStartTrial)
    }

    @Test
    fun `trial can start only when server says it is available`() {
        val available = SubscriptionSnapshot(
            status = SubscriptionStatus.FREE,
            serverTimeMillis = now,
            trialAvailable = true,
            serverVerified = true
        )
        assertTrue(SubscriptionEntitlements.resolve(available).canStartTrial)
        assertFalse(SubscriptionEntitlements.resolve(available.copy(serverVerified = false)).canStartTrial)
    }
}
