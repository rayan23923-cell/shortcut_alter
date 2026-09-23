package com.shortcutalter.app.ui.nav

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.shortcutalter.app.di.AppContainer
import com.shortcutalter.app.ui.editor.EditorScreen
import com.shortcutalter.app.ui.editor.EditorViewModel
import com.shortcutalter.app.ui.library.LibraryScreen
import com.shortcutalter.app.ui.library.LibraryViewModel
import com.shortcutalter.app.ui.picker.ActionPickerScreen

private object Routes {
    const val LIBRARY = "library"
    const val EDITOR = "editor/{id}"
    const val PICKER = "editor/{id}/picker"
    fun editor(id: String) = "editor/$id"
    fun picker(id: String) = "editor/$id/picker"
}

@Composable
fun ShortcutAlterNavGraph(container: AppContainer, navController: NavHostController = rememberNavController()) {
    val libraryViewModel: LibraryViewModel = viewModel(
        factory = LibraryViewModel.Factory(container.repository, container.runner),
    )

    NavHost(navController, startDestination = Routes.LIBRARY) {
        composable(Routes.LIBRARY) {
            LibraryScreen(
                viewModel = libraryViewModel,
                onCreate = { blank ->
                    // Not yet saved; the editor persists it on first Save.
                    navController.navigate(Routes.editor(blank.id))
                },
                onEdit = { id -> navController.navigate(Routes.editor(id)) },
            )
        }

        composable(Routes.EDITOR) { backStackEntry ->
            val id = backStackEntry.arguments?.getString("id").orEmpty()
            val editorViewModel: EditorViewModel = viewModel(
                factory = EditorViewModel.Factory(container.repository, container.actionRegistry, id, libraryViewModel.createBlank().copy(id = id)),
            )
            EditorScreen(
                viewModel = editorViewModel,
                onOpenPicker = { navController.navigate(Routes.picker(id)) },
                onBack = { navController.popBackStack() },
            )
        }

        composable(Routes.PICKER) { backStackEntry ->
            val id = backStackEntry.arguments?.getString("id").orEmpty()
            // Re-fetch the same EditorViewModel instance via the parent back-stack entry so the pick lands on it.
            val parentEntry = remember(backStackEntry) { navController.getBackStackEntry(Routes.editor(id)) }
            val editorViewModel: EditorViewModel = viewModel(
                parentEntry,
                factory = EditorViewModel.Factory(container.repository, container.actionRegistry, id, libraryViewModel.createBlank().copy(id = id)),
            )
            ActionPickerScreen(
                registry = container.actionRegistry,
                onPick = { action -> editorViewModel.addAction(action.type); navController.popBackStack() },
                onBack = { navController.popBackStack() },
            )
        }
    }
}
