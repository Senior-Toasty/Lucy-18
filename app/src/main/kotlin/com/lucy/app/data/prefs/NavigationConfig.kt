package com.lucy.app.data.prefs

import com.lucy.app.data.cloud.CloudAuthState
import com.lucy.app.data.cloud.PendingAccountTransition
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

enum class NavTabId(
    val storageKey: String,
    val isEssential: Boolean,
) {
    HOME("home", isEssential = true),
    TRANSACTIONS("transactions", isEssential = false),
    GOALS("goals", isEssential = false),
    ANALYTICS("analytics", isEssential = false),
    REWARDS("rewards", isEssential = false);

    companion object {
        val DEFAULT_ORDER: List<NavTabId> = listOf(
            HOME,
            TRANSACTIONS,
            ANALYTICS,
            GOALS,
            REWARDS,
        )

        fun fromStorageOrNull(raw: String?): NavTabId? {
            val cleaned = raw?.trim()?.lowercase() ?: return null
            return entries.firstOrNull { it.storageKey == cleaned }
        }
    }
}

data class NavigationPreferencesConfig(
    val order: List<NavTabId> = NavTabId.DEFAULT_ORDER,
    val hidden: Set<NavTabId> = emptySet(),
) {
    init {
        require(order.size == NavTabId.entries.size && order.toSet().size == NavTabId.entries.size) {
            "Navigation order must contain each tab exactly once."
        }
        require(hidden.none { it.isEssential }) {
            "Essential navigation tabs cannot be hidden."
        }
    }

    fun visibleTabs(): List<NavTabId> = order.filter { it !in hidden }

    fun hiddenTabs(): List<NavTabId> = order.filter { it in hidden }

    fun isVisible(tabId: NavTabId): Boolean = tabId !in hidden

    fun canHide(tabId: NavTabId): Boolean = !tabId.isEssential

    fun canMoveUp(tabId: NavTabId): Boolean = order.indexOf(tabId) > 0

    fun canMoveDown(tabId: NavTabId): Boolean {
        val idx = order.indexOf(tabId)
        return idx in 0 until order.lastIndex
    }

    fun setTabVisibility(
        tabId: NavTabId,
        visible: Boolean,
    ): NavigationPreferencesConfig {
        if (!visible && tabId.isEssential) {
            return this
        }
        val nextHidden = hidden.toMutableSet().apply {
            if (visible) remove(tabId) else add(tabId)
        }
        return sanitized(order = order, hidden = nextHidden)
    }

    fun moveTab(
        fromIndex: Int,
        toIndex: Int,
    ): NavigationPreferencesConfig {
        if (fromIndex !in order.indices || toIndex !in order.indices || fromIndex == toIndex) {
            return this
        }
        val mutable = order.toMutableList()
        val moved = mutable.removeAt(fromIndex)
        mutable.add(toIndex, moved)
        return sanitized(order = mutable, hidden = hidden)
    }

    fun moveTabBy(
        tabId: NavTabId,
        delta: Int,
    ): NavigationPreferencesConfig {
        val from = order.indexOf(tabId)
        if (from < 0) return this
        val target = (from + delta).coerceIn(0, order.lastIndex)
        return moveTab(from, target)
    }

    fun isDefault(): Boolean = this == DEFAULT

    companion object {
        val DEFAULT: NavigationPreferencesConfig = NavigationPreferencesConfig(
            order = NavTabId.DEFAULT_ORDER,
            hidden = emptySet(),
        )

        fun sanitized(
            order: List<NavTabId>,
            hidden: Set<NavTabId>,
        ): NavigationPreferencesConfig {
            val normalizedOrder = buildList {
                order.forEach { tab ->
                    if (tab !in this) add(tab)
                }
                NavTabId.DEFAULT_ORDER.forEach { fallbackTab ->
                    if (fallbackTab !in this) add(fallbackTab)
                }
            }
            val normalizedHidden = hidden.filterNotTo(mutableSetOf()) { it.isEssential }
            if (normalizedHidden.size >= NavTabId.entries.size) {
                normalizedHidden.remove(NavTabId.HOME)
            }
            return NavigationPreferencesConfig(
                order = normalizedOrder,
                hidden = normalizedHidden,
            )
        }
    }
}

@Serializable
private data class NavigationConfigPayload(
    val schemaVersion: Int = CURRENT_SCHEMA_VERSION,
    val order: List<String> = emptyList(),
    val hidden: List<String> = emptyList(),
) {
    companion object {
        const val CURRENT_SCHEMA_VERSION = 1
    }
}

