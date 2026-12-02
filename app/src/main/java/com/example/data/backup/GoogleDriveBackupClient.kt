package com.example.data.backup

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.InputStream
import java.io.OutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.nio.charset.StandardCharsets

/**
 * Uploads the app's JSON export to the user's Google Drive.
 * The caller must obtain an OAuth access token after the user grants Drive file access.
 */
class GoogleDriveBackupClient(private val accessToken: String) {
    companion object {
        private const val API = "https://www.googleapis.com/drive/v3"
        private const val UPLOAD_API = "https://www.googleapis.com/upload/drive/v3"
        private const val BACKUP_FILE_NAME = "AlawalaAluminium_AutoBackup.json"
        private const val MIME_TYPE = "application/json"
        private const val CONNECT_TIMEOUT_MS = 15_000
        private const val READ_TIMEOUT_MS = 30_000
    }

    data class UploadResult(val fileId: String, val fileName: String, val webViewLink: String?)

    suspend fun uploadOrReplaceBackup(json: String): UploadResult = withContext(Dispatchers.IO) {
        require(accessToken.isNotBlank()) { "Google Drive authorization is required." }
        val existingId = findExistingBackupId()
        val boundary = "AlawalaBackup-${System.currentTimeMillis()}"
        val metadata = JSONObject().apply {
            put("name", BACKUP_FILE_NAME)
            put("mimeType", MIME_TYPE)
        }.toString()

        val endpoint = if (existingId == null) {
            "$UPLOAD_API/files?uploadType=multipart&fields=id,name,webViewLink"
        } else {
            "$UPLOAD_API/files/$existingId?uploadType=multipart&fields=id,name,webViewLink"
        }
        val connection = openConnection(URL(endpoint), if (existingId == null) "POST" else "PATCH")
        connection.setRequestProperty("Content-Type", "multipart/related; boundary=$boundary")
        connection.doOutput = true

        connection.outputStream.use { output ->
            writePart(output, "--$boundary\r\nContent-Type: application/json; charset=UTF-8\r\n\r\n")
            writePart(output, metadata)
            writePart(output, "\r\n--$boundary\r\nContent-Type: $MIME_TYPE\r\n\r\n")
            writePart(output, json)
            writePart(output, "\r\n--$boundary--")
        }

        val result = JSONObject(readResponse(connection))
        UploadResult(
            fileId = result.getString("id"),
            fileName = result.optString("name", BACKUP_FILE_NAME),
            webViewLink = result.optString("webViewLink").takeIf { it.isNotBlank() }
        )
    }

    private fun findExistingBackupId(): String? {
        val escapedName = BACKUP_FILE_NAME.replace("\\", "\\\\").replace("'", "\\'")
        val query = "name='$escapedName' and trashed=false"
        val encodedQuery = URLEncoder.encode(query, StandardCharsets.UTF_8.name())
        val url = URL("$API/files?q=$encodedQuery&pageSize=10&fields=files(id,name,modifiedTime)&orderBy=modifiedTime desc")
        val response = readResponse(openConnection(url, "GET"))
        val files = JSONObject(response).optJSONArray("files") ?: JSONArray()
        return if (files.length() == 0) null
        else files.getJSONObject(0).optString("id").takeIf { it.isNotBlank() }
    }

    private fun openConnection(url: URL, method: String): HttpURLConnection =
        (url.openConnection() as HttpURLConnection).apply {
            requestMethod = method
            connectTimeout = CONNECT_TIMEOUT_MS
            readTimeout = READ_TIMEOUT_MS
            setRequestProperty("Authorization", "Bearer $accessToken")
            setRequestProperty("Accept", "application/json")
        }

    private fun readResponse(connection: HttpURLConnection): String {
        val status = connection.responseCode
        val stream: InputStream = if (status in 200..299) connection.inputStream
        else connection.errorStream ?: throw IllegalStateException("Google Drive request failed (HTTP $status).")
        val body = stream.bufferedReader(StandardCharsets.UTF_8).use { it.readText() }
        connection.disconnect()
        if (status !in 200..299) {
            val message = runCatching { JSONObject(body).optJSONObject("error")?.optString("message") }
                .getOrNull().orEmpty()
            throw IllegalStateException("Google Drive request failed (HTTP $status): $message")
        }
        return body
    }

    private fun writePart(output: OutputStream, value: String) {
        output.write(value.toByteArray(StandardCharsets.UTF_8))
    }
}
