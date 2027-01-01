package com.example.ui.screens

import java.net.URI
import java.util.Locale

/**
 * Account registration is supported by both official BizFlow environments.
 * Match the parsed hostname exactly so lookalike or unrelated API URLs cannot
 * accidentally enable account creation.
 */
internal fun canRegisterBizFlowCloudAccount(baseUrl: String): Boolean {
    val host = runCatching { URI(baseUrl.trim()).host?.lowercase(Locale.ROOT) }.getOrNull()
        ?: return false
    return host == "bizflow-erp-staging-api.gayan86000.workers.dev" ||
        host == "bizflow-erp-production-api.gayan86000.workers.dev"
}
