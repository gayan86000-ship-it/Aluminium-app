package com.example.data.sync

import java.net.URI
import java.util.Locale

/**
 * Restrict BizFlow cloud operations to the exact first-party staging and production API hosts.
 * Exact hostname matching prevents lookalike domains from being accepted.
 */
internal fun isOfficialBizFlowApi(baseUrl: String): Boolean {
    val host = runCatching { URI(baseUrl.trim()).host?.lowercase(Locale.ROOT) }.getOrNull()
        ?: return false
    return host == "bizflow-erp-staging-api.gayan86000.workers.dev" ||
        host == "bizflow-erp-production-api.gayan86000.workers.dev"
}

internal fun canRegisterBizFlowCloudAccount(baseUrl: String): Boolean = isOfficialBizFlowApi(baseUrl)


/**
 * Restrict the legacy Alawala app to its own cloud API. It must never sign in to BizFlow.
 */
internal fun isOfficialAlawalaApi(baseUrl: String): Boolean {
    val host = runCatching { URI(baseUrl.trim()).host?.lowercase(Locale.ROOT) }.getOrNull()
        ?: return false
    return host == "alawala-aluminium-api.gayan86000.workers.dev"
}
