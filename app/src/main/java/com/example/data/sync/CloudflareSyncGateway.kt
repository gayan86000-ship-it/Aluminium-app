package com.example.data.sync

import com.example.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import com.example.data.subscription.SubscriptionPlan
import com.example.data.subscription.SubscriptionSnapshot
import com.example.data.subscription.SubscriptionStatus
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.util.concurrent.TimeUnit

enum class SyncContractState { API_VERIFIED }

data class SyncStatusReport(
    val contractState: SyncContractState = SyncContractState.API_VERIFIED,
    val baseUrl: String,
    val isServerReachable: Boolean? = null,
    val httpStatusCode: Int? = null,
    val statusMessage: String
)

data class CloudflareLoginResult(val token: String, val username: String)

enum class VerifiedDocumentType(val apiValue: String) {
    INVOICE("INVOICE"),
    QUOTATION("QUOTATION"),
    PURCHASE_ORDER("PURCHASE_ORDER")
}

data class DocumentQrRegistration(
    val verificationUrl: String,
    val expiresAtMillis: Long
)

data class PublicDocumentVerification(
    val verified: Boolean,
    val businessName: String? = null,
    val documentType: String? = null,
    val documentNumber: String? = null,
    val issueDate: String? = null,
    val totalAmount: Double? = null,
    val currencyCode: String? = null,
    val documentStatus: String? = null,
    val verifiedAtMillis: Long? = null,
    val expiresAtMillis: Long? = null,
    val verificationNote: String? = null,
    val error: String? = null
)
data class AdminOverview(val totalAccounts: Int, val pendingPayments: Int, val activePremium: Int)
data class AdminUser(
    val id: String, val username: String, val email: String?,
    val emailVerified: Boolean, val premiumCode: String?,
    val plan: String, val status: String,
    val trialUsed: Boolean = false, val trialStartedAtMillis: Long? = null,
    val trialEndsAtMillis: Long? = null, val premiumUntilMillis: Long? = null
)
data class AdminBusiness(
    val ownerUserId: String, val ownerUsername: String,
    val businessId: String, val businessName: String,
    val phone: String, val email: String, val currencyCode: String
)
data class AdminPayment(
    val id: String, val userId: String, val billingPeriod: String,
    val amountLkr: Int, val payerName: String, val transferReference: String,
    val paymentDate: String, val status: String
)
data class AdminAuditEvent(
    val id: String, val action: String, val targetUserId: String?,
    val targetPaymentId: String?, val detailsJson: String?,
    val createdAtMillis: Long, val actorUsername: String?
)
data class CustomerPaymentRequest(
    val id: String, val billingPeriod: String, val amountLkr: Int,
    val payerName: String, val transferReference: String, val paymentDate: String,
    val status: String, val decisionNote: String?
)
data class TrackerTask(
    val id: String, val title: String, val description: String,
    val category: String, val status: String, val updatedAtMillis: Long
)
data class TrackerSummary(
    val total: Int, val completedPercent: Int,
    val counts: Map<String, Int>
)

private fun JSONObject.toSubscriptionSnapshot(): SubscriptionSnapshot {
    val data = optJSONObject("subscription") ?: JSONObject()
    val plan = runCatching {
        SubscriptionPlan.valueOf(data.optString("plan", "free").uppercase())
    }.getOrDefault(SubscriptionPlan.FREE)
    val status = runCatching {
        SubscriptionStatus.valueOf(data.optString("status", "free").uppercase())
    }.getOrDefault(SubscriptionStatus.FREE)
    val trialEnd = if (data.has("trialEndsAtMillis") && !data.isNull("trialEndsAtMillis")) {
        data.optLong("trialEndsAtMillis")
    } else null
    val premiumUntil = if (data.has("premiumUntilMillis") && !data.isNull("premiumUntilMillis")) {
        data.optLong("premiumUntilMillis")
    } else null
    val serverTime = if (data.has("serverTimeMillis") && !data.isNull("serverTimeMillis")) {
        data.optLong("serverTimeMillis")
    } else null
    return SubscriptionSnapshot(
        plan = plan,
        status = status,
        trialEndsAtMillis = trialEnd,
        premiumUntilMillis = premiumUntil,
        serverTimeMillis = serverTime,
        trialAvailable = data.optBoolean("trialAvailable", false),
        serverVerified = optBoolean("ok", false) && data.optBoolean("serverVerified", false) && serverTime != null
    )
}

