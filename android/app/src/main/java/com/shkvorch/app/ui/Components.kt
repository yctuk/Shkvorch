package com.shkvorch.app.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shkvorch.app.R

@Composable
fun BrandMark(compact: Boolean, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Image(
            painter = painterResource(R.drawable.shkvorch_logo_mark),
            contentDescription = null,
            contentScale = ContentScale.Fit,
            modifier = Modifier.size(if (compact) 29.dp else 34.dp)
        )
        Spacer(Modifier.width(if (compact) 7.dp else 9.dp))
        Text(
            text = "ШКВОРЧ",
            color = Ink,
            fontFamily = AppSerif,
            fontWeight = FontWeight.SemiBold,
            fontSize = if (compact) 19.sp else 26.sp,
            letterSpacing = (-0.5).sp,
            maxLines = 1
        )
    }
}

@Composable
fun TopBar(onProfileClick: () -> Unit, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(top = 10.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        BrandMark(compact = true)
        Spacer(Modifier.weight(1f))
        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(CircleShape)
                .background(Ink)
                .clickable(role = Role.Button, onClick = onProfileClick),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "Ш",
                color = Paper,
                fontFamily = AppSerif,
                fontWeight = FontWeight.SemiBold,
                fontSize = 16.sp
            )
        }
    }
}

@Composable
fun RoundIconButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    containerColor: Color = CardColor,
    iconTint: Color = Ink,
    size: Dp = 40.dp,
    iconSize: Dp = 18.dp,
    borderColor: Color? = null
) {
    val shape = CircleShape
    var base = modifier
        .size(size)
        .clip(shape)
        .background(containerColor)
    if (borderColor != null) base = base.border(1.dp, borderColor, shape)
    Box(
        modifier = base.clickable(role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = iconTint,
            modifier = Modifier.size(iconSize)
        )
    }
}

@Composable
fun FavoriteIconButton(
    isFavorite: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    containerColor: Color = CardColor.copy(alpha = 0.94f),
    size: Dp = 40.dp,
    iconSize: Dp = 18.dp,
    borderColor: Color? = null
) {
    RoundIconButton(
        icon = if (isFavorite) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
        contentDescription = if (isFavorite) "Убрать из избранного" else "Добавить в избранное",
        onClick = onClick,
        modifier = modifier,
        containerColor = containerColor,
        iconTint = if (isFavorite) Tomato else Ink,
        size = size,
        iconSize = iconSize,
        borderColor = borderColor
    )
}

@Composable
fun AppEyebrow(text: String, modifier: Modifier = Modifier, color: Color = Tomato) {
    Text(
        text = text.uppercase(),
        modifier = modifier,
        color = color,
        fontFamily = AppSans,
        fontWeight = FontWeight.Bold,
        fontSize = 9.5.sp,
        lineHeight = 13.sp,
        letterSpacing = 1.35.sp,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis
    )
}

@Composable
fun ScreenHeading(
    eyebrow: String,
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier.fillMaxWidth()) {
        AppEyebrow(eyebrow)
        Spacer(Modifier.height(6.dp))
        Text(
            text = title,
            color = Ink,
            fontFamily = AppSerif,
            fontWeight = FontWeight.SemiBold,
            fontSize = 32.sp,
            lineHeight = 34.sp,
            letterSpacing = (-0.9).sp
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = subtitle,
            color = Muted,
            fontFamily = AppSans,
            fontSize = 12.sp,
            lineHeight = 18.sp
        )
    }
}

@Composable
fun PrimaryPillButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    containerColor: Color = Ink,
    contentColor: Color = Paper,
    icon: ImageVector? = null
) {
    Row(
        modifier = modifier
            .clip(CircleShape)
            .background(containerColor)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 18.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null, tint = contentColor, modifier = Modifier.size(15.dp))
            Spacer(Modifier.width(7.dp))
        }
        Text(
            text = text,
            color = contentColor,
            fontFamily = AppSans,
            fontWeight = FontWeight.SemiBold,
            fontSize = 12.sp,
            lineHeight = 15.sp
        )
    }
}

@Composable
fun AppChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    activeColor: Color = Ink
) {
    val shape = CircleShape
    val background = if (selected) activeColor else Color.Transparent
    val foreground = if (selected) Paper else InkSoft
    val borderColor = if (selected) activeColor else LineStrong
    Row(
        modifier = modifier
            .height(34.dp)
            .clip(shape)
            .background(background)
            .border(1.dp, borderColor, shape)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 13.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null, tint = foreground, modifier = Modifier.size(13.dp))
            Spacer(Modifier.width(5.dp))
        }
        Text(
            text = label,
            color = foreground,
            fontFamily = AppSans,
            fontWeight = FontWeight.SemiBold,
            fontSize = 11.sp,
            lineHeight = 14.sp,
            maxLines = 1
        )
    }
}

@Composable
fun EmptyState(
    icon: ImageVector,
    title: String,
    message: String,
    actionLabel: String,
    onAction: () -> Unit,
    modifier: Modifier = Modifier,
    olive: Boolean = false
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(start = 20.dp, end = 20.dp, top = 34.dp, bottom = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .size(106.dp)
                .clip(CircleShape)
                .background(if (olive) OliveSoft else TomatoSoft),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (olive) Olive else Tomato,
                modifier = Modifier.size(46.dp)
            )
        }
        Spacer(Modifier.height(18.dp))
        Text(
            text = title,
            color = Ink,
            fontFamily = AppSerif,
            fontWeight = FontWeight.SemiBold,
            fontSize = 24.sp,
            lineHeight = 28.sp,
            letterSpacing = (-0.4).sp,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(7.dp))
        Text(
            text = message,
            color = Muted,
            fontFamily = AppSans,
            fontSize = 12.sp,
            lineHeight = 19.sp,
            textAlign = TextAlign.Center,
            modifier = Modifier.width(260.dp)
        )
        Spacer(Modifier.height(17.dp))
        PrimaryPillButton(text = actionLabel, onClick = onAction)
    }
}

@Composable
fun AppDivider(modifier: Modifier = Modifier, color: Color = Line) {
    Box(
        modifier
            .fillMaxWidth()
            .height(1.dp)
            .background(color)
    )
}

@Composable
fun CardTitleText(
    text: String,
    modifier: Modifier = Modifier,
    color: Color = Ink,
    fontSize: Int = 15
) {
    Text(
        text = text,
        modifier = modifier,
        color = color,
        fontFamily = AppSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = fontSize.sp,
        lineHeight = (fontSize * 1.22f).sp,
        letterSpacing = (-0.25).sp,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis
    )
}
