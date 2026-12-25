package com.nuvio.app.features.party
import com.nuvio.app.core.sync.SyncClientIdentity
import com.nuvio.app.features.addons.httpRequestRaw
import kotlinx.coroutines.*
import kotlinx.serialization.json.*
fun rpc(f: String, vararg p: Pair<String, JsonElement>) = Json.parseToJsonElement(httpRequestRaw("POST","http://127.0.0.1:8811/party/rpc/watch_party_$f", mapOf("Content-Type" to "application/json"), JsonObject(p.toMap()).toString()).body).jsonObject
fun s(x: String) = JsonPrimitive(x)
fun main() = runBlocking(Dispatchers.Default) {
  val a = rpc("create","p_device_id" to s("device-of-ali"),"p_display_name" to s("ali"),"p_media" to buildJsonObject { put("type","movie");put("meta_id","tt1");put("meta_type","movie") })
  val party = a["party"]!!.jsonObject; val id = party["id"]!!.jsonPrimitive.content; val code = party["code"]!!
  val b = rpc("join","p_code" to code,"p_device_id" to s("device-of-sara"),"p_display_name" to s("sara"))
  suspend fun open(name: String, member: String): PartyChannel { SyncClientIdentity.id = "device-of-$name"; val c = PartyChannel(id, member)
    c.open(this, { e, p -> println("$name heard $e $p") }, { println("$name connected=$it") }, { j, l -> println("$name presence +${j.mapValues { it.value.state }} -${l.keys}") }); delay(1500); return c }
  val one = open("ali", a["member_id"]!!.jsonPrimitive.content); one.track(buildJsonObject { put("member_id","x"); put("status","ready") }); delay(300)
  val two = open("sara", b["member_id"]!!.jsonPrimitive.content); two.track(buildJsonObject { put("status","loading") }); delay(300)
  one.send("state", buildJsonObject { put("seq",1); put("position_ms",5000) }); two.send("state", buildJsonObject { put("seq",2) }); delay(400)
  rpc("send_message","p_party_id" to s(id),"p_device_id" to s("device-of-sara"),"p_body" to s("هلا"),"p_client_id" to s("c")); delay(300)
  println("waiting for heartbeats"); delay(17000); one.send("state", buildJsonObject { put("seq",3) }); delay(400)
  println("open: ${one.isConnected} ${two.isConnected}"); two.close(); delay(500); one.close(); println("closed"); System.exit(0)
}
