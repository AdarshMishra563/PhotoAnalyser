package com.datepe.photoanalyzer.network

import com.datepe.photoanalyzer.model.AiObservations
import com.datepe.photoanalyzer.model.AiResult
import com.datepe.photoanalyzer.model.Background
import com.datepe.photoanalyzer.model.Expression
import com.datepe.photoanalyzer.model.EyeContact
import com.datepe.photoanalyzer.model.FaceVisibility
import com.datepe.photoanalyzer.model.Lighting
import com.datepe.photoanalyzer.model.Recent
import com.datepe.photoanalyzer.model.SafetyFlag
import com.datepe.photoanalyzer.model.Shot
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.util.concurrent.TimeUnit

/**
 * Asks the backend's AI what it sees in the photo: POST {baseUrl}/v1/photo/analyze with the JPEG.
 * Never throws: every failure becomes AiResult.Unavailable, and the app then scores from the
 * phone's own checks.
 */
class AiClient(private val baseUrl: String, private val key: String) {

    private val http = OkHttpClient.Builder()
        .connectTimeout(5, TimeUnit.SECONDS)
        .readTimeout(45, TimeUnit.SECONDS)
        .callTimeout(50, TimeUnit.SECONDS)
        .build()

    suspend fun observe(jpeg: ByteArray): AiResult = withContext(Dispatchers.IO) {
        if (key.isBlank()) return@withContext AiResult.Unavailable("The app has no analyzer key set.")
        val request = Request.Builder()
            .url("$baseUrl/v1/photo/analyze")
            .header("X-Analyzer-Key", key)
            .post(jpeg.toRequestBody("image/jpeg".toMediaType()))
            .build()
        try {
            http.newCall(request).execute().use { res ->
                val body = res.body.string()
                val json = runCatching { JSONObject(body) }.getOrNull()
                    ?: return@use AiResult.Unavailable("The analyzer server sent an unreadable answer.")
                when {
                    !res.isSuccessful -> AiResult.Unavailable(errorText(res.code, json))
                    json.optBoolean("blocked") -> AiResult.Blocked(json.optString("message", "The safety check refused this photo."))
                    json.has("observations") -> AiResult.Seen(parseObservations(json.getJSONObject("observations")), json.optString("model"))
                    else -> AiResult.Unavailable("The analyzer server sent an unexpected answer.")
                }
            }
        } catch (e: IOException) {
            AiResult.Unavailable("Couldn't reach the analyzer server.")
        }
    }

    private fun errorText(code: Int, json: JSONObject): String = when (code) {
        401 -> "The app's analyzer key doesn't match the server."
        429 -> "Too many checks in a minute. Wait a moment and try again."
        503 -> "The AI service isn't available right now."
        else -> json.optJSONObject("error")?.optString("message")?.takeIf { it.isNotBlank() }
            ?: "The analyzer server answered with an error ($code)."
    }

    companion object {
        /** Reads the backend's observations. Unknown values fall back to the most cautious choice. */
        fun parseObservations(o: JSONObject): AiObservations = AiObservations(
            peopleCount = o.optInt("peopleCount", 1).coerceIn(0, 50),
            faceVisibility = enumOf(o.optString("faceVisibility"), FaceVisibility.PARTLY_HIDDEN),
            sunglasses = o.optBoolean("sunglasses"),
            faceCovered = o.optBoolean("faceCovered"),
            lighting = enumOf(o.optString("lighting"), Lighting.OK),
            lightingNote = o.optString("lightingNote"),
            background = enumOf(o.optString("background"), Background.SOME_CLUTTER),
            backgroundNote = o.optString("backgroundNote"),
            expression = enumOf(o.optString("expression"), Expression.NEUTRAL),
            eyeContact = enumOf(o.optString("eyeContact"), EyeContact.PARTLY),
            shot = enumOf(o.optString("shot"), Shot.HALF_BODY),
            poseNote = o.optString("poseNote"),
            heavyFilter = o.optBoolean("heavyFilter"),
            looksAiGenerated = o.optBoolean("looksAiGenerated"),
            screenshotOrReshot = o.optBoolean("screenshotOrReshot"),
            textOrWatermark = o.optBoolean("textOrWatermark"),
            looksRecent = enumOf(o.optString("looksRecent"), Recent.UNSURE),
            safetyFlags = strings(o.optJSONArray("safetyFlags"))
                .mapNotNull { name -> SafetyFlag.entries.firstOrNull { it.name.equals(name, ignoreCase = true) } }
                .toSet(),
            strengths = strings(o.optJSONArray("strengths")).take(4),
            problems = strings(o.optJSONArray("problems")).take(4),
        )

        private inline fun <reified E : Enum<E>> enumOf(value: String, fallback: E): E =
            enumValues<E>().firstOrNull { it.name.equals(value, ignoreCase = true) } ?: fallback

        private fun strings(a: JSONArray?): List<String> =
            if (a == null) emptyList() else (0 until a.length()).mapNotNull { a.optString(it).trim().takeIf(String::isNotEmpty) }
    }
}
