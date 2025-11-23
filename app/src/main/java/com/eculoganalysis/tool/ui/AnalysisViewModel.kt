package com.eculoganalysis.tool.ui

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.eculoganalysis.tool.R
import com.eculoganalysis.tool.analysis.AfrAnalyzer
import com.eculoganalysis.tool.analysis.BoostControlAnalyzer
import com.eculoganalysis.tool.analysis.FuelTrimAnalyzer
import com.eculoganalysis.tool.analysis.KnockDetector
import com.eculoganalysis.tool.data.DataProcessor
import com.eculoganalysis.tool.model.AnalysisBundle
import com.eculoganalysis.tool.model.ProcessingState
import com.eculoganalysis.tool.model.SelectedFileInfo
import com.eculoganalysis.tool.model.SmoothingConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class AnalysisViewModel(application: Application) : AndroidViewModel(application) {

    private val _processingState = MutableStateFlow<ProcessingState>(ProcessingState.Idle)
    val processingState: StateFlow<ProcessingState> = _processingState.asStateFlow()

    private val _analysisBundle = MutableStateFlow<AnalysisBundle?>(null)
    val analysisBundle: StateFlow<AnalysisBundle?> = _analysisBundle.asStateFlow()

    private val _smoothingConfig = MutableStateFlow(SmoothingConfig())
    val smoothingConfig: StateFlow<SmoothingConfig> = _smoothingConfig.asStateFlow()

    private val _selectedFileInfo = MutableStateFlow<SelectedFileInfo?>(null)
    val selectedFileInfo: StateFlow<SelectedFileInfo?> = _selectedFileInfo.asStateFlow()

    private val knockDetector = KnockDetector()
    private val boostAnalyzer = BoostControlAnalyzer()
    private val afrAnalyzer = AfrAnalyzer()
    private val stftAnalyzer = FuelTrimAnalyzer(
        columnCandidates = listOf("Fuel Trim - Short Term (%)", "Short Term Fuel Trim", "STFT"),
        abnormalThreshold = 10.0,
        minimumDuration = 0.25
    )
    private val ltftAnalyzer = FuelTrimAnalyzer(
        columnCandidates = listOf("Fuel Trim - Long Term (%)", "Long Term Fuel Trim", "LTFT"),
        abnormalThreshold = 5.0
    )

    fun loadLog(uri: Uri) {
        viewModelScope.launch {
            val app = getApplication<Application>()
            val resolver = app.contentResolver
            val processor = DataProcessor(resolver)
            _analysisBundle.value = null
            _processingState.value = ProcessingState.Parsing(0, app.getString(R.string.label_progress_starting))
            try {
                val processedLog = processor.parseCsv(uri) { percent, message ->
                    _processingState.value = ProcessingState.Parsing(percent, message)
                }
                _processingState.value = ProcessingState.Analyzing(app.getString(R.string.label_progress_knock))
                val results = withContext(Dispatchers.Default) {
                    val knock = knockDetector.analyze(processedLog)
                    _processingState.value = ProcessingState.Analyzing(app.getString(R.string.label_progress_boost))
                    val boost = boostAnalyzer.analyze(processedLog)
                    _processingState.value = ProcessingState.Analyzing(app.getString(R.string.label_progress_afr))
                    val afr = afrAnalyzer.analyze(processedLog)
                    _processingState.value = ProcessingState.Analyzing(app.getString(R.string.label_progress_stft))
                    val stft = stftAnalyzer.analyze(processedLog)
                    _processingState.value = ProcessingState.Analyzing(app.getString(R.string.label_progress_ltft))
                    val ltft = ltftAnalyzer.analyze(processedLog)
                    _processingState.value = ProcessingState.Analyzing(app.getString(R.string.label_progress_rendering))
                    AnalysisBundle(
                        processedLog = processedLog,
                        knock = knock,
                        boost = boost,
                        afr = afr,
                        shortTermFuelTrim = stft,
                        longTermFuelTrim = ltft
                    )
                }
                _analysisBundle.value = results
                _processingState.value = ProcessingState.Complete
            } catch (error: Throwable) {
                _processingState.value = ProcessingState.Error(error)
            }
        }
    }

    fun setSmoothingEnabled(enabled: Boolean) {
        _smoothingConfig.value = _smoothingConfig.value.copy(enabled = enabled)
    }

    fun toggleSmoothing() {
        setSmoothingEnabled(!_smoothingConfig.value.enabled)
    }

    fun updateSelectedFileInfo(info: SelectedFileInfo?) {
        _selectedFileInfo.value = info
    }
}

