package com.nuvio.app.core.sync
object SyncClientIdentity { val now = ThreadLocal<String>(); var id = "device-of-ali"; fun currentClientId() = id }
