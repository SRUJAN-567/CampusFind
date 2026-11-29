package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.model.ThemeMode
import com.example.data.prefs.AppSettings
import com.example.data.prefs.SettingsRepository
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class SettingsViewModel(
    private val settingsRepository: SettingsRepository
) : ViewModel() {

    val settings: StateFlow<AppSettings> = settingsRepository.settingsFlow
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = AppSettings()
        )

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch { settingsRepository.setThemeMode(mode) }
    }

    fun setNearbyLostAlerts(enabled: Boolean) {
        viewModelScope.launch { settingsRepository.setNearbyLostAlerts(enabled) }
    }

    fun setFriendRequestAlerts(enabled: Boolean) {
        viewModelScope.launch { settingsRepository.setFriendRequestAlerts(enabled) }
    }

    fun setChatAlerts(enabled: Boolean) {
        viewModelScope.launch { settingsRepository.setChatAlerts(enabled) }
    }

    fun setShowResolvedInFeed(enabled: Boolean) {
        viewModelScope.launch { settingsRepository.setShowResolvedInFeed(enabled) }
    }

    fun setDiscoverableByUsername(enabled: Boolean) {
        viewModelScope.launch { settingsRepository.setDiscoverableByUsername(enabled) }
    }
}