class CloudflareSyncGateway {
    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .writeTimeout(30, TimeUnit.SECONDS)
        .build()

    private val jsonType = "application/json; charset=utf-8".toMediaType()

    private fun cleanBaseUrl(baseUrl: String): String {
        val clean = baseUrl.trim().trimEnd('/')
        val allowed = if (BuildConfig.BIZFLOW_EDITION) {
            isOfficialBizFlowApi(clean)
        } else {
            isOfficialAlawalaApi(clean)
        }
        require(allowed) {
            if (BuildConfig.BIZFLOW_EDITION) {
                "BizFlow cloud sync must use the official BizFlow staging or production API."
            } else {
                "Alawala Aluminium cloud sync must use the official Alawala API."
            }
        }
        return clean
    }

    private fun request(
        baseUrl: String,
        path: String,
        method: String = "GET",
        body: JSONObject? = null,
        token: String? = null
    ): JSONObject {
        val url = cleanBaseUrl(baseUrl) + path
        val builder = Request.Builder().url(url).header("Accept", "application/json")
        if (!token.isNullOrBlank()) builder.header("Authorization", "Bearer " + token)
        when (method) {
            "GET" -> builder.get()
            "POST" -> builder.post((body ?: JSONObject()).toString().toRequestBody(jsonType))
            "PUT" -> builder.put((body ?: JSONObject()).toString().toRequestBody(jsonType))
            "DELETE" -> builder.delete((body ?: JSONObject()).toString().toRequestBody(jsonType))
            else -> error("Unsupported cloud request method.")
        }
        client.newCall(builder.build()).execute().use { response ->
            val raw = response.body?.string().orEmpty()
            val parsed = runCatching { JSONObject(raw) }.getOrElse { JSONObject() }
            if (!response.isSuccessful || parsed.optBoolean("ok", false).not()) {
                val message = parsed.optString("error").ifBlank { "Cloud server returned HTTP " + response.code }
                throw IllegalStateException(message)
            }
            return parsed
        }
    }

    suspend fun checkConnectivityReadOnly(baseUrl: String): SyncStatusReport =
        withContext(Dispatchers.IO) {
            val clean = runCatching { cleanBaseUrl(baseUrl) }.getOrElse {
                return@withContext SyncStatusReport(baseUrl = baseUrl, isServerReachable = false, statusMessage = it.message ?: "Invalid server URL.")
            }
            try {
                val response = request(clean, "/health")
                SyncStatusReport(
                    baseUrl = clean,
                    isServerReachable = response.optBoolean("ok", false),
                    httpStatusCode = 200,
                    statusMessage = if (response.optBoolean("ok", false)) "Cloud API and database are reachable." else "Cloud API responded, but database health check failed."
                )
            } catch (e: Exception) {
                SyncStatusReport(
                    baseUrl = clean,
                    isServerReachable = false,
                    statusMessage = "Cloud API is unavailable: " + (e.message ?: e.javaClass.simpleName)
                )
            }
        }

    suspend fun register(baseUrl: String, username: String, password: String): CloudflareLoginResult =
        withContext(Dispatchers.IO) {
            require(username.isNotBlank()) { "Enter a username for the new cloud account." }
            require(password.length >= 6) { "Use a password with at least 6 characters." }
            val response = request(
                baseUrl,
                "/register",
                "POST",
                JSONObject().put("username", username.trim()).put("password", password)
            )
            val token = response.optString("token")
            require(token.isNotBlank()) { "Cloud registration did not return a session token." }
            CloudflareLoginResult(token, response.optString("username", username.trim()))
        }

    suspend fun login(baseUrl: String, username: String, password: String): CloudflareLoginResult =
        withContext(Dispatchers.IO) {
            require(username.isNotBlank()) { "Enter your cloud account username." }
            require(password.isNotBlank()) { "Enter your cloud account password." }
            val response = request(
                baseUrl,
                "/login",
                "POST",
                JSONObject().put("username", username.trim()).put("password", password)
            )
            val token = response.optString("token")
            require(token.isNotBlank()) { "Cloud login did not return a session token." }
            CloudflareLoginResult(token, response.optString("username", username.trim()))
        }

    suspend fun requestPasswordRecovery(baseUrl: String, username: String): String =
        withContext(Dispatchers.IO) {
            request(baseUrl, "/account/recovery/request", "POST", JSONObject().put("username", username.trim()))
                .optString("message", "If this account has a verified email, a recovery code will be sent.")
        }

