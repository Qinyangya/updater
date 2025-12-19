import react.*
import react.dom.client.createRoot
import web.dom.ElementId
import web.dom.document
import kotlin.js.json
import kotlinx.coroutines.*
import org.w3c.dom.HTMLInputElement
import kotlinx.browser.window
import org.w3c.files.Blob

data class AppConfig(
    val id: String,
    val name: String,
    val filePath: String,
    val autoStart: Boolean,
    val args: List<String>
)

data class AppStatusInfo(
    val id: String,
    val config: AppConfig,
    val running: Boolean,
    val pid: Double?, // JS numbers are doubles
    val exitCode: Int?
)

external interface AppProps : Props {
    var app: AppStatusInfo
    var onRefresh: () -> Unit
}

val AppCard = FC<AppProps> { props ->
    val app = props.app
    
    fun handleStart() {
        MainScope().launch {
            api("/api/app/start", json("id" to app.id))
            props.onRefresh()
        }
    }

    fun handleStop() {
        MainScope().launch {
            api("/api/app/stop", json("id" to app.id))
            props.onRefresh()
        }
    }

    fun handleRemove() {
        MainScope().launch {
            api("/api/app/remove", json("id" to app.id))
            props.onRefresh()
        }
    }

    fun handleUpload(e: dynamic) {
        val file = e.target.files[0]
        if (file != null) {
            val formData = org.w3c.xhr.FormData()
            formData.append("file", file as Blob)
            MainScope().launch {
                uploadFile("/api/app/upload?id=${app.id}", formData)
                props.onRefresh()
            }
        }
    }

    create(Card) { p ->
        p.title = app.config.name
        p.extra = Fragment.create {
             create(Space) {
                 if (app.running) {
                     create(Button) { btn ->
                         btn.danger = true
                         btn.onClick = { handleStop() }
                         +"Stop"
                     }
                 } else {
                     create(Button) { btn ->
                         btn.type = "primary"
                         btn.onClick = { handleStart() }
                         +"Start"
                     }
                 }
                 create(Button) { btn ->
                     btn.danger = true
                     btn.icon = Fragment.create { create(DeleteOutlined) }
                     btn.onClick = { handleRemove() }
                 }
             }
        }
        p.style = styles("marginBottom" to "16px")

        create(Flex) { f ->
            f.vertical = true
            f.gap = "small"

            create(Typography.Text) { t ->
               +"Path: ${app.config.filePath}"
            }
            create(Typography.Text) { t ->
               +"Args: ${app.config.args.joinToString(" ")}"
            }
            create(Typography.Text) { t ->
               +"AutoStart: ${app.config.autoStart}"
            }
            
            create(Space) {
                create(Typography.Text) { t ->
                    t.strong = true
                    t.type = if (app.running) "success" else "secondary"
                    +"Status: ${if (app.running) "RUNNING (PID: ${app.pid})" else "STOPPED"}"
                }
                if (!app.running && app.exitCode != null) {
                    create(Typography.Text) { t ->
                        t.type = "danger"
                        +"(Exit Code: ${app.exitCode})"
                    }
                }
            }

            create(Divider)
            
            create(Typography.Text) { t -> +"Update AppImage:" }
            create(Input) { i ->
                i.type = "file"
                i.onChange = { e: dynamic -> handleUpload(e) }
            }
        }
    }
}

val App = FC<Props> {
    var apps by useState(emptyList<AppStatusInfo>())
    var newAppName by useState("")
    var newAppPath by useState("")
    var newAppArgs by useState("")

    fun refresh() {
        MainScope().launch {
            val data = api("/api/apps")
            val list = (data as Array<dynamic>).map { obj ->
                val configObj = obj.config
                val argsArr = configObj.args as Array<String>
                AppStatusInfo(
                    id = obj.id as String,
                    config = AppConfig(
                        id = configObj.id as String,
                        name = configObj.name as String,
                        filePath = configObj.filePath as String,
                        autoStart = configObj.autoStart as Boolean,
                        args = argsArr.toList()
                    ),
                    running = obj.running as Boolean,
                    pid = obj.pid as? Double,
                    exitCode = obj.exitCode as? Int
                )
            }
            apps = list
        }
    }

    useEffect(emptyArray<Any?>()) {
        refresh()
    }

    fun handleAdd() {
        if (newAppName.isNotBlank() && newAppPath.isNotBlank()) {
            MainScope().launch {
                api("/api/app/add", json(
                    "name" to newAppName,
                    "filePath" to newAppPath,
                    "autoStart" to true,
                    "args" to newAppArgs.split(" ").filter { it.isNotBlank() }.toTypedArray()
                ))
                newAppName = ""
                newAppPath = ""
                newAppArgs = ""
                refresh()
            }
        }
    }

    create(Row) { r ->
        r.justify = "center"
        r.style = styles("padding" to "20px")
        
        create(Col) { c ->
            c.xs = 24; c.md = 16; c.lg = 12
            
            create(Flex) { f ->
                f.justify = "space-between"
                f.align = "center"
                create(Typography.Title) { t ->
                    t.level = 2
                    +"AppImage Manager"
                }
                create(Button) { b ->
                    b.icon = Fragment.create { create(ReloadOutlined) }
                    b.onClick = { refresh() }
                    +"Refresh"
                }
            }

            // Add Form
            create(Card) { card ->
                card.title = "Add New App"
                card.style = styles("marginBottom" to "20px")
                
                create(Flex) { f ->
                    f.vertical = true
                    f.gap = "small"
                    
                    create(Input) { i ->
                        i.placeholder = "Name"
                        i.value = newAppName
                        i.onChange = { e: dynamic -> newAppName = e.target.value as String }
                    }
                    create(Input) { i ->
                        i.placeholder = "File Path (e.g. /home/user/apps/myapp.AppImage)"
                        i.value = newAppPath
                        i.onChange = { e: dynamic -> newAppPath = e.target.value as String }
                    }
                    create(Input) { i ->
                        i.placeholder = "Args (space separated)"
                        i.value = newAppArgs
                        i.onChange = { e: dynamic -> newAppArgs = e.target.value as String }
                    }
                    create(Button) { b ->
                        b.type = "primary"
                        b.onClick = { handleAdd() }
                        b.icon = Fragment.create { create(PlusOutlined) }
                        +"Add App"
                    }
                }
            }

            // List
            if (apps.isEmpty()) {
                create(Empty)
            } else {
                apps.forEach { app ->
                     create(AppCard) { p ->
                         p.key = app.id
                         p.app = app
                         p.onRefresh = { refresh() }
                     }
                }
            }
        }
    }
}

fun main() {
    val container = document.getElementById(ElementId("root")) ?: error("Couldn't find root container!")
    createRoot(container).render(App.create())
}
