package com.example.ambamart.data.remote

import io.github.jan.supabase.auth.Auth
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.createSupabaseClient
import io.github.jan.supabase.postgrest.Postgrest
import io.github.jan.supabase.postgrest.postgrest
import io.github.jan.supabase.storage.Storage
import io.github.jan.supabase.storage.storage

object SupabaseClient {
    // ------------------------------------------------------------------
    // KREDENSIAL SUPABASE (Project Settings > API Keys).
    // Hanya publishable/anon key yang boleh ada di aplikasi, JANGAN secret/service_role key.
    // Skema database & policy: supabase/schema.sql
    // ------------------------------------------------------------------
    const val SUPABASE_URL = "https://ssphjakzyjsijjmvvutk.supabase.co"
    const val SUPABASE_ANON_KEY = "sb_publishable_PV1VVdzJ7iZ1mpyID22nPA_YWq_OhKd"

    // Supabase Auth needs an email; usernames are mapped to internal addresses that never receive mail
    const val USERNAME_EMAIL_DOMAIN = "ambamart.app"

    val client = createSupabaseClient(SUPABASE_URL, SUPABASE_ANON_KEY) {
        install(Auth)
        install(Postgrest)
        install(Storage)
    }

    val auth get() = client.auth
    val db get() = client.postgrest
    val storage get() = client.storage
}
