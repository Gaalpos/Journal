package com.denser.june.presentation.utils

import android.content.Context
import com.denser.june.core.domain.model.JournalLocation
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json

/**
 * Places used in journals, most recent first, offered in the location picker for quick
 * reuse. Stored on this device only.
 */
object SavedPlaces {

    private const val PREFS = "saved_places"
    private const val KEY = "places"
    private const val MAX_PLACES = 30
    // Same spot for reuse purposes: roughly 10 m.
    private const val SAME_PLACE_THRESHOLD = 1e-4

    private val json = Json { ignoreUnknownKeys = true }
    private val serializer = ListSerializer(JournalLocation.serializer())

    private val places = MutableStateFlow<List<JournalLocation>>(emptyList())
    private var loaded = false

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun places(context: Context): StateFlow<List<JournalLocation>> {
        if (!loaded) {
            loaded = true
            places.value = prefs(context).getString(KEY, null)
                ?.let { runCatching { json.decodeFromString(serializer, it) }.getOrNull() }
                .orEmpty()
        }
        return places.asStateFlow()
    }

    /** Adds [location] to the front, replacing a saved place with the same name or spot. */
    fun save(context: Context, location: JournalLocation) {
        val name = location.name?.trim()
        if (name.isNullOrEmpty() || (location.latitude == 0.0 && location.longitude == 0.0)) return
        val place = location.copy(name = name)
        val current = places(context).value
        write(context, (listOf(place) + current.filterNot { isSame(it, place) }).take(MAX_PLACES))
    }

    fun remove(context: Context, location: JournalLocation) {
        write(context, places(context).value.filterNot { it == location })
    }

    private fun isSame(a: JournalLocation, b: JournalLocation): Boolean =
        a.name.equals(b.name, ignoreCase = true) ||
            MapProviderUtils.isSameCoordinates(
                a.latitude, a.longitude, b.latitude, b.longitude, SAME_PLACE_THRESHOLD
            )

    private fun write(context: Context, list: List<JournalLocation>) {
        places.value = list
        prefs(context).edit().putString(KEY, json.encodeToString(serializer, list)).apply()
    }
}
