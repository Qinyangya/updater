package cyou.kw92.updater

import io.vertx.core.json.JsonArray
import io.vertx.core.json.JsonObject
import kotlinx.coroutines.*
import java.io.File
import kotlin.uuid.ExperimentalUuidApi
import kotlin.uuid.Uuid

@OptIn(DelicateCoroutinesApi::class, ExperimentalCoroutinesApi::class, ExperimentalUuidApi::class)
object State : AutoCloseable {
    val writeDispatcher = newSingleThreadContext("StateWriteDispatcher")

    val file = File("data.ndjson")
    val configs = mutableMapOf<Uuid, AppConfig>()
    val stdout = mutableMapOf<Uuid, MutableList<String>>()
    val stderr = mutableMapOf<Uuid, MutableList<String>>()

    init {
        if (file.exists()) {
            file.forEachLine { line ->
                if (line.isNotBlank()) {
                    try {
                        JsonArray(line).forEach { json ->
                            when (json) {
                                is JsonObject -> Event.fromJson(json).applyTo(this)
                            }
                        }
                    } catch (e: Throwable) {
                        e.printStackTrace()
                    }
                }
            }
        }
    }

    suspend fun persistAndApply(vararg events: Event) {
        val json = "[${events.joinToString(", ") { it.toJson().encode() }}]\n"
        withContext(writeDispatcher) { file.appendText(json) }
        events.forEach { it.applyTo(this); it.action(this) }
    }

    override fun close() {
        writeDispatcher.close()
    }
}
