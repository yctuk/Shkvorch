package com.shkvorch.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.KeyboardArrowRight
import androidx.compose.material3.Icon
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shkvorch.app.data.AppViewModel
import com.shkvorch.app.domain.RecipeRules
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun ProfileScreen(
    vm: AppViewModel,
    onOpenAbout: () -> Unit,
    onMessage: (String) -> Unit
) {
    val state = vm.uiState
    val scrollState = rememberScrollState()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(scrollState)
            .padding(horizontal = 20.dp)
    ) {
        Spacer(Modifier.height(18.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(60.dp)
                    .clip(CircleShape)
                    .background(Olive),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "Ш",
                    color = Color(0xFFFFFDF8),
                    fontFamily = AppSerif,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 27.sp
                )
            }
            Spacer(Modifier.width(14.dp))
            Column {
                Text(
                    text = "Профиль",
                    color = Ink,
                    fontFamily = AppSerif,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 29.sp,
                    lineHeight = 32.sp,
                    letterSpacing = (-0.8).sp
                )
                Spacer(Modifier.height(3.dp))
                Text(
                    text = "Без регистрации · данные на устройстве",
                    color = Muted,
                    fontFamily = AppSans,
                    fontSize = 11.5.sp,
                    lineHeight = 16.sp
                )
            }
        }
        Spacer(Modifier.height(22.dp))

        Panel {
            Column(modifier = Modifier.padding(horizontal = 15.dp)) {
                Text(
                    text = "НАСТРОЙКИ",
                    color = Muted,
                    fontFamily = AppSans,
                    fontWeight = FontWeight.Bold,
                    fontSize = 9.5.sp,
                    letterSpacing = 1.25.sp,
                    modifier = Modifier.padding(top = 13.dp, bottom = 10.dp)
                )
                AppDivider()
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 11.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Показывать калории",
                            color = Ink,
                            fontFamily = AppSans,
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.5.sp,
                            lineHeight = 16.sp
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = "В карточке дня, завтраках и рецептах",
                            color = Muted,
                            fontFamily = AppSans,
                            fontSize = 10.5.sp,
                            lineHeight = 15.sp
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                    Switch(
                        checked = state.showKcal,
                        onCheckedChange = { checked ->
                            vm.setShowKcal(checked)
                            onMessage(if (checked) "Калории снова показаны" else "Калории скрыты")
                        },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = CardColor,
                            checkedTrackColor = Olive,
                            checkedBorderColor = Color.Transparent,
                            uncheckedThumbColor = CardColor,
                            uncheckedTrackColor = TrackOff,
                            uncheckedBorderColor = Color.Transparent
                        )
                    )
                }
            }
        }
        Spacer(Modifier.height(12.dp))

        Panel {
            Column(modifier = Modifier.padding(horizontal = 15.dp)) {
                Text(
                    text = "БАЗА РЕЦЕПТОВ",
                    color = Muted,
                    fontFamily = AppSans,
                    fontWeight = FontWeight.Bold,
                    fontSize = 9.5.sp,
                    letterSpacing = 1.25.sp,
                    modifier = Modifier.padding(top = 13.dp, bottom = 10.dp)
                )
                AppDivider()
                Spacer(Modifier.height(11.dp))
                val dataLabel = if (state.usingSeedFallback) {
                    "Демо-база · ${RecipeRules.plural(state.recipes.size, "рецепт", "рецепта", "рецептов")}"
                } else {
                    "Офлайн-кэш · ${RecipeRules.plural(state.recipes.size, "рецепт", "рецепта", "рецептов")}" +
                        (if (state.dataVersion > 0) " · v${state.dataVersion}" else "")
                }
                Text(
                    text = dataLabel,
                    color = Ink,
                    fontFamily = AppSans,
                    fontWeight = FontWeight.Bold,
                    fontSize = 12.5.sp,
                    lineHeight = 16.sp
                )
                Spacer(Modifier.height(3.dp))
                Text(
                    text = when {
                        state.isSyncing && state.usingSeedFallback ->
                            "Загружаем расширенную базу. До загрузки доступны 12 встроенных рецептов."
                        state.isSyncing -> "Обновляем базу в фоне. Можно продолжать пользоваться приложением."
                        state.usingSeedFallback ->
                            "Нет сети или база ещё не загружена — доступны 12 встроенных демо-рецептов."
                        state.lastSyncAt != null ->
                            "База сохранена на устройстве и доступна без интернета. Обновлено ${formatSyncTime(state.lastSyncAt)}."
                        else ->
                            "База загружена с GitHub и сохранена на устройстве. Работает без интернета."
                    },
                    color = Muted,
                    fontFamily = AppSans,
                    fontSize = 10.5.sp,
                    lineHeight = 15.sp
                )
                state.syncError?.let { error ->
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = error,
                        color = TomatoDark,
                        fontFamily = AppSans,
                        fontSize = 10.5.sp,
                        lineHeight = 15.sp
                    )
                }
                Spacer(Modifier.height(10.dp))
                PrimaryPillButton(
                    text = if (state.isSyncing) "Загружаем базу…" else "Обновить базу",
                    onClick = { vm.refreshRecipes() },
                    modifier = Modifier.fillMaxWidth(),
                    containerColor = Olive
                )
                Spacer(Modifier.height(12.dp))
            }
        }
        Spacer(Modifier.height(12.dp))

        Panel {
            Column(modifier = Modifier.padding(horizontal = 15.dp)) {
                Text(
                    text = "ЧТО УЖЕ В ПРИЛОЖЕНИИ",
                    color = Muted,
                    fontFamily = AppSans,
                    fontWeight = FontWeight.Bold,
                    fontSize = 9.5.sp,
                    letterSpacing = 1.25.sp,
                    modifier = Modifier.padding(top = 13.dp, bottom = 10.dp)
                )
                AppDivider()
                Column(
                    modifier = Modifier.padding(top = 6.dp, bottom = 6.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    ChecklistLine(
                        RecipeRules.plural(state.recipes.size, "рецепт", "рецепта", "рецептов"),
                        " с источниками и иллюстрациями"
                    )
                    ChecklistLine("Блюдо дня", " для обеда или ужина — с заменой в один тап")
                    ChecklistLine("5 быстрых завтраков", " до 20 минут в горизонтальной ленте")
                    ChecklistLine("Поиск, фильтры и избранное", " — всё работает без интернета")
                }
            }
        }
        Spacer(Modifier.height(12.dp))

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(23.dp))
                .background(
                    Brush.linearGradient(
                        colors = listOf(Color(0xFF3F664E), Color(0xFF243B2D))
                    )
                )
                .padding(start = 18.dp, end = 18.dp, top = 18.dp, bottom = 17.dp)
        ) {
            Text(
                text = "ЛОКАЛЬНО И ОФЛАЙН",
                color = Color(0xFFD8C9A8),
                fontFamily = AppSans,
                fontWeight = FontWeight.Bold,
                fontSize = 9.5.sp,
                letterSpacing = 1.35.sp
            )
            Spacer(Modifier.height(7.dp))
            Text(
                text = "Рецепты — под рукой, даже без интернета",
                color = Color(0xFFF9F4E9),
                fontFamily = AppSerif,
                fontWeight = FontWeight.SemiBold,
                fontSize = 21.sp,
                lineHeight = 24.sp,
                letterSpacing = (-0.45).sp
            )
            Spacer(Modifier.height(7.dp))
            Text(
                text = "Недельное меню и список покупок появятся в следующих версиях. Ваши данные остаются на устройстве.",
                color = Color(0xFFF9F4E9).copy(alpha = 0.76f),
                fontFamily = AppSans,
                fontSize = 11.5.sp,
                lineHeight = 18.sp
            )
        }
        Spacer(Modifier.height(12.dp))

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(47.dp)
                .clip(RoundedCornerShape(16.dp))
                .border(1.dp, LineStrong, RoundedCornerShape(16.dp))
                .clickable(role = Role.Button, onClick = onOpenAbout)
                .padding(horizontal = 15.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "О приложении, данных и лицензиях",
                color = Ink,
                fontFamily = AppSans,
                fontWeight = FontWeight.SemiBold,
                fontSize = 11.5.sp
            )
            Spacer(Modifier.weight(1f))
            Icon(
                imageVector = Icons.Rounded.KeyboardArrowRight,
                contentDescription = null,
                tint = Ink,
                modifier = Modifier.size(18.dp)
            )
        }
        Spacer(Modifier.height(15.dp))
        Text(
            text = "ШКВОРЧ · версия 1.4.0",
            color = Muted,
            fontFamily = AppSans,
            fontSize = 9.5.sp,
            letterSpacing = 0.4.sp,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(27.dp))
    }
}

private fun formatSyncTime(timestamp: Long): String =
    SimpleDateFormat("d MMMM, HH:mm", Locale.forLanguageTag("ru-RU")).format(Date(timestamp))

@Composable
private fun Panel(content: @Composable () -> Unit) {
    val shape = RoundedCornerShape(22.dp)
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(CardColor)
            .border(1.dp, Line, shape)
    ) {
        content()
    }
}

@Composable
private fun ChecklistLine(title: String, rest: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 7.dp),
        verticalAlignment = Alignment.Top
    ) {
        Box(
            modifier = Modifier
                .padding(top = 1.dp)
                .size(18.dp)
                .clip(CircleShape)
                .background(OliveSoft),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Rounded.Check,
                contentDescription = null,
                tint = Olive,
                modifier = Modifier.size(11.dp)
            )
        }
        Spacer(Modifier.width(10.dp))
        Text(
            text = buildAnnotatedString {
                withStyle(SpanStyle(fontWeight = FontWeight.Bold, color = Ink)) { append(title) }
                withStyle(SpanStyle(color = InkSoft)) { append(rest) }
            },
            fontFamily = AppSans,
            fontSize = 12.sp,
            lineHeight = 18.sp,
            modifier = Modifier.weight(1f)
        )
    }
}
