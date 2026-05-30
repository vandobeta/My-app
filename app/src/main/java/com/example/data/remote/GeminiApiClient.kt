package com.example.data.remote

import android.util.Log
import com.example.BuildConfig
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.util.concurrent.TimeUnit
import com.squareup.moshi.JsonClass
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@JsonClass(generateAdapter = true)
data class GeminiRequest(
    val contents: List<GeminiContent>,
    val systemInstruction: GeminiContent? = null
)

@JsonClass(generateAdapter = true)
data class GeminiContent(
    val parts: List<GeminiPart>,
    val role: String? = null
)

@JsonClass(generateAdapter = true)
data class GeminiPart(
    val text: String? = null,
    val inlineData: GeminiInlineData? = null
)

@JsonClass(generateAdapter = true)
data class GeminiInlineData(
    val mimeType: String,
    val data: String // Base64 representation of the snapshot
)

@JsonClass(generateAdapter = true)
data class GeminiResponse(
    val candidates: List<GeminiCandidate>?
)

@JsonClass(generateAdapter = true)
data class GeminiCandidate(
    val content: GeminiContent?
)

class GeminiApiClient {
    private val client = OkHttpClient.Builder()
        .connectTimeout(60, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .writeTimeout(60, TimeUnit.SECONDS)
        .build()

    private val moshi = Moshi.Builder()
        .add(KotlinJsonAdapterFactory())
        .build()

    private val requestAdapter = moshi.adapter(GeminiRequest::class.java)
    private val responseAdapter = moshi.adapter(GeminiResponse::class.java)

    suspend fun generateContent(
        systemInstruction: String,
        history: List<GeminiContent>,
        prompt: String,
        chartBase64: String? = null
    ): String = withContext(Dispatchers.IO) {
        val apiKey = BuildConfig.GEMINI_API_KEY
        if (apiKey == "MY_GEMINI_API_KEY" || apiKey.isEmpty()) {
            return@withContext "Error: Gemini API Key is missing. Please configure it in the AI Studio Secrets panel."
        }

        val url = "https://generativelanguage.googleapis.com/v1beta/models/gemini-3.5-flash:generateContent?key=$apiKey"
        
        // Combine history logs and user's new prompt
        val userParts = mutableListOf<GeminiPart>()
        userParts.add(GeminiPart(text = prompt))
        if (!chartBase64.isNullOrEmpty()) {
            userParts.add(GeminiPart(inlineData = GeminiInlineData(mimeType = "image/jpeg", data = chartBase64)))
        }
        val contents = history + GeminiContent(parts = userParts, role = "user")
        
        val requestBodyObject = GeminiRequest(
            contents = contents,
            systemInstruction = GeminiContent(parts = listOf(GeminiPart(text = systemInstruction)))
        )

        try {
            val requestBodyJson = requestAdapter.toJson(requestBodyObject)
            val mediaType = "application/json; charset=utf-8".toMediaType()
            val requestBody = requestBodyJson.toRequestBody(mediaType)

            val request = Request.Builder()
                .url(url)
                .post(requestBody)
                .build()

            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    val errorString = response.body?.string() ?: ""
                    Log.e("GeminiAPI", "Failed request: Code ${response.code}, Error: $errorString")
                    return@withContext "Error: API request failed (Code ${response.code}). Ensure your API key has Google AI permissions."
                }

                val responseBody = response.body?.string() ?: ""
                val geminiResponse = responseAdapter.fromJson(responseBody)
                val reply = geminiResponse?.candidates?.firstOrNull()?.content?.parts?.firstOrNull()?.text
                return@withContext reply ?: "Error: Received empty response contents from Gemini."
            }
        } catch (e: Exception) {
            Log.e("GeminiAPI", "Error calling Gemini API endpoint", e)
            return@withContext "Error details: ${e.localizedMessage ?: e.message}"
        }
    }
}
