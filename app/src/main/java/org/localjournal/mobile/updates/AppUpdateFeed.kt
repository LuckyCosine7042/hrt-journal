package org.localjournal.mobile.updates

import java.io.IOException
import java.net.URI
import javax.net.ssl.HttpsURLConnection
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.*

internal data class AppRelease(val version: String, val url: String, val code: Int?)

internal fun secureUri(text: String): URI? = runCatching { URI(text.trim()) }.getOrNull()
    ?.takeIf { it.scheme.equals("https", ignoreCase = true) && !it.host.isNullOrBlank() && it.userInfo == null }

internal fun updateEndpoint(text: String): URI? {
    val source = secureUri(text)?.takeIf { it.fragment == null } ?: return null
    if (!source.host.equals("github.com", ignoreCase = true)) return source
    val repo = Regex("/([A-Za-z0-9_.-]+)/([A-Za-z0-9_.-]+?)(?:/releases(?:/latest)?)?/?")
        .matchEntire(source.path) ?: return null
    if (repo.groupValues.drop(1).any { it in setOf(".", "..") }) return null
    return URI("https://api.github.com/repos/${repo.groupValues[1]}/${repo.groupValues[2]}/releases/latest")
}

private fun versionParts(text: String): List<Int>? {
    val tokens = Regex("[vV]?(\\d+)\\.(\\d+)\\.(\\d+)").matchEntire(text.trim())?.groupValues?.drop(1) ?: return null
    return tokens.map { it.toIntOrNull() ?: return null }
}

internal fun parseRelease(raw: String, installedVersion: String, installedCode: Int): AppRelease? {
    val json = Json.parseToJsonElement(raw).jsonObject
    fun string(key: String) = (json[key] as? JsonPrimitive)?.takeIf { it.isString }?.contentOrNull
    val github = "tag_name" in json
    if (github && listOf("draft", "prerelease").any { (json[it] as? JsonPrimitive)?.booleanOrNull == true }) return null
    val name = requireNotNull(string(if (github) "tag_name" else "versionName"))
    val latest = requireNotNull(versionParts(name))
    val url = requireNotNull(secureUri(requireNotNull(string(if (github) "html_url" else "url"))))
    val code = if (github) null else requireNotNull((json["versionCode"] as? JsonPrimitive)?.takeUnless { it.isString }?.intOrNull)
    val newer = if (code == null) {
        val installed = requireNotNull(versionParts(installedVersion))
        latest.zip(installed).map { (a, b) -> a.compareTo(b) }.firstOrNull { it != 0 } == 1
    } else {
        require(code > 0)
        code > installedCode
    }
    return if (newer) AppRelease(latest.joinToString("."), url.toASCIIString(), code) else null
}

internal suspend fun fetchAppRelease(source: String, installedVersion: String, installedCode: Int): AppRelease? =
    withContext(Dispatchers.IO) {
        val endpoint = requireNotNull(updateEndpoint(source))
        val connection = endpoint.toURL().openConnection() as HttpsURLConnection
        try {
            connection.instanceFollowRedirects = false
            connection.useCaches = false
            connection.connectTimeout = 8_000
            connection.readTimeout = 8_000
            connection.setRequestProperty("Accept", "application/json")
            connection.setRequestProperty("User-Agent", "hrt-and-Journal")
            if (connection.responseCode != 200) throw IOException("HTTP ${connection.responseCode}")
            val maxBytes = 256 * 1024
            val body = connection.inputStream.use { input ->
                val contents = java.io.ByteArrayOutputStream()
                val buffer = ByteArray(8192)
                while (true) {
                    val read = input.read(buffer)
                    if (read == -1) break
                    if (contents.size() + read > maxBytes) throw IOException("Update response is too large")
                    contents.write(buffer, 0, read)
                }
                contents.toString(Charsets.UTF_8.name())
            }
            parseRelease(body, installedVersion, installedCode)
        } finally {
            connection.disconnect()
        }
    }