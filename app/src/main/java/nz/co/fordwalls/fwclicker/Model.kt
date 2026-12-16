package nz.co.fordwalls.fwclicker

import kotlin.math.*
import kotlin.random.Random
import java.util.UUID

data class Pt(val x: Float, val y: Float)
data class Span(val min: Long, val max: Long = min) {
    fun sample(rng: Random): Long = if (min == max) min else rng.nextLong(min, max + 1)
    fun valid(lo: Long, hi: Long) = min in lo..hi && max in min..hi
    override fun toString() = if (min == max) "$min" else "$min–$max"
}
enum class Kind { TAP, HOLD, SWIPE, DRAG, WAIT, GROUP, SCROLL, MULTI_TAP }
fun newId() = UUID.randomUUID().toString()
data class Node(
    val id: String = newId(), var name: String = "", var kind: Kind = Kind.TAP,
    var repeats: Span = Span(1), var infinite: Boolean = false,
    var before: Span = Span(0), var duration: Span = Span(50), var after: Span = Span(0),
    var delay: Span = Span(200), var jitter: Int = 0,
    var points: List<Pt> = emptyList(), var width: Int = 0, var height: Int = 0,
    val children: MutableList<Node> = mutableListOf(), var scrollSpeed: Int = 200, var scrollSeconds: Span? = null
) {
    fun title() = name.ifBlank { if(kind==Kind.SCROLL) "Continuous scroll" else if(kind==Kind.MULTI_TAP) "Multi-finger tap" else kind.name.lowercase().replaceFirstChar { it.uppercase() } }
    fun moving() = kind == Kind.SWIPE || kind == Kind.DRAG || kind == Kind.SCROLL
    fun gesture() = kind != Kind.WAIT && kind != Kind.GROUP
    fun summary(): String = when (kind) {
        Kind.GROUP -> "${children.size} actions · ${if (infinite) "∞" else repeats.toString()} repeats"
        Kind.SCROLL -> "${if(points.size<2) "Not placed" else "Track set"} · $scrollSpeed px/s · ${if(infinite) "Until stopped" else scrollSeconds?.let { "$it s" } ?: "$repeats passes"}"
        Kind.MULTI_TAP -> "${if(points.isEmpty()) "Not placed" else "${points.size} fingers"} · ${duration} ms · ${if(infinite) "∞" else repeats.toString()} repeats"
        Kind.WAIT -> "${duration} ms · ${if (infinite) "∞" else repeats.toString()} repeats"
        else -> "${if (points.isEmpty()) "Not placed" else "${points.size} points"} · ${duration} ms · ${if (infinite) "∞" else repeats.toString()} repeats"
    }
}
data class Profile(var name: String = "Untitled", var repeats: Span = Span(1), var infinite: Boolean = false,
                   val nodes: MutableList<Node> = mutableListOf())
sealed interface Step {
    data class Gesture(val node: Node, val before: Long, val duration: Long, val after: Long, val jitter: Pt, val pathFraction: Double = 1.0) : Step
    data class Wait(val ms: Long) : Step
}
fun findNode(nodes: List<Node>, id: String): Node? {
    for (n in nodes) { if (n.id == id) return n; findNode(n.children, id)?.let { return it } }
    return null
}
fun hasGesture(nodes: List<Node>): Boolean = nodes.any { it.gesture() || hasGesture(it.children) }
fun validate(profile: Profile, requirePlaced: Boolean = true): String? {
    if (!profile.repeats.valid(1, 100000)) return "Invalid profile repeat range."
    if (profile.nodes.isEmpty() && requirePlaced) return "Add an action first."
    val ids = mutableSetOf<String>(); var count = 0
    fun walk(nodes: List<Node>, depth: Int): String? {
        if (depth > 12) return "Groups can be nested up to 12 levels."
        for (n in nodes) {
            if (++count > 2000) return "A profile can contain at most 2000 actions."
            if (n.id.isBlank() || !ids.add(n.id)) return "Duplicate or missing action ID."
            if (!n.repeats.valid(1, 100000)) return "${n.title()}: invalid repeat range."
            if (!n.before.valid(0, 600000) || !n.after.valid(0, 600000) || !n.delay.valid(0, 600000) || !n.duration.valid(1, 600000)) return "${n.title()}: invalid timing range."
            if (n.jitter !in 0..500) return "${n.title()}: invalid random offset."
            if (n.kind == Kind.GROUP) {
                if (requirePlaced && n.children.isEmpty()) return "${n.title()}: empty group."
                walk(n.children, depth + 1)?.let { return it }
            } else if (n.children.isNotEmpty()) return "Only groups can contain children."
            if(n.kind!=Kind.SCROLL && n.scrollSeconds!=null) return "Only scroll can have a time limit."
            if(n.kind==Kind.SCROLL) {
                if(n.scrollSeconds?.valid(1,86400)==false || (n.infinite && n.scrollSeconds!=null)) return "Invalid scroll time limit."
                if(n.scrollSpeed !in 10..2000) return "Invalid scroll speed (10–2000 px/s)."
                if(n.points.isNotEmpty() && (n.points.size!=2 || n.points.first()==n.points.last())) return "Record two distinct scroll endpoints."
                if(n.points.size==2 && n.points.all{it.x.isFinite() && it.y.isFinite()} && scrollDuration(n)>600000) return "Scroll track too long for speed."
            }
            if(n.kind==Kind.MULTI_TAP) {
                if(!n.duration.valid(1,1000) || n.before!=Span(0) || n.after!=Span(0)) return "Multi-finger contact must be 1–1000 ms, with no before/after hold."
                if((n.points.isNotEmpty() || requirePlaced) && !validMultiPoints(n.points)) return "Record 2–5 distinct finger positions."
            }
            if (n.gesture()) {
                if (n.points.isNotEmpty()) {
                    if (n.width <= 0 || n.height <= 0 || n.points.size > 10000 || n.points.any { !it.x.isFinite() || !it.y.isFinite() || it.x < 0 || it.y < 0 || it.x > n.width - 1f || it.y > n.height - 1f }) return "${n.title()}: invalid recorded coordinates."
                }
                if (requirePlaced && n.points.size < if (n.moving()) 2 else 1) return "${n.title()}: record its position or path."
            }
        }
        return null
    }
    return walk(profile.nodes, 0)
}
// Find an endless action that makes later actions unreachable, including nested groups.
fun unreachableAction(nodes: List<Node>): Node? {
    fun endless(n:Node):Boolean = n.infinite || (n.kind==Kind.GROUP && n.children.any(::endless))
    for ((i,n) in nodes.withIndex()) {
        if(n.kind==Kind.GROUP) unreachableAction(n.children)?.let{return it}
        if(i<nodes.lastIndex && endless(n)) return n
    }
    return null
}
fun steps(profile: Profile, rng: Random = Random.Default): Sequence<Step> = sequence {
    suspend fun SequenceScope<Step>.visit(nodes: List<Node>) {
        for (n in nodes) {
            val time = n.scrollSeconds
            if (n.kind == Kind.SCROLL && time != null) {
                var budget = time.sample(rng)*1000
                val full = scrollDuration(n)
                while (budget > 0) {
                    val ms = minOf(full,budget)
                    val angle = rng.nextDouble()*2*PI; val radius = sqrt(rng.nextDouble())*n.jitter
                    yield(Step.Gesture(n,0,ms,0,Pt((cos(angle)*radius).toFloat(),(sin(angle)*radius).toFloat()),ms.toDouble()/full))
                    budget -= ms
                    val gap = minOf(budget,n.delay.sample(rng))
                    if (gap > 0) { yield(Step.Wait(gap)); budget -= gap }
                }
                if(n.after.max>0){val settle=n.after.sample(rng);if(settle>0)yield(Step.Wait(settle))}
                continue
            }
            var remaining = if (n.infinite) Long.MAX_VALUE else n.repeats.sample(rng)
            while (remaining-- > 0) {
                when (n.kind) {
                    Kind.GROUP -> { if (n.children.isEmpty()) break; visit(n.children) }
                    Kind.WAIT -> yield(Step.Wait(n.duration.sample(rng)))
                    else -> {
                        val r = n.jitter.toFloat(); val angle = rng.nextDouble() * 2 * PI; val radius = sqrt(rng.nextDouble()) * r
                        yield(Step.Gesture(n, if(n.kind==Kind.SCROLL) 0 else n.before.sample(rng), if(n.kind==Kind.SCROLL) scrollDuration(n) else n.duration.sample(rng), if(n.kind==Kind.SCROLL) 0 else n.after.sample(rng), Pt((cos(angle)*radius).toFloat(), (sin(angle)*radius).toFloat())))
                    }
                }
                val gap = n.delay.sample(rng); if (gap > 0) yield(Step.Wait(gap))
            }
            if(n.kind==Kind.SCROLL && n.after.max>0){val settle=n.after.sample(rng);if(settle>0)yield(Step.Wait(settle))}
        }
    }
    if (profile.nodes.isNotEmpty()) {
        var count = if (profile.infinite) Long.MAX_VALUE else profile.repeats.sample(rng)
        while (count-- > 0) visit(profile.nodes)
    }
}
fun scrollDuration(n:Node):Long {
    require(n.points.size==2 && n.scrollSpeed in 10..2000)
    val a=n.points.first();val b=n.points.last()
    return (hypot((b.x-a.x).toDouble(),(b.y-a.y).toDouble())*1000/n.scrollSpeed).roundToLong().coerceAtLeast(1)
}
// Arc-length interpolation retains every original corner when cutting into continuation strokes.
class Polyline(private val pts: List<Pt>) {
    init { require(pts.isNotEmpty()) }
    private val distances = DoubleArray(pts.size).apply { for (i in 1 until size) this[i] = this[i-1] + hypot((pts[i].x-pts[i-1].x).toDouble(), (pts[i].y-pts[i-1].y).toDouble()) }
    val length = distances.last()
    fun at(fraction: Double): Pt {
        if (fraction <= 0 || length == 0.0) return pts.first()
        if (fraction >= 1) return pts.last()
        val target = fraction * length
        val i = distances.binarySearch(target).let { if (it >= 0) it else -it-1 }.coerceIn(1, pts.lastIndex)
        val len = distances[i]-distances[i-1]; if (len == 0.0) return pts[i]
        val t = ((target-distances[i-1])/len).toFloat()
        return Pt(pts[i-1].x + (pts[i].x-pts[i-1].x)*t, pts[i-1].y + (pts[i].y-pts[i-1].y)*t)
    }
    fun slice(from: Double, to: Double): List<Pt> = buildList {
        add(at(from)); if (length > 0) for (i in 1 until pts.lastIndex) if (distances[i] > from*length && distances[i] < to*length) add(pts[i]); add(at(to))
    }
}
data class Segment(val points: List<Pt>, val duration: Long)
fun segments(g: Step.Gesture, screenWidth: Int, screenHeight: Int, chunk: Long = 400): List<Segment> {
    require(chunk > 0 && screenWidth > 0 && screenHeight > 0)
    val n = g.node; require(n.points.isNotEmpty() && n.kind!=Kind.MULTI_TAP)
    val raw = when (n.kind) { Kind.SWIPE, Kind.SCROLL -> listOf(n.points.first(), n.points.last()); Kind.DRAG -> n.points; else -> listOf(n.points.first()) }
    // One bounded offset for the whole stroke: preserves the recorded shape.
    val dx = g.jitter.x.coerceIn(-raw.minOf { it.x }, screenWidth-1f-raw.maxOf { it.x })
    val dy = g.jitter.y.coerceIn(-raw.minOf { it.y }, screenHeight-1f-raw.maxOf { it.y })
    val p = raw.map { Pt(it.x+dx, it.y+dy) }; val poly = Polyline(if(n.kind==Kind.SCROLL && g.pathFraction < 1.0) Polyline(p).slice(0.0,g.pathFraction) else p)
    // Stationary holds use one native contact for the first second, rather than
    // requiring a continuation before Android's usual long-press threshold.
    // Longer holds retain bounded continuation checkpoints for emergency stop.
    if (n.kind == Kind.HOLD) {
        val total = g.before + g.duration + g.after
        return buildList {
            var remaining = total
            var limit = 1000L
            while (remaining > 0) {
                val ms = minOf(remaining, limit)
                add(Segment(listOf(p.first()), ms))
                remaining -= ms
                limit = chunk
            }
        }
    }
    return buildList {
        fun phase(ms: Long, path: Polyline) {
            var elapsed = 0L
            while (elapsed < ms) { val time = minOf(chunk, ms-elapsed); add(Segment(path.slice(elapsed.toDouble()/ms, (elapsed+time).toDouble()/ms), time)); elapsed += time }
        }
        phase(g.before, Polyline(listOf(p.first())))
        phase(g.duration, poly)
        phase(g.after, Polyline(listOf(p.last())))
    }
}

