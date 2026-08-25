package com.example.aireceiptprocess.Data

import io.github.jan.supabase.createSupabaseClient
import io.github.jan.supabase.postgrest.Postgrest
import io.github.jan.supabase.storage.Storage
import io.github.jan.supabase.gotrue.Auth

// One shared connection to Supabase for the whole app.
// "Client" here just means "connection object" — it is NOT customer data.
// Ask your teammate who built login if they already made one of these —
// there should only be ONE in the whole project.
object SupabaseClient {

    val instance = createSupabaseClient(
        supabaseUrl = "https://muuqycoxdyeeqzgiluxj.supabase.co",
        supabaseKey = "sb_publishable_plxllMLLNMQGtSDXEYuRZw__WaeA5xg"
    ) {
        install(Postgrest)
        install(Storage)
        install(Auth)
    }
}