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

suspend fun api(path: String, body: Any? = null): dynamic {
    val options = json(
        "method" to "POST",
        "headers" to json("Content-Type" to "application/json"),
        "body" to if (body != null) JSON.stringify(body) else "{}"
    )
    return window.fetch(path, options.unsafeCast<org.w3c.fetch.RequestInit>()).await()
        .json().await()
}

// Helper for file upload
suspend fun uploadFile(path: String, formData: org.w3c.xhr.FormData): dynamic {
     val options = json(
        "method" to "POST",
        "body" to formData
    )
    return window.fetch(path, options.unsafeCast<org.w3c.fetch.RequestInit>()).await()
        .json().await()
}
