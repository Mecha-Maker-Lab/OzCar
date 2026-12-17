package com.ozcar.feature.car.screen

import androidx.car.app.CarContext
import androidx.car.app.CarToast
import androidx.car.app.Screen
import androidx.car.app.model.Action
import androidx.car.app.model.Header
import androidx.car.app.model.ItemList
import androidx.car.app.model.ListTemplate
import androidx.car.app.model.Row
import androidx.car.app.model.SectionedItemList
import androidx.car.app.model.Template
import androidx.car.app.model.Toggle
import androidx.lifecycle.lifecycleScope
import com.ozcar.core.domain.model.AppSettings
import com.ozcar.core.domain.model.InputMethod
import com.ozcar.feature.car.CarDependencies
import com.ozcar.feature.car.R
import com.ozcar.feature.car.stream.StreamController
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

/**
 * إعدادات سريعة على شاشة السيارة: طبقة التصحيح، طريقة إدخال النص (A أو B أو C أو B+C)،
 * ونقل التطبيق المفتوح إلى الهاتف. بقية الإعدادات على الهاتف.
 */
class QuickSettingsScreen(carContext: CarContext, private val deps: CarDependencies, private val controller: StreamController) : Screen(carContext) {
    private var settings: AppSettings? = null

    init {
        lifecycleScope.launch {
            deps.settings.settings.collectLatest {
                settings = it
                invalidate()
            }
        }
    }

    override fun onGetTemplate(): Template {
        val header = Header.Builder().setTitle(carContext.getString(R.string.car_quick_settings)).setStartHeaderAction(Action.BACK).build()
        val s = settings ?: return ListTemplate.Builder().setHeader(header).setLoading(true).build()

        val general = ItemList.Builder()
            .addItem(
                toggleRow(R.string.car_setting_debug, s.debugOverlay) { on ->
                    lifecycleScope.launch { deps.settings.update { it.copy(debugOverlay = on) } }
                },
            )
            .addItem(
                Row.Builder().setTitle(carContext.getString(R.string.car_return_to_phone)).setOnClickListener {
                    lifecycleScope.launch { controller.onDisconnect() }
                    CarToast.makeText(carContext, R.string.car_return_to_phone, CarToast.LENGTH_SHORT).show()
                }.build(),
            )
            .build()

        val inputs = ItemList.Builder()
        listOf(
            InputMethod.CAR_KEYBOARD to R.string.car_setting_car_keyboard,
            InputMethod.PHONE_KEYBOARD to R.string.car_setting_phone_keyboard,
            InputMethod.VOICE to R.string.car_setting_voice,
        ).forEach { (method, label) ->
            inputs.addItem(toggleRow(label, method in s.inputMethods) { lifecycleScope.launch { deps.updateSettings.toggleInput(method) } })
        }

        return ListTemplate.Builder()
            .setHeader(header)
            .addSectionedList(SectionedItemList.create(general, carContext.getString(R.string.car_quick_settings)))
            .addSectionedList(SectionedItemList.create(inputs.build(), carContext.getString(R.string.car_input_section)))
            .build()
    }

    private fun toggleRow(label: Int, checked: Boolean, onChange: (Boolean) -> Unit): Row = Row.Builder()
        .setTitle(carContext.getString(label))
        .setToggle(Toggle.Builder { onChange(it) }.setChecked(checked).build())
        .build()
}
