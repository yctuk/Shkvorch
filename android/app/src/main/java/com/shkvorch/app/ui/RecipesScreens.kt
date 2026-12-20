package com.shkvorch.app.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.RestaurantMenu
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shkvorch.app.data.AppTab
import com.shkvorch.app.data.AppViewModel
import com.shkvorch.app.data.MealCategory
import com.shkvorch.app.data.Recipe
import com.shkvorch.app.data.RecipesData
import com.shkvorch.app.domain.RecipeRules

@Composable
fun CatalogScreen(
    vm: AppViewModel,
    onOpenRecipe: (Recipe) -> Unit,
    onMessage: (String) -> Unit
) {
    val state = vm.uiState
    val recipes = vm.visibleRecipes()
    val scrollState = rememberScrollState()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(scrollState)
            .padding(horizontal = 20.dp)
    ) {
        TopBar(onProfileClick = { vm.selectTab(AppTab.PROFILE) })
        Spacer(Modifier.height(5.dp))
        ScreenHeading(
            eyebrow = "Каталог рецептов",
            title = "Что приготовим?",
            subtitle = "${RecipeRules.plural(RecipesData.recipes.size, "рецепт", "рецепта", "рецептов")} на каждый день. Ищите по названию или продуктам."
        )
        Spacer(Modifier.height(16.dp))

        SearchField(
            query = state.searchQuery,
            onValueChange = vm::setSearchQuery
        )
        Spacer(Modifier.height(11.dp))

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(7.dp)
        ) {
            AppChip(
                label = "Все",
                selected = state.categoryFilter == null,
                onClick = { vm.setCategoryFilter(null) }
            )
            MealCategory.entries.forEach { category ->
                AppChip(
                    label = category.filterLabel,
                    selected = state.categoryFilter == category,
                    onClick = { vm.setCategoryFilter(category) }
                )
            }
        }
        Spacer(Modifier.height(8.dp))
        AppChip(
            label = "До 20 минут",
            selected = state.quickOnly,
            onClick = { vm.setQuickOnly(!state.quickOnly) },
            icon = Icons.Rounded.Schedule,
            activeColor = Olive
        )
        Spacer(Modifier.height(14.dp))

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 1.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = RecipeRules.plural(recipes.size, "рецепт", "рецепта", "рецептов"),
                color = InkSoft,
                fontFamily = AppSans,
                fontWeight = FontWeight.SemiBold,
                fontSize = 10.5.sp,
                lineHeight = 14.sp
            )
            Text(
                text = "Завтраки · обеды · ужины",
                color = Muted,
                fontFamily = AppSans,
                fontSize = 10.5.sp,
                lineHeight = 14.sp
            )
        }
        Spacer(Modifier.height(10.dp))

        if (recipes.isEmpty()) {
            EmptyState(
                icon = Icons.Rounded.Search,
                title = "Ничего не нашлось",
                message = "Попробуйте изменить запрос или убрать один из фильтров — в каталоге точно есть что-то вкусное.",
                actionLabel = "Сбросить фильтры",
                onAction = vm::resetFilters
            )
        } else {
            RecipeGrid(
                recipes = recipes,
                favorites = state.favorites,
                showKcal = state.showKcal,
                onOpenRecipe = onOpenRecipe,
                onToggleFavorite = { recipe ->
                    val added = vm.toggleFavorite(recipe.id)
                    onMessage(if (added) "Добавлено в избранное" else "Убрано из избранного")
                }
            )
        }
        Spacer(Modifier.height(28.dp))
    }
}

@Composable
fun FavoritesScreen(
    vm: AppViewModel,
    onOpenRecipe: (Recipe) -> Unit,
    onMessage: (String) -> Unit
) {
    val state = vm.uiState
    val favorites = vm.favoriteRecipes()
    val scrollState = rememberScrollState()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(scrollState)
            .padding(horizontal = 20.dp)
    ) {
        TopBar(onProfileClick = { vm.selectTab(AppTab.PROFILE) })
        Spacer(Modifier.height(5.dp))
        ScreenHeading(
            eyebrow = "Сохранённое",
            title = "Избранное",
            subtitle = if (favorites.isEmpty()) {
                "Рецепты, которые захочется повторить."
            } else {
                "Сохранённые идеи — ${RecipeRules.plural(favorites.size, "рецепт", "рецепта", "рецептов")} под рукой."
            }
        )
        Spacer(Modifier.height(18.dp))

        if (favorites.isEmpty()) {
            EmptyState(
                icon = Icons.Rounded.RestaurantMenu,
                title = "Здесь пока пусто",
                message = "Нажимайте на сердечко в карточке рецепта — он появится здесь и будет всегда под рукой.",
                actionLabel = "Перейти к рецептам",
                onAction = { vm.selectTab(AppTab.RECIPES) },
                olive = true
            )
        } else {
            RecipeGrid(
                recipes = favorites,
                favorites = state.favorites,
                showKcal = state.showKcal,
                onOpenRecipe = onOpenRecipe,
                onToggleFavorite = { recipe ->
                    val added = vm.toggleFavorite(recipe.id)
                    onMessage(if (added) "Добавлено в избранное" else "Убрано из избранного")
                }
            )
        }
        Spacer(Modifier.height(28.dp))
    }
}

