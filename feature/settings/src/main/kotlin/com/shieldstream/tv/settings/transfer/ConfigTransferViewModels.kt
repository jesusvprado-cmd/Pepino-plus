package com.shieldstream.tv.settings.transfer

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

sealed interface SendUiState {
    data object Starting : SendUiState
    data class Ready(val session: SendSession) : SendUiState
    data object Expired : SendUiState
    data object Error : SendUiState
}

@HiltViewModel
class SendConfigViewModel @Inject constructor(
    private val transfer: ConfigTransfer,
) : ViewModel() {
    private val _state = MutableStateFlow<SendUiState>(SendUiState.Starting)
    val state: StateFlow<SendUiState> = _state.asStateFlow()
    val sent: StateFlow<Boolean> = transfer.sent
    private var expiry: Job? = null

    init { start() }

    fun start() {
        expiry?.cancel()
        _state.value = SendUiState.Starting
        viewModelScope.launch {
            val session = runCatching { withContext(Dispatchers.IO) { transfer.startSending() } }.getOrElse {
                _state.value = SendUiState.Error
                return@launch
            }
            _state.value = SendUiState.Ready(session)
            expiry = launch {
                delay((session.expiresAt - System.currentTimeMillis()).coerceAtLeast(0))
                transfer.stopSending()
                _state.value = SendUiState.Expired
            }
        }
    }

    override fun onCleared() {
        transfer.stopSending()
        super.onCleared()
    }
}

sealed interface ReceiveUiState {
    data object Idle : ReceiveUiState
    data object Copying : ReceiveUiState
    data class Failed(val reason: ReceiveResult) : ReceiveUiState
    data object Done : ReceiveUiState
}

@HiltViewModel
class ReceiveConfigViewModel @Inject constructor(
    private val transfer: ConfigTransfer,
) : ViewModel() {
    val peers: StateFlow<List<TransferPeer>> =
        transfer.discover().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    private val _state = MutableStateFlow<ReceiveUiState>(ReceiveUiState.Idle)
    val state: StateFlow<ReceiveUiState> = _state.asStateFlow()

    fun copy(peer: TransferPeer?, address: String, code: String) {
        if (_state.value == ReceiveUiState.Copying) return
        _state.value = ReceiveUiState.Copying
        viewModelScope.launch {
            val result = if (peer != null) transfer.receive(peer, code) else transfer.receive(address, code)
            _state.value = if (result == ReceiveResult.DONE) ReceiveUiState.Done else ReceiveUiState.Failed(result)
        }
    }

    fun reset() {
        if (_state.value != ReceiveUiState.Copying && _state.value != ReceiveUiState.Done) _state.value = ReceiveUiState.Idle
    }
}
