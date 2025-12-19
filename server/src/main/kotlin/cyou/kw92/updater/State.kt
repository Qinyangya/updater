package cyou.kw92.updater

import io.vertx.core.json.JsonArray
import io.vertx.core.json.JsonObject
import kotlinx.coroutines.DelicateCoroutinesApi
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.newSingleThreadContext
import kotlinx.coroutines.withContext
import java.io.File
import java.util.*

@OptIn(DelicateCoroutinesApi::class, ExperimentalCoroutinesApi::class)
object State : AutoCloseable {
    val writeDispatcher = newSingleThreadContext("StateWriteDispatcher")
    val applyDispatcher = newSingleThreadContext("StateApplyDispatcher")

    val file = File("data.ndjson")
    val configs = mutableMapOf<UUID, AppConfig>()
    val stdout = mutableMapOf<UUID, MutableList<String>>()
    val stderr = mutableMapOf<UUID, MutableList<String>>()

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
        events.forEach { event ->
            withContext(applyDispatcher) {
                event.applyTo(this@State)
                this@State
            }.let { event.action(it) }
        }
    }

    override fun close() {
        writeDispatcher.close()
        applyDispatcher.close()
    }
}
