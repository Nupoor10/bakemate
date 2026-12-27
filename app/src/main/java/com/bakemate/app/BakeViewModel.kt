package com.bakemate.app

import android.os.SystemClock
import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.Serializable
import java.util.UUID

const val BREATHING_SESSION_DURATION_MS = 180_000L

data class RecipeStep(val title: String, val instruction: String, val seconds: Int = 0)
data class Recipe(
    val name: String, val description: String, val servings: String, val pan: String,
    val ingredients: List<String>, val equipment: List<String>, val prep: List<String>,
    val steps: List<RecipeStep>, val prepMinutes: Int = 0, val cookMinutes: Int = 0,
    val yieldLabel: String = servings, val nutrition: NutritionInfo = NutritionInfo(0, 0, 0, 0)
) {
    val imageResourceName: String
        get() = "recipe_" + name.lowercase().replace(Regex("[^a-z0-9]+"), "_").trim('_')
}
data class NutritionInfo(val calories: Int, val proteinGrams: Int, val carbsGrams: Int, val fatGrams: Int)

val recipes = listOf(
    Recipe("Chocolate cake", "A simple cocoa sponge", "8 slices", "20 cm round tin", listOf(
        "150 g all-purpose flour", "30 g unsweetened cocoa powder", "1½ tsp baking powder",
        "¼ tsp salt", "115 g softened butter", "150 g sugar", "2 eggs", "120 ml milk"
    ), listOf("20 cm round cake tin", "Mixing bowl", "Whisk", "Spatula", "Baking parchment", "Cooling rack"),
        listOf("Set the butter out to soften", "Bring eggs and milk to room temperature",
            "Preheat the oven to 175°C", "Grease and line the cake tin"), listOf(
        RecipeStep("Prepare the oven", "Preheat the oven to 175°C. Grease and line a 20 cm round cake tin.", 600),
        RecipeStep("Mix dry ingredients", "Whisk the flour, cocoa, baking powder and salt in a bowl."),
        RecipeStep("Mix wet ingredients", "Beat the butter and sugar until fluffy. Beat in the eggs one at a time, then stir in the milk."),
        RecipeStep("Combine the batter", "Fold the dry ingredients into the wet mixture until just combined."),
        RecipeStep("Bake the cake", "Pour into the tin. Bake for 25–35 minutes, until a toothpick inserted in the center comes out clean.", 1800),
        RecipeStep("Cool and serve", "Let the cake cool in the tin for 10 minutes before transferring to a rack.", 600)
    ), prepMinutes = 30, cookMinutes = 35, yieldLabel = "8 slices", nutrition = NutritionInfo(280, 4, 39, 12)),
    Recipe("Banana bread", "A soft, one-bowl loaf", "10 slices", "23 × 13 cm loaf tin", listOf(
        "3 ripe bananas", "75 g melted butter", "120 g sugar", "1 egg",
        "190 g all-purpose flour", "1 tsp baking soda", "¼ tsp salt"
    ), listOf("23 × 13 cm loaf tin", "Mixing bowl", "Fork", "Spatula", "Baking parchment"),
        listOf("Check that the bananas are ripe", "Melt the butter and let it cool",
            "Preheat the oven to 175°C", "Line the loaf tin"), listOf(
        RecipeStep("Prepare the oven", "Preheat the oven to 175°C and line a loaf tin.", 600),
        RecipeStep("Mash the bananas", "Mash ripe bananas in a large bowl with a fork."),
        RecipeStep("Mix the batter", "Stir in the melted butter, sugar and egg. Fold in the flour, baking soda and salt."),
        RecipeStep("Bake the loaf", "Transfer to the tin. Bake for 50–60 minutes, until a toothpick inserted in the center comes out clean.", 3000),
        RecipeStep("Cool the loaf", "Cool in the tin before moving to a rack.", 600)
    ), prepMinutes = 15, cookMinutes = 55, yieldLabel = "10 slices", nutrition = NutritionInfo(210, 4, 34, 7)),
    Recipe("Blueberry muffins", "Tender muffins with juicy blueberries", "12 muffins", "12-cup muffin tin", listOf(
        "250 g all-purpose flour", "150 g sugar", "2 tsp baking powder", "¼ tsp salt",
        "1 egg", "180 ml milk", "80 ml neutral oil", "150 g blueberries"
    ), listOf("12-cup muffin tin", "Paper liners", "Mixing bowl", "Whisk", "Spatula", "Cooling rack"),
        listOf("Preheat the oven to 200°C", "Line the muffin tin", "Rinse and dry the blueberries"), listOf(
        RecipeStep("Prepare the tin", "Preheat the oven to 200°C and line a 12-cup muffin tin."),
        RecipeStep("Mix the dry ingredients", "Whisk the flour, sugar, baking powder and salt in a large bowl."),
        RecipeStep("Mix the wet ingredients", "In another bowl, whisk the egg, milk and oil until combined."),
        RecipeStep("Make the batter", "Pour the wet mixture into the dry ingredients. Stir gently until just combined, then fold in the blueberries."),
        RecipeStep("Bake the muffins", "Divide the batter between the cups. Bake for 18–22 minutes, until golden and a toothpick comes out clean.", 1200),
        RecipeStep("Cool the muffins", "Rest in the tin for 5 minutes, then move the muffins to a cooling rack.", 300)
    ), prepMinutes = 15, cookMinutes = 22, yieldLabel = "12 muffins", nutrition = NutritionInfo(210, 4, 32, 7)),
    Recipe("Lemon sugar cookies", "Soft cookies with a bright lemon finish", "18 cookies", "2 baking sheets", listOf(
        "250 g all-purpose flour", "½ tsp baking soda", "¼ tsp salt", "115 g softened butter",
        "150 g sugar", "1 egg", "1 tbsp lemon zest", "1 tbsp lemon juice"
    ), listOf("2 baking sheets", "Baking parchment", "Mixing bowl", "Whisk", "Spatula", "Cooling rack"),
        listOf("Set the butter out to soften", "Zest and juice one lemon", "Preheat the oven to 180°C", "Line the baking sheets"), listOf(
        RecipeStep("Prepare the oven", "Preheat the oven to 180°C and line two baking sheets with parchment."),
        RecipeStep("Whisk the dry ingredients", "Whisk the flour, baking soda and salt together in a bowl."),
        RecipeStep("Cream the butter and sugar", "Beat the softened butter and sugar until light and fluffy."),
        RecipeStep("Finish the dough", "Beat in the egg, lemon zest and lemon juice. Stir in the dry ingredients until a soft dough forms."),
        RecipeStep("Bake the cookies", "Place rounded spoonfuls of dough on the sheets with space between them. Bake until the edges are lightly golden, about 10–12 minutes.", 660),
        RecipeStep("Cool and serve", "Cool on the baking sheet for 5 minutes, then transfer to a rack.", 300)
    ), prepMinutes = 20, cookMinutes = 12, yieldLabel = "18 cookies", nutrition = NutritionInfo(125, 2, 18, 5)),
    Recipe("Apple crumble", "Warm cinnamon apples under a crisp oat topping", "6 servings", "20 cm baking dish", listOf(
        "5 medium apples", "2 tbsp sugar", "1 tsp ground cinnamon", "1 tbsp lemon juice",
        "100 g all-purpose flour", "75 g rolled oats", "75 g cold butter", "70 g brown sugar"
    ), listOf("20 cm baking dish", "Peeler", "Knife", "Mixing bowl", "Pastry cutter or fork"),
        listOf("Preheat the oven to 190°C", "Grease the baking dish", "Wash the apples"), listOf(
        RecipeStep("Prepare the dish", "Preheat the oven to 190°C and lightly grease a 20 cm baking dish."),
        RecipeStep("Prepare the apples", "Peel, core and slice the apples. Toss with sugar, cinnamon and lemon juice, then spread in the dish."),
        RecipeStep("Make the crumble topping", "Rub the cold butter into the flour until crumbly. Stir in the oats and brown sugar."),
        RecipeStep("Top the apples", "Scatter the crumble mixture evenly over the apples."),
        RecipeStep("Bake the crumble", "Bake until the topping is golden and the apples are bubbling at the edges, about 35–40 minutes.", 2250),
        RecipeStep("Cool and serve", "Let the crumble stand for 10 minutes before serving warm.", 600)
    ), prepMinutes = 20, cookMinutes = 40, yieldLabel = "6 servings", nutrition = NutritionInfo(315, 4, 50, 11))
)

enum class Screen { HOME, RECIPES, RECIPE_DETAIL, CALIBRATION, BAKE, TIMERS, HELP, UNWIND, SUMMARY }

data class BakeTimer(
    val id: String,
    val label: String,
    val recipeName: String,
    val durationMs: Long,
    val pausedRemainingMs: Long,
    val endsAtEpochMs: Long? = null,
    val completed: Boolean = false
) : Serializable {
    fun remainingAt(nowEpochMs: Long) =
        if (endsAtEpochMs == null) pausedRemainingMs else (endsAtEpochMs - nowEpochMs).coerceAtLeast(0)
}

sealed interface TimerAlarmCommand {
    data class Schedule(val id: String, val label: String, val endsAtEpochMs: Long) : TimerAlarmCommand
    data class Cancel(val id: String) : TimerAlarmCommand
}

data class BakeState(
    val screen: Screen = Screen.HOME,
    val recipeIndex: Int = 0,
    val checkedIngredients: Set<Int> = emptySet(),
    val checkedEquipment: Set<Int> = emptySet(),
    val checkedPrep: Set<Int> = emptySet(),
    val detailFromBake: Boolean = false,
    val timersFromBake: Boolean = false,
    val completedSteps: Set<Int> = emptySet(),
    val breathingSessions: Int = 0,
    val stepIndex: Int = 0,
    val timers: List<BakeTimer> = emptyList(),
    val nowEpochMs: Long = System.currentTimeMillis(),
    val breakTaken: Boolean = false,
    val breathingStarted: Boolean = false,
    val breathingSessionStarted: Boolean = false,
    val breathingElapsedMs: Long = 0,
    val breathingHadSignal: Boolean = false,
    val unwindFromBake: Boolean = false,
    val breathingSummary: Boolean = false,
    val completed: Boolean = false,
    val sessionPhase: BakeSessionPhase? = null,
    val resumingSession: Boolean = false,
    val restoring: Boolean = true,
    val incompleteChecklistWarning: Boolean = false,
    val message: String = ""
) {
    val recipe get() = recipes[recipeIndex]
    val step get() = recipe.steps[stepIndex]
    val currentStepTimerId get() = "step-$recipeIndex-$stepIndex"
    val currentStepTimer get() = timers.firstOrNull { it.id == currentStepTimerId }
    val activeTimers get() = timers.filter { !it.completed && it.remainingAt(nowEpochMs) > 0 }
    val checklistTotal get() = recipe.ingredients.size + recipe.equipment.size + recipe.prep.size
    val checklistChecked get() = checkedIngredients.size + checkedEquipment.size + checkedPrep.size
    val checklistComplete get() = checklistChecked == checklistTotal
    val breathingSeconds get() = (breathingElapsedMs / 1000).toInt()
}

class BakeViewModel(application: Application) : AndroidViewModel(application) {
    private val store = BakeSessionStore(application)
    private val mutable = MutableStateFlow(BakeState())
    val state = mutable.asStateFlow()
    private val alarmCommands = MutableSharedFlow<TimerAlarmCommand>(extraBufferCapacity = 64)
    val timerAlarmCommands = alarmCommands.asSharedFlow()
    private var breathingStart = 0L

    init {
        viewModelScope.launch {
            val saved = store.data.first()
            val session = saved.session
            mutable.value = BakeState(
                recipeIndex = session?.recipeIndex ?: 0,
                checkedIngredients = session?.checkedIngredients.orEmpty(),
                checkedEquipment = session?.checkedEquipment.orEmpty(),
                checkedPrep = session?.checkedPrep.orEmpty(),
                completedSteps = session?.completedSteps.orEmpty(),
                stepIndex = session?.stepIndex ?: 0,
                timers = saved.timers,
                nowEpochMs = System.currentTimeMillis(),
                sessionPhase = session?.phase,
                restoring = false
            )
            launch {
                mutable.map(::persistentSnapshot).distinctUntilChanged().collect { store.save(it) }
            }
            while (true) {
                val now = System.currentTimeMillis()
                val elapsed = SystemClock.elapsedRealtime()
                mutable.update { s ->
                    val timers = s.timers.map { timer ->
                        if (!timer.completed && timer.endsAtEpochMs != null && timer.endsAtEpochMs <= now) {
                            timer.copy(pausedRemainingMs = 0, endsAtEpochMs = null, completed = true)
                        } else timer
                    }
                    val finished = s.timers.any { !it.completed && it.endsAtEpochMs != null && it.endsAtEpochMs <= now }
                    val breathingElapsed = if (s.breathingStarted)
                        (elapsed - breathingStart).coerceAtLeast(0) else s.breathingElapsedMs
                    val breathingFinished = s.breathingStarted &&
                        breathingElapsed >= BREATHING_SESSION_DURATION_MS
                    s.copy(timers = timers, nowEpochMs = now,
                        screen = if (breathingFinished && s.breathingSessionStarted) Screen.SUMMARY else s.screen,
                        breathingStarted = s.breathingStarted && !breathingFinished,
                        breathingElapsedMs = if (s.breathingSessionStarted)
                            breathingElapsed.coerceAtMost(BREATHING_SESSION_DURATION_MS) else s.breathingElapsedMs,
                        breathingSummary = s.breathingSummary || breathingFinished && s.breathingSessionStarted,
                        breathingSessions = s.breathingSessions +
                            if (breathingFinished && s.breathingSessionStarted) 1 else 0,
                        message = if (finished && s.screen == Screen.BAKE) "Timer finished" else s.message)
                }
                delay(500)
            }
        }
    }

    private fun persistentSnapshot(s: BakeState) = SavedBakeData(
        session = s.sessionPhase?.let { phase ->
            SavedBakeSession(s.recipeIndex, phase, s.checkedIngredients, s.checkedEquipment,
                s.checkedPrep, s.stepIndex, s.completedSteps)
        },
        timers = s.timers
    )

    fun home() { mutable.update { it.copy(screen = Screen.HOME, message = "") } }
    fun recipes() { mutable.update { it.copy(screen = Screen.RECIPES, message = "") } }
    fun help() { mutable.update { it.copy(screen = Screen.HELP) } }
    fun openTimers(fromBake: Boolean = state.value.screen == Screen.BAKE) {
        mutable.update { it.copy(screen = Screen.TIMERS, timersFromBake = fromBake) }
    }
    fun openRecipe(index: Int) {
        mutable.update { it.copy(screen = Screen.RECIPE_DETAIL, recipeIndex = index,
            checkedIngredients = emptySet(), checkedEquipment = emptySet(), checkedPrep = emptySet(),
            completedSteps = emptySet(), stepIndex = 0, sessionPhase = BakeSessionPhase.CHECKLIST,
            resumingSession = false, detailFromBake = false, message = "") }
    }
    fun showIngredients() {
        mutable.update { it.copy(screen = Screen.RECIPE_DETAIL, detailFromBake = true, message = "") }
    }
    fun toggleIngredient(index: Int) {
        mutable.update { it.copy(checkedIngredients = toggleSet(it.checkedIngredients, index)) }
    }
    fun toggleEquipment(index: Int) {
        mutable.update { it.copy(checkedEquipment = toggleSet(it.checkedEquipment, index)) }
    }
    fun togglePrep(index: Int) {
        mutable.update { it.copy(checkedPrep = toggleSet(it.checkedPrep, index)) }
    }
    fun selectAllChecklist() {
        mutable.update { s ->
            if (s.checklistComplete) s.copy(checkedIngredients = emptySet(), checkedEquipment = emptySet(), checkedPrep = emptySet())
            else s.copy(checkedIngredients = s.recipe.ingredients.indices.toSet(),
                checkedEquipment = s.recipe.equipment.indices.toSet(), checkedPrep = s.recipe.prep.indices.toSet())
        }
    }
    private fun toggleSet(set: Set<Int>, index: Int) = if (index in set) set - index else set + index

    fun requestStartRecipe() {
        mutable.update { s ->
            if (s.checklistComplete) s.copy(screen = Screen.CALIBRATION,
                sessionPhase = BakeSessionPhase.BAKING, resumingSession = false)
            else s.copy(incompleteChecklistWarning = true)
        }
    }
    fun dismissChecklistWarning() { mutable.update { it.copy(incompleteChecklistWarning = false) } }
    fun startAnyway() {
        mutable.update { s -> s.copy(screen = Screen.CALIBRATION, incompleteChecklistWarning = false,
            sessionPhase = BakeSessionPhase.BAKING, resumingSession = false) }
    }
    fun startBaking() {
        mutable.update { s ->
            if (s.resumingSession) s.copy(screen = Screen.BAKE, resumingSession = false,
                detailFromBake = false, message = "") else startRecipeState(s)
        }
    }
    fun cancelCalibration() { mutable.update { it.copy(screen = Screen.RECIPE_DETAIL, message = "") } }
    private fun startRecipeState(s: BakeState) = s.copy(screen = Screen.BAKE, stepIndex = 0, detailFromBake = false,
        completedSteps = emptySet(), completed = false, sessionPhase = BakeSessionPhase.BAKING,
        resumingSession = false, message = "")

    fun resumeSession(calibrationReady: Boolean) {
        mutable.update { s ->
            when (s.sessionPhase) {
                BakeSessionPhase.CHECKLIST -> s.copy(screen = Screen.RECIPE_DETAIL,
                    detailFromBake = false, resumingSession = false, message = "")
                BakeSessionPhase.BAKING -> s.copy(
                    screen = if (calibrationReady) Screen.BAKE else Screen.CALIBRATION,
                    detailFromBake = false, resumingSession = !calibrationReady, message = "")
                null -> s
            }
        }
    }
    fun closeRecipeDetail() {
        mutable.update { it.copy(screen = if (it.detailFromBake) Screen.BAKE else Screen.RECIPES, detailFromBake = false) }
    }
    fun resumeBaking() {
        mutable.update { s ->
            when {
                s.screen == Screen.RECIPE_DETAIL && s.detailFromBake ->
                    s.copy(screen = Screen.BAKE, detailFromBake = false, message = "")
                s.screen == Screen.UNWIND && s.unwindFromBake -> {
                    val elapsed = if (s.breathingStarted)
                        (SystemClock.elapsedRealtime() - breathingStart).coerceAtLeast(0)
                    else s.breathingElapsedMs
                    s.copy(screen = Screen.BAKE, breathingStarted = false, breathingSessionStarted = false,
                        breathingElapsedMs = elapsed.coerceAtMost(BREATHING_SESSION_DURATION_MS),
                        breathingSummary = false, message = "")
                }
                else -> s
            }
        }
    }
    fun toggleBakeUnwind() {
        when (state.value.screen) {
            Screen.BAKE -> unwind()
            Screen.UNWIND -> resumeBaking()
            else -> Unit
        }
    }
    fun next() {
        mutable.update { s ->
            if (s.screen != Screen.BAKE) s
            else if (s.stepIndex == s.recipe.steps.lastIndex)
                s.copy(screen = Screen.SUMMARY, completed = true, completedSteps = s.completedSteps + s.stepIndex,
                    breathingStarted = false, sessionPhase = null, resumingSession = false, message = "")
            else s.copy(stepIndex = s.stepIndex + 1, completedSteps = s.completedSteps + s.stepIndex, message = "Next step")
        }
    }
    fun previous() { mutable.update { if (it.stepIndex > 0) it.copy(stepIndex = it.stepIndex - 1, message = "") else it } }

    fun toggleCurrentStepTimer() {
        val s = state.value
        if (s.screen != Screen.BAKE || s.step.seconds <= 0) return
        val existing = s.currentStepTimer
        if (existing == null || existing.completed) {
            startTimer(s.currentStepTimerId, s.step.title, s.step.seconds)
        } else toggleTimer(existing.id)
    }
    fun addCustomTimer(label: String, seconds: Int) {
        if (label.isBlank() || seconds <= 0) return
        startTimer(UUID.randomUUID().toString(), label.trim(), seconds)
    }
    private fun startTimer(id: String, label: String, seconds: Int) {
        val now = System.currentTimeMillis()
        val timer = BakeTimer(id, label, state.value.recipe.name, seconds * 1000L,
            seconds * 1000L, now + seconds * 1000L)
        updateTimers { timers -> timers.filterNot { it.id == id } + timer }
        alarmCommands.tryEmit(TimerAlarmCommand.Schedule(id, label, timer.endsAtEpochMs!!))
    }
    fun toggleTimer(id: String) {
        val now = System.currentTimeMillis()
        val timer = state.value.timers.firstOrNull { it.id == id } ?: return
        if (timer.completed) return
        if (timer.endsAtEpochMs != null) {
            val remaining = (timer.endsAtEpochMs - now).coerceAtLeast(0)
            updateTimers { list -> list.map { if (it.id == id) it.copy(pausedRemainingMs = remaining, endsAtEpochMs = null) else it } }
            alarmCommands.tryEmit(TimerAlarmCommand.Cancel(id))
        } else {
            if (timer.pausedRemainingMs <= 0) return
            val end = now + timer.pausedRemainingMs
            updateTimers { list -> list.map { if (it.id == id) it.copy(endsAtEpochMs = end) else it } }
            alarmCommands.tryEmit(TimerAlarmCommand.Schedule(id, timer.label, end))
        }
    }
    fun removeTimer(id: String) {
        updateTimers { list -> list.filterNot { it.id == id } }
        alarmCommands.tryEmit(TimerAlarmCommand.Cancel(id))
    }
    private fun updateTimers(transform: (List<BakeTimer>) -> List<BakeTimer>) {
        mutable.update { s ->
            val next = transform(s.timers)
            s.copy(timers = next, nowEpochMs = System.currentTimeMillis())
        }
    }
    fun clearMessage(message: String) {
        mutable.update { if (it.message == message) it.copy(message = "") else it }
    }

    fun unwind() {
        mutable.update { it.copy(screen = Screen.UNWIND, breakTaken = true, unwindFromBake = true,
            breathingStarted = false, breathingSessionStarted = false, breathingElapsedMs = 0,
            breathingHadSignal = false, breathingSummary = false, message = "") }
    }
    fun beginBreathing() {
        val current = state.value
        if (current.screen != Screen.UNWIND || current.breathingElapsedMs >= BREATHING_SESSION_DURATION_MS) return
        breathingStart = SystemClock.elapsedRealtime() - current.breathingElapsedMs
        mutable.update { it.copy(breathingStarted = true, breathingSessionStarted = true) }
    }
    fun pauseBreathing() {
        val now = SystemClock.elapsedRealtime()
        val elapsed = (now - breathingStart).coerceAtLeast(0)
        if (state.value.breathingStarted && elapsed >= BREATHING_SESSION_DURATION_MS) {
            finishBreak()
        } else mutable.update { if (it.breathingStarted) it.copy(breathingStarted = false,
            breathingElapsedMs = elapsed.coerceAtMost(BREATHING_SESSION_DURATION_MS)) else it }
    }
    fun noteBreathingSignal() {
        mutable.update { if (it.screen == Screen.UNWIND && it.breathingStarted)
            it.copy(breathingHadSignal = true) else it }
    }
    fun standaloneUnwind() {
        mutable.update { it.copy(screen = Screen.UNWIND, unwindFromBake = false,
            breathingStarted = false, breathingSessionStarted = false, breathingElapsedMs = 0,
            breathingHadSignal = false, breathingSummary = false) }
    }
    fun finishBreak() {
        val elapsed = if (state.value.breathingStarted) (SystemClock.elapsedRealtime() - breathingStart).coerceAtLeast(0)
            else state.value.breathingElapsedMs
        mutable.update { it.copy(screen = if (it.breathingSessionStarted) Screen.SUMMARY
                else if (it.unwindFromBake) Screen.BAKE else Screen.HOME,
            breathingStarted = false, breathingElapsedMs = elapsed.coerceAtMost(BREATHING_SESSION_DURATION_MS),
            breathingSummary = it.breathingSessionStarted,
            breathingSessions = it.breathingSessions + if (it.breathingSessionStarted) 1 else 0, message = "") }
    }
    fun closeBreathingSummary() {
        mutable.update { if (it.unwindFromBake) it.copy(screen = Screen.BAKE, breathingSummary = false)
            else it.copy(screen = Screen.HOME, breathingSummary = false) }
    }
    fun back() {
        when (state.value.screen) {
            Screen.HOME -> Unit
            Screen.RECIPES -> home()
            Screen.RECIPE_DETAIL -> closeRecipeDetail()
            Screen.CALIBRATION -> cancelCalibration()
            Screen.BAKE -> home()
            Screen.TIMERS -> mutable.update { it.copy(screen = if (it.timersFromBake) Screen.BAKE else Screen.HOME) }
            Screen.HELP -> home()
            Screen.UNWIND -> finishBreak()
            Screen.SUMMARY -> if (state.value.breathingSummary) closeBreathingSummary() else home()
        }
    }
}
