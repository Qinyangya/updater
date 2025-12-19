//package cyou.kw92.updater
//
//import java.io.File
//import java.io.InputStream
//import java.nio.file.Files
//import java.nio.file.StandardCopyOption
//import java.util.UUID
//import java.util.concurrent.ConcurrentHashMap
//import java.util.concurrent.TimeUnit
//
//object ProcessManager {
//    private val processes = ConcurrentHashMap<UUID, Process>()
//
//    fun getStatus(id: UUID): AppStatus? {
//        val config = State.apps[id] ?: return null
//        val process = processes[id]
//        val running = process?.isAlive == true
//        return AppStatus(
//            id = id,
//            config = config,
//            running = running,
//            pid = if (running) process?.pid() else null,
//            exitCode = if (process != null && !process.isAlive) process.exitValue() else null
//        )
//    }
//
//    fun getAllStatus(): List<AppStatus> {
//        return State.apps.keys.mapNotNull { getStatus(it) }
//    }
//
//    @Synchronized
//    fun reconcile() {
//        State.apps.values.forEach { config ->
//            val process = processes[config.id]
//
//            if (config.autoStart) {
//                if (process == null || !process.isAlive) {
//                    println("[ProcessManager] Starting app ${config.name} (${config.id})")
//                    startProcess(config)
//                }
//            } else {
//                if (process != null && process.isAlive) {
//                    println("[ProcessManager] Stopping app ${config.name} (${config.id}) because autoStart is false")
//                    stopProcess(process)
//                }
//            }
//        }
//
//        // Cleanup removed apps
//        processes.keys.toList().forEach { id ->
//            if (!State.apps.containsKey(id)) {
//                val process = processes[id]
//                if (process != null && process.isAlive) {
//                    println("[ProcessManager] Stopping removed app $id")
//                    stopProcess(process)
//                }
//                processes.remove(id)
//            }
//        }
//    }
//
//    private fun startProcess(config: AppConfig) {
//        val file = File(config.filePath)
//        if (!file.exists()) {
//            println("[ProcessManager] File not found for ${config.name}: ${config.filePath}")
//            return
//        }
//        if (!file.canExecute()) {
//            file.setExecutable(true)
//        }
//
//        try {
//            val builder = ProcessBuilder(listOf(config.filePath) + config.args)
//            // Redirect output to inherit or log file? KISS: Inherit for now so we see it in updater logs
//            builder.redirectOutput(ProcessBuilder.Redirect.INHERIT)
//            builder.redirectError(ProcessBuilder.Redirect.INHERIT)
//            // builder.directory(file.parentFile) // Run in same dir as AppImage?
//
//            val process = builder.start()
//            processes[config.id] = process
//            println("[ProcessManager] Started ${config.name}, PID: ${process.pid()}")
//        } catch (e: Exception) {
//            e.printStackTrace()
//        }
//    }
//
//    private fun stopProcess(process: Process) {
//        process.destroy()
//        try {
//            if (!process.waitFor(5, TimeUnit.SECONDS)) {
//                process.destroyForcibly()
//            }
//        } catch (e: InterruptedException) {
//            process.destroyForcibly()
//        }
//    }
//
//    // Called for upgrade
//    fun upgradeApp(id: UUID, stream: InputStream) {
//        val config = State.apps[id] ?: throw IllegalArgumentException("App not found")
//
//        // 1. Stop if running
//        val process = processes[id]
//        if (process != null && process.isAlive) {
//            println("[ProcessManager] Stopping for upgrade: ${config.name}")
//            stopProcess(process)
//        }
//        processes.remove(id) // Remove from map so reconcile doesn't restart it prematurely if we were async (we are sync here though)
//
//        // 2. Replace file
//        val file = File(config.filePath)
//        println("[ProcessManager] Replacing file: ${config.filePath}")
//        // Ensure parent dir exists
//        file.parentFile?.mkdirs()
//
//        Files.copy(stream, file.toPath(), StandardCopyOption.REPLACE_EXISTING)
//        file.setExecutable(true)
//
//        // 3. Restart handled by next reconcile() or explicitly
//        // If autoStart is true, reconcile() will pick it up.
//        // But to be responsive, we can trigger reconcile immediately.
//        println("[ProcessManager] Upgrade complete. Triggering reconcile.")
//        reconcile()
//    }
//}
