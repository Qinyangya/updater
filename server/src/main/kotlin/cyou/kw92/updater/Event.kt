package cyou.kw92.updater

import io.vertx.core.json.JsonObject
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.*
import kotlin.jvm.optionals.getOrNull
import kotlin.uuid.ExperimentalUuidApi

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
                "AppRequestedStart" -> json.mapTo(AppRequestedStart::class.java)
                "Stdout" -> json.mapTo(Stdout::class.java)
                "Stderr" -> json.mapTo(Stderr::class.java)
                "AppStarted" -> json.mapTo(AppStarted::class.java)
                "AppRequestedStop" -> json.mapTo(AppRequestedStop::class.java)
                "AppStopped" -> json.mapTo(AppStopped::class.java)
                else -> throw IllegalArgumentException("Unknown event type: $type")
            }
        }
    }

    data class AppCreated(val id: UUID, val config: AppConfig) : Event() {
        override fun applyTo(state: State) {
            state.configs[id] = config
        }

        override fun toJson(): JsonObject = JsonObject.mapFrom(this).put("eventType", "AppCreated")
    }

    data class AppRemoved(val id: UUID) : Event() {
        override fun applyTo(state: State) {
            state.configs.remove(id)
        }

        override fun toJson(): JsonObject = JsonObject.mapFrom(this).put("eventType", "AppRemoved")
    }

    data class AppRequestedStart(val id: UUID) : Event() {
        override fun applyTo(state: State) = Unit
        override fun toJson(): JsonObject = JsonObject.mapFrom(this).put("eventType", "AppRequestedStart")

        override suspend fun action(state: State) {
            val config = state.configs[id] ?: return
            if (config.pid != 0L) return
            val file = File(config.filePath)
            if (!file.exists()) return
            if (!file.canExecute()) file.setExecutable(true)
            val process = withContext(Dispatchers.IO) {
                ProcessBuilder(listOf(config.filePath) + config.args).start()
            }
            State.persistAndApply(AppStarted(id, process.pid()))
            process.onExit().thenAccept {
                CoroutineScope(Dispatchers.IO).launch {
                    runCatching { State.persistAndApply(AppStopped(id)) }.onFailure { it.printStackTrace() }
                }
            }
            CoroutineScope(Dispatchers.IO).launch {
                runCatching {
                    process.inputReader().useLines { lines ->
                        lines.forEach { line -> State.persistAndApply(Stdout(id, line)) }
                    }
                }.onFailure { it.printStackTrace() }
            }
            CoroutineScope(Dispatchers.IO).launch {
                runCatching {
                    process.errorReader().useLines { lines ->
                        lines.forEach { line -> State.persistAndApply(Stderr(id, line)) }
                    }
                }.onFailure { it.printStackTrace() }
            }
        }
    }

    data class Stdout(val id: UUID, val line: String) : Event() {
        override fun applyTo(state: State) {
            state.stdout.getOrPut(id) { mutableListOf() }.add(line)
        }

        override fun toJson(): JsonObject = JsonObject.mapFrom(this).put("eventType", "Stdout")
    }

    data class Stderr(val id: UUID, val line: String) : Event() {
        override fun applyTo(state: State) {
            state.stderr.getOrPut(id) { mutableListOf() }.add(line)
        }

        override fun toJson(): JsonObject = JsonObject.mapFrom(this).put("eventType", "Stderr")
    }

    data class AppStarted(val id: UUID, val pid: Long) : Event() {
        override fun applyTo(state: State) = state.configs[id]?.pid = pid
        override fun toJson(): JsonObject = JsonObject.mapFrom(this).put("eventType", "AppStarted")
    }

    data class AppRequestedStop(val id: UUID) : Event() {
        override fun applyTo(state: State) = Unit
        override fun toJson(): JsonObject = JsonObject.mapFrom(this).put("eventType", "AppRequestedStop")

        override suspend fun action(state: State) {
            val config = state.configs[id] ?: return
            if (config.pid == 0L) return
            ProcessHandle.of(config.pid).getOrNull()?.destroyForcibly()
            State.persistAndApply(AppStopped(id))
        }
    }

    data class AppStopped(val id: UUID) : Event() {
        override fun applyTo(state: State) = state.configs[id]?.pid = 0L
        override fun toJson(): JsonObject = JsonObject.mapFrom(this).put("eventType", "AppStopped")
    }
}
