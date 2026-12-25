package com.nuvio.app.features.party

import com.nuvio.app.core.network.RealtimeSocketFactory
import com.nuvio.app.core.sync.SyncClientIdentity
import com.nuvio.app.features.addons.httpRequestRaw
import com.nuvio.app.features.share.ShareConfig
import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.annotations.SupabaseInternal
import io.github.jan.supabase.createSupabaseClient
import io.github.jan.supabase.realtime.Realtime
import io.github.jan.supabase.realtime.websocket.KtorRealtimeWebsocketFactory
import io.github.jan.supabase.supabaseJson
import io.ktor.client.plugins.websocket.WebSockets
import io.ktor.http.encodeURLParameter
import io.ktor.serialization.kotlinx.KotlinxWebsocketSerializationConverter
import kotlinx.serialization.json.JsonObject
import kotlin.time.Duration.Companion.seconds

/**
 * Rooms live on our own server (share-server/party.js), which speaks the same language as the one this
 * was written for. It knows who is in a room by the device, so nobody has to have an account.
 */
internal object PartyServer {
    private val base: String get() = ShareConfig.SERVER_URL.trimEnd('/')

    val isAvailable: Boolean get() = base.startsWith("https://")

    fun inviteLink(code: String): String = "$base/party/$code"

    suspend fun call(function: String, params: JsonObject? = null): String {
        check(isAvailable) { "no server" }
        val answer = httpRequestRaw(
            method = "POST",
            url = "$base/party/rpc/$function",
            headers = mapOf("Accept" to "application/json", "Content-Type" to "application/json"),
            body = params?.toString() ?: "{}",
        )
        check(answer.status in 200..299) { "watch party call answered ${answer.status}" }
        return answer.body
    }

    /** A line of its own for each room, because the room is part of its address. */
    @OptIn(SupabaseInternal::class)
    fun connect(partyId: String): SupabaseClient {
        val device = SyncClientIdentity.currentClientId()
        val address = base.replaceFirst("http", "ws") + "/party/live/$partyId/websocket?apikey=${device.encodeURLParameter()}&vsn=1.0.0"
        lateinit var client: SupabaseClient
        client = createSupabaseClient(supabaseUrl = base, supabaseKey = device) {
            httpConfig {
                install(WebSockets) {
                    contentConverter = KotlinxWebsocketSerializationConverter(supabaseJson)
                }
            }
            install(Realtime) {
                reconnectDelay = 3.seconds
                // The library only knows one address for everything, so the room's own is given here.
                websocketFactory = RealtimeSocketFactory { _ ->
                    KtorRealtimeWebsocketFactory(client.httpClient.httpClient).create(address)
                }
            }
        }
        return client
    }
}
