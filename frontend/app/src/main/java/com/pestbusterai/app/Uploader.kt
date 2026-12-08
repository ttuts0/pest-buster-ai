package com.pestbusterai.app

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject

object Uploader {
    private val ENDPOINT = BuildConfig.PBAI_ENDPOINT
    private val APP_SECRET = BuildConfig.PBAI_APP_SECRET
    private val http = OkHttpClient()

    suspend fun upload(bytes: ByteArray, filename: String, flightId: String) = withContext(Dispatchers.IO) {
        // 1. Ask the Lambda for a one-time upload link
        val body = JSONObject()
            .put("flight_id", flightId)
            .put("filename", filename)
            .toString()
        val ask = Request.Builder()
            .url(ENDPOINT)
            .header("x-app-secret", APP_SECRET)
            .post(body.toRequestBody("application/json".toMediaType()))
            .build()
        val link = http.newCall(ask).execute().use { resp ->
            val text = resp.body?.string().orEmpty()
            if (!resp.isSuccessful) error("Link request failed (${resp.code}): $text")
            JSONObject(text).getString("url")
        }

        // 2. Upload the photo straight to S3
        val put = Request.Builder()
            .url(link)
            .put(bytes.toRequestBody("image/jpeg".toMediaType()))
            .build()
        http.newCall(put).execute().use { resp ->
            if (!resp.isSuccessful) error("Upload failed (${resp.code})")
        }
    }
}