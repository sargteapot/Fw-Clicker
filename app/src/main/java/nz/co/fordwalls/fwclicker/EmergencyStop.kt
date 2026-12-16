package nz.co.fordwalls.fwclicker

enum class VolumeStop(val label: String) {
    OFF("Off"), DOWN("Volume down"), UP("Volume up"), EITHER("Either volume button");
    fun matches(key: VolumeKey) = this == EITHER || (this == DOWN && key == VolumeKey.DOWN) || (this == UP && key == VolumeKey.UP)
    companion object { fun read(value: String?) = values().firstOrNull { it.name == value } ?: OFF }
}
enum class VolumeKey { DOWN, UP }
data class KeyDecision(val consume: Boolean = false, val stop: Boolean = false, val reveal: Boolean = false)
class EmergencyKeys {
    private val swallowed = mutableSetOf<VolumeKey>()
    private var lastPress: Long? = null
    fun resetPress() { lastPress = null }
    val pendingRelease: Boolean get() = swallowed.isNotEmpty()
    fun down(key: VolumeKey, repeat: Boolean, mode: VolumeStop, running: Boolean, doublePress: Boolean = false, now: Long = 0L): KeyDecision {
        if (key in swallowed) return KeyDecision(consume = true)
        if (!running) resetPress()
        if (repeat || !running || !mode.matches(key)) return KeyDecision()
        swallowed.add(key)
        if (!doublePress) { resetPress(); return KeyDecision(consume = true, stop = true) }
        val previous = lastPress
        if (previous != null && now - previous in 0L..800L) { resetPress(); return KeyDecision(consume = true, stop = true) }
        lastPress = now
        return KeyDecision(consume = true, reveal = true)
    }
    fun up(key: VolumeKey) = KeyDecision(consume = swallowed.remove(key))
}

/** One compact controller contact may do exactly one of tap, drag or expand. */
class CompactPress {
    var active=false; private set
    private var dragged=false
    private var held=false
    fun down(){active=true;dragged=false;held=false}
    fun move(beyondSlop:Boolean):Boolean {if(!active||held)return false;if(beyondSlop)dragged=true;return dragged}
    fun hold():Boolean {if(!active||dragged||held)return false;held=true;return true}
    fun up():Boolean {val tap=active&&!dragged&&!held;cancel();return tap}
    fun cancel(){active=false;dragged=false;held=false}
}
