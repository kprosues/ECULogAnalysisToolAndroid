package com.eculoganalysis.tool.model

sealed interface ProcessingState {
    data object Idle : ProcessingState
    data class Parsing(val progress: Int, val message: String) : ProcessingState
    data class Analyzing(val message: String) : ProcessingState
    data object Complete : ProcessingState
    data class Error(val throwable: Throwable) : ProcessingState
}

