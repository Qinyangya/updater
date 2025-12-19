package cyou.kw92.updater

import io.vertx.core.json.JsonArray
import io.vertx.core.json.JsonObject
import io.vertx.ext.web.RoutingContext
import io.vertx.kotlin.coroutines.toReceiveChannel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.nio.file.Files
import java.nio.file.Paths
import java.nio.file.StandardCopyOption
import kotlin.uuid.ExperimentalUuidApi
import kotlin.uuid.Uuid

@OptIn(ExperimentalUuidApi::class)
data class AppConfig(
    val name: String,
    val filePath: String,
    val autoStart: Boolean = true,
    val args: List<String> = emptyList(),
    var pid: Long = 0L,
) {
    companion object {
        suspend fun create(request: JsonObject): JsonObject {
            val id = (request.remove("id") as? String)?.let { Uuid.parse(it) } ?: Uuid.random()
            State.persistAndApply(Event.AppCreated(id, request.mapTo(AppConfig::class.java)))
            return JsonObject().put("ok", true).put("id", id.toString())
        }

        suspend fun update(request: JsonObject): JsonObject {
            val id = Uuid.parse(request.remove("id") as String)
            State.persistAndApply(Event.AppRemoved(id))
            State.persistAndApply(Event.AppCreated(id, request.mapTo(AppConfig::class.java)))
            return JsonObject().put("ok", true)
        }

        suspend fun remove(request: JsonObject): JsonObject {
            val id = Uuid.parse(request.remove("id") as String)
            State.persistAndApply(Event.AppRemoved(id))
            return JsonObject().put("ok", true)
        }

        suspend fun start(request: JsonObject): JsonObject {
            val id = Uuid.parse(request.remove("id") as String)
            State.persistAndApply(Event.AppRequestedStart(id))
            return JsonObject().put("ok", true)
        }

        suspend fun stop(request: JsonObject): JsonObject {
            val id = Uuid.parse(request.remove("id") as String)
            State.persistAndApply(Event.AppRequestedStop(id))
            return JsonObject().put("ok", true)
        }

        fun list(request: JsonObject): JsonArray {
            val idMatcher = request.getString("id")
            val result = JsonArray()
            for ((id, config) in State.configs) {
                if (idMatcher == null || idMatcher == id.toString()) {
                    result.add(JsonObject.mapFrom(config).put("id", id))
                }
            }
            return result
        }

        suspend fun upload(ctx: RoutingContext): JsonObject {
            val idParam = ctx.request().getParam("id") ?: return JsonObject().put("ok", false)
            val id = Uuid.parse(idParam)
            waitForStopped(id)
            val config = State.configs[id] ?: return JsonObject().put("ok", false)
            val targetPath = Paths.get(config.filePath)
            withContext(Dispatchers.IO) {
                Files.createDirectories(targetPath.parent)
                val fileUploads = ctx.fileUploads()
                val fileUpload = fileUploads.first()
                val uploadedFile = Paths.get(fileUpload.uploadedFileName())
                Files.move(uploadedFile, targetPath, StandardCopyOption.REPLACE_EXISTING)
            }
            waitForStarted(id)
            return JsonObject().put("ok", true)
        }

        suspend fun waitForStopped(id: Uuid) {
            val consumerStop = vertx.eventBus().consumer<Any>("app_stopped.$id")
            val channelStop = consumerStop.toReceiveChannel(vertx)
            try {
                State.persistAndApply(Event.AppRequestedStop(id))
                channelStop.receive()
            } finally {
                consumerStop.unregister()
            }
        }

        suspend fun waitForStarted(id: Uuid) {
            val consumerStart = vertx.eventBus().consumer<Any>("app_started.$id")
            val channelStart = consumerStart.toReceiveChannel(vertx)
            try {
                State.persistAndApply(Event.AppRequestedStop(id))
                channelStart.receive()
            } finally {
                consumerStart.unregister()
            }
        }
    }
}
