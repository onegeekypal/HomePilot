package pl.onegeekypal.homepilot

import io.github.jan.supabase.auth.Auth
import io.github.jan.supabase.auth.FlowType
import io.github.jan.supabase.createSupabaseClient
import io.github.jan.supabase.logging.LogLevel
import pl.onegeekypal.homepilot.BuildKonfig.supabaseApiKey
import pl.onegeekypal.homepilot.BuildKonfig.supabaseUrl

val supabaseModule = createSupabaseClient(
            supabaseUrl = supabaseUrl,
            supabaseKey = supabaseApiKey,
        ) {
            defaultLogLevel = LogLevel.DEBUG
            install(Auth) {
                flowType = FlowType.PKCE
            }
        }
