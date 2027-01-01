package com.example

import com.example.ui.screens.canRegisterBizFlowCloudAccount
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CloudAccountRegistrationPolicyTest {
    @Test
    fun enablesRegistrationForOfficialStagingAndProductionApis() {
        assertTrue(canRegisterBizFlowCloudAccount("https://bizflow-erp-staging-api.gayan86000.workers.dev"))
        assertTrue(canRegisterBizFlowCloudAccount("https://bizflow-erp-production-api.gayan86000.workers.dev/"))
    }

    @Test
    fun rejectsUnrelatedLookalikeAndMalformedApiUrls() {
        assertFalse(canRegisterBizFlowCloudAccount("https://alawala-aluminium-api.gayan86000.workers.dev"))
        assertFalse(canRegisterBizFlowCloudAccount("https://bizflow-erp-production-api.gayan86000.workers.dev.attacker.example"))
        assertFalse(canRegisterBizFlowCloudAccount("not a url"))
        assertFalse(canRegisterBizFlowCloudAccount(""))
    }
}