@Composable
private fun SearchField(
    query: String,
    onValueChange: (String) -> Unit
) {
    var focused by remember { mutableStateOf(false) }
    val focusManager = LocalFocusManager.current
    val shape = RoundedCornerShape(16.dp)
    val borderColor = if (focused) Tomato.copy(alpha = 0.6f) else Line

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(48.dp)
            .clip(shape)
            .background(CardColor)
            .border(1.dp, borderColor, shape)
            .padding(start = 14.dp, end = 9.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = Icons.Rounded.Search,
            contentDescription = null,
            tint = Muted,
            modifier = Modifier.size(18.dp)
        )
        Spacer(Modifier.width(9.dp))
        Box(modifier = Modifier.weight(1f)) {
            if (query.isEmpty()) {
                Text(
                    text = "Найти блюдо или ингредиент",
                    color = Muted.copy(alpha = 0.82f),
                    fontFamily = AppSans,
                    fontSize = 13.sp,
                    lineHeight = 18.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            BasicTextField(
                value = query,
                onValueChange = onValueChange,
                singleLine = true,
                textStyle = TextStyle(
                    color = Ink,
                    fontFamily = AppSans,
                    fontSize = 13.sp,
                    lineHeight = 18.sp
                ),
                cursorBrush = SolidColor(Tomato),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { focusManager.clearFocus() }),
                modifier = Modifier
                    .fillMaxWidth()
                    .onFocusChanged { focused = it.isFocused }
            )
        }
        if (query.isNotEmpty()) {
            Spacer(Modifier.width(5.dp))
            Box(
                modifier = Modifier
                    .size(28.dp)
                    .clip(CircleShape)
                    .background(PaperDeep)
                    .clickable(role = Role.Button) { onValueChange("") },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = "Очистить поиск",
                    tint = InkSoft,
                    modifier = Modifier.size(13.dp)
                )
            }
        }
    }
}

@Composable
fun RecipeGrid(
    recipes: List<Recipe>,
    favorites: Set<String>,
    showKcal: Boolean,
    onOpenRecipe: (Recipe) -> Unit,
    onToggleFavorite: (Recipe) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        recipes.chunked(2).forEach { rowRecipes ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(11.dp)
            ) {
                rowRecipes.forEach { recipe ->
                    RecipeGridCard(
                        recipe = recipe,
                        isFavorite = recipe.id in favorites,
                        showKcal = showKcal,
                        onOpen = { onOpenRecipe(recipe) },
                        onToggleFavorite = { onToggleFavorite(recipe) },
                        modifier = Modifier.weight(1f)
                    )
                }
                if (rowRecipes.size == 1) {
                    Spacer(Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun RecipeGridCard(
    recipe: Recipe,
    isFavorite: Boolean,
    showKcal: Boolean,
    onOpen: () -> Unit,
    onToggleFavorite: () -> Unit,
    modifier: Modifier = Modifier
) {
    val shape = RoundedCornerShape(22.dp)
    var meta = "${recipe.category.label} · ${recipe.timeMinutes} мин"
    if (showKcal && recipe.kcal != null) meta += " · ${recipe.kcal} ккал"

    Column(
        modifier = modifier
            .shadow(
                elevation = 7.dp,
                shape = shape,
                ambientColor = Color(0x263F2F1F),
                spotColor = Color(0x263F2F1F)
            )
            .clip(shape)
            .background(CardColor)
            .border(1.dp, Line, shape)
            .clickable(role = Role.Button, onClick = onOpen)
            .padding(start = 7.dp, end = 7.dp, top = 7.dp, bottom = 11.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1.27f)
                .clip(RoundedCornerShape(16.dp))
        ) {
            Image(
                painter = painterResource(recipe.imageRes),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
            FavoriteIconButton(
                isFavorite = isFavorite,
                onClick = onToggleFavorite,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(6.dp),
                size = 30.dp,
                iconSize = 14.dp
            )
        }
        Spacer(Modifier.height(9.dp))
        Text(
            text = recipe.title,
            color = Ink,
            fontFamily = AppSerif,
            fontWeight = FontWeight.SemiBold,
            fontSize = 15.sp,
            lineHeight = 18.5.sp,
            letterSpacing = (-0.25).sp,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .heightIn(min = 38.dp)
                .padding(horizontal = 3.dp)
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = meta,
            color = Muted,
            fontFamily = AppSans,
            fontWeight = FontWeight.SemiBold,
            fontSize = 9.5.sp,
            lineHeight = 13.sp,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .heightIn(min = 26.dp)
                .padding(horizontal = 3.dp)
        )
    }
}
