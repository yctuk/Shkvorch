package com.shkvorch.app.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.RestaurantMenu
import androidx.compose.material3.Icon
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shkvorch.app.data.AppTab
import com.shkvorch.app.data.AppViewModel
import com.shkvorch.app.data.Recipe
import kotlinx.coroutines.launch

@Composable
fun ShkvorchApp(vm: AppViewModel) {
    val state = vm.uiState
    var selectedRecipeId by rememberSaveable { mutableStateOf<String?>(null) }
    var showAbout by rememberSaveable { mutableStateOf(false) }
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    val showMessage: (String) -> Unit = remember(snackbarHostState, scope) {
        { message ->
            scope.launch {
                snackbarHostState.currentSnackbarData?.dismiss()
                snackbarHostState.showSnackbar(message)
            }
        }
    }

    BackHandler(enabled = selectedRecipeId != null) {
        selectedRecipeId = null
    }
    BackHandler(enabled = selectedRecipeId == null && !showAbout && state.tab != AppTab.TODAY) {
        vm.selectTab(AppTab.TODAY)
    }
    LaunchedEffect(selectedRecipeId, state.recipes) {
        if (selectedRecipeId != null && state.recipes.none { it.id == selectedRecipeId }) {
            selectedRecipeId = null
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Paper)
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .statusBarsPadding()
            ) {
                when (state.tab) {
                    AppTab.TODAY -> TodayScreen(
                        vm = vm,
                        onOpenRecipe = { selectedRecipeId = it.id },
                        onMessage = showMessage
                    )

                    AppTab.RECIPES -> CatalogScreen(
                        vm = vm,
                        onOpenRecipe = { selectedRecipeId = it.id },
                        onMessage = showMessage
                    )

                    AppTab.FAVORITES -> FavoritesScreen(
                        vm = vm,
                        onOpenRecipe = { selectedRecipeId = it.id },
                        onMessage = showMessage
                    )

                    AppTab.PROFILE -> ProfileScreen(
                        vm = vm,
                        onOpenAbout = { showAbout = true },
                        onMessage = showMessage
                    )
                }
            }
            BottomBar(
                current = state.tab,
                onSelect = vm::selectTab,
                modifier = Modifier.navigationBarsPadding()
            )
        }

        selectedRecipeId?.let { id ->
            val recipe: Recipe? = state.recipes.firstOrNull { it.id == id }
            if (recipe != null) {
                RecipeDetailScreen(
                    recipe = recipe,
                    isFavorite = recipe.id in state.favorites,
                    showKcal = state.showKcal,
                    onBack = { selectedRecipeId = null },
                    onFavorite = {
                        val added = vm.toggleFavorite(recipe.id)
                        showMessage(if (added) "Добавлено в избранное" else "Убрано из избранного")
                    }
                )
            }
        }

        if (showAbout) {
            AboutSheet(
                recipeCount = state.recipes.size,
                usingSeedFallback = state.usingSeedFallback,
                onDismiss = { showAbout = false }
            )
        }

        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(start = 20.dp, end = 20.dp, bottom = 83.dp)
        ) { data ->
            Snackbar(
                snackbarData = data,
                containerColor = Ink,
                contentColor = Paper,
                actionColor = Gold,
                shape = RoundedCornerShape(18.dp)
            )
        }
    }
}

@Composable
private fun BottomBar(
    current: AppTab,
    onSelect: (AppTab) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(Paper)
    ) {
        AppDivider(color = Line)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(66.dp)
                .padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            AppTab.entries.forEach { tab ->
                val active = tab == current
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clickable(role = Role.Tab) { onSelect(tab) },
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Box(
                            modifier = Modifier
                                .width(22.dp)
                                .height(2.dp)
                                .clip(CircleShape)
                                .background(if (active) Tomato else Color.Transparent)
                        )
                        Spacer(Modifier.height(5.dp))
                        Icon(
                            imageVector = iconForTab(tab, active),
                            contentDescription = null,
                            tint = if (active) Ink else Muted,
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = tab.label,
                            color = if (active) Ink else Muted,
                            fontFamily = AppSans,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 9.5.sp,
                            lineHeight = 12.sp
                        )
                    }
                }
            }
        }
    }
}

private fun iconForTab(tab: AppTab, active: Boolean): ImageVector = when (tab) {
    AppTab.TODAY -> Icons.Rounded.Home
    AppTab.RECIPES -> Icons.Rounded.RestaurantMenu
    AppTab.FAVORITES -> if (active) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder
    AppTab.PROFILE -> Icons.Rounded.Person
}
