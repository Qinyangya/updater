package cyou.kw92.updater

import io.vertx.core.Vertx
import io.vertx.kotlin.coroutines.coAwait

val vertx = Vertx.vertx()!!

suspend fun main() {
    vertx.deployVerticle(MainVerticle()).coAwait()
}
