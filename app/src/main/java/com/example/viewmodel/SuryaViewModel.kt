package com.example.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.SuryaRepository
import com.example.game.GameHudSnapshot
import com.example.model.MissionCatalog
import com.example.model.PowerUpType
import com.example.model.RunHistoryEntry
import com.example.model.UiState
import com.example.model.UserProfile
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class SuryaViewModel(
    private val repository: SuryaRepository
) : ViewModel() {

    private val _toastMessage = MutableStateFlow<String?>(null)
    val toastMessage: StateFlow<String?> = _toastMessage.asStateFlow()

    val profileState: StateFlow<UiState<UserProfile>> = repository.observeProfile()
        .map<UserProfile, UiState<UserProfile>> { UiState.Success(it) }
        .catch { error ->
            if (error is CancellationException) throw error
            Log.w(TAG, "Error observing profile", error)
            emit(UiState.Error(error.localizedMessage ?: "Failed to load runner profile"))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading
        )

    val runHistoryState: StateFlow<UiState<List<RunHistoryEntry>>> = repository.observeRunHistory()
        .map<List<RunHistoryEntry>, UiState<List<RunHistoryEntry>>> { UiState.Success(it) }
        .catch { error ->
            if (error is CancellationException) throw error
            Log.w(TAG, "Error observing run history", error)
            emit(UiState.Error(error.localizedMessage ?: "Failed to load run history"))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading
        )

    val topRunsState: StateFlow<UiState<List<RunHistoryEntry>>> = repository.observeTopRuns()
        .map<List<RunHistoryEntry>, UiState<List<RunHistoryEntry>>> { UiState.Success(it) }
        .catch { error ->
            if (error is CancellationException) throw error
            Log.w(TAG, "Error observing top runs", error)
            emit(UiState.Error(error.localizedMessage ?: "Failed to load temple records"))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading
        )

    init {
        viewModelScope.launch {
            runCatching { repository.ensureProfileExists() }
                .onFailure { error ->
                    if (error is CancellationException) throw error
                    _toastMessage.value = error.localizedMessage ?: "Could not initialize runner profile"
                }
        }
    }

    fun clearToast() {
        _toastMessage.value = null
    }

    fun recordRun(snapshot: GameHudSnapshot) {
        val currentProfile = (profileState.value as? UiState.Success)?.data ?: return
        val completedIds = MissionCatalog.all
            .filter { mission ->
                !currentProfile.completedMissionIds.contains(mission.id) &&
                    mission.checkCompleted(
                        snapshot.distanceMeters,
                        snapshot.coinsCollected,
                        snapshot.score,
                        snapshot.realmShifts,
                        snapshot.jumpsPerformed,
                        snapshot.slidesPerformed
                    )
            }
            .map { it.id }

        viewModelScope.launch {
            runCatching {
                repository.recordRunCompletion(
                    score = snapshot.score,
                    distanceMeters = snapshot.distanceMeters,
                    coinsCollected = snapshot.coinsCollected,
                    runnerId = currentProfile.selectedRunnerId,
                    realmShifts = snapshot.realmShifts,
                    endedReason = snapshot.endedReason,
                    newlyCompletedMissionIds = completedIds,
                    missionBonusCoins = snapshot.missionBonusCoins
                )
            }.onFailure { error ->
                if (error is CancellationException) throw error
                _toastMessage.value = error.localizedMessage ?: "Failed to save run"
            }
        }
    }

    fun selectOrUnlockRunner(runnerId: String) {
        viewModelScope.launch {
            val result = repository.unlockOrEquipRunner(runnerId)
            result.onSuccess {
                _toastMessage.value = "Runner equipped!"
            }.onFailure { error ->
                _toastMessage.value = error.localizedMessage ?: "Unable to unlock runner"
            }
        }
    }

    fun upgradePowerUp(type: PowerUpType) {
        viewModelScope.launch {
            val result = repository.upgradePowerUp(type)
            result.onSuccess {
                _toastMessage.value = "${type.title} upgraded!"
            }.onFailure { error ->
                _toastMessage.value = error.localizedMessage ?: "Upgrade failed"
            }
        }
    }

    fun updateSettings(displayName: String, tiltEnabled: Boolean, soundEnabled: Boolean) {
        viewModelScope.launch {
            val result = repository.updateSettings(displayName, tiltEnabled, soundEnabled)
            result.onSuccess {
                _toastMessage.value = "Settings saved"
            }.onFailure { error ->
                _toastMessage.value = error.localizedMessage ?: "Could not save settings"
            }
        }
    }

    private companion object {
        const val TAG = "SuryaVM"
        const val STOP_TIMEOUT_MILLIS = 5000L
    }
}
