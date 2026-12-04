package com.evolo.app.ui.reward

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.evolo.app.data.db.RedemptionHistoryEntry
import com.evolo.app.data.db.RewardEntity
import com.evolo.app.data.repo.InsufficientPointsException
import com.evolo.app.data.repo.PointsRepository
import com.evolo.app.data.repo.RewardInput
import com.evolo.app.data.repo.RewardRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class RewardUiState(
    val balance: Int = 0,
    val rewards: List<RewardEntity> = emptyList(),
    val history: List<RedemptionHistoryEntry> = emptyList(),
)

@HiltViewModel
class RewardViewModel @Inject constructor(
    private val rewardRepository: RewardRepository,
    pointsRepository: PointsRepository,
) : ViewModel() {
    private val _message = MutableStateFlow<Int?>(null)
    val message: StateFlow<Int?> = _message

    val state: StateFlow<RewardUiState> = combine(
        pointsRepository.balance,
        rewardRepository.observeActive(),
        rewardRepository.observeHistory(),
    ) { balance, rewards, history -> RewardUiState(balance, rewards, history) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), RewardUiState())

    fun save(id: Long?, name: String, cost: Int?, note: String) {
        viewModelScope.launch {
            _message.value = null
            if (cost == null || name.isBlank()) {
                _message.value = com.evolo.app.R.string.reward_fields_required
                return@launch
            }
            runCatching { rewardRepository.save(RewardInput(id, name, cost, note)) }
                .onFailure { _message.value = com.evolo.app.R.string.action_failed }
        }
    }

    fun deactivate(rewardId: Long) {
        viewModelScope.launch {
            runCatching { rewardRepository.deactivate(rewardId) }
                .onFailure { _message.value = com.evolo.app.R.string.action_failed }
        }
    }

    fun redeem(rewardId: Long) {
        viewModelScope.launch {
            _message.value = null
            runCatching { rewardRepository.redeem(rewardId) }
                .onFailure { error ->
                    _message.value = if (error is InsufficientPointsException) {
                        com.evolo.app.R.string.points_insufficient
                    } else {
                        com.evolo.app.R.string.action_failed
                    }
                }
        }
    }

    fun clearMessage() {
        _message.value = null
    }
}
