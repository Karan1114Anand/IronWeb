package app.ironweb.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import app.ironweb.AppContainer
import app.ironweb.IronwebApp

/** Factory that builds a ViewModel from the app's [AppContainer]. */
inline fun <reified VM : ViewModel> containerFactory(
    container: AppContainer,
    noinline create: (AppContainer) -> VM,
): ViewModelProvider.Factory = viewModelFactory { initializer<VM> { create(container) } }

/** `val vm = ironwebViewModel { HomeViewModel(it.repository, it.settingsStore.settings) }` */
@Composable
inline fun <reified VM : ViewModel> ironwebViewModel(key: String? = null, noinline create: (AppContainer) -> VM): VM {
    val app = LocalContext.current.applicationContext as IronwebApp
    return viewModel(key = key, factory = containerFactory(app.container, create))
}
