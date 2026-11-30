package com.sakib.mymoviehouse.data.remote

import com.google.gson.JsonParser
import com.sakib.mymoviehouse.data.local.PrefsStore
import retrofit2.HttpException
import java.io.IOException
import java.net.SocketTimeoutException
import java.net.UnknownHostException

/**
 * Extracts precise backend/HTTP error messages (e.g. HTTP 404 Not Found + JSON {"error":"..."} + Base URL)
 * so the user immediately sees why a request failed and can fix the Backend URL in Settings.
 */
object ApiErrorParser {
    fun format(throwable: Throwable, contextLabel: String? = null): String {
        val currentBase = PrefsStore.getBaseUrl()
        val prefix = if (!contextLabel.isNullOrBlank()) "$contextLabel: " else ""

        return when (throwable) {
            is HttpException -> {
                val code = throwable.code()
                val rawUrl = throwable.response()?.raw()?.request?.url?.toString() ?: currentBase
                val rawBody = try {
                    throwable.response()?.errorBody()?.string()?.trim()
                } catch (_: Exception) {
                    null
                }
                val parsedJsonError = rawBody?.let { extractJsonError(it) }
                val baseMsg = parsedJsonError
                    ?: rawBody?.takeIf { it.isNotBlank() && !it.startsWith("<") }
                    ?: throwable.message().takeIf { it.isNotBlank() }
                    ?: "Request failed"

                if (code == 404) {
                    "${prefix}HTTP 404 Not Found at $rawUrl ($baseMsg). Update Backend URL in Settings if your Render/server URL changed."
                } else {
                    "${prefix}HTTP $code at $rawUrl: $baseMsg"
                }
            }
            is SocketTimeoutException ->
                "${prefix}Connection timed out waiting for $currentBase (Render free tier servers may take 30-60s to wake up)."
            is UnknownHostException ->
                "${prefix}Cannot resolve host for $currentBase. Check your internet connection or Backend URL in Settings."
            is IOException ->
                "${prefix}Network error reaching $currentBase: ${throwable.localizedMessage ?: "IO Error"}"
            else ->
                "${prefix}${throwable.localizedMessage ?: "Unexpected error"}"
        }
    }

    private fun extractJsonError(rawBody: String): String? {
        return try {
            val el = JsonParser.parseString(rawBody)
            if (el.isJsonObject) {
                val obj = el.asJsonObject
                obj.get("error")?.takeIf { it.isJsonPrimitive }?.asString
                    ?: obj.get("message")?.takeIf { it.isJsonPrimitive }?.asString
            } else null
        } catch (_: Exception) {
            null
        }
    }
}
