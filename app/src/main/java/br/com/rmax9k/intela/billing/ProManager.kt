package br.com.rmax9k.intela.billing

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

object ProManager {
    var isPro by mutableStateOf(false)
        private set

    fun unlockProForTesting() {
        isPro = true
    }
}
