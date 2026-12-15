package com.ozcar.feature.car

import android.content.Intent
import android.graphics.Rect
import androidx.car.app.AppManager
import androidx.car.app.Screen
import androidx.car.app.Session
import androidx.car.app.SurfaceCallback
import androidx.car.app.SurfaceContainer
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.lifecycleScope
import com.ozcar.feature.car.screen.FavoritesGridScreen
import com.ozcar.feature.car.service.StreamForegroundService
import com.ozcar.feature.car.stream.DebugOverlay
import com.ozcar.feature.car.stream.StreamController
import kotlinx.coroutines.launch

/**
 * جلسة سيارة واحدة (من الاتصال حتى الانقطاع، سلكيًا أو لاسلكيًا).
 * - عند الإنشاء: خدمة أمامية + استقبال سطح السيارة وتمريره لمتحكم البث.
 * - عند الانقطاع: نعيد التطبيق المفتوح إلى الهاتف في نطاق التطبيق (لأن نطاق الجلسة ينتهي فورًا).
 */
class OzCarSession(private val deps: CarDependencies) : Session() {

    private lateinit var controller: StreamController
    private lateinit var overlay: DebugOverlay

    override fun onCreateScreen(intent: Intent): Screen {
        controller = StreamController(deps.root, deps.settings, deps.calculator, lifecycleScope, carContext.packageName)
        overlay = DebugOverlay(carContext, controller, deps.settings, lifecycleScope)
        lifecycle.addObserver(object : DefaultLifecycleObserver {
            override fun onCreate(owner: LifecycleOwner) {
                StreamForegroundService.start(carContext)
                carContext.getCarService(AppManager::class.java).setSurfaceCallback(surfaceCallback)
                overlay.start()
            }

            override fun onDestroy(owner: LifecycleOwner) {
                overlay.stop()
                val c = controller
                deps.appScope.launch { c.onDisconnect() }
                StreamForegroundService.stop(carContext)
            }
        })
        deps.crashLog.recordScreen("car:grid")
        return FavoritesGridScreen(carContext, deps, controller)
    }

    /** يمرر سطح السيارة وإيماءاته إلى متحكم البث. */
    private val surfaceCallback = object : SurfaceCallback {
        override fun onSurfaceAvailable(container: SurfaceContainer) {
            val surface = container.surface ?: return
            controller.onSurfaceAvailable(surface, container.width, container.height, container.dpi)
        }

        override fun onSurfaceDestroyed(container: SurfaceContainer) = controller.onSurfaceDestroyed()

        override fun onVisibleAreaChanged(visibleArea: Rect) = Unit

        override fun onStableAreaChanged(stableArea: Rect) = Unit

        override fun onClick(x: Float, y: Float) = controller.onClick(x, y)

        override fun onScroll(distanceX: Float, distanceY: Float) = controller.onScroll(distanceX, distanceY)

        override fun onFling(velocityX: Float, velocityY: Float) = controller.onFling(velocityX, velocityY)

        override fun onScale(focusX: Float, focusY: Float, scaleFactor: Float) = controller.onScale(focusX, focusY, scaleFactor)
    }
}
