package com.slimenull.customsidebuttonfunctions.data
import io.github.libxposed.service.XposedService
import io.github.libxposed.service.XposedServiceHelper
import java.util.concurrent.CopyOnWriteArrayList
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

object XposedServiceManager {

    internal data class Connection(val service: XposedService?, val generation: Long = 0)

    private val mutableConnection = MutableStateFlow(Connection(null))
    internal val connection = mutableConnection.asStateFlow()

    val xposedService: XposedService?
        get() = connection.value.service

    val isModuleActive: Boolean
        get() = xposedService != null

    private val bindListeners = CopyOnWriteArrayList<(XposedService) -> Unit>()

    fun registerBindListener(listener: (XposedService) -> Unit) {
        bindListeners += listener
        xposedService?.let(listener)
    }

    init {
        XposedServiceHelper.registerListener(object : XposedServiceHelper.OnServiceListener {
            override fun onServiceBind(service: XposedService) {
                synchronized(XposedServiceManager) {
                    mutableConnection.value = Connection(service, connection.value.generation + 1)
                }
                bindListeners.forEach { listener -> listener(service) }
            }

            override fun onServiceDied(service: XposedService) {
                synchronized(XposedServiceManager) {
                    if (xposedService === service) {
                        mutableConnection.value = Connection(null, connection.value.generation + 1)
                    }
                }
            }
        })
    }
}
