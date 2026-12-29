package com.aaron.foodlog

import android.app.Application
import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.room.Room
import com.aaron.foodlog.data.AppDatabase
import com.aaron.foodlog.data.DataTransfer
import com.aaron.foodlog.data.MIGRATION_1_2
import com.aaron.foodlog.data.Prefs
import com.aaron.foodlog.data.Repository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.time.LocalDate

class FoodLogApp : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }
}

/** Simple manual dependency container. */
class AppContainer(context: Context) {
    val db: AppDatabase = Room.databaseBuilder(context, AppDatabase::class.java, "foodlog.db")
        .addMigrations(MIGRATION_1_2)
        .build()
    val prefs = Prefs(context)
    val repo = Repository(db, prefs)
    val data = DataTransfer(context, repo)

    private val _today = MutableStateFlow(LocalDate.now())
    val today: StateFlow<LocalDate> = _today.asStateFlow()

    /** The day being viewed/edited on the Today screen. Shared so History can jump to a day. */
    val selectedDate = MutableStateFlow(LocalDate.now())

    /** Called on resume: if the calendar day rolled over, move "today" forward. */
    fun refreshToday() {
        val now = LocalDate.now()
        val prev = _today.value
        if (now != prev) {
            if (selectedDate.value == prev) selectedDate.value = now
            _today.value = now
        }
    }
}

@Composable
inline fun <reified VM : ViewModel> appViewModel(crossinline create: (AppContainer) -> VM): VM {
    val app = LocalContext.current.applicationContext as FoodLogApp
    return viewModel(factory = viewModelFactory { initializer { create(app.container) } })
}
