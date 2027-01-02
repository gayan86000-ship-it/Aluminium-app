package com.example

import com.example.data.sync.CloudBackupEditionPolicy
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class CloudBackupEditionPolicyTest {
    @Test
    fun uploadValidationAcceptsOnlyTheInstalledEdition() {
        val bizFlow = """{"appIdentifier":"BizFlowERPBackup"}"""
        val alawala = """{"appIdentifier":"AlawalaAluminiumBackup"}"""

        assertEquals("BizFlowERPBackup", CloudBackupEditionPolicy.validateUpload(bizFlow, true).optString("appIdentifier"))
        assertFalse(runCatching { CloudBackupEditionPolicy.validateUpload(alawala, true) }.isSuccess)

        assertEquals("AlawalaAluminiumBackup", CloudBackupEditionPolicy.validateUpload(alawala, false).optString("appIdentifier"))
        assertFalse(runCatching { CloudBackupEditionPolicy.validateUpload(bizFlow, false) }.isSuccess)
    }

    @Test
    fun downloadAcceptsWrappedAndDirectBackupsOnlyForTheMatchingEdition() {
        val bizFlowBackup = JSONObject().put("appIdentifier", "BizFlowERPBackup")
        val alawalaBackup = JSONObject().put("appIdentifier", "AlawalaAluminiumBackup")

        assertEquals(
            "BizFlowERPBackup",
            CloudBackupEditionPolicy.extractDownload(JSONObject().put("androidAppBackup", bizFlowBackup), true)?.optString("appIdentifier")
        )
        assertEquals(
            "BizFlowERPBackup",
            CloudBackupEditionPolicy.extractDownload(bizFlowBackup, true)?.optString("appIdentifier")
        )
        assertNull(CloudBackupEditionPolicy.extractDownload(JSONObject().put("androidAppBackup", alawalaBackup), true))
        assertNull(CloudBackupEditionPolicy.extractDownload(alawalaBackup, true))

        assertEquals(
            "AlawalaAluminiumBackup",
            CloudBackupEditionPolicy.extractDownload(JSONObject().put("androidAppBackup", alawalaBackup), false)?.optString("appIdentifier")
        )
        assertNull(CloudBackupEditionPolicy.extractDownload(bizFlowBackup, false))
    }
}