@Serializable
private data class ScopedNavigationConfigsPayload(
    val schemaVersion: Int = CURRENT_SCHEMA_VERSION,
    val accounts: Map<String, NavigationConfigPayload> = emptyMap(),
) {
    companion object {
        const val CURRENT_SCHEMA_VERSION = 1
    }
}

object NavigationConfigCodec {
    private const val CURRENT_SCHEMA_VERSION = 1
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        isLenient = false
    }

    fun encode(config: NavigationPreferencesConfig): String {
        val safe = NavigationPreferencesConfig.sanitized(config.order, config.hidden)
        val payload = NavigationConfigPayload(
            schemaVersion = CURRENT_SCHEMA_VERSION,
            order = safe.order.map { it.storageKey },
            hidden = safe.order.filter { it in safe.hidden }.map { it.storageKey },
        )
        return json.encodeToString(payload)
    }

    fun decodeOrDefault(raw: String?): NavigationPreferencesConfig {
        if (raw.isNullOrBlank()) return NavigationPreferencesConfig.DEFAULT
        val payload = runCatching {
            json.decodeFromString(NavigationConfigPayload.serializer(), raw)
        }.getOrNull() ?: return NavigationPreferencesConfig.DEFAULT

        return decodePayloadOrDefault(payload)
    }

    fun encodeAccountMap(configs: Map<String, NavigationPreferencesConfig>): String {
        val cleanAccounts = configs.entries
            .mapNotNull { (uid, config) ->
                val cleanUid = uid.trim()
                if (cleanUid.isEmpty()) {
                    null
                } else {
                    val safe = NavigationPreferencesConfig.sanitized(config.order, config.hidden)
                    cleanUid to NavigationConfigPayload(
                        schemaVersion = CURRENT_SCHEMA_VERSION,
                        order = safe.order.map { it.storageKey },
                        hidden = safe.order.filter { it in safe.hidden }.map { it.storageKey },
                    )
                }
            }
            .toMap()
        return json.encodeToString(
            ScopedNavigationConfigsPayload(
                schemaVersion = CURRENT_SCHEMA_VERSION,
                accounts = cleanAccounts,
            ),
        )
    }

    fun decodeAccountMap(raw: String?): Map<String, NavigationPreferencesConfig> {
        if (raw.isNullOrBlank()) return emptyMap()
        val payload = runCatching {
            json.decodeFromString(ScopedNavigationConfigsPayload.serializer(), raw)
        }.getOrNull() ?: return emptyMap()

        if (payload.schemaVersion !in 1..CURRENT_SCHEMA_VERSION) {
            return emptyMap()
        }

        return payload.accounts.entries
            .mapNotNull { (uid, entryPayload) ->
                val cleanUid = uid.trim()
                if (cleanUid.isEmpty()) {
                    null
                } else {
                    cleanUid to decodePayloadOrDefault(entryPayload)
                }
            }
            .toMap()
    }

    private fun decodePayloadOrDefault(payload: NavigationConfigPayload): NavigationPreferencesConfig {
        if (payload.schemaVersion !in 1..CURRENT_SCHEMA_VERSION) {
            return NavigationPreferencesConfig.DEFAULT
        }
        val parsedOrder = payload.order.mapNotNull { NavTabId.fromStorageOrNull(it) }.distinct()
        if (parsedOrder.isEmpty()) {
            return NavigationPreferencesConfig.DEFAULT
        }
        val parsedHidden = payload.hidden
            .mapNotNull { NavTabId.fromStorageOrNull(it) }
            .filterNot { it.isEssential }
            .toSet()

        return NavigationPreferencesConfig.sanitized(
            order = parsedOrder,
            hidden = parsedHidden,
        )
    }
}

/**
 * Resolves the active navigation customization scope without leaking preferences across
 * guest and signed-in accounts or during unresolved cross-account transitions.
 */
fun resolveNavigationOwnerUid(
    authState: CloudAuthState,
    pendingAccountTransition: PendingAccountTransition?,
    lastCloudAccountUid: String?,
): String? {
    if (pendingAccountTransition != null) {
        return null
    }
    return when (authState) {
        is CloudAuthState.SignedIn -> authState.user.uid.trim().takeIf { it.isNotEmpty() }
        CloudAuthState.Loading -> lastCloudAccountUid?.trim()?.takeIf { it.isNotEmpty() }
        CloudAuthState.SignedOut -> null
    }
}
