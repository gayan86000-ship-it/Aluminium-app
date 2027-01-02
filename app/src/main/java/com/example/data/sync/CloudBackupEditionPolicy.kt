package com.example.data.sync

import org.json.JSONObject

internal object CloudBackupEditionPolicy {
    fun expectedIdentifier(bizFlowEdition: Boolean): String =
        if (bizFlowEdition) "BizFlowERPBackup" else "AlawalaAluminiumBackup"

    fun validateUpload(backupJson: String, bizFlowEdition: Boolean): JSONObject {
        val backup = runCatching { JSONObject(backupJson) }.getOrElse {
            throw IllegalArgumentException("The backup JSON is invalid.")
        }
        require(backup.optString("appIdentifier") == expectedIdentifier(bizFlowEdition)) {
            "This backup belongs to a different app edition."
        }
        return backup
    }

    fun extractDownload(cloudData: JSONObject, bizFlowEdition: Boolean): JSONObject? {
        val expected = expectedIdentifier(bizFlowEdition)
        val backup = if (cloudData.has("androidAppBackup")) {
            cloudData.optJSONObject("androidAppBackup")
        } else if (cloudData.optString("appIdentifier") == expected) {
            cloudData
        } else {
            null
        }
        return backup?.takeIf { it.optString("appIdentifier") == expected }
    }
}
