package com.ozcar.core.root.client

import android.os.Binder
import android.os.IBinder
import com.ozcar.core.root.IOzRootService
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * حامل اتصال عملية الجذر داخل التطبيق. ContentProvider يُنشأ قبل Hilt، لذا هذا كائن مفرد بسيط
 * يربط بين المزوّد و[RootClient]. يصبح null عند موت عملية الجذر.
 */
internal object RootConnection {
    val appToken: IBinder = Binder()

    private val _service = MutableStateFlow<IOzRootService?>(null)
    val service: StateFlow<IOzRootService?> = _service.asStateFlow()

    fun attach(binder: IBinder) {
        val service = IOzRootService.Stub.asInterface(binder)
        runCatching {
            binder.linkToDeath({ _service.value = null }, 0)
            _service.value = service
        }
    }

    fun clear() {
        _service.value = null
    }
}
