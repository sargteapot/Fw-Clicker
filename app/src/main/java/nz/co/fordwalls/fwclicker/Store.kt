package nz.co.fordwalls.fwclicker

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

object Codec {
    private fun span(s: Span) = JSONArray().put(s.min).put(s.max)
    private fun readSpan(o: JSONObject, key: String, fallback: Span): Span = o.optJSONArray(key)?.let { Span(it.getLong(0), it.getLong(1)) } ?: fallback
    private fun node(n: Node): JSONObject = JSONObject().apply {
        put("id", n.id); put("name", n.name); put("kind", n.kind.name); put("repeats", span(n.repeats)); put("infinite", n.infinite)
        put("before", span(n.before)); put("duration", span(n.duration)); put("after", span(n.after)); put("delay", span(n.delay)); put("jitter", n.jitter)
        put("scrollSpeed",n.scrollSpeed); n.scrollSeconds?.let { put("scrollSeconds",span(it)) }; put("width", n.width); put("height", n.height); put("points", JSONArray().apply { n.points.forEach { put(JSONArray().put(it.x.toDouble()).put(it.y.toDouble())) } })
        put("children", JSONArray().apply { n.children.forEach { put(node(it)) } })
    }
    private fun readNode(o: JSONObject, depth: Int): Node {
        require(depth <= 12) { "Too many nested groups" }
        val p = o.optJSONArray("points") ?: JSONArray(); require(p.length() <= 10000)
        val c = o.optJSONArray("children") ?: JSONArray(); require(c.length() <= 2000)
        return Node(id=o.getString("id"), name=o.optString("name"), kind=Kind.valueOf(o.getString("kind")), repeats=readSpan(o,"repeats",Span(1)), infinite=o.optBoolean("infinite"), before=readSpan(o,"before",Span(0)), duration=readSpan(o,"duration",Span(50)), after=readSpan(o,"after",Span(0)), delay=readSpan(o,"delay",Span(200)), jitter=o.optInt("jitter"), points=List(p.length()) { i -> p.getJSONArray(i).let { Pt(it.getDouble(0).toFloat(),it.getDouble(1).toFloat()) } }, width=o.optInt("width"), height=o.optInt("height"), children=MutableList(c.length()) { readNode(c.getJSONObject(it),depth+1) }, scrollSpeed=o.optInt("scrollSpeed",200), scrollSeconds=o.optJSONArray("scrollSeconds")?.let { Span(it.getLong(0),it.getLong(1)) })
    }
    fun encode(p: Profile): String = JSONObject().put("schema",1).put("name",p.name).put("repeats",span(p.repeats)).put("infinite",p.infinite).put("nodes",JSONArray().apply { p.nodes.forEach { put(node(it)) } }).toString()
    fun decode(raw: String): Profile {
        require(raw.length <= 5_000_000) { "Profile too large" }; val o=JSONObject(raw); require(o.getInt("schema")==1) { "Unsupported profile version" }
        val a=o.getJSONArray("nodes"); require(a.length() <= 2000)
        return Profile(o.optString("name","Untitled"),readSpan(o,"repeats",Span(1)),o.optBoolean("infinite"),MutableList(a.length()) { readNode(a.getJSONObject(it),0) }).also { p -> validate(p,false)?.let { error(it) } }
    }
    fun duplicate(n: Node): Node = n.copy(id=newId(),points=n.points.toList(),children=n.children.map { duplicate(it) }.toMutableList())
}
class Store(context: Context) {
    private val prefs=context.getSharedPreferences("fw_clicker",Context.MODE_PRIVATE)
    fun active(): Profile = prefs.getString("active",null)?.let { runCatching { Codec.decode(it) }.getOrNull() } ?: Profile()
    private fun checked(p:Profile):String{validate(p,false)?.let{error(it)};return Codec.encode(p).also{require(it.length<=5_000_000){"Profile is too large"}}}
    fun saveActive(p: Profile) { prefs.edit().putString("active",checked(p)).apply() }
    fun names(): List<String> = prefs.all.keys.filter { it.startsWith("profile:") }.map { it.removePrefix("profile:") }.sorted()
    fun saveNamed(p: Profile) { prefs.edit().putString("profile:${p.name}",checked(p)).apply() }
    fun loadNamed(name: String): Profile? = prefs.getString("profile:$name",null)?.let { runCatching { Codec.decode(it) }.getOrNull() }
    fun deleteNamed(name: String) { prefs.edit().remove("profile:$name").apply() }
    var accessibilityConsent: Boolean
        get()=prefs.getInt("accessibility_consent_revision",0)==1
        set(value){prefs.edit().putInt("accessibility_consent_revision",if(value)1 else 0).apply()}
    var volumeStop: VolumeStop
        get()=VolumeStop.read(prefs.getString("volume_stop",null))
        set(value) { prefs.edit().putString("volume_stop",value.name).apply() }
    var doublePressStop: Boolean
        get()=prefs.getBoolean("double_press_stop",false)
        set(value){prefs.edit().putBoolean("double_press_stop",value).apply()}
    var toolbarOpacity: Int
        get()=prefs.getInt("toolbar_opacity",100).coerceIn(30,100)
        set(value){prefs.edit().putInt("toolbar_opacity",value.coerceIn(30,100)).apply()}
    var collapseOnRun: Boolean
        get()=prefs.getBoolean("collapse_on_run",true)
        set(value){prefs.edit().putBoolean("collapse_on_run",value).apply()}
    var hideOnRun: Boolean
        get()=prefs.getBoolean("hide_on_run",false)
        set(value){prefs.edit().putBoolean("hide_on_run",value).apply()}
    var selected: String?
        get()=prefs.getString("selected",null)
        set(value) { prefs.edit().putString("selected",value).apply() }
}
