package com.example.vacupet.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import com.example.vacupet.repository.AppRepository
import com.example.vacupet.utils.RecordatorioNotificationScheduler

/**
 * AppViewModel necesita un Repository y el uid del usuario en su constructor,
 * y Android no sabe construirlo solo. Esta fábrica le indica cómo hacerlo.
 */
class AppViewModelFactory(
    private val repository: AppRepository,
    private val userId: String,
    private val notificationScheduler: RecordatorioNotificationScheduler
) : ViewModelProvider.Factory {

    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        require(modelClass.isAssignableFrom(AppViewModel::class.java)) {
            "ViewModel desconocido: ${modelClass.name}"
        }
        return AppViewModel(repository, userId, notificationScheduler) as T
    }
}
