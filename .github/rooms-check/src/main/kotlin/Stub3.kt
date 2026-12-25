package com.nuvio.app.features.addons
import java.net.http.*
import java.net.URI
data class Raw(val status: Int, val body: String)
fun httpRequestRaw(method: String, url: String, headers: Map<String,String>, body: String): Raw {
  val r = HttpClient.newHttpClient().send(HttpRequest.newBuilder(URI(url)).method(method, HttpRequest.BodyPublishers.ofString(body)).also { b -> headers.forEach { (k,v) -> b.header(k,v) } }.build(), HttpResponse.BodyHandlers.ofString())
  return Raw(r.statusCode(), r.body())
}