    suspend fun confirmPasswordRecovery(
        baseUrl: String, username: String, code: String, newPassword: String
    ): CloudflareLoginResult = withContext(Dispatchers.IO) {
        require(newPassword.length >= 6) { "Use a password with at least 6 characters." }
        val response = request(
            baseUrl, "/account/recovery/confirm", "POST",
            JSONObject().put("username", username.trim()).put("code", code.trim()).put("newPassword", newPassword)
        )
        val token = response.optString("token")
        require(token.isNotBlank()) { "Password recovery did not return a new session." }
        CloudflareLoginResult(token, response.optString("username", username.trim()))
    }

    suspend fun deleteCloudAccount(baseUrl: String, token: String, password: String): String =
        withContext(Dispatchers.IO) {
            request(baseUrl, "/account/delete", "POST", JSONObject().put("password", password), token)
                .optString("message", "Cloud account and cloud data deleted.")
        }

    suspend fun uploadData(baseUrl: String, token: String, backupJson: String): String =
        withContext(Dispatchers.IO) {
            val backup = CloudBackupEditionPolicy.validateUpload(backupJson, BuildConfig.BIZFLOW_EDITION)
            val current = request(baseUrl, "/data", "GET", token = token)
            val existingData = current.optJSONObject("data") ?: JSONObject()
            // Preserve the existing web app's settings/docs/inventory/payroll records.
            // Android data is stored in a namespaced child key instead of replacing the shared JSON root.
            val mergedData = JSONObject(existingData.toString())
                .put("androidAppBackup", backup)
            val response = request(baseUrl, "/data", "PUT", JSONObject().put("data", mergedData), token)
            response.optString("savedAt")
        }

    suspend fun downloadData(baseUrl: String, token: String): String =
        withContext(Dispatchers.IO) {
            val response = request(baseUrl, "/data", "GET", token = token)
            val cloudData = response.optJSONObject("data")
                ?: throw IllegalStateException("There is no saved cloud backup for this account yet.")
            val androidBackup = CloudBackupEditionPolicy.extractDownload(cloudData, BuildConfig.BIZFLOW_EDITION)
            androidBackup?.toString()
                ?: throw IllegalStateException("No Android backup for this app edition exists in the cloud account. Upload this phone's data first.")
        }

    /**
     * Registers one locally saved document against the account's latest cloud backup.
     * Callers must upload a fresh backup before issuing so the server derives canonical
     * values from the same document snapshot that will be printed.
     */
    suspend fun issueDocumentVerification(
        baseUrl: String,
        token: String,
        businessId: Int,
        documentType: VerifiedDocumentType,
        documentId: Long
    ): DocumentQrRegistration = withContext(Dispatchers.IO) {
        require(businessId > 0) { "A valid business is required for QR verification." }
        require(documentId > 0L) { "Save the document before creating its QR code." }
        val response = request(
            baseUrl,
            "/documents/verification",
            "POST",
            JSONObject()
                .put("businessId", businessId.toString())
                .put("documentType", documentType.apiValue)
                .put("documentId", documentId.toString()),
            token
        )
        val url = response.optString("verificationUrl")
        require(url.startsWith("https://")) { "The verification server returned an invalid URL." }
        DocumentQrRegistration(url, response.optLong("expiresAtMillis"))
    }

    suspend fun revokeDocumentVerification(
        baseUrl: String,
        token: String,
        businessId: Int,
        documentType: VerifiedDocumentType,
        documentId: Long
    ): Boolean = withContext(Dispatchers.IO) {
        require(businessId > 0 && documentId > 0L) { "A valid saved document is required." }
        request(
            baseUrl,
            "/documents/verification/revoke",
            "POST",
            JSONObject()
                .put("businessId", businessId.toString())
                .put("documentType", documentType.apiValue)
                .put("documentId", documentId.toString()),
            token
        ).optBoolean("revoked", false)
    }

