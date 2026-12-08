package com.example.taskmanager.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelStore

/**
 * Clears [viewModel] (cancels its viewModelScope) when the Swift screen that owns it goes away.
 * Android does this through its ViewModelStoreOwner; Swift has no such owner.
 */
fun clearViewModel(viewModel: ViewModel) {
    ViewModelStore().apply {
        put("viewModel", viewModel)
        clear()
    }
}
