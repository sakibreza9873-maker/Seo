package com.example

import android.app.Application
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.ServiceConnection
import android.os.Build
import android.os.IBinder
import androidx.annotation.RequiresApi
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.Executor

/**
 * Custom Application that safely intercepts Privacy Sandbox AdServices
 * (`android.adservices.MEASUREMENT_SERVICE`, `TOPICS_SERVICE`, etc.) service bindings on
 * emulators/devices where the system AdServices service returns a null IBinder.
 *
 * IMPORTANT: Do NOT wrap `attachBaseContext` in a custom `ContextWrapper`, as initializers
 * (`ProcessLifecycleInitializer`, `RazorpayInitializer`, `MobileAdsInitProvider`, etc.) cast
 * `context.applicationContext` directly to `android.app.Application`.
 */
class MinesafApplication : Application() {

    private val connectionWrappers = ConcurrentHashMap<ServiceConnection, ServiceConnection>()

    override fun bindService(service: Intent, conn: ServiceConnection, flags: Int): Boolean {
        val wrapped = wrapIfAdServices(this, service, conn, connectionWrappers)
        return runCatching { super.bindService(service, wrapped, flags) }.getOrDefault(false)
    }

    override fun bindService(
        service: Intent,
        flags: Int,
        executor: Executor,
        conn: ServiceConnection
    ): Boolean {
        val wrapped = wrapIfAdServices(this, service, conn, connectionWrappers)
        return runCatching { super.bindService(service, flags, executor, wrapped) }.getOrDefault(false)
    }

    @RequiresApi(Build.VERSION_CODES.UPSIDE_DOWN_CAKE)
    override fun bindService(
        service: Intent,
        conn: ServiceConnection,
        flags: BindServiceFlags
    ): Boolean {
        val wrapped = wrapIfAdServices(this, service, conn, connectionWrappers)
        return runCatching { super.bindService(service, wrapped, flags) }.getOrDefault(false)
    }

    @RequiresApi(Build.VERSION_CODES.UPSIDE_DOWN_CAKE)
    override fun bindService(
        service: Intent,
        flags: BindServiceFlags,
        executor: Executor,
        conn: ServiceConnection
    ): Boolean {
        val wrapped = wrapIfAdServices(this, service, conn, connectionWrappers)
        return runCatching { super.bindService(service, flags, executor, wrapped) }.getOrDefault(false)
    }

    override fun unbindService(conn: ServiceConnection) {
        val wrapped = connectionWrappers.remove(conn) ?: conn
        runCatching { super.unbindService(wrapped) }
    }
}

private fun isAdServicesBinding(intent: Intent?, conn: ServiceConnection): Boolean {
    val action = intent?.action.orEmpty()
    val pkg = intent?.`package`.orEmpty()
    val componentPkg = intent?.component?.packageName.orEmpty()
    val componentClass = intent?.component?.className.orEmpty()
    val connClass = conn.javaClass.name
    return action.contains("adservices", ignoreCase = true) ||
        action.contains("MEASUREMENT_SERVICE", ignoreCase = true) ||
        pkg.contains("adservices", ignoreCase = true) ||
        componentPkg.contains("adservices", ignoreCase = true) ||
        componentClass.contains("adservices", ignoreCase = true) ||
        componentClass.contains("Measurement", ignoreCase = true) ||
        connClass.contains("adservices", ignoreCase = true)
}

private fun wrapIfAdServices(
    hostContext: Context,
    intent: Intent?,
    conn: ServiceConnection,
    registry: ConcurrentHashMap<ServiceConnection, ServiceConnection>
): ServiceConnection {
    if (!isAdServicesBinding(intent, conn)) return conn
    return registry.computeIfAbsent(conn) { delegate ->
        object : ServiceConnection {
            override fun onServiceConnected(name: ComponentName?, service: IBinder?) {
                runCatching { delegate.onServiceConnected(name, service) }
            }

            override fun onServiceDisconnected(name: ComponentName?) {
                runCatching { delegate.onServiceDisconnected(name) }
            }

            override fun onBindingDied(name: ComponentName?) {
                runCatching { delegate.onBindingDied(name) }
            }

            override fun onNullBinding(name: ComponentName?) {
                registry.remove(delegate)
                runCatching { hostContext.unbindService(this) }
            }
        }
    }
}
