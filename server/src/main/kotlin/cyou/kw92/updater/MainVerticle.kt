package cyou.kw92.updater

import io.vertx.ext.web.Router
import io.vertx.ext.web.handler.BodyHandler
import io.vertx.ext.web.handler.StaticHandler
import io.vertx.kotlin.coroutines.CoroutineRouterSupport
import io.vertx.kotlin.coroutines.CoroutineVerticle
import io.vertx.kotlin.coroutines.coAwait
import kotlin.uuid.ExperimentalUuidApi

@OptIn(ExperimentalUuidApi::class)
class MainVerticle : CoroutineVerticle(), CoroutineRouterSupport {
    override suspend fun start() {
        val router = Router.router(vertx)
        router.route().handler(BodyHandler.create().setUploadsDirectory("file-uploads"))
        router.post("/api/app/create").coRespond { ctx -> AppConfig.create(ctx.body().asJsonObject()) }
        router.post("/api/app/update").coRespond { ctx -> AppConfig.update(ctx.body().asJsonObject()) }
        router.post("/api/app/remove").coRespond { ctx -> AppConfig.remove(ctx.body().asJsonObject()) }
        router.post("/api/app/start").coRespond { ctx -> AppConfig.start(ctx.body().asJsonObject()) }
        router.post("/api/app/stop").coRespond { ctx -> AppConfig.stop(ctx.body().asJsonObject()) }
        router.post("/api/app/list").coRespond { ctx -> AppConfig.list(ctx.body().asJsonObject()) }
        router.post("/api/app/logs").coRespond { ctx -> AppConfig.logs(ctx.body().asJsonObject()) }
        router.post("/api/app/upload").coRespond { ctx -> AppConfig.upload(ctx) }
        router.route("/*").handler(
            StaticHandler.create("public").setIndexPage("index.html").setDirectoryListing(false)
                .setCachingEnabled(false)
        )
        val server = vertx.createHttpServer().requestHandler(router).listen(44444).coAwait()
        println("HTTP server started on port ${server.actualPort()}")
        for ((id, config) in State.configs) {
            if (config.pid != 0L) {
                println("stopping application $id")
                State.persistAndApply(Event.AppRequestedStop(id))
            }
            if (config.autoStart) {
                println("starting application $id")
                State.persistAndApply(Event.AppRequestedStart(id))
            }
        }
    }
}
