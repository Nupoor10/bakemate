package com.bakemate.app

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject

private val Context.bakeStateDataStore by preferencesDataStore(name = "bakely_state")
private val snapshotKey = stringPreferencesKey("snapshot_v1")

enum class BakeSessionPhase { CHECKLIST, BAKING }

data class SavedBakeSession(
    val recipeIndex: Int,
    val phase: BakeSessionPhase,
    val checkedIngredients: Set<Int>,
    val checkedEquipment: Set<Int>,
    val checkedPrep: Set<Int>,
    val stepIndex: Int,
    val completedSteps: Set<Int>
)

data class SavedBakeData(val session: SavedBakeSession? = null, val timers: List<BakeTimer> = emptyList())

class BakeSessionStore(context: Context) {
    private val dataStore = context.applicationContext.bakeStateDataStore

    val data: Flow<SavedBakeData> = dataStore.data
        .catch { emit(androidx.datastore.preferences.core.emptyPreferences()) }
        .map { preferences -> decode(preferences[snapshotKey]) }

    suspend fun save(data: SavedBakeData) {
        dataStore.edit { preferences -> preferences[snapshotKey] = encode(data) }
    }

    private fun encode(data: SavedBakeData): String {
        val root = JSONObject().put("version", 1)
        val session = data.session
        if (session == null) root.put("session", JSONObject.NULL)
        else root.put("session", JSONObject()
            .put("recipeIndex", session.recipeIndex)
            .put("phase", session.phase.name)
            .put("checkedIngredients", session.checkedIngredients.toJsonArray())
            .put("checkedEquipment", session.checkedEquipment.toJsonArray())
            .put("checkedPrep", session.checkedPrep.toJsonArray())
            .put("stepIndex", session.stepIndex)
            .put("completedSteps", session.completedSteps.toJsonArray()))
        val timers = JSONArray()
        data.timers.forEach { timer ->
            timers.put(JSONObject()
                .put("id", timer.id)
                .put("label", timer.label)
                .put("recipeName", timer.recipeName)
                .put("durationMs", timer.durationMs)
                .put("pausedRemainingMs", timer.pausedRemainingMs)
                .put("endsAtEpochMs", timer.endsAtEpochMs ?: JSONObject.NULL)
                .put("completed", timer.completed))
        }
        return root.put("timers", timers).toString()
    }

    private fun decode(serialized: String?): SavedBakeData = runCatching {
        if (serialized.isNullOrBlank()) return SavedBakeData()
        val root = JSONObject(serialized)
        val sessionJson = root.optJSONObject("session")
        val session = sessionJson?.let { json ->
            val index = json.optInt("recipeIndex", -1)
            val phase = runCatching { BakeSessionPhase.valueOf(json.optString("phase")) }.getOrNull()
            if (index !in recipes.indices || phase == null) null
            else SavedBakeSession(
                recipeIndex = index,
                phase = phase,
                checkedIngredients = json.optJSONArray("checkedIngredients").toIntSet().filterTo(mutableSetOf()) { it in recipes[index].ingredients.indices },
                checkedEquipment = json.optJSONArray("checkedEquipment").toIntSet().filterTo(mutableSetOf()) { it in recipes[index].equipment.indices },
                checkedPrep = json.optJSONArray("checkedPrep").toIntSet().filterTo(mutableSetOf()) { it in recipes[index].prep.indices },
                stepIndex = json.optInt("stepIndex", 0).coerceIn(0, recipes[index].steps.lastIndex),
                completedSteps = json.optJSONArray("completedSteps").toIntSet().filterTo(mutableSetOf()) { it in recipes[index].steps.indices }
            )
        }
        val timers = root.optJSONArray("timers").toTimerList()
        SavedBakeData(session, timers)
    }.getOrDefault(SavedBakeData())

    private fun Set<Int>.toJsonArray() = JSONArray().also { array -> forEach(array::put) }

    private fun JSONArray?.toIntSet(): Set<Int> = buildSet {
        if (this@toIntSet != null) for (index in 0 until this@toIntSet.length()) {
            val value = this@toIntSet.optInt(index, -1)
            if (value >= 0) add(value)
        }
    }

    private fun JSONArray?.toTimerList(): List<BakeTimer> = buildList {
        if (this@toTimerList != null) for (index in 0 until this@toTimerList.length()) {
            val item = this@toTimerList.optJSONObject(index) ?: continue
            val id = item.optString("id")
            if (id.isBlank()) continue
            add(BakeTimer(
                id = id,
                label = item.optString("label", "Timer"),
                recipeName = item.optString("recipeName", ""),
                durationMs = item.optLong("durationMs", 0).coerceAtLeast(0),
                pausedRemainingMs = item.optLong("pausedRemainingMs", 0).coerceAtLeast(0),
                endsAtEpochMs = if (item.isNull("endsAtEpochMs")) null else item.optLong("endsAtEpochMs"),
                completed = item.optBoolean("completed", false)
            ))
        }
    }
}