    /** Public verification deliberately sends no account bearer token. */
    suspend fun verifyDocumentQr(baseUrl: String, verificationUrl: String): PublicDocumentVerification =
        withContext(Dispatchers.IO) {
            val cleanBase = cleanBaseUrl(baseUrl)
            val parsedUrl = java.net.URI(verificationUrl)
            require(parsedUrl.scheme == "https" && parsedUrl.host == java.net.URI(cleanBase).host) {
                "This QR code does not belong to the configured BizFlow verification service."
            }
            val tokenPath = parsedUrl.rawPath ?: ""
            require(tokenPath.matches(Regex("/verify/[a-fA-F0-9]{64}"))) {
                "The QR verification link is invalid."
            }
            try {
                val response = request(cleanBase, tokenPath, "GET")
                val doc = response.optJSONObject("document") ?: JSONObject()
                PublicDocumentVerification(
                    verified = response.optBoolean("verified", false),
                    businessName = doc.optString("businessName").takeIf { it.isNotBlank() },
                    documentType = doc.optString("documentType").takeIf { it.isNotBlank() },
                    documentNumber = doc.optString("documentNumber").takeIf { it.isNotBlank() },
                    issueDate = doc.optString("issueDate").takeIf { it.isNotBlank() },
                    totalAmount = if (doc.has("totalAmount")) doc.optDouble("totalAmount") else null,
                    currencyCode = doc.optString("currencyCode").takeIf { it.isNotBlank() },
                    documentStatus = doc.optString("documentStatus").takeIf { it.isNotBlank() },
                    verifiedAtMillis = response.optLong("verifiedAtMillis").takeIf { it > 0L },
                    expiresAtMillis = response.optLong("expiresAtMillis").takeIf { it > 0L },
                    verificationNote = response.optString("verificationNote").takeIf { it.isNotBlank() }
                )
            } catch (error: Exception) {
                PublicDocumentVerification(verified = false, error = error.message ?: "Verification service is unavailable.")
            }
        }

    suspend fun sendEmailBackup(baseUrl: String, token: String): String =
        withContext(Dispatchers.IO) {
            val response = request(baseUrl, "/backup", "POST", JSONObject(), token)
            response.optString("message", "Email backup request accepted.")
        }


    suspend fun fetchSubscription(baseUrl: String, token: String): SubscriptionSnapshot =
        withContext(Dispatchers.IO) {
            request(baseUrl, "/subscription", "GET", token = token).toSubscriptionSnapshot()
        }

    suspend fun startPremiumTrial(baseUrl: String, token: String): SubscriptionSnapshot =
        withContext(Dispatchers.IO) {
            request(baseUrl, "/trial/start", "POST", JSONObject(), token).toSubscriptionSnapshot()
        }

    suspend fun submitPremiumPaymentRequest(
        baseUrl: String, token: String, billingPeriod: String, payerName: String,
        transferReference: String, paymentDate: String
    ): CustomerPaymentRequest = withContext(Dispatchers.IO) {
        val response = request(
            baseUrl, "/payments/request", "POST",
            JSONObject().put("plan", billingPeriod).put("payerName", payerName.trim())
                .put("transferReference", transferReference.trim()).put("paymentDate", paymentDate.trim()),
            token
        )
        val row = response.optJSONObject("request") ?: JSONObject()
        CustomerPaymentRequest(
            id = row.optString("id"), billingPeriod = row.optString("billingPeriod", billingPeriod),
            amountLkr = row.optInt("amountLkr"), payerName = payerName.trim(),
            transferReference = transferReference.trim(), paymentDate = paymentDate.trim(),
            status = row.optString("status", "pending"), decisionNote = null
        )
    }

    suspend fun fetchMyPaymentRequests(baseUrl: String, token: String): List<CustomerPaymentRequest> =
        withContext(Dispatchers.IO) {
            val rows = request(baseUrl, "/payments/requests", "GET", token = token)
                .optJSONArray("requests") ?: org.json.JSONArray()
            (0 until rows.length()).mapNotNull { index ->
                rows.optJSONObject(index)?.let { row ->
                    CustomerPaymentRequest(
                        id = row.optString("id"), billingPeriod = row.optString("billing_period"),
                        amountLkr = row.optInt("amount_lkr"), payerName = row.optString("payer_name"),
                        transferReference = row.optString("transfer_reference"), paymentDate = row.optString("payment_date"),
                        status = row.optString("status"), decisionNote = row.optString("decision_note").takeIf { it.isNotBlank() }
                    )
                }
            }
        }

    suspend fun requestEmailVerification(baseUrl: String, token: String, email: String): String =
        withContext(Dispatchers.IO) {
            request(baseUrl, "/account/email/request", "POST", JSONObject().put("email", email.trim()), token)
                .optString("message", "Verification code sent.")
        }

