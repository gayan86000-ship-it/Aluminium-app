package com.example.data.sync

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AppEndpointPolicyTest {
    @Test
    fun bizFlowAllowsOnlyItsOwnStagingAndProductionApis() {
        assertTrue(isOfficialBizFlowApi("https://bizflow-erp-staging-api.gayan86000.workers.dev"))
        assertTrue(isOfficialBizFlowApi("https://bizflow-erp-production-api.gayan86000.workers.dev"))
        assertFalse(isOfficialBizFlowApi("https://alawala-aluminium-api.gayan86000.workers.dev"))
        assertFalse(isOfficialBizFlowApi("https://bizflow-erp-production-api.gayan86000.workers.dev.evil.test"))
        assertFalse(isOfficialBizFlowApi("http://bizflow-erp-production-api.gayan86000.workers.dev"))
        assertFalse(isOfficialBizFlowApi("https://bizflow-erp-production-api.gayan86000.workers.dev:8443"))
        assertFalse(isOfficialBizFlowApi("https://bizflow-erp-production-api.gayan86000.workers.dev/api"))
        assertTrue(isOfficialBizFlowApi("https://bizflow-erp-production-api.gayan86000.workers.dev/"))
    }

    @Test
    fun alawalaAllowsOnlyItsOwnApi() {
        assertTrue(isOfficialAlawalaApi("https://alawala-aluminium-api.gayan86000.workers.dev"))
        assertFalse(isOfficialAlawalaApi("https://bizflow-erp-staging-api.gayan86000.workers.dev"))
        assertFalse(isOfficialAlawalaApi("https://bizflow-erp-production-api.gayan86000.workers.dev"))
        assertFalse(isOfficialAlawalaApi("https://alawala-aluminium-api.gayan86000.workers.dev.evil.test"))
        assertFalse(isOfficialAlawalaApi("http://alawala-aluminium-api.gayan86000.workers.dev"))
        assertFalse(isOfficialAlawalaApi("https://alawala-aluminium-api.gayan86000.workers.dev:8443"))
        assertFalse(isOfficialAlawalaApi("https://alawala-aluminium-api.gayan86000.workers.dev/api"))
        assertTrue(isOfficialAlawalaApi("https://alawala-aluminium-api.gayan86000.workers.dev/"))
    }
}