// Android suppresses stationary MOVE events. A non-final stroke must generate
// a real motion event; preserve its endpoints with a one-pixel excursion.
fun continuationPoints(seg: Segment, more: Boolean, w: Int, h: Int): List<Pt> {
    val a=seg.points.first()
    if (!more || seg.points.any { it.x.roundToInt()!=a.x.roundToInt() || it.y.roundToInt()!=a.y.roundToInt() }) return seg.points
    val b=when {
        a.x+1f<=w-1f -> Pt(a.x+1f,a.y)
        a.x-1f>=0f -> Pt(a.x-1f,a.y)
        a.y+1f<=h-1f -> Pt(a.x,a.y+1f)
        a.y-1f>=0f -> Pt(a.x,a.y-1f)
        else -> return seg.points
    }
    return listOf(a,b,seg.points.last())
}
fun remainingStrokeTime(start:Long,duration:Long,now:Long)=(duration-(now-start)).coerceAtLeast(0L)

// Shared editor helpers keep sequence ordering and drag geometry independent of Android.
data class ActionEntry(val node:Node,val siblings:MutableList<Node>,val number:String)
fun actionEntries(nodes:MutableList<Node>,prefix:String=""):List<ActionEntry> = buildList {
    nodes.forEachIndexed { index,n -> val number=if(prefix.isEmpty()) "${index+1}" else "$prefix.${index+1}";add(ActionEntry(n,nodes,number));addAll(actionEntries(n.children,number)) }
}
fun placeInOrder(nodes:MutableList<Node>,n:Node,position:Int){
    val existing=nodes.indexOfFirst{it.id==n.id};val total=nodes.size+if(existing<0)1 else 0
    require(position in 1..total);if(existing>=0)nodes.removeAt(existing);nodes.add(position-1,n)
}
fun defaultAction(kind:Kind)=Node(kind=kind,duration=Span(when(kind){Kind.TAP,Kind.MULTI_TAP->50L;Kind.HOLD,Kind.WAIT->1000L;Kind.SWIPE,Kind.DRAG,Kind.SCROLL->500L;Kind.GROUP->1L}),delay=Span(when(kind){Kind.WAIT,Kind.GROUP->0L;Kind.SCROLL->30L;else->200L}),after=Span(if(kind==Kind.SCROLL)500L else 0L))
fun translatePath(points:List<Pt>,dx:Float,dy:Float,w:Int,h:Int):List<Pt>{
    if(points.isEmpty())return points
    val x=dx.coerceIn(-points.minOf{it.x},w-1f-points.maxOf{it.x});val y=dy.coerceIn(-points.minOf{it.y},h-1f-points.maxOf{it.y})
    return points.map{Pt(it.x+x,it.y+y)}
}

// One gesture with concurrent stationary strokes, never a continuation chain.
fun validMultiPoints(points:List<Pt>):Boolean = points.size in 2..5 && points.all{it.x.isFinite() && it.y.isFinite()} && points.map{it.x.roundToInt() to it.y.roundToInt()}.distinct().size==points.size
data class MultiTapPlan(val points:List<Pt>,val duration:Long)
fun multiTapPlan(g:Step.Gesture,w:Int,h:Int):MultiTapPlan {
    require(g.node.kind==Kind.MULTI_TAP && validMultiPoints(g.node.points))
    require(g.duration in 1..1000 && g.before==0L && g.after==0L)
    require(w>0 && h>0 && g.node.points.all{it.x in 0f..(w-1f) && it.y in 0f..(h-1f)})
    val moved=translatePath(g.node.points,g.jitter.x,g.jitter.y,w,h)
    return MultiTapPlan(if(validMultiPoints(moved)) moved else g.node.points,g.duration)
}