    suspend fun verifyAccountEmail(baseUrl: String, token: String, code: String): Boolean =
        withContext(Dispatchers.IO) {
            request(baseUrl, "/account/email/verify", "POST", JSONObject().put("code", code.trim()), token)
                .optBoolean("emailVerified", false)
        }

    suspend fun fetchAdminOverview(baseUrl: String, token: String): AdminOverview =
        withContext(Dispatchers.IO) {
            val data = request(baseUrl, "/admin/overview", "GET", token = token).optJSONObject("overview") ?: JSONObject()
            AdminOverview(data.optInt("totalAccounts"), data.optInt("pendingPayments"), data.optInt("activePremium"))
        }

    suspend fun fetchAdminUsers(baseUrl: String, token: String): List<AdminUser> =
        withContext(Dispatchers.IO) {
            val rows = request(baseUrl, "/admin/users", "GET", token = token).optJSONArray("users") ?: org.json.JSONArray()
            (0 until rows.length()).mapNotNull { index ->
                rows.optJSONObject(index)?.let { row ->
                    AdminUser(
                        id = row.optString("id"), username = row.optString("username"),
                        email = row.optString("email").takeIf { it.isNotBlank() },
                        emailVerified = row.optLong("email_verified_at_ms") > 0L,
                        premiumCode = row.optString("premium_code").takeIf { it.isNotBlank() },
                        plan = row.optString("plan", "free"), status = row.optString("status", "free"),
                        trialUsed = row.optInt("trial_used", 0) == 1,
                        trialStartedAtMillis = row.optLong("trial_started_at_ms").takeIf { it > 0L },
                        trialEndsAtMillis = row.optLong("trial_ends_at_ms").takeIf { it > 0L },
                        premiumUntilMillis = row.optLong("premium_until_ms").takeIf { it > 0L }
                    )
                }
            }
        }

    suspend fun fetchAdminBusinesses(baseUrl: String, token: String): List<AdminBusiness> =
        withContext(Dispatchers.IO) {
            val rows = request(baseUrl, "/admin/businesses", "GET", token = token)
                .optJSONArray("businesses") ?: org.json.JSONArray()
            (0 until rows.length()).flatMap { index ->
                val row = rows.optJSONObject(index) ?: return@flatMap emptyList()
                val ownerId = row.optString("owner_user_id")
                val ownerName = row.optString("owner_username")
                val profiles = row.optJSONArray("businesses") ?: org.json.JSONArray()
                (0 until profiles.length()).mapNotNull { profileIndex ->
                    profiles.optJSONObject(profileIndex)?.let { profile ->
                        AdminBusiness(
                            ownerUserId = ownerId, ownerUsername = ownerName,
                            businessId = profile.optString("id", profile.optString("businessId", "1")),
                            businessName = profile.optString("businessName", "Unnamed business"),
                            phone = profile.optString("phone"), email = profile.optString("email"),
                            currencyCode = profile.optString("currencyCode", "LKR")
                        )
                    }
                }
            }
        }

    suspend fun regenerateAdminPremiumCode(baseUrl: String, token: String, userId: String): String =
        withContext(Dispatchers.IO) {
            request(baseUrl, "/admin/users/" + userId + "/premium-code/regenerate", "POST", JSONObject(), token)
                .optString("premiumCode").also { code ->
                    if (code.isBlank()) throw IllegalStateException("Server did not return a Premium code.")
                }
        }

    suspend fun resetAdminTrial(baseUrl: String, token: String, userId: String) =
        withContext(Dispatchers.IO) {
            request(baseUrl, "/admin/users/" + userId + "/trial/reset", "POST", JSONObject(), token)
        }

    suspend fun fetchAdminAuditEvents(baseUrl: String, token: String): List<AdminAuditEvent> =
        withContext(Dispatchers.IO) {
            val rows = request(baseUrl, "/admin/audit", "GET", token = token)
                .optJSONArray("events") ?: org.json.JSONArray()
            (0 until rows.length()).mapNotNull { index ->
                rows.optJSONObject(index)?.let { row ->
                    AdminAuditEvent(
                        id = row.optString("id"),
                        action = row.optString("action"),
                        targetUserId = row.optString("target_user_id").takeIf { it.isNotBlank() },
                        targetPaymentId = row.optString("target_payment_id").takeIf { it.isNotBlank() },
                        detailsJson = row.optString("details_json").takeIf { it.isNotBlank() },
                        createdAtMillis = row.optLong("created_at_ms"),
                        actorUsername = row.optString("actor_username").takeIf { it.isNotBlank() }
                    )
                }
            }
        }

