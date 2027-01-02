package com.example.data.sync

import java.net.URI
import java.util.Locale

private const val ALAWALA_API_HOST = "alawala-aluminium-api.gayan86000.workers.dev"
private val BIZFLOW_API_HOSTS = setOf(
    "bizflow-erp-staging-api.gayan86000.workers.dev",
    "bizflow-erp-production-api.gayan86000.workers.dev"
)

/**
 * Accept only HTTPS root URLs on an exact first-party Cloudflare Worker host.
 * This prevents HTTP downgrade, lookalike hosts, custom ports and cross-app endpoints.
 */
private fun isOfficialHttpsWorkerApi(baseUrl: String, allowedHosts: Set<String>): Boolean {
    val uri = runCatching { URI(baseUrl.trim()) }.getOrNull() ?: return false
    val host = uri.host?.lowercase(Locale.ROOT) ?: return false
    return uri.scheme.equals("https", ignoreCase = true) &&
        (uri.port == -1 || uri.port == 443) &&
        uri.userInfo == null &&
        (uri.path.isNullOrBlank() || uri.path == "/") &&
        uri.query == null &&
        uri.fragment == null &&
        host in allowedHosts
}

/** BizFlow may connect only to its own official staging or production API. */
internal fun isOfficialBizFlowApi(baseUrl: String): Boolean =
    isOfficialHttpsWorkerApi(baseUrl, BIZFLOW_API_HOSTS)

internal fun canRegisterBizFlowCloudAccount(baseUrl: String): Boolean =
    isOfficialBizFlowApi(baseUrl)

/** Alawala Aluminium may connect only to its own legacy cloud API, never BizFlow. */
internal fun isOfficialAlawalaApi(baseUrl: String): Boolean =
    isOfficialHttpsWorkerApi(baseUrl, setOf(ALAWALA_API_HOST))
