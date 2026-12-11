package com.example.ui

import android.app.Application
import android.util.Log
import android.view.TextureView
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.R
import com.example.ai.VisualAssistantAiClient
import com.example.camera.Camera2Controller
import com.example.camera.CameraDeviceItem
import com.example.speech.SpanishAudioController
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

private const val TAG = "VistaViewModel"
private const val CONTINUOUS_INTERVAL_MS = 4_000L

private const val PROMPT_ON_DEMAND =
    "Describe brevemente qué hay frente a mí y si hay obstáculos."
private const val PROMPT_CONTINUOUS =
    "Describe obstáculos, orientación o textos relevantes delante de mí."

enum class AssistantStatus {
    IDLE,
    ANALYZING,
    LISTENING,
    CONTINUOUS,
    ERROR
}

data class VistaUiState(
    val cameras: List<CameraDeviceItem> = emptyList(),
    val selectedCameraId: String? = null,
    val isPreviewActive: Boolean = false,
    val hasCameraPermission: Boolean = false,
    val hasAudioPermission: Boolean = false,
    val isContinuousMode: Boolean = false,
    val isPocketMode: Boolean = false,
    val isListening: Boolean = false,
    val isAnalyzing: Boolean = false,
    val speechRate: Float = 1.15f,
    val status: AssistantStatus = AssistantStatus.IDLE,
    val displayLog: String = "",
    val lastQuestion: String? = null,
    val errorMessage: String? = null
) {
    val hasExternalCamera: Boolean
        get() = cameras.any { it.isExternal }

    val selectedCamera: CameraDeviceItem?
        get() = cameras.firstOrNull { it.id == selectedCameraId } ?: cameras.firstOrNull()
}

class VistaViewModel(application: Application) : AndroidViewModel(application) {

    private val appContext = application.applicationContext
    private val aiClient = VisualAssistantAiClient()
    private val audioController = SpanishAudioController(appContext)
    private val cameraController = Camera2Controller(appContext) { errorMsg ->
        _uiState.update { state ->
            state.copy(
                status = AssistantStatus.ERROR,
                displayLog = errorMsg,
                errorMessage = errorMsg
            )
        }
    }

    private val _uiState = MutableStateFlow(
        VistaUiState(
            displayLog = appContext.getString(R.string.log_initial)
        )
    )
    val uiState: StateFlow<VistaUiState> = _uiState.asStateFlow()

    private var continuousJob: Job? = null
    private var singleAnalysisJob: Job? = null

    init {
        viewModelScope.launch {
            combine(
                cameraController.cameras,
                cameraController.selectedCameraId,
                cameraController.isPreviewActive
            ) { cameras, selectedId, previewActive ->
                Triple(cameras, selectedId, previewActive)
            }.collect { (cameras, selectedId, previewActive) ->
                _uiState.update {
                    it.copy(
                        cameras = cameras,
                        selectedCameraId = selectedId,
                        isPreviewActive = previewActive
                    )
                }
            }
        }
    }

    fun onPermissionsUpdated(cameraGranted: Boolean, audioGranted: Boolean) {
        val prevCamera = _uiState.value.hasCameraPermission
        _uiState.update {
            it.copy(
                hasCameraPermission = cameraGranted,
                hasAudioPermission = audioGranted
            )
        }
        if (cameraGranted != prevCamera) {
            cameraController.updatePermission(cameraGranted)
        }
    }

    fun startCameraPipeline() {
        cameraController.start(_uiState.value.hasCameraPermission)
    }

    fun stopCameraPipeline() {
        cameraController.stop()
    }

    fun attachTextureView(textureView: TextureView) {
        cameraController.attachTextureView(textureView)
    }

    fun refreshCameras() {
        cameraController.refreshCameras(autoPreferExternal = true)
    }

    fun selectCamera(cameraId: String) {
        cameraController.selectCamera(cameraId)
    }

