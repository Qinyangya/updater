import kotlinx.browser.window
import kotlinx.coroutines.await
import react.*
import kotlin.js.json
import kotlin.reflect.KProperty

fun ChildrenBuilder.create(
    component: dynamic,
    content: (ChildrenBuilder.(dynamic) -> Unit)? = null
) {
    val fc = component.unsafeCast<FC<Props>>()
    fc {
        content?.invoke(this.unsafeCast<ChildrenBuilder>(), this.asDynamic())
    }
}

fun styles(vararg pairs: Pair<String, Any?>): CSSProperties = json(*pairs).unsafeCast<CSSProperties>()

operator fun <T> StateInstance<T>.getValue(thisRef: Any?, property: KProperty<*>): T {
    return this.component1()
}

operator fun <T> StateInstance<T>.setValue(thisRef: Any?, property: KProperty<*>, value: T) {
    this.component2()(value)
}

private var sessionKey: String? = null

fun requireKey(action: (String) -> Unit) {
    val key = sessionKey
    if (key != null) {
        action(key)
    } else {
        val input = window.prompt("请输入密钥")
        if (!input.isNullOrBlank()) {
            sessionKey = input
            action(input)
        }
    }
}

private fun appendKey(path: String, key: String?): String {
    if (key == null) return path
    val separator = if (path.contains("?")) "&" else "?"
    return "$path${separator}key=$key"
}

suspend fun api(path: String, body: Any? = null, key: String? = null): dynamic {
    val options = json(
        "method" to "POST",
        "headers" to json("Content-Type" to "application/json"),
        "body" to if (body != null) JSON.stringify(body) else "{}"
    )
    val url = appendKey(path, key)
    val res = window.fetch(url, options.unsafeCast<org.w3c.fetch.RequestInit>()).await()
    if (!res.ok) {
        val text = res.text().await()
        throw Exception("HTTP ${res.status}: $text")
    }
    return res.json().await()
}

suspend fun uploadFile(path: String, formData: org.w3c.xhr.FormData, key: String? = null): dynamic {
     val options = json(
        "method" to "POST",
        "body" to formData
    )
    val url = appendKey(path, key)
    val res = window.fetch(url, options.unsafeCast<org.w3c.fetch.RequestInit>()).await()
    if (!res.ok) {
        val text = res.text().await()
        throw Exception("HTTP ${res.status}: $text")
    }
    return res.json().await()
}
