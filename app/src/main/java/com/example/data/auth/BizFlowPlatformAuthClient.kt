package com.example.data.auth

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.util.concurrent.TimeUnit

data class PlatformAuthResult(
    val accessToken: String? = null,
    val refreshToken: String? = null,
    val mfaToken: String? = null,
    val verificationRequired: Boolean = false,
    val mfaRequired: Boolean = false,
    val message: String? = null
)

/**
 * Client for the next-generation NestJS API.
 *
 * Kept separate from the legacy Cloudflare account gateway until the new API
 * has a verified staging URL and the complete sign-in UI can be switched safely.
 */
class BizFlowPlatformAuthClient(
    private val baseUrl: String,
    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .writeTimeout(20, TimeUnit.SECONDS)
        .build()
) {
    private val jsonType = "application/json; charset=utf-8".toMediaType()

    private fun request(
        path: String,
        payload: JSONObject,
        bearerToken: String? = null
    ): JSONObject {
        val url = baseUrl.trim().trimEnd('/') + "/api/v1" + path
        require(url.startsWith("https://")) { "BizFlow API must use HTTPS." }
        val builder = Request.Builder()
            .url(url)
            .header("Accept", "application/json")
            .post(payload.toString().toRequestBody(jsonType))
        if (!bearerToken.isNullOrBlank()) {
            builder.header("Authorization", "Bearer $bearerToken")
        }
        client.newCall(builder.build()).execute().use { response ->
            val raw = response.body?.string().orEmpty()
            val parsed = runCatching { JSONObject(raw) }.getOrElse { JSONObject() }
            if (!response.isSuccessful) {
                val message = parsed.optString("message")
                    .ifBlank { parsed.optString("error") }
                    .ifBlank { "BizFlow API returned HTTP ${response.code}." }
                throw IllegalStateException(message)
            }
            return parsed
        }
    }

    suspend fun register(email: String, password: String, businessName: String): PlatformAuthResult =
        withContext(Dispatchers.IO) {
            val response = request(
                "/auth/register",
                JSONObject()
                    .put("email", email.trim())
                    .put("password", password)
                    .put("businessName", businessName.trim())
            )
            PlatformAuthResult(
                verificationRequired = response.optBoolean("verificationRequired"),
                message = response.optString("message").takeIf { it.isNotBlank() }
            )
        }

    suspend fun verifyEmail(email: String, code: String): PlatformAuthResult =
        withContext(Dispatchers.IO) {
            val response = request(
                "/auth/verify-email",
                JSONObject().put("email", email.trim()).put("code", code.trim())
            )
            PlatformAuthResult(
                accessToken = response.optString("accessToken").takeIf { it.isNotBlank() },
                refreshToken = response.optString("refreshToken").takeIf { it.isNotBlank() },
                message = response.optString("message").takeIf { it.isNotBlank() }
            )
        }

    suspend fun resendVerification(email: String): String = withContext(Dispatchers.IO) {
        request("/auth/resend-verification", JSONObject().put("email", email.trim()))
            .optString("message", "If the account needs verification, a code will be sent.")
    }

    suspend fun login(email: String, password: String): PlatformAuthResult =
        withContext(Dispatchers.IO) {
            val response = request(
                "/auth/login",
                JSONObject().put("email", email.trim()).put("password", password)
            )
            PlatformAuthResult(
                accessToken = response.optString("accessToken").takeIf { it.isNotBlank() },
                refreshToken = response.optString("refreshToken").takeIf { it.isNotBlank() },
                mfaToken = response.optString("mfaToken").takeIf { it.isNotBlank() },
                mfaRequired = response.optBoolean("mfaRequired"),
                message = response.optString("message").takeIf { it.isNotBlank() }
            )
        }

    suspend fun verifyMfa(challengeToken: String, code: String): PlatformAuthResult =
        withContext(Dispatchers.IO) {
            val response = request(
                "/auth/verify-mfa",
                JSONObject().put("mfaToken", challengeToken).put("code", code.trim())
            )
            PlatformAuthResult(
                accessToken = response.optString("accessToken").takeIf { it.isNotBlank() },
                refreshToken = response.optString("refreshToken").takeIf { it.isNotBlank() },
                message = response.optString("message").takeIf { it.isNotBlank() }
            )
        }

    suspend fun refresh(refreshToken: String): PlatformAuthResult = withContext(Dispatchers.IO) {
        val response = request("/auth/refresh", JSONObject().put("refreshToken", refreshToken))
        PlatformAuthResult(
            accessToken = response.optString("accessToken").takeIf { it.isNotBlank() },
            refreshToken = response.optString("refreshToken").takeIf { it.isNotBlank() }
        )
    }

    suspend fun logout(refreshToken: String) = withContext(Dispatchers.IO) {
        request("/auth/logout", JSONObject().put("refreshToken", refreshToken))
    }

    suspend fun setupMfa(accessToken: String): JSONObject = withContext(Dispatchers.IO) {
        request("/auth/mfa/setup", JSONObject(), accessToken)
    }

    suspend fun confirmMfa(accessToken: String, code: String): JSONObject = withContext(Dispatchers.IO) {
        request("/auth/mfa/confirm", JSONObject().put("code", code.trim()), accessToken)
    }

    suspend fun disableMfa(accessToken: String, code: String): JSONObject = withContext(Dispatchers.IO) {
        request("/auth/mfa/disable", JSONObject().put("code", code.trim()), accessToken)
    }
}
