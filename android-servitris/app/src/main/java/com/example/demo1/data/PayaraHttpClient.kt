package com.example.demo1.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URI

/** Basadressen kan inkludera Payaras kontext och API-prefix. */
class PayaraHttpClient(baseUrl: String) {
    private val baseUri = URI(baseUrl.trim()).let { uri ->
        require(
            uri.scheme in listOf("https", "http") && uri.host != null &&
                uri.rawUserInfo == null && uri.rawQuery == null && uri.rawFragment == null
        ) { "Ange en fullständig serveradress med http eller https." }
        URI(uri.toString().trimEnd('/') + "/")
    }

    suspend fun get(path: String): String = request("GET", path)

    suspend fun post(path: String, json: String): String = request("POST", path, json)

    private suspend fun request(method: String, path: String, json: String? = null): String =
        withContext(Dispatchers.IO) {
            val relativePath = URI(path)
            require(
                !relativePath.isAbsolute && relativePath.rawAuthority == null &&
                    !relativePath.path.isNullOrEmpty() && !relativePath.path.startsWith("/") &&
                    ".." !in relativePath.path.split('/') && relativePath.rawFragment == null
            ) { "Ange en relativ API-sökväg, till exempel tables." }

            val connection = baseUri.resolve(relativePath).toURL().openConnection() as HttpURLConnection
            try {
                connection.requestMethod = method
                connection.connectTimeout = 10_000
                connection.readTimeout = 10_000
                connection.instanceFollowRedirects = false
                connection.useCaches = false
                connection.setRequestProperty("Accept", "application/json")
                if (json != null) {
                    connection.doOutput = true
                    connection.setRequestProperty("Content-Type", "application/json; charset=utf-8")
                    connection.outputStream.use { it.write(json.toByteArray(Charsets.UTF_8)) }
                }

                val status = connection.responseCode
                if (status !in 200..299) {
                    val body = connection.errorStream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }
                    val details = body?.let {
                        runCatching { JSONObject(it) }.getOrNull()
                    }
                    throw HttpStatusException(
                        status,
                        details?.optString("message")?.takeIf { it.isNotBlank() },
                        details?.optString("code")?.takeIf { it.isNotBlank() }
                    )
                }
                if (status == HttpURLConnection.HTTP_NO_CONTENT) return@withContext ""
                connection.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
            } finally {
                connection.disconnect()
            }
        }
}

class HttpStatusException(
    val statusCode: Int,
    val serverMessage: String? = null,
    val serverCode: String? = null
) : IOException("HTTP $statusCode")
