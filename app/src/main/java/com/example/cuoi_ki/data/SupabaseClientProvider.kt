package com.example.cuoi_ki.data

import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.auth.Auth
import io.github.jan.supabase.createSupabaseClient
import io.github.jan.supabase.postgrest.Postgrest
import io.github.jan.supabase.storage.Storage

object SupabaseClientProvider {
    const val SUPABASE_URL = "https://gaambilmlozhhgomqxzg.supabase.co"
    const val SUPABASE_PUBLISHABLE_KEY = "sb_publishable_oxdiak8sFPqdaj1AErjctg_rPK20Uov"

    val client: SupabaseClient by lazy {
        createSupabaseClient(
            supabaseUrl = SUPABASE_URL,
            supabaseKey = SUPABASE_PUBLISHABLE_KEY
        ) {
            install(Auth)
            install(Postgrest)
            install(Storage)
        }
    }
}
