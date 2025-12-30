package cyou.kw92.updater

import io.vertx.core.json.JsonArray
import io.vertx.core.json.JsonObject
import io.vertx.ext.web.RoutingContext
import io.vertx.ext.web.multipart.MultipartForm
import io.vertx.kotlin.coroutines.coAwait
import kotlinx.coroutines.*
import java.nio.file.Files
import java.nio.file.Paths
import java.nio.file.StandardCopyOption
import java.util.*
import kotlin.uuid.ExperimentalUuidApi

@OptIn(ExperimentalUuidApi::class)
data class AppConfig(
    val name: String,
    val filePath: String,
    val autoStart: Boolean,
    val args: List<String>,
    var pid: Long = 0L,
) {
    companion object {
        suspend fun create(request: JsonObject): JsonObject {
            val id = (request.remove("id") as? String)?.let { UUID.fromString(it) } ?: UUID.randomUUID()
            State.persistAndApply(Event.AppCreated(id, request.mapTo(AppConfig::class.java)))
            return JsonObject().put("ok", true).put("id", id.toString())
        }

        suspend fun update(request: JsonObject): JsonObject {
            val id = UUID.fromString(request.remove("id") as String)
            State.persistAndApply(Event.AppRemoved(id))
            State.persistAndApply(Event.AppCreated(id, request.mapTo(AppConfig::class.java)))
            return JsonObject().put("ok", true)
        }

        suspend fun remove(request: JsonObject): JsonObject {
            val id = UUID.fromString(request.remove("id") as String)
            State.persistAndApply(Event.AppRemoved(id))
            return JsonObject().put("ok", true)
        }

        suspend fun start(request: JsonObject): JsonObject {
            val id = UUID.fromString(request.remove("id") as String)
            State.persistAndApply(Event.AppRequestedStart(id))
            return JsonObject().put("ok", true)
        }

        suspend fun stop(request: JsonObject): JsonObject {
            val id = UUID.fromString(request.remove("id") as String)
            State.persistAndApply(Event.AppRequestedStop(id))
            return JsonObject().put("ok", true)
        }

        fun list(request: JsonObject): JsonArray {
            val idMatcher = request.getString("id")
            val result = JsonArray()
            for ((id, config) in State.configs) {
                if (idMatcher == null || idMatcher == id.toString()) {
                    val json = JsonObject.mapFrom(config)
                        .put("id", id.toString())
                        .put("pid", if (config.pid != 0L) config.pid.toString() else null)
                    result.add(json)
                }
            }
            return result
        }

        suspend fun upload(ctx: RoutingContext): JsonObject {
            val idParam = ctx.request().getParam("id") ?: return JsonObject().put("ok", false)
            val id = UUID.fromString(idParam)
            val config = State.configs[id] ?: return JsonObject().put("ok", false)
            val targetPathParam = ctx.request().getParam("targetPath")
            val targetPath = Paths.get(if (targetPathParam.isNullOrBlank()) config.filePath else targetPathParam)
            if (config.pid != 0L) {
                println("stopping application $id")
                State.persistAndApply(Event.AppRequestedStop(id))
            }
            withContext(Dispatchers.IO) {
                Files.createDirectories(targetPath.parent)
                val fileUploads = ctx.fileUploads()
                val fileUpload = fileUploads.first()
                val uploadedFile = Paths.get(fileUpload.uploadedFileName())
                Files.move(uploadedFile, targetPath, StandardCopyOption.REPLACE_EXISTING)
            }
            if (config.autoStart) {
                println("starting application $id")
                State.persistAndApply(Event.AppRequestedStart(id))
            }

            val also = ctx.request().getParam("also")
            if (!also.isNullOrBlank()) {
                val ips = also.split(",").map { it.trim() }.filter { it.isNotEmpty() }
                coroutineScope {
                    ips.map { ip ->
                        async {
                            println("forwarding upload to $ip")
                            val form = MultipartForm.create()
                            form.binaryFileUpload(
                                "file",
                                targetPath.fileName.toString(),
                                targetPath.toString(),
                                "application/octet-stream"
                            )
                            try {
                                client.post(44444, ip, "/api/app/upload")
                                    .addQueryParam("id", id.toString())
                                    .let {
                                        if (!targetPathParam.isNullOrBlank()) it.addQueryParam(
                                            "targetPath",
                                            targetPathParam
                                        ) else it
                                    }
                                    .sendMultipartForm(form)
                                    .coAwait()
                                println("successfully forwarded upload to $ip")
                            } catch (e: Exception) {
                                System.err.println("failed to forward upload to $ip: ${e.message}")
                            }
                        }
                    }.awaitAll()
                }
            }

            return JsonObject().put("ok", true)
        }

        fun logs(request: JsonObject): JsonObject {
            val id = UUID.fromString(request.getString("id"))
            return JsonObject()
                .put("stdout", JsonArray(State.stdout[id] ?: emptyList<String>()))
                .put("stderr", JsonArray(State.stderr[id] ?: emptyList<String>()))
        }
    }
}
