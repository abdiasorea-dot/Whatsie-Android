package app.whatsie.android.web

sealed interface WebState {
    data object Idle : WebState
    data class Loading(val progress: Int = 0) : WebState
    data object Ready : WebState
    data class Error(val message: String, val offline: Boolean) : WebState
}
