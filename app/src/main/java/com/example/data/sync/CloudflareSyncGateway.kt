package com.example.data.sync

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.concurrent.TimeUnit

enum class SyncContractState {
    PENDING_API_VERIFICATION
}

data class SyncStatusReport(
    val contractState: SyncContractState = SyncContractState.PENDING_API_VERIFICATION,
    val baseUrl: String,
    val isServerReachable: Boolean? = null,
    val httpStatusCode: Int? = null,
    val statusMessage: String
)

/**
 * Offline-first synchronization gateway for the existing Cloudflare Worker + D1 backend.
 *
 * IMPORTANT SAFETY RULE:
 * The exact production API endpoints, authentication tokens, and D1 table contracts for
 * https://alawala-aluminium.gayan86000.workers.dev/ could not be verified from public sources.
 * Therefore, this gateway NEVER invents endpoints, NEVER writes/overwrites production D1 data,
 * and operates safely in read-only reachability check mode until the API contract is verified.
 */
class CloudflareSyncGateway {
    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(8, TimeUnit.SECONDS)
        .readTimeout(8, TimeUnit.SECONDS)
        .build()

    suspend fun checkConnectivityReadOnly(baseUrl: String): SyncStatusReport =
        withContext(Dispatchers.IO) {
            val cleanUrl = baseUrl.trim().ifBlank {
                "https://alawala-aluminium.gayan86000.workers.dev/"
            }
            if (!cleanUrl.startsWith("https://")) {
                return@withContext SyncStatusReport(
                    baseUrl = cleanUrl,
                    isServerReachable = false,
                    statusMessage = "Only HTTPS URLs are allowed for secure synchronization."
                )
            }
            return@withContext try {
                // Safe read-only HEAD request to verify HTTPS host availability without mutating data
                val request = Request.Builder()
                    .url(cleanUrl)
                    .head()
                    .build()
                client.newCall(request).execute().use { response ->
                    SyncStatusReport(
                        baseUrl = cleanUrl,
                        isServerReachable = true,
                        httpStatusCode = response.code,
                        statusMessage = "HTTPS host responded (HTTP ${response.code}). Data sync remains safely paused pending verified Worker API contract."
                    )
                }
            } catch (e: Exception) {
                SyncStatusReport(
                    baseUrl = cleanUrl,
                    isServerReachable = false,
                    statusMessage = "Offline mode active: could not reach host (${e.javaClass.simpleName}). Local Room records remain safe."
                )
            }
        }
}
