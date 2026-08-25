package com.example.aireceiptprocess.AI

import android.util.Base64
import com.example.aireceiptprocess.Model.Receipt
import com.example.aireceiptprocess.Model.ReceiptItem
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException

/**
 * Sends a receipt photo to Google Gemini (free tier) and turns the reply into a Receipt.
 * Get a free API key at https://aistudio.google.com/apikey
 */
class ReceiptAIService(private val apiKey: String) {

    private val client = OkHttpClient()

    private val endpoint =
        "https://generativelanguage.googleapis.com/v1beta/models/gemini-3.1-flash-lite:generateContent?key=$apiKey"

    private val instructions = """
        Read this receipt photo and reply with ONLY this JSON, nothing else, no markdown:
        {
          "store": "store name",
          "date": "yyyy-MM-dd",
          "total": 0.00,
          "items": [
            { "qty": 1, "name": "item name", "description": "options if any", "amount": 0.00 }
          ]
        }
    """.trimIndent()

    // Runs on a background thread — call this from viewModelScope.launch(Dispatchers.IO)
    fun scanReceipt(imageBytes: ByteArray): Receipt {
        val base64Image = Base64.encodeToString(imageBytes, Base64.NO_WRAP)

        // IMPORTANT: build every array with JSONArray explicitly.
        // Android's org.json.JSONObject.put(key, Object) does NOT auto-convert a
        // Kotlin List into a JSON array — it just stringifies the list, which produces
        // broken double-encoded JSON that the AI rejects with a 400 error.
        val textPart = JSONObject().put("text", instructions)

        val imagePart = JSONObject().put(
            "inline_data",
            JSONObject()
                .put("mime_type", "image/jpeg")
                .put("data", base64Image)
        )

        val parts = JSONArray()
            .put(textPart)
            .put(imagePart)

        val contentItem = JSONObject().put("parts", parts)

        val contents = JSONArray().put(contentItem)

        val requestJson = JSONObject().put("contents", contents)

        val body = requestJson.toString().toRequestBody("application/json".toMediaType())
        val request = Request.Builder()
            .url(endpoint)
            .post(body)
            .build()

        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) {
                throw IOException("AI request failed: ${response.code} — ${response.body?.string()}")
            }

            val responseText = response.body?.string().orEmpty()

            val aiReply = JSONObject(responseText)
                .getJSONArray("candidates")
                .getJSONObject(0)
                .getJSONObject("content")
                .getJSONArray("parts")
                .getJSONObject(0)
                .getString("text")
                .trim()
                .removePrefix("```json")
                .removePrefix("```")
                .removeSuffix("```")
                .trim()

            return parseReceiptJson(aiReply)
        }
    }

    private fun parseReceiptJson(text: String): Receipt {
        val json = JSONObject(text)
        val itemsArray = json.getJSONArray("items")

        val items = mutableListOf<ReceiptItem>()
        for (i in 0 until itemsArray.length()) {
            val itemJson = itemsArray.getJSONObject(i)
            items.add(
                ReceiptItem(
                    name = itemJson.getString("name"),
                    description = itemJson.optString("description", ""),
                    qty = itemJson.optInt("qty", 1),
                    amount = itemJson.getDouble("amount")
                )
            )
        }

        return Receipt(
            storeName = json.getString("store"),
            date = json.getString("date"),
            totalAmount = json.getDouble("total"),
            items = items
        )
    }
}