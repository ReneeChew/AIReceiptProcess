package com.example.aireceiptprocess.Data

import com.example.aireceiptprocess.Model.Receipt
import io.github.jan.supabase.gotrue.auth
import io.github.jan.supabase.postgrest.postgrest
import io.github.jan.supabase.storage.storage
import kotlinx.serialization.Serializable
import java.util.UUID

/**
 * Saves an AI-scanned receipt to Supabase:
 *  1. upload the photo to Storage
 *  2. insert the receipt row (with the items as a JSON column — simplest option
 *     for a student project, no need for a second "receipt_items" table)
 *
 * Supabase SQL (run once in the Supabase SQL editor):
 *
 * create table receipts (
 *   id uuid primary key default gen_random_uuid(),
 *   user_id uuid references auth.users not null,
 *   store_name text not null,
 *   date not null,
 *   total_amount numeric(10,2) not null,
 *   image_url text,
 *   items jsonb,
 *   created_at timestamptz default now()
 * );
 *
 * Also create a Storage bucket named "receipts" from the Supabase dashboard.
 */
class ReceiptRepository {

    private val supabase = SupabaseClient.instance

    // Row shape matching the "receipts" table above
    @Serializable
    private data class ReceiptRow(
        val user_id: String,
        val store_name: String,
        val date: String,
        val total_amount: Double,
        val image_url: String,
        val items: String // items list saved as a JSON string
    )

    suspend fun uploadImage(imageBytes: ByteArray): String {
        // FIX: this used to be `?: "unknown"` — that silently uploaded to a
        // literal "unknown/" folder when nobody was logged in, which then hit
        // Supabase's Row-Level Security policy and failed with a confusing raw
        // HTTP error instead of a clear message. Now it fails immediately and
        // clearly, matching how saveReceipt() below already handles this.
        val userId = supabase.auth.currentUserOrNull()?.id
            ?: throw IllegalStateException("No user is logged in")

        val fileName = "$userId/${UUID.randomUUID()}.jpg"
        supabase.storage.from("receipts").upload(fileName, imageBytes)
        return supabase.storage.from("receipts").publicUrl(fileName)
    }

    suspend fun saveReceipt(receipt: Receipt, imageUrl: String) {
        val userId = supabase.auth.currentUserOrNull()?.id
            ?: throw IllegalStateException("No user is logged in")

        val itemsAsJsonText = buildItemsJson(receipt)

        val row = ReceiptRow(
            user_id = userId,
            store_name = receipt.storeName,
            date = receipt.date,
            total_amount = receipt.totalAmount,
            image_url = imageUrl,
            items = itemsAsJsonText
        )

        supabase.postgrest["receipts"].insert(row)
    }

    private fun buildItemsJson(receipt: Receipt): String {
        val jsonArray = org.json.JSONArray()
        receipt.items.forEach { item ->
            val obj = org.json.JSONObject()
            obj.put("name", item.name)
            obj.put("description", item.description)
            obj.put("qty", item.qty)
            obj.put("amount", item.amount)
            jsonArray.put(obj)
        }
        return jsonArray.toString()
    }
}