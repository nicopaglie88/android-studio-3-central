package it.evoluzione.evo4.ui.diario

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import it.evoluzione.evo4.data.model.FoodMealRecord
import it.evoluzione.evo4.data.repository.EvoRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.util.UUID

/**
 * ViewModel Diario: carica il diario di oggi da Room, crea pasti con UUID
 * client (backendId provvisorio + externalRequestId = stesso UUID, chiave di
 * dedup per la futura sync) e persiste subito ogni mutazione via
 * EvoRepository.saveMeal/deleteMeal. Il fabbisogno viene dallo snapshot di
 * oggi (total_calories_kcal), mai stimato: se manca, nessun residuo.
 */
class DiarioViewModel(private val repository: EvoRepository) : ViewModel() {

    private val _state = MutableStateFlow<DiarioState?>(null)
    val state: StateFlow<DiarioState?> = _state

    private var selectedMealId: String? = null

    fun load(date: LocalDate = LocalDate.now()) {
        viewModelScope.launch {
            val iso = date.toString()
            val requirement = repository.snapshot(iso).value("total_calories_kcal")
            _state.value = buildDiario(iso, repository.diary(iso), requirement)
        }
    }

    fun addMeal(mealType: String) {
        viewModelScope.launch {
            val iso = LocalDate.now().toString()
            val meal = createMeal(UUID.randomUUID().toString(), iso, mealType) ?: return@launch
            repository.saveMeal(meal)
            selectedMealId = meal.backendId
            load()
        }
    }

    fun selectMeal(mealId: String) { selectedMealId = mealId }

    fun selectedMeal(): FoodMealRecord? =
        _state.value?.meals?.firstOrNull { it.backendId == selectedMealId }
            ?: _state.value?.meals?.lastOrNull()

    fun addItem(foodName: String, quantity: Double?, quantityUnit: String?,
                caloriesKcal: Double?, proteinG: Double?, carbohydrateG: Double?, fatG: Double?) {
        val meal = selectedMeal() ?: return
        viewModelScope.launch {
            val updated = addItem(meal, foodName, quantity, quantityUnit, caloriesKcal, proteinG, carbohydrateG, fatG)
            if (updated != meal) { repository.saveMeal(updated); selectedMealId = updated.backendId }
            load()
        }
    }

    fun removeItem(mealId: String, itemIndex: Int) {
        val meal = _state.value?.meals?.firstOrNull { it.backendId == mealId } ?: return
        viewModelScope.launch {
            val updated = removeItem(meal, itemIndex)
            if (updated != meal) repository.saveMeal(updated)
            load()
        }
    }

    fun removeMeal(mealId: String) {
        viewModelScope.launch {
            repository.deleteMeal(mealId)
            if (selectedMealId == mealId) selectedMealId = null
            load()
        }
    }
}
