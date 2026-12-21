package com.example.upk.appicon

internal class FakeComponentStateGateway : ComponentStateGateway {

    private val states = mutableMapOf<String, ComponentState>()
    private val _setCalls = mutableListOf<Pair<String, Boolean>>()

    val setCalls: List<Pair<String, Boolean>>
        get() = _setCalls.toList()

    fun setInitialState(className: String, state: ComponentState) {
        states[className] = state
    }

    override fun getComponentEnabledSetting(className: String): ComponentState =
        states[className] ?: ComponentState.DEFAULT

    override fun setComponentEnabled(className: String, enabled: Boolean) {
        _setCalls.add(className to enabled)
        states[className] = if (enabled) ComponentState.ENABLED else ComponentState.DISABLED
    }
}
