package com.example.capsule

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.update

/**
 * Central registry that decouples the Live Capsule renderers (floating background overlay,
 * in-app Dynamic Camera Capsule, and foreground service) from individual feature modules.
 *
 * Any module implementing [ReminderProvider] can register itself here to push live content
 * and receive user actions from the capsule without adding module-specific logic to the capsule.
 */
class LiveCapsuleRegistry(
    private val onSyncRequested: () -> Unit
) {
    private val _providers = MutableStateFlow<List<ReminderProvider>>(emptyList())
    val providers: StateFlow<List<ReminderProvider>> = _providers.asStateFlow()

    private val _selectedProviderId = MutableStateFlow<String?>(null)
    val selectedProviderId: StateFlow<String?> = _selectedProviderId.asStateFlow()

    /**
     * Registers (or replaces by [ReminderProvider.providerId]) a provider module.
     */
    fun registerProvider(provider: ReminderProvider) {
        _providers.update { current ->
            current.filterNot { it.providerId == provider.providerId } + provider
        }
    }

    /**
     * Unregisters a provider module by its [providerId].
     */
    fun unregisterProvider(providerId: String) {
        _providers.update { current ->
            current.filterNot { it.providerId == providerId }
        }
        if (_selectedProviderId.value == providerId) {
            _selectedProviderId.value = null
        }
        onSyncRequested()
    }

    /**
     * Selects which provider tab is focused in the expanded Live Capsule.
     */
    fun selectProvider(providerId: String) {
        if (_providers.value.any { it.providerId == providerId }) {
            _selectedProviderId.value = providerId
        }
    }

    /**
     * Reactive aggregated snapshot across all currently registered providers.
     */
    @OptIn(ExperimentalCoroutinesApi::class)
    fun observeSnapshot(): Flow<CapsuleSnapshot> {
        return _providers.flatMapLatest { list ->
            if (list.isEmpty()) {
                flowOf(CapsuleSnapshot())
            } else {
                val itemFlows = list.map { it.observeCapsuleItem() }
                combine(
                    combine(itemFlows) { array -> array.filterNotNull() },
                    _selectedProviderId
                ) { items, selectedId ->
                    CapsuleSnapshot(
                        items = items,
                        selectedProviderId = selectedId
                    )
                }
            }
        }
    }

    /**
     * One-shot snapshot used by background [com.example.livealert.LivePinService] syncs.
     */
    suspend fun getCurrentSnapshot(nowMillis: Long = System.currentTimeMillis()): CapsuleSnapshot {
        val items = _providers.value.mapNotNull { provider ->
            runCatching { provider.getCurrentCapsuleItem(nowMillis) }.getOrNull()
        }
        return CapsuleSnapshot(
            items = items,
            selectedProviderId = _selectedProviderId.value
        )
    }

    /**
     * Routes an action from any Live Capsule surface directly to its owning [ReminderProvider],
     * then notifies the background service to keep the overlay and notification in sync.
     */
    suspend fun dispatchAction(action: CapsuleAction) {
        val provider = _providers.value.firstOrNull { it.providerId == action.providerId } ?: return
        provider.handleAction(action)
        onSyncRequested()
    }

    /**
     * Returns a typed provider instance if registered, useful for module-specific controls.
     */
    inline fun <reified T : ReminderProvider> getProvider(): T? {
        return providers.value.filterIsInstance<T>().firstOrNull()
    }
}