    fun describeNow() {
        if (_uiState.value.isAnalyzing) return
        audioController.speak(appContext.getString(R.string.tts_analyzing))
        singleAnalysisJob?.cancel()
        singleAnalysisJob = viewModelScope.launch {
            analyzeSingleFrame(
                prompt = PROMPT_ON_DEMAND,
                isContinuousCycle = false
            )
        }
    }

    fun startVoiceQuestion() {
        if (_uiState.value.isListening) {
            audioController.stopListening()
            _uiState.update {
                it.copy(
                    isListening = false,
                    status = if (it.isContinuousMode) AssistantStatus.CONTINUOUS else AssistantStatus.IDLE
                )
            }
            return
        }

        if (!audioController.isSpeechRecognitionAvailable()) {
            val msg = appContext.getString(R.string.tts_speech_unavailable)
            audioController.speak(msg)
            _uiState.update {
                it.copy(
                    status = AssistantStatus.ERROR,
                    displayLog = msg,
                    errorMessage = msg
                )
            }
            return
        }

        _uiState.update {
            it.copy(
                isListening = true,
                status = AssistantStatus.LISTENING,
                displayLog = appContext.getString(R.string.log_listening),
                errorMessage = null
            )
        }

        audioController.startListening(
            onListeningStarted = {
                _uiState.update {
                    it.copy(
                        isListening = true,
                        status = AssistantStatus.LISTENING,
                        displayLog = appContext.getString(R.string.log_listening)
                    )
                }
            },
            onPartialResult = { partial ->
                _uiState.update {
                    it.copy(
                        displayLog = appContext.getString(R.string.log_question_prefix, partial)
                    )
                }
            },
            onFinalResult = { question ->
                _uiState.update {
                    it.copy(
                        isListening = false,
                        lastQuestion = question,
                        displayLog = appContext.getString(R.string.log_question_prefix, question)
                    )
                }
                singleAnalysisJob?.cancel()
                singleAnalysisJob = viewModelScope.launch {
                    analyzeSingleFrame(prompt = question, isContinuousCycle = false)
                }
            },
            onError = {
                val retryMsg = appContext.getString(R.string.tts_speech_retry)
                audioController.speak(retryMsg)
                _uiState.update {
                    it.copy(
                        isListening = false,
                        status = if (it.isContinuousMode) AssistantStatus.CONTINUOUS else AssistantStatus.IDLE,
                        displayLog = retryMsg
                    )
                }
            }
        )
    }

    fun toggleContinuousMode() {
        if (_uiState.value.isContinuousMode) {
            continuousJob?.cancel()
            continuousJob = null
            _uiState.update {
                it.copy(
                    isContinuousMode = false,
                    isAnalyzing = false,
                    status = AssistantStatus.IDLE
                )
            }
            val msg = appContext.getString(R.string.tts_continuous_off)
            audioController.speak(msg)
            _uiState.update { it.copy(displayLog = msg) }
        } else {
            _uiState.update {
                it.copy(
                    isContinuousMode = true,
                    status = AssistantStatus.CONTINUOUS,
                    errorMessage = null
                )
            }
            val msg = appContext.getString(R.string.tts_continuous_on)
            audioController.speak(msg)
            _uiState.update { it.copy(displayLog = msg) }

            continuousJob?.cancel()
            continuousJob = viewModelScope.launch {
                // Brief pause so initial announcement doesn't overlap immediate scan speech
                delay(700L)
                while (isActive && _uiState.value.isContinuousMode) {
                    if (!_uiState.value.isListening && !_uiState.value.isAnalyzing) {
                        analyzeSingleFrame(
                            prompt = PROMPT_CONTINUOUS,
                            isContinuousCycle = true
                        )
                    }
                    delay(CONTINUOUS_INTERVAL_MS)
                }
            }
        }
    }

    fun enablePocketMode() {
        _uiState.update { it.copy(isPocketMode = true) }
        audioController.speak(appContext.getString(R.string.tts_pocket_on))
    }

    fun disablePocketMode() {
        _uiState.update { it.copy(isPocketMode = false) }
        audioController.speak(appContext.getString(R.string.tts_pocket_off))
    }

