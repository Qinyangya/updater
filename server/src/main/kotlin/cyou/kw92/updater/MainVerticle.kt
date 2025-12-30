package cyou.kw92.updater

import io.vertx.ext.web.Router
import io.vertx.ext.web.RoutingContext
import io.vertx.ext.web.handler.BodyHandler
import io.vertx.ext.web.handler.StaticHandler
import io.vertx.kotlin.coroutines.CoroutineRouterSupport
import io.vertx.kotlin.coroutines.CoroutineVerticle
import io.vertx.kotlin.coroutines.coAwait
import kotlin.uuid.ExperimentalUuidApi

@OptIn(ExperimentalUuidApi::class)
class MainVerticle : CoroutineVerticle(), CoroutineRouterSupport {
    companion object {
        const val API_KEY = "8C9F82PB"
    }

    override suspend fun start() {
        val router = Router.router(vertx)
        router.route().handler(BodyHandler.create().setUploadsDirectory("file-uploads").setBodyLimit(2048L * 1024 * 1024))
        router.route().failureHandler { ctx ->
            val failure = ctx.failure()
            val method = ctx.request().method()
            val uri = ctx.request().uri()
            if (failure != null) {
                System.err.println("Router failure on $method $uri:")
                failure.printStackTrace()
            } else {
                System.err.println("Router error ${ctx.statusCode()} on $method $uri")
            }
            if (!ctx.response().ended()) {
                ctx.response().setStatusCode(ctx.statusCode().takeIf { it != -1 } ?: 500)
                    .end(failure?.message ?: "Internal Server Error")
            }
        }

        fun checkKey(ctx: RoutingContext): Boolean {
            val key = ctx.request().getParam("key")
            if (key != API_KEY) {
                ctx.response().setStatusCode(403).putHeader("content-type", "application/json").end("""{"error":"Invalid API key"}""")
                return false
            }
            return true
        }

        router.post("/api/app/create").coRespond { ctx ->
            if (checkKey(ctx)) AppConfig.create(ctx.body().asJsonObject())
        }
        router.post("/api/app/update").coRespond { ctx ->
            if (checkKey(ctx)) AppConfig.update(ctx.body().asJsonObject())
        }
        router.post("/api/app/remove").coRespond { ctx ->
            if (checkKey(ctx)) AppConfig.remove(ctx.body().asJsonObject())
        }
        router.post("/api/app/start").coRespond { ctx ->
            if (checkKey(ctx)) AppConfig.start(ctx.body().asJsonObject())
        }
        router.post("/api/app/stop").coRespond { ctx ->
            if (checkKey(ctx)) AppConfig.stop(ctx.body().asJsonObject())
        }
        router.post("/api/app/list").coRespond { ctx -> AppConfig.list(ctx.body().asJsonObject()) }
        router.post("/api/app/logs").coRespond { ctx -> AppConfig.logs(ctx.body().asJsonObject()) }
        router.post("/api/app/upload").coRespond { ctx ->
            if (checkKey(ctx)) AppConfig.upload(ctx)
        }
        router.route("/*").handler(
            StaticHandler.create("public").setIndexPage("index.html").setDirectoryListing(false)
                .setCachingEnabled(false)
        )
        val server = vertx.createHttpServer().requestHandler(router).listen(44444).coAwait()
        println("HTTP server started on port ${server.actualPort()}")
        for ((id, config) in State.configs) {
            runCatching {
                if (config.pid != 0L) {
                    println("stopping application $id")
                    State.persistAndApply(Event.AppRequestedStop(id))
                }
                if (config.autoStart) {
                    println("starting application $id")
                    State.persistAndApply(Event.AppRequestedStart(id))
                }
            }.onFailure { it.printStackTrace() }
        }
    }
}
