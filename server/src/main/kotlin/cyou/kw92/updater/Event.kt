package cyou.kw92.updater

import io.vertx.core.json.JsonObject
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.collections.set
import kotlin.jvm.optionals.getOrNull
import kotlin.uuid.ExperimentalUuidApi
import kotlin.uuid.Uuid

@OptIn(ExperimentalUuidApi::class)
abstract class Event {
    abstract fun applyTo(state: State)
    abstract fun toJson(): JsonObject
    open suspend fun action(state: State) = Unit

    companion object {
        fun fromJson(json: JsonObject): Event {
            return when (val type = json.remove("eventType") as String) {
                "AppCreated" -> json.mapTo(AppCreated::class.java)
                "AppRemoved" -> json.mapTo(AppRemoved::class.java)
                else -> throw IllegalArgumentException("Unknown event type: $type")
            }
        }
    }

    data class AppCreated(val id: Uuid, val config: AppConfig) : Event() {
        override fun applyTo(state: State) {
            state.configs[id] = config
        }

        override fun toJson(): JsonObject = JsonObject.mapFrom(this).put("eventType", "AppCreated")
    }

    data class AppRemoved(val id: Uuid) : Event() {
        override fun applyTo(state: State) {
            state.configs.remove(id)
        }

        override fun toJson(): JsonObject = JsonObject.mapFrom(this).put("eventType", "AppRemoved")
    }

    data class AppRequestedStart(val id: Uuid) : Event() {
        override fun applyTo(state: State) = Unit

        override fun toJson(): JsonObject = JsonObject.mapFrom(this).put("eventType", "AppRequestedStart")

        override suspend fun action(state: State) {
            val config = state.configs[id] ?: return
            val file = File(config.filePath)
            if (!file.exists()) return
            if (!file.canExecute()) file.setExecutable(true)
            val process = withContext(Dispatchers.IO) {
                ProcessBuilder(listOf(config.filePath) + config.args).start()
            }
            CoroutineScope(Dispatchers.IO).launch {
                process.inputReader().useLines { lines ->
                    lines.forEach { line -> State.persistAndApply(Stdout(id, line)) }
                }
            }
            CoroutineScope(Dispatchers.IO).launch {
                process.errorReader().useLines { lines ->
                    lines.forEach { line -> State.persistAndApply(Stderr(id, line)) }
                }
            }
            State.persistAndApply(AppStarted(id, process.pid()))
        }
    }

    data class Stdout(val id: Uuid, val line: String) : Event() {
        override fun applyTo(state: State) {
            state.stdout.getOrPut(id) { mutableListOf() }.add(line)
        }

        override fun toJson(): JsonObject = JsonObject.mapFrom(this).put("eventType", "Stdout")
    }

    data class Stderr(val id: Uuid, val line: String) : Event() {
        override fun applyTo(state: State) {
            state.stderr.getOrPut(id) { mutableListOf() }.add(line)
        }

        override fun toJson(): JsonObject = JsonObject.mapFrom(this).put("eventType", "Stderr")
    }

    data class AppStarted(val id: Uuid, val pid: Long) : Event() {
        override fun applyTo(state: State) {
            state.configs[id]?.pid = pid
        }

        override fun toJson(): JsonObject = JsonObject.mapFrom(this).put("eventType", "AppStarted")

        override suspend fun action(state: State) {
            vertx.eventBus().publish("app_started.$id", null)
        }
    }

    data class AppRequestedStop(val id: Uuid) : Event() {
        override fun applyTo(state: State) = Unit
        override fun toJson(): JsonObject = JsonObject.mapFrom(this).put("eventType", "AppRequestedStop")

        override suspend fun action(state: State) {
            val config = state.configs[id] ?: return
            ProcessHandle.of(config.pid).getOrNull()?.destroyForcibly()
            State.persistAndApply(AppStopped(id))
        }
    }

    data class AppStopped(val id: Uuid) : Event() {
        override fun applyTo(state: State) { state.configs[id]?.pid = 0L }
        override fun toJson(): JsonObject = JsonObject.mapFrom(this).put("eventType", "AppStopped")

        override suspend fun action(state: State) {
            vertx.eventBus().publish("app_stopped.$id", null)
        }
    }
}
