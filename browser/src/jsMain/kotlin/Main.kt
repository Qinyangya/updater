import react.*
import react.dom.client.createRoot
import web.dom.ElementId
import web.dom.document
import kotlin.js.json
import kotlinx.coroutines.*
import org.w3c.dom.HTMLInputElement
import kotlinx.browser.window
import org.w3c.files.Blob

data class AppStatusInfo(
    val id: String,
    val name: String,
    val filePath: String,
    val autoStart: Boolean,
    val args: List<String>,
    val pid: Double? // JS numbers are doubles, 0 = not running
) {
    val running: Boolean get() = pid != null && pid > 0
}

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
        p.title = app.name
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
               +"Path: ${app.filePath}"
            }
            create(Typography.Text) { t ->
               +"Args: ${app.args.joinToString(" ")}"
            }
            create(Typography.Text) { t ->
               +"AutoStart: ${app.autoStart}"
            }
            
            create(Space) {
                create(Typography.Text) { t ->
                    t.strong = true
                    t.type = if (app.running) "success" else "secondary"
                    +if (app.running) "Status: RUNNING (PID: ${app.pid?.toInt()})" else "Status: STOPPED"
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
    var newAppAutoStart by useState(true)

    fun refresh() {
        MainScope().launch {
            val data = api("/api/app/list", json("id" to null))
            val list = (data as Array<dynamic>).map { obj ->
                val argsArr = obj.args as Array<String>
                AppStatusInfo(
                    id = obj.id as String,
                    name = obj.name as String,
                    filePath = obj.filePath as String,
                    autoStart = obj.autoStart as Boolean,
                    args = argsArr.toList(),
                    pid = obj.pid as? Double
                )
            }
            apps = list
        }
    }

    useEffect(emptyArray<Any?>()) {
        refresh()
    }

    fun handleCreate() {
        if (newAppName.isNotBlank() && newAppPath.isNotBlank()) {
            MainScope().launch {
                api("/api/app/create", json(
                    "name" to newAppName,
                    "filePath" to newAppPath,
                    "autoStart" to newAppAutoStart,
                    "args" to newAppArgs.split(" ").filter { it.isNotBlank() }.toTypedArray()
                ))
                newAppName = ""
                newAppPath = ""
                newAppArgs = ""
                newAppAutoStart = true
                refresh()
            }
        }
    }

    create(Row) { r ->
        r.key = "row"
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

            // Create Form
            create(Card) { card ->
                card.title = "Create New App"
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
                        b.onClick = { handleCreate() }
                        b.icon = Fragment.create { create(PlusOutlined) }
                        +"Create App"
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
