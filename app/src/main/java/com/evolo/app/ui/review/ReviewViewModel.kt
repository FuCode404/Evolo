package com.evolo.app.ui.review

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.evolo.app.R
import com.evolo.app.data.ai.AiChatMessage
import com.evolo.app.data.ai.AiClient
import com.evolo.app.data.ai.AiClientException
import com.evolo.app.data.ai.AiConfig
import com.evolo.app.data.ai.AiFailure
import com.evolo.app.data.ai.SecretStore
import com.evolo.app.data.db.ReviewWithAdjustments
import com.evolo.app.data.repo.WeeklyReviewRepository
import com.evolo.app.data.settings.SettingsStore
import com.evolo.app.domain.review.ReviewPrompt
import com.evolo.app.domain.review.ReviewResponseParser
import com.evolo.app.domain.review.ReviewValidator
import com.evolo.app.domain.review.WeekStats
import com.evolo.app.domain.review.WeeklyStatsPromptFormatter
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.Instant
import java.time.ZoneId
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

data class ReviewUiState(
    val weekStartEpochDay: Long = 0,
    val stats: WeekStats? = null,
    val review: ReviewWithAdjustments? = null,
    val isLoading: Boolean = true,
    val isApplying: Boolean = false,
    val errorMessage: Int? = null,
)

@HiltViewModel
class ReviewViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val settingsStore: SettingsStore,
    private val secretStore: SecretStore,
    private val aiClient: AiClient,
    private val reviewRepository: WeeklyReviewRepository,
) : ViewModel() {
    private val weekStartEpochDay = requireNotNull(savedStateHandle.get<String>("weekStart")).toLong()
    private val _state = MutableStateFlow(ReviewUiState(weekStartEpochDay = weekStartEpochDay))
    val state: StateFlow<ReviewUiState> = _state

    init {
        loadOrGenerate()
    }

    fun retry() {
        if (_state.value.errorMessage != null && _state.value.review == null) loadOrGenerate()
    }

    fun setSelected(adjustmentId: Long, selected: Boolean) {
        viewModelScope.launch { runCatching { reviewRepository.setSelected(adjustmentId, selected) } }
    }

    fun applySelected() {
        val reviewId = _state.value.review?.review?.id ?: return
        if (_state.value.isApplying) return
        _state.value = _state.value.copy(isApplying = true, errorMessage = null)
        viewModelScope.launch {
            val settings = settingsStore.get()
            val today = com.evolo.app.domain.DayClock.todayEpochDay(
                Instant.now(), ZoneId.systemDefault(), settings.dayStartHour,
            )
            runCatching { reviewRepository.applySelected(reviewId, today) }
                .onFailure { _state.value = _state.value.copy(isApplying = false, errorMessage = R.string.review_apply_error) }
                .onSuccess { _state.value = _state.value.copy(isApplying = false) }
        }
    }

    private fun loadOrGenerate() {
        viewModelScope.launch {
            _state.value = _state.value.copy(isLoading = true, errorMessage = null)
            try {
                val settings = settingsStore.get()
                val stats = reviewRepository.stats(weekStartEpochDay, settings)
                _state.value = _state.value.copy(stats = stats)
                val existing = reviewRepository.findForWeek(weekStartEpochDay)
                val reviewId = if (existing != null) {
                    existing.id
                } else {
                    val key = secretStore.read() ?: throw AiClientException(AiFailure.CONFIGURATION)
                    val taskValues = reviewRepository.taskReviewValues()
                    val statsJson = WeeklyStatsPromptFormatter.encode(stats)
                    val raw = aiClient.completeJson(
                        AiConfig(settings.aiBaseUrl, settings.aiModel, key),
                        listOf(
                            AiChatMessage("system", ReviewPrompt.SYSTEM),
                            AiChatMessage("user", statsJson),
                        ),
                    ) { response ->
                        ReviewValidator.validate(ReviewResponseParser.parse(response), taskValues)
                    }
                    reviewRepository.createReview(weekStartEpochDay, stats, ReviewResponseParser.parse(raw))
                }
                settingsStore.markReviewViewed(weekStartEpochDay)
                reviewRepository.observe(reviewId).collect { review ->
                    _state.value = _state.value.copy(isLoading = false, review = review)
                }
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                _state.value = _state.value.copy(isLoading = false, errorMessage = errorMessage(error))
            }
        }
    }

    private fun errorMessage(error: Throwable): Int = when ((error as? AiClientException)?.failure) {
        AiFailure.CONFIGURATION -> R.string.ai_config_required
        AiFailure.AUTHENTICATION -> R.string.ai_auth_error
        AiFailure.ENDPOINT -> R.string.ai_endpoint_error
        AiFailure.SERVICE -> R.string.ai_service_error
        AiFailure.NETWORK -> R.string.ai_network_error
        AiFailure.RESPONSE_FORMAT -> R.string.ai_response_error
        null -> R.string.review_load_error
    }

}