    suspend fun fetchAdminPayments(baseUrl: String, token: String): List<AdminPayment> =
        withContext(Dispatchers.IO) {
            val rows = request(baseUrl, "/admin/payments", "GET", token = token).optJSONArray("requests") ?: org.json.JSONArray()
            (0 until rows.length()).mapNotNull { index ->
                rows.optJSONObject(index)?.let { row ->
                    AdminPayment(
                        id = row.optString("id"), userId = row.optString("user_id"),
                        billingPeriod = row.optString("billing_period"), amountLkr = row.optInt("amount_lkr"),
                        payerName = row.optString("payer_name"), transferReference = row.optString("transfer_reference"),
                        paymentDate = row.optString("payment_date"), status = row.optString("status")
                    )
                }
            }
        }

    suspend fun reviewAdminPayment(baseUrl: String, token: String, paymentId: String, approve: Boolean): String =
        withContext(Dispatchers.IO) {
            val action = if (approve) "approve" else "reject"
            request(baseUrl, "/admin/payments/" + paymentId + "/" + action, "POST", JSONObject(), token)
                .optString("status", action)
        }

    suspend fun setAdminPremium(baseUrl: String, token: String, userId: String, active: Boolean) =
        withContext(Dispatchers.IO) {
            val action = if (active) "activate" else "deactivate"
            request(baseUrl, "/admin/users/" + userId + "/premium/" + action, "POST", JSONObject(), token)
        }

    suspend fun fetchTrackerTasks(baseUrl: String, token: String): List<TrackerTask> =
        withContext(Dispatchers.IO) {
            val rows = request(baseUrl, "/owner/tracker/tasks", "GET", token = token)
                .optJSONArray("tasks") ?: org.json.JSONArray()
            (0 until rows.length()).mapNotNull { index ->
                rows.optJSONObject(index)?.let { row ->
                    TrackerTask(
                        id = row.optString("id"),
                        title = row.optString("title"),
                        description = row.optString("description"),
                        category = row.optString("category"),
                        status = row.optString("status"),
                        updatedAtMillis = row.optLong("updated_at_ms")
                    )
                }
            }
        }

    suspend fun fetchTrackerSummary(baseUrl: String, token: String): TrackerSummary =
        withContext(Dispatchers.IO) {
            val data = request(baseUrl, "/owner/tracker/summary", "GET", token = token)
                .optJSONObject("summary") ?: JSONObject()
            val countsJson = data.optJSONObject("counts") ?: JSONObject()
            val counts = listOf("pending", "in_progress", "blocked", "verification", "completed")
                .associateWith { countsJson.optInt(it, 0) }
            TrackerSummary(data.optInt("total"), data.optInt("completedPercent"), counts)
        }

    suspend fun createTrackerMcpToken(baseUrl: String, token: String): String =
        withContext(Dispatchers.IO) {
            val result = request(baseUrl, "/owner/tracker/mcp-token", "POST", JSONObject(), token)
            result.optString("token").also {
                require(it.startsWith("bft_")) { "The server did not return a valid one-time Tracker token." }
            }
        }

    suspend fun revokeTrackerMcpToken(baseUrl: String, token: String) =
        withContext(Dispatchers.IO) {
            request(baseUrl, "/owner/tracker/mcp-token", "DELETE", JSONObject(), token)
        }

    suspend fun startTrackerTask(baseUrl: String, token: String, taskId: String, note: String = "") =
        withContext(Dispatchers.IO) {
            request(baseUrl, "/owner/tracker/tasks/$taskId/start", "POST", JSONObject().put("note", note), token)
        }

    suspend fun updateTrackerTaskStatus(baseUrl: String, token: String, taskId: String, status: String, note: String) =
        withContext(Dispatchers.IO) {
            request(baseUrl, "/owner/tracker/tasks/$taskId/status", "POST",
                JSONObject().put("status", status).put("note", note), token)
        }

    suspend fun addTrackerTaskNote(baseUrl: String, token: String, taskId: String, note: String) =
        withContext(Dispatchers.IO) {
            request(baseUrl, "/owner/tracker/tasks/$taskId/notes", "POST", JSONObject().put("note", note), token)
        }

    suspend fun logout(baseUrl: String, token: String) =
        withContext(Dispatchers.IO) {
            request(baseUrl, "/logout", "POST", JSONObject(), token)
        }
}
