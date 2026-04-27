package com.example.roaddamageapp.ui.main

import androidx.lifecycle.ViewModel
import com.example.roaddamageapp.util.ConnectivityObserver
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject

@HiltViewModel
class MainShellViewModel @Inject constructor(obs: ConnectivityObserver) : ViewModel() {
    val isOnline = obs.isOnline
}
