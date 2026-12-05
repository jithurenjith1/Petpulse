package com.petpulse.app.data.remote

import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.util.concurrent.TimeUnit

/**
 * Pings the Cloudflare Worker so the SOS push leaves within seconds.
 *
 * Deliberately fire-and-forget: the alert is already saved in Firestore by the time
 * this runs, so a failed ping must never fail the alert. If the placeholders below are
 * still unfilled the call returns immediately and the five-minute cron picks it up.
 */
object SosDispatch {

    // ===== OWNER: paste the two values from the Cloudflare Worker =====
    private const val WORKER_URL = "https://wagmiya-sos.itspetpulse.workers.dev"
    private const val WORKER_KEY = "wagmiyaSOS2026xK9mPzQ"
    // =================================================================

    private const val TAG = "SosDispatch"

    private val client by lazy {
        OkHttpClient.Builder()
            .connectTimeout(10, TimeUnit.SECONDS)
            .writeTimeout(10, TimeUnit.SECONDS)
            .readTimeout(10, TimeUnit.SECONDS)
            .build()
    }

    private fun configured(): Boolean =
        !WORKER_URL.startsWith("PASTE_") && !WORKER_KEY.startsWith("PASTE_")

    suspend fun dispatch(petName: String, species: String, lat: Double, lng: Double) {
        if (!configured()) return
        withContext(Dispatchers.IO) {
            try {
                val json = JSONObject()
                    .put("petName", petName)
                    .put("species", species)
                    .put("lat", lat)
                    .put("lng", lng)
                    .toString()
                val req = Request.Builder()
                    .url(WORKER_URL)
                    .header("x-wagmiya-key", WORKER_KEY)
                    .post(json.toRequestBody("application/json".toMediaType()))
                    .build()
                client.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) {
                        Log.e(TAG, "worker returned " + resp.code)
                    }
                }
            } catch (e: Exception) {
                // The cron still covers this alert; never surface it to the user.
                Log.e(TAG, "instant dispatch failed", e)
            }
        }
    }
}
