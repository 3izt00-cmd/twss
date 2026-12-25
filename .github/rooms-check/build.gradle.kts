plugins { kotlin("jvm") version "2.4.10"; kotlin("plugin.serialization") version "2.4.10"; application }
repositories { mavenCentral() }
dependencies { implementation("io.github.jan-tennert.supabase:realtime-kt:3.4.1"); implementation("io.ktor:ktor-client-okhttp:3.4.1"); implementation("org.slf4j:slf4j-nop:2.0.16") }
application { mainClass.set("com.nuvio.app.features.party.MainKt") }
