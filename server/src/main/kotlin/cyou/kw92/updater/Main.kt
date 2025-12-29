package cyou.kw92.updater

import com.fasterxml.jackson.module.kotlin.registerKotlinModule
import io.vertx.core.Vertx
import io.vertx.core.json.jackson.DatabindCodec
import io.vertx.ext.web.client.WebClient
import io.vertx.kotlin.coroutines.coAwait
import java.util.logging.Level
import java.util.logging.Logger

val vertx = Vertx.vertx()!!
val client = WebClient.create(vertx)!!

suspend fun main() {
    Logger.getLogger("").level = Level.INFO
    DatabindCodec.mapper().registerKotlinModule()
    vertx.deployVerticle(MainVerticle()).coAwait()
}
