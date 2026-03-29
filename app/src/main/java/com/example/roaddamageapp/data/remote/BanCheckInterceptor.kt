package com.example.roaddamageapp.data.remote

import com.example.roaddamageapp.util.BanEventBus
import com.example.roaddamageapp.util.BanInfo
import com.google.gson.Gson
import com.google.gson.JsonObject
import okhttp3.Interceptor
import okhttp3.Response
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class BanCheckInterceptor @Inject constructor(
    private val banEventBus: BanEventBus
) : Interceptor {

    private val gson = Gson()

    override fun intercept(chain: Interceptor.Chain): Response {
        val response = chain.proceed(chain.request())
        if (response.code == 403) {
            try {
                val bodyString = response.peekBody(Long.MAX_VALUE).string()
                if (bodyString.contains("USER_BANNED")) {
                    val banInfo = parseBanInfo(bodyString)
                    banEventBus.tryEmit(banInfo)
                }
            } catch (_: Exception) {
                // Parsing failed — don't crash the interceptor
            }
        }
        return response
    }

    private fun parseBanInfo(body: String): BanInfo {
        return try {
            val root = gson.fromJson(body, JsonObject::class.java)
            val detail = root.getAsJsonObject("detail")
            BanInfo(
                isPermanent = detail?.get("is_permanent")?.asBoolean ?: false,
                banUntilMs = detail?.get("ban_until")?.asLong,
                reason = detail?.get("reason")?.asString,
                falseReportCount = detail?.get("false_report_count")?.asInt ?: 0
            )
        } catch (_: Exception) {
            BanInfo(isPermanent = false)
        }
    }
}