    fun cycleSpeechRate() {
        val nextRate = when (_uiState.value.speechRate) {
            1.0f -> 1.15f
            1.15f -> 1.35f
            else -> 1.0f
        }
        audioController.setSpeechRate(nextRate)
        _uiState.update { it.copy(speechRate = nextRate) }
        val formatted = if (nextRate == 1.0f) "1.0" else nextRate.toString()
        audioController.speak("Velocidad $formatted")
    }

    fun notifyAudioPermissionDenied() {
        val msg = appContext.getString(R.string.permission_audio_denied)
        audioController.speak(msg)
        _uiState.update {
            it.copy(
                status = AssistantStatus.ERROR,
                displayLog = msg,
                errorMessage = msg
            )
        }
    }

    private suspend fun analyzeSingleFrame(prompt: String, isContinuousCycle: Boolean) {
        _uiState.update {
            it.copy(
                isAnalyzing = true,
                status = if (isContinuousCycle) AssistantStatus.CONTINUOUS else AssistantStatus.ANALYZING,
                displayLog = if (isContinuousCycle) it.displayLog else appContext.getString(R.string.log_analyzing),
                errorMessage = null
            )
        }

        try {
            val bitmap = cameraController.captureFrameBitmap()
            if (bitmap == null) {
                val noFrame = appContext.getString(R.string.log_no_frame)
                _uiState.update {
                    it.copy(
                        isAnalyzing = false,
                        status = if (it.isContinuousMode) AssistantStatus.CONTINUOUS else AssistantStatus.IDLE,
                        displayLog = noFrame
                    )
                }
                return
            }

            val reply = try {
                aiClient.analyzeFrame(bitmap, prompt)
            } finally {
                if (!bitmap.isRecycled) {
                    bitmap.recycle()
                }
            }

            if (reply.isBlank()) {
                val emptyErr = appContext.getString(R.string.error_ai_empty)
                _uiState.update {
                    it.copy(
                        isAnalyzing = false,
                        status = AssistantStatus.ERROR,
                        displayLog = emptyErr,
                        errorMessage = emptyErr
                    )
                }
                return
            }

            val isClearInContinuous = isContinuousCycle &&
                _uiState.value.isContinuousMode &&
                reply.lowercase().contains("despejado")

            if (isClearInContinuous) {
                val quietLog = appContext.getString(R.string.status_clear_quiet)
                _uiState.update {
                    it.copy(
                        isAnalyzing = false,
                        status = AssistantStatus.CONTINUOUS,
                        displayLog = quietLog,
                        errorMessage = null
                    )
                }
            } else {
                audioController.speak(reply)
                _uiState.update {
                    it.copy(
                        isAnalyzing = false,
                        status = if (it.isContinuousMode) AssistantStatus.CONTINUOUS else AssistantStatus.IDLE,
                        displayLog = reply,
                        errorMessage = null
                    )
                }
            }
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "AI vision analysis timed out", e)
            val msg = appContext.getString(R.string.error_ai_timeout)
            if (!isContinuousCycle) {
                audioController.speak(msg)
            }
            _uiState.update {
                it.copy(
                    isAnalyzing = false,
                    status = AssistantStatus.ERROR,
                    displayLog = msg,
                    errorMessage = msg
                )
            }
        } catch (e: CancellationException) {
            _uiState.update {
                it.copy(
                    isAnalyzing = false,
                    status = if (it.isContinuousMode) AssistantStatus.CONTINUOUS else AssistantStatus.IDLE
                )
            }
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "AI vision analysis failed", e)
            val msg = appContext.getString(
                R.string.error_ai_generic,
                e.localizedMessage ?: "error de red"
            )
            if (!isContinuousCycle) {
                audioController.speak(msg)
            }
            _uiState.update {
                it.copy(
                    isAnalyzing = false,
                    status = AssistantStatus.ERROR,
                    displayLog = msg,
                    errorMessage = msg
                )
            }
        }
    }

    override fun onCleared() {
        super.onCleared()
        continuousJob?.cancel()
        singleAnalysisJob?.cancel()
        cameraController.stop()
        audioController.release()
    }
}
