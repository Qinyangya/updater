import kotlinx.coroutines.MainScope
import kotlinx.coroutines.launch
import org.w3c.files.Blob
import react.*
import react.dom.client.createRoot
import web.dom.ElementId
import web.dom.document
import kotlin.js.json

data class AppStatusInfo(
    val id: String,
    val name: String,
    val filePath: String,
    val autoStart: Boolean,
    val args: List<String>,
    val pid: Long? // null = not running
) {
    val running: Boolean get() = pid != null && pid > 0L
}

external interface AppProps : Props {
    var app: AppStatusInfo
    var onRefresh: () -> Unit
}

val AppCard = FC<AppProps> { props ->
    val app = props.app
    val scope = useMemo(emptyArray<Any?>()) { MainScope() }
    var isLogsModalOpen by useState(false)
    var stdout by useState(emptyList<String>())
    var stderr by useState(emptyList<String>())
    var useCustomPath by useState(false)
    var customPath by useState("")
    var alsoIps by useState("")
    var selectedFile by useState<dynamic>(null)

    fun fetchLogs() {
        scope.launch {
            val res = api("/api/app/logs", json("id" to app.id))
            stdout = (res.stdout as Array<String>).toList()
            stderr = (res.stderr as Array<String>).toList()
            isLogsModalOpen = true
        }
    }

    fun handleStart() {
        requireKey { key ->
            scope.launch {
                api("/api/app/start", json("id" to app.id), key = key)
                props.onRefresh()
            }
        }
    }

    fun handleStop() {
        requireKey { key ->
            scope.launch {
                api("/api/app/stop", json("id" to app.id), key = key)
                props.onRefresh()
            }
        }
    }

    fun handleRemove() {
        requireKey { key ->
            scope.launch {
                api("/api/app/remove", json("id" to app.id), key = key)
                props.onRefresh()
            }
        }
    }

    fun handleUpload() {
        val file = selectedFile
        if (file != null) {
            requireKey { key ->
                val formData = org.w3c.xhr.FormData()
                formData.append("file", file as Blob)
                val encodedPath = js("encodeURIComponent") as (String) -> String
                var url = if (useCustomPath && customPath.isNotBlank())
                    "/api/app/upload?id=${app.id}&targetPath=${encodedPath(customPath)}"
                else
                    "/api/app/upload?id=${app.id}"
                if (alsoIps.isNotBlank()) {
                    url += "&also=${encodedPath(alsoIps)}"
                }
                scope.launch {
                    uploadFile(url, formData, key = key)
                    selectedFile = null
                    message.success("成功")
                    props.onRefresh()
                }
            }
        }
    }

    create(Fragment) { p ->
        p.key = "fragment"
        create(Card) { p ->
            p.title = app.name
            p.extra = Fragment.create {
                create(Space) {
                    create(Button) { btn ->
                        btn.onClick = { fetchLogs() }
                        +"查看日志"
                    }
                    if (app.running) {
                        create(Button) { btn ->
                            btn.danger = true
                            btn.onClick = { handleStop() }
                            +"停止"
                        }
                    } else {
                        create(Button) { btn ->
                            btn.type = "primary"
                            btn.onClick = { handleStart() }
                            +"启动"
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

                create(Typography.Text) {
                    +"路径: ${app.filePath}"
                }
                create(Flex) { f2 ->
                    f2.align = "center"
                    f2.gap = "small"
                    create(Typography.Text) { +"自动启动:" }
                    create(Switch) { s ->
                        s.checked = app.autoStart
                        s.onChange = { checked: Boolean ->
                            requireKey { key ->
                                scope.launch {
                                    api(
                                        "/api/app/update", json(
                                            "id" to app.id,
                                            "name" to app.name,
                                            "filePath" to app.filePath,
                                            "autoStart" to checked,
                                            "args" to app.args.toTypedArray()
                                        ), key = key
                                    )
                                    props.onRefresh()
                                }
                            }
                        }
                    }
                }
                create(Typography.Text) {
                    +"参数: ${app.args.joinToString(" ")}"
                }

                create(Space) {
                    create(Typography.Text) { t ->
                        t.strong = true
                        t.type = if (app.running) "success" else "secondary"
                        +if (app.running) "状态: 运行中 (PID: ${app.pid})" else "状态: 已停止"
                    }
                }

                create(Divider)

                create(Typography.Text) { +"更新文件:" }
                create(Input) { i ->
                    i.type = "file"
                    i.onChange = { e: dynamic -> selectedFile = e.target.files[0] }
                }

                if (selectedFile != null) {
                    create(Button) { btn ->
                        btn.type = "primary"
                        btn.onClick = { handleUpload() }
                        +"执行更新"
                    }
                }

                create(Flex) { f2 ->
                    f2.align = "center"
                    f2.gap = "small"
                    create(Typography.Text) { +"自定义路径:" }
                    create(Switch) { s ->
                        s.checked = useCustomPath
                        s.onChange = { checked: Boolean -> useCustomPath = checked }
                    }
                }
                if (useCustomPath) {
                    create(Input) { i ->
                        i.placeholder = "目标文件绝对路径 (例如 /home/user/.config/app/config.json)"
                        i.value = customPath
                        i.onChange = { e: dynamic -> customPath = e.target.value as String }
                    }
                }
                create(Typography.Text) { +"同步更新这些 IP (逗号分隔):" }
                create(Input) { i ->
                    i.placeholder = "192.168.1.101, 192.168.1.102"
                    i.value = alsoIps
                    i.onChange = { e: dynamic -> alsoIps = e.target.value as String }
                }
            }
        }

        create(Modal) { m ->
            m.title = "${app.name} 日志"
            m.open = isLogsModalOpen
            m.onCancel = { isLogsModalOpen = false }
            m.onOk = { isLogsModalOpen = false }
            m.width = 800

            create(Tabs) { t ->
                t.items = arrayOf(
                    json(
                        "key" to "stdout",
                        "label" to "Stdout",
                        "children" to Fragment.create {
                            create(List) { l ->
                                l.dataSource = stdout.toTypedArray()
                                l.size = "small"
                                l.renderItem = { item: String, index: Int ->
                                    Fragment.create {
                                        this.asDynamic().key = index.toString()
                                        create(Typography.Text) { txt ->
                                            txt.code = true
                                            +item
                                        }
                                        create(Divider) { d ->
                                            d.style = styles("margin" to "4px 0")
                                        }
                                    }
                                }
                            }
                        }
                    ),
                    json(
                        "key" to "stderr",
                        "label" to "Stderr",
                        "children" to Fragment.create {
                            create(List) { l ->
                                l.dataSource = stderr.toTypedArray()
                                l.size = "small"
                                l.renderItem = { item: String, index: Int ->
                                    Fragment.create {
                                        this.asDynamic().key = index.toString()
                                        create(Typography.Text) { txt ->
                                            txt.code = true
                                            txt.type = "danger"
                                            +item
                                        }
                                        create(Divider) { d ->
                                            d.style = styles("margin" to "4px 0")
                                        }
                                    }
                                }
                            }
                        }
                    )
                )
            }
        }
    }
}

val AppManager = FC<Props> {
    var apps by useState(emptyList<AppStatusInfo>())
    var newAppName by useState("")
    var newAppPath by useState("")
    var newAppArgs by useState(emptyList<String>())
    var newAppAutoStart by useState(true)

    val scope = useMemo(emptyArray<Any?>()) { MainScope() }

    fun refresh() {
        scope.launch {
            val data = api("/api/app/list", json("id" to null))
            val list = (data as Array<dynamic>).map { obj ->
                val argsArr = obj.args as Array<String>
                AppStatusInfo(
                    id = obj.id as String,
                    name = obj.name as String,
                    filePath = obj.filePath as String,
                    autoStart = obj.autoStart as Boolean,
                    args = argsArr.toList(),
                    pid = (obj.pid as? String)?.toLongOrNull()
                )
            }
            apps = list
        }
    }

    useEffectOnce {
        refresh()
    }

    fun handleCreate() {
        if (newAppName.isNotBlank() && newAppPath.isNotBlank()) {
            requireKey { key ->
                scope.launch {
                    api(
                        "/api/app/create", json(
                            "name" to newAppName,
                            "filePath" to newAppPath,
                            "autoStart" to newAppAutoStart,
                            "args" to newAppArgs.filter { it.isNotBlank() }.toTypedArray()
                        ), key = key
                    )
                    newAppName = ""
                    newAppPath = ""
                    newAppArgs = emptyList()
                    newAppAutoStart = true
                    refresh()
                }
            }
        }
    }

    create(Row) { r ->
        r.justify = "center"
        r.style = styles("padding" to "20px")

        create(Col) { c ->
            c.xs = 24; c.md = 20; c.lg = 18

            create(Typography.Title) { t ->
                t.level = 2
                +"AppImage 管理"
            }

            // Create Form
            create(Card) { card ->
                card.title = "创建新应用"
                card.style = styles("marginBottom" to "20px")

                create(Flex) { f ->
                    f.vertical = true
                    f.gap = "small"

                    create(Input) { i ->
                        i.placeholder = "应用名称"
                        i.value = newAppName
                        i.onChange = { e: dynamic -> newAppName = e.target.value as String }
                    }
                    create(Input) { i ->
                        i.placeholder = "文件路径 (例如 /home/user/apps/myapp.AppImage)"
                        i.value = newAppPath
                        i.onChange = { e: dynamic -> newAppPath = e.target.value as String }
                    }

                    create(Flex) { f2 ->
                        f2.align = "center"
                        f2.gap = "small"
                        create(Typography.Text) { +"自动启动:" }
                        create(Switch) { s ->
                            s.checked = newAppAutoStart
                            s.onChange = { checked: Boolean -> newAppAutoStart = checked }
                        }
                    }

                    create(Typography.Text) { +"启动参数:" }
                    newAppArgs.forEachIndexed { index, arg ->
                        create(Flex) { argFlex ->
                            argFlex.key = index.toString()
                            argFlex.gap = "small"
                            create(Input) { i ->
                                i.value = arg
                                i.onChange = { e: dynamic ->
                                    val newVal = e.target.value as String
                                    newAppArgs = newAppArgs.toMutableList().apply { this[index] = newVal }
                                }
                            }
                            create(Button) { b ->
                                b.icon = Fragment.create { create(MinusOutlined) }
                                b.onClick = {
                                    newAppArgs = newAppArgs.toMutableList().apply { removeAt(index) }
                                }
                            }
                        }
                    }
                    create(Button) { b ->
                        b.icon = Fragment.create { create(PlusOutlined) }
                        b.onClick = { newAppArgs = newAppArgs + "" }
                        +"添加参数"
                    }

                    create(Button) { b ->
                        b.type = "primary"
                        b.onClick = { handleCreate() }
                        b.icon = Fragment.create { create(PlusOutlined) }
                        +"创建应用"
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

val App = FC<Props> {
    var selectedKey by useState("apps")

    create(Layout) { l ->
        l.style = styles("minHeight" to "100vh")

        create(Layout.Sider) { s ->
            s.width = 200
            s.theme = "dark"

            create(Menu) { m ->
                m.theme = "dark"
                m.mode = "inline"
                m.selectedKeys = arrayOf(selectedKey)
                m.onClick = { e: dynamic -> selectedKey = e.key as String }
                m.items = arrayOf(
                    json(
                        "key" to "realtime",
                        "label" to "实时视频",
                        "icon" to Fragment.create { create(VideoCameraOutlined) }
                    ),
                    json(
                        "key" to "history",
                        "label" to "历史视频",
                        "icon" to Fragment.create { create(HistoryOutlined) }
                    ),
                    json(
                        "key" to "alarm",
                        "label" to "报警中心",
                        "icon" to Fragment.create { create(BellOutlined) }
                    ),
                    json(
                        "key" to "monitor",
                        "label" to "设备监控",
                        "icon" to Fragment.create { create(MonitorOutlined) }
                    ),
                    json(
                        "key" to "config",
                        "label" to "配置管理",
                        "icon" to Fragment.create { create(SettingOutlined) },
                        "children" to arrayOf(
                            json("key" to "config_model", "label" to "模型管理"),
                            json("key" to "config_camera", "label" to "摄像机管理"),
                            json("key" to "config_location", "label" to "地点管理"),
                            json("key" to "config_network", "label" to "网络配置")
                        )
                    ),
                    json(
                        "key" to "apps",
                        "label" to "应用管理",
                        "icon" to Fragment.create { create(DashboardOutlined) }
                    )
                )
            }
        }

        create(Layout) { l2 ->
            create(Layout.Content) { c ->
                c.style = styles("background" to "#fff", "padding" to "24px", "margin" to 0)

                when (selectedKey) {
                    "apps" -> create(AppManager)
                    else -> create(Empty) {
                        it.description = "模块 $selectedKey 正在开发中..."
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
