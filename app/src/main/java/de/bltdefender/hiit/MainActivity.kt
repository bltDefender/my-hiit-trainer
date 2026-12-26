package de.bltdefender.hiit

import android.app.Application
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope

class TrainerViewModel(application: Application) : AndroidViewModel(application) {
    val core = TrainerCore(
        catalog = Catalog.load(application),
        store = Store(application),
        audio = Cues(application),
        scope = viewModelScope,
    )

    override fun onCleared() {
        core.shutdown()
        super.onCleared()
    }
}

class MainActivity : ComponentActivity() {
    private val vm: TrainerViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            HiitTheme {
                HiitApp(vm.core)
            }
        }
    }
}
