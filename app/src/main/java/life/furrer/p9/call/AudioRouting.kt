package life.furrer.p9.call

import android.telecom.CallAudioState
import android.telecom.InCallService

/** Audio routing and mute live on the bound `InCallService`. Uses the older `CallAudioState` API
 *  (the `CallEndpoint` API needs Android 14; this app targets Android 11+). */
@Suppress("DEPRECATION")
object AudioRouting {
    private var service: InCallService? = null
    private var state: CallAudioState? = null
    private val listeners = mutableListOf<() -> Unit>()

    fun attach(service: InCallService) {
        this.service = service
        state = null
        notifyChanged()
    }

    fun detach(service: InCallService) {
        if (this.service === service) this.service = null
    }

    fun reset() {
        service = null
        state = null
        listeners.clear()
    }

    fun update(newState: CallAudioState?) {
        state = newState
        notifyChanged()
    }

    fun isMuted(): Boolean = (state ?: service?.callAudioState)?.isMuted == true

    fun setMuted(muted: Boolean) {
        service?.setMuted(muted)
    }

    fun currentLabel(): String = labelFor(current()?.route)

    fun isOnEarpiece(): Boolean = current()?.route.let { it == null || it == CallAudioState.ROUTE_EARPIECE }

    /** Earpiece -> speaker -> Bluetooth (if paired) -> earpiece; wired headset takes the earpiece slot. */
    fun cycle() {
        val svc = service ?: return
        val s = current() ?: return
        val mask = s.supportedRouteMask
        val order = listOf(
            CallAudioState.ROUTE_EARPIECE or CallAudioState.ROUTE_WIRED_HEADSET,
            CallAudioState.ROUTE_SPEAKER,
            CallAudioState.ROUTE_BLUETOOTH,
        )
        val currentIndex = order.indexOfFirst { it and s.route != 0 }.let { if (it < 0) 0 else it }
        for (step in 1..order.size) {
            val group = order[(currentIndex + step) % order.size]
            val available = group and mask
            if (available == 0) continue
            val target = if (available and CallAudioState.ROUTE_WIRED_HEADSET != 0) CallAudioState.ROUTE_WIRED_HEADSET else available
            svc.setAudioRoute(target)
            return
        }
    }

    fun addListener(listener: () -> Unit) {
        listeners.add(listener)
    }

    fun removeListener(listener: () -> Unit) {
        listeners.remove(listener)
    }

    fun notifyChanged() = listeners.toList().forEach { it() }

    private fun current(): CallAudioState? = state ?: service?.callAudioState

    private fun labelFor(route: Int?): String = when (route) {
        CallAudioState.ROUTE_SPEAKER -> "speaker"
        CallAudioState.ROUTE_BLUETOOTH -> "bluetooth"
        CallAudioState.ROUTE_WIRED_HEADSET -> "headset"
        else -> "earpiece"
    }
}
