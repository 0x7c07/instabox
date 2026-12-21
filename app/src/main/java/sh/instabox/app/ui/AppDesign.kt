package sh.instabox.app.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.time.Duration
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

@Immutable
internal data class AppColors(
    val dark: Boolean,
    val backgroundTop: Color,
    val backgroundBottom: Color,
    val surface: Color,
    val surfaceElevated: Color,
    val surfaceMuted: Color,
    val border: Color,
    val borderStrong: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val textTertiary: Color,
    val accent: Color,
    val accentText: Color,
    val accentSoft: Color,
    val onAccent: Color,
    val cyan: Color,
    val green: Color,
    val greenText: Color,
    val greenSoft: Color,
    val amber: Color,
    val amberText: Color,
    val amberSoft: Color,
    val red: Color,
    val redText: Color,
    val redSoft: Color,
    val gradStart: Color,
    val gradEnd: Color,
    val onGradient: Color,
    val heroStart: Color,
    val heroEnd: Color,
)

private val AaDarkColors = AppColors(
    dark = true,
    backgroundTop = Color(0xFF070C17),
    backgroundBottom = Color(0xFF0B1222),
    surface = Color(0xFF0F172A),
    surfaceElevated = Color(0xFF162135),
    surfaceMuted = Color(0xFF1A263B),
    border = Color(0x1FFFFFFF),
    borderStrong = Color(0x3DFFFFFF),
    textPrimary = Color(0xFFF3F7FF),
    textSecondary = Color(0xFFA8B7CF),
    textTertiary = Color(0xFF7C8EA8),
    accent = Color(0xFF60A5FA),
    accentText = Color(0xFFBFDBFE),
    accentSoft = Color(0x2460A5FA),
    onAccent = Color(0xFF05101F),
    cyan = Color(0xFF22D3EE),
    green = Color(0xFF34D399),
    greenText = Color(0xFFA7F3D0),
    greenSoft = Color(0x2234D399),
    amber = Color(0xFFFBBF24),
    amberText = Color(0xFFFDE68A),
    amberSoft = Color(0x22FBBF24),
    red = Color(0xFFFB7185),
    redText = Color(0xFFFECDD3),
    redSoft = Color(0x26FB7185),
    gradStart = Color(0xFF2563EB),
    gradEnd = Color(0xFF0891B2),
    onGradient = Color.White,
    heroStart = Color(0xFF152C50),
    heroEnd = Color(0xFF0E1B31),
)

private val AaLightColors = AppColors(
    dark = false,
    backgroundTop = Color(0xFFF7F9FE),
    backgroundBottom = Color(0xFFEEF3FB),
    surface = Color(0xFFFFFFFF),
    surfaceElevated = Color(0xFFFFFFFF),
    surfaceMuted = Color(0xFFF0F4FB),
    border = Color(0x140B1220),
    borderStrong = Color(0x240B1220),
    textPrimary = Color(0xFF0F172A),
    textSecondary = Color(0xFF4B5D73),
    textTertiary = Color(0xFF6E7E96),
    accent = Color(0xFF2563EB),
    accentText = Color(0xFF1D4ED8),
    accentSoft = Color(0x142563EB),
    onAccent = Color.White,
    cyan = Color(0xFF0891B2),
    green = Color(0xFF059669),
    greenText = Color(0xFF065F46),
    greenSoft = Color(0x1A059669),
    amber = Color(0xFFD97706),
    amberText = Color(0xFF92400E),
    amberSoft = Color(0x1CD97706),
    red = Color(0xFFDC2626),
    redText = Color(0xFF991B1B),
    redSoft = Color(0x1CDC2626),
    gradStart = Color(0xFF2563EB),
    gradEnd = Color(0xFF0284C7),
    onGradient = Color.White,
    heroStart = Color(0xFFE7F0FF),
    heroEnd = Color(0xFFFFFFFF),
)

internal val LocalAppColors = staticCompositionLocalOf { AaDarkColors }

@Composable
internal fun AppTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    val dark = darkTheme
    val c = if (dark) AaDarkColors else AaLightColors
    val scheme = if (dark) {
        darkColorScheme(
            primary = c.accent,
            onPrimary = c.onAccent,
            primaryContainer = c.accentSoft,
            onPrimaryContainer = c.accentText,
            secondary = c.cyan,
            onSecondary = Color(0xFF04131C),
            secondaryContainer = c.accentSoft,
            onSecondaryContainer = c.accentText,
            tertiary = c.amber,
            tertiaryContainer = c.amberSoft,
            onTertiaryContainer = c.amberText,
            background = c.backgroundBottom,
            onBackground = c.textPrimary,
            surface = c.surface,
            onSurface = c.textPrimary,
            surfaceVariant = c.surfaceMuted,
            onSurfaceVariant = c.textSecondary,
            surfaceContainer = c.surfaceElevated,
            surfaceContainerHigh = c.surfaceElevated,
            surfaceContainerLow = c.surface,
            outline = c.borderStrong,
            outlineVariant = c.border,
            error = c.red,
            onError = Color(0xFF3B0812),
            errorContainer = c.redSoft,
            onErrorContainer = c.redText,
        )
    } else {
        lightColorScheme(
            primary = c.accent,
            onPrimary = c.onAccent,
            primaryContainer = c.accentSoft,
            onPrimaryContainer = c.accentText,
            secondary = c.cyan,
            onSecondary = Color.White,
            secondaryContainer = c.accentSoft,
            onSecondaryContainer = c.accentText,
            tertiary = c.amber,
            tertiaryContainer = c.amberSoft,
            onTertiaryContainer = c.amberText,
            background = c.backgroundBottom,
            onBackground = c.textPrimary,
            surface = c.surface,
            onSurface = c.textPrimary,
            surfaceVariant = c.surfaceMuted,
            onSurfaceVariant = c.textSecondary,
            surfaceContainer = c.surfaceElevated,
            surfaceContainerHigh = c.surfaceElevated,
            surfaceContainerLow = c.surface,
            outline = c.borderStrong,
            outlineVariant = c.border,
            error = c.red,
            onError = Color.White,
            errorContainer = c.redSoft,
            onErrorContainer = c.redText,
        )
    }
    CompositionLocalProvider(LocalAppColors provides c) {
        MaterialTheme(colorScheme = scheme, content = content)
    }
}

@Composable
internal fun AppBackdrop(modifier: Modifier = Modifier) {
    val c = LocalAppColors.current
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(c.backgroundTop, c.backgroundBottom))),
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val glow = if (c.dark) 0.22f else 0.12f
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(c.accent.copy(alpha = glow), Color.Transparent),
                    center = Offset(w * 0.88f, h * 0.06f),
                    radius = w * 0.75f,
                ),
                radius = w * 0.75f,
                center = Offset(w * 0.88f, h * 0.06f),
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(c.cyan.copy(alpha = glow * 0.5f), Color.Transparent),
                    center = Offset(w * 0.04f, h * 0.62f),
                    radius = w * 0.68f,
                ),
                radius = w * 0.68f,
                center = Offset(w * 0.04f, h * 0.62f),
            )
        }
    }
}

@Composable
internal fun AppCard(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(22.dp),
    padding: PaddingValues = PaddingValues(16.dp),
    onClick: (() -> Unit)? = null,
    highlight: Boolean = false,
    highlightColor: Color? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val c = LocalAppColors.current
    val shadowModifier = if (!c.dark) {
        Modifier.shadow(
            elevation = if (onClick != null) 6.dp else 3.dp,
            shape = shape,
            ambientColor = Color(0x140B1220),
            spotColor = Color(0x140B1220),
        )
    } else {
        Modifier
    }
    val accent = highlightColor ?: c.accent
    val borderBrush = if (highlight) {
        Brush.linearGradient(listOf(accent.copy(alpha = 0.65f), accent.copy(alpha = 0.18f)))
    } else {
        Brush.verticalGradient(listOf(c.borderStrong, c.border))
    }
    var base = modifier
        .then(shadowModifier)
        .clip(shape)
        .background(Brush.verticalGradient(listOf(c.surfaceElevated, c.surface)))
        .border(1.dp, borderBrush, shape)
    if (onClick != null) {
        base = base.clickable(role = Role.Button, onClick = onClick)
    }
    Column(modifier = base.padding(padding), content = content)
}

@Composable
internal fun AppBrandMark(
    modifier: Modifier = Modifier,
    size: Dp = 72.dp,
    icon: ImageVector = Icons.Rounded.AutoAwesome,
    shadowElevation: Dp = 14.dp,
) {
    val c = LocalAppColors.current
    val shape = RoundedCornerShape(size * 0.3f)
    Box(
        modifier = modifier
            .size(size)
            .shadow(
                elevation = shadowElevation,
                shape = shape,
                ambientColor = c.gradStart.copy(alpha = 0.4f),
                spotColor = c.gradEnd.copy(alpha = 0.28f),
            )
            .clip(shape)
            .background(Brush.linearGradient(listOf(c.gradStart, c.gradEnd)))
            .border(
                width = 1.dp,
                brush = Brush.verticalGradient(
                    listOf(Color.White.copy(alpha = 0.4f), Color.Transparent),
                ),
                shape = shape,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val w = this.size.width
            val h = this.size.height
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Color.White.copy(alpha = 0.35f), Color.Transparent),
                    center = Offset(w * 0.24f, h * 0.18f),
                    radius = w * 0.55f,
                ),
                radius = w * 0.55f,
                center = Offset(w * 0.24f, h * 0.18f),
            )
        }
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = c.onGradient,
            modifier = Modifier.size(size * 0.46f),
        )
    }
}

@Composable
internal fun AppIconTile(
    icon: ImageVector,
    tint: Color,
    container: Color,
    modifier: Modifier = Modifier,
    size: Dp = 44.dp,
    corner: Dp = 14.dp,
    contentDescription: String? = null,
) {
    val shape = RoundedCornerShape(corner)
    Box(
        modifier = modifier
            .size(size)
            .clip(shape)
            .background(container)
            .border(1.dp, tint.copy(alpha = 0.16f), shape),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = tint,
            modifier = Modifier.size(size * 0.48f),
        )
    }
}

@Composable
internal fun AppTopBar(
    title: String,
    subtitle: String? = null,
    subtitleDotColor: Color? = null,
    onBack: (() -> Unit)? = null,
    actions: @Composable RowScope.() -> Unit = {},
) {
    val c = LocalAppColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(start = 12.dp, end = 12.dp, top = 8.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (onBack != null) {
            AppIconActionButton(
                icon = Icons.Rounded.ArrowBack,
                contentDescription = "返回",
                onClick = onBack,
            )
            Spacer(Modifier.width(8.dp))
        }
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(horizontal = 4.dp),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = c.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                letterSpacing = (-0.3).sp,
            )
            if (!subtitle.isNullOrBlank()) {
                Spacer(Modifier.height(2.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (subtitleDotColor != null) {
                        Box(
                            Modifier
                                .size(7.dp)
                                .clip(CircleShape)
                                .background(subtitleDotColor),
                        )
                        Spacer(Modifier.width(5.dp))
                    }
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.labelMedium,
                        color = c.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            content = actions,
        )
    }
}

@Composable
internal fun AppIconActionButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    loading: Boolean = false,
    tint: Color? = null,
    containerColor: Color? = null,
) {
    val c = LocalAppColors.current
    val shape = CircleShape
    val shadowModifier = if (!c.dark) {
        Modifier.shadow(
            elevation = 3.dp,
            shape = shape,
            ambientColor = Color(0x140B1220),
            spotColor = Color(0x140B1220),
        )
    } else {
        Modifier
    }
    val base = modifier
        .size(42.dp)
        .then(shadowModifier)
        .clip(shape)
        .background(containerColor ?: c.surfaceElevated.copy(alpha = if (c.dark) 0.88f else 1f))
        .border(1.dp, c.borderStrong, shape)
        .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
    Box(modifier = base, contentAlignment = Alignment.Center) {
        if (loading) {
            CircularProgressIndicator(
                modifier = Modifier.size(18.dp),
                strokeWidth = 2.dp,
                color = c.accent,
            )
        } else {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = if (enabled) tint ?: c.textPrimary else c.textTertiary,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}

@Composable
internal fun AppGradientButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    enabled: Boolean = true,
    loading: Boolean = false,
    height: Dp = 52.dp,
) {
    val c = LocalAppColors.current
    val shape = RoundedCornerShape(18.dp)
    val shadowModifier = if (enabled) {
        Modifier.shadow(
            elevation = 10.dp,
            shape = shape,
            ambientColor = c.gradStart.copy(alpha = 0.35f),
            spotColor = c.gradEnd.copy(alpha = 0.2f),
        )
    } else {
        Modifier
    }
    val base = modifier
        .height(height)
        .then(shadowModifier)
        .clip(shape)
        .background(
            if (enabled) {
                Brush.linearGradient(listOf(c.gradStart, c.gradEnd))
            } else {
                Brush.linearGradient(listOf(c.surfaceMuted, c.surfaceMuted))
            },
        )
        .border(
            width = 1.dp,
            brush = if (enabled) {
                Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.28f), Color.White.copy(alpha = 0.06f)))
            } else {
                Brush.verticalGradient(listOf(c.border, c.border))
            },
            shape = shape,
        )
        .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
    Box(modifier = base, contentAlignment = Alignment.Center) {
        Row(
            modifier = Modifier.padding(horizontal = 18.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (loading) {
                CircularProgressIndicator(
                    modifier = Modifier.size(18.dp),
                    strokeWidth = 2.dp,
                    color = if (enabled) c.onGradient else c.textTertiary,
                )
            } else if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = if (enabled) c.onGradient else c.textTertiary,
                    modifier = Modifier.size(19.dp),
                )
            }
            Text(
                text = text,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                color = if (enabled) c.onGradient else c.textTertiary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
internal fun AppSoftButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    enabled: Boolean = true,
    loading: Boolean = false,
    containerColor: Color? = null,
    contentColor: Color? = null,
    borderColor: Color? = null,
    height: Dp = 48.dp,
) {
    val c = LocalAppColors.current
    val shape = RoundedCornerShape(16.dp)
    val fg = if (enabled) contentColor ?: c.accentText else c.textTertiary
    val bg = if (enabled) containerColor ?: c.accentSoft else c.surfaceMuted
    val bc = if (enabled) borderColor ?: c.borderStrong else c.border
    Box(
        modifier = modifier
            .height(height)
            .clip(shape)
            .background(bg)
            .border(1.dp, bc, shape)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (loading) {
                CircularProgressIndicator(
                    modifier = Modifier.size(18.dp),
                    strokeWidth = 2.dp,
                    color = fg,
                )
            } else if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = fg,
                    modifier = Modifier.size(18.dp),
                )
            }
            Text(
                text = text,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                color = fg,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
internal fun AppTextField(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    label: String? = null,
    placeholder: String? = null,
    supportingText: String? = null,
    enabled: Boolean = true,
    singleLine: Boolean = true,
    minLines: Int = 1,
    maxLines: Int = if (singleLine) 1 else 5,
    leadingIcon: ImageVector? = null,
    trailingIcon: (@Composable () -> Unit)? = null,
    visualTransformation: VisualTransformation = VisualTransformation.None,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    isError: Boolean = false,
) {
    val c = LocalAppColors.current
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier,
        enabled = enabled,
        label = label?.let { { Text(it) } },
        placeholder = placeholder?.let { { Text(it) } },
        leadingIcon = leadingIcon?.let {
            {
                Icon(
                    imageVector = it,
                    contentDescription = null,
                    modifier = Modifier.size(19.dp),
                )
            }
        },
        trailingIcon = trailingIcon,
        supportingText = supportingText?.let { { Text(it) } },
        isError = isError,
        singleLine = singleLine,
        minLines = minLines,
        maxLines = maxLines,
        visualTransformation = visualTransformation,
        keyboardOptions = keyboardOptions,
        shape = RoundedCornerShape(16.dp),
        textStyle = MaterialTheme.typography.bodyMedium,
        colors = OutlinedTextFieldDefaults.colors(
            focusedTextColor = c.textPrimary,
            unfocusedTextColor = c.textPrimary,
            disabledTextColor = c.textTertiary,
            focusedContainerColor = c.surfaceMuted,
            unfocusedContainerColor = c.surfaceMuted,
            disabledContainerColor = c.surfaceMuted.copy(alpha = 0.55f),
            cursorColor = c.accent,
            focusedBorderColor = c.accent,
            unfocusedBorderColor = c.borderStrong,
            disabledBorderColor = c.border,
            errorBorderColor = c.red,
            focusedLabelColor = c.accent,
            unfocusedLabelColor = c.textSecondary,
            disabledLabelColor = c.textTertiary,
            errorLabelColor = c.red,
            focusedLeadingIconColor = c.accent,
            unfocusedLeadingIconColor = c.textSecondary,
            disabledLeadingIconColor = c.textTertiary,
            focusedTrailingIconColor = c.accent,
            unfocusedTrailingIconColor = c.textSecondary,
            focusedPlaceholderColor = c.textTertiary,
            unfocusedPlaceholderColor = c.textTertiary,
            disabledPlaceholderColor = c.textTertiary,
            focusedSupportingTextColor = c.textSecondary,
            unfocusedSupportingTextColor = c.textTertiary,
            disabledSupportingTextColor = c.textTertiary,
            errorSupportingTextColor = c.red,
        ),
    )
}

@Composable
internal fun AppPill(
    text: String,
    container: Color,
    contentColor: Color,
    modifier: Modifier = Modifier,
    dotColor: Color? = null,
    icon: ImageVector? = null,
) {
    val shape = RoundedCornerShape(999.dp)
    Row(
        modifier = modifier
            .clip(shape)
            .background(container)
            .border(1.dp, contentColor.copy(alpha = 0.14f), shape)
            .padding(horizontal = 9.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        dotColor?.let {
            Box(
                Modifier
                    .size(6.dp)
                    .clip(CircleShape)
                    .background(it),
            )
        }
        icon?.let {
            Icon(
                imageVector = it,
                contentDescription = null,
                tint = contentColor,
                modifier = Modifier.size(12.dp),
            )
        }
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            color = contentColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
internal fun AppStatusPill(status: String?, modifier: Modifier = Modifier) {
    val c = LocalAppColors.current
    val (fg, bg) = when (status) {
        "running", "in_progress", "completed" -> c.greenText to c.greenSoft
        "waiting_interaction", "pending" -> c.amberText to c.amberSoft
        "error", "failed" -> c.redText to c.redSoft
        else -> c.textSecondary to c.surfaceMuted
    }
    AppPill(
        text = statusLabel(status),
        container = bg,
        contentColor = fg,
        modifier = modifier,
        dotColor = fg,
    )
}

@Composable
internal fun AppToolStatusPill(status: String?, modifier: Modifier = Modifier) {
    val c = LocalAppColors.current
    val (fg, bg) = when (status) {
        "completed" -> c.greenText to c.greenSoft
        "failed" -> c.redText to c.redSoft
        "in_progress", "pending" -> c.amberText to c.amberSoft
        else -> c.textSecondary to c.surfaceMuted
    }
    AppPill(
        text = toolStatusLabel(status),
        container = bg,
        contentColor = fg,
        modifier = modifier,
        dotColor = fg,
    )
}

@Composable
internal fun AppMetricChip(
    icon: ImageVector,
    text: String,
    contentColor: Color,
    containerColor: Color,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(12.dp)
    Row(
        modifier = modifier
            .clip(shape)
            .background(containerColor)
            .border(1.dp, contentColor.copy(alpha = 0.12f), shape)
            .padding(horizontal = 9.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = contentColor,
            modifier = Modifier.size(14.dp),
        )
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Medium,
            color = contentColor,
            maxLines = 1,
        )
    }
}

@Composable
internal fun AppSectionHeader(
    title: String,
    modifier: Modifier = Modifier,
    trailing: String? = null,
) {
    val c = LocalAppColors.current
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 4.dp, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold,
            color = c.textSecondary,
            letterSpacing = 0.3.sp,
            modifier = Modifier.weight(1f),
        )
        if (trailing != null) {
            Text(
                text = trailing,
                style = MaterialTheme.typography.labelSmall,
                color = c.textTertiary,
            )
        }
    }
}

@Composable
internal fun AppLoadingState(text: String, modifier: Modifier = Modifier) {
    val c = LocalAppColors.current
    Column(
        modifier = modifier.padding(28.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        CircularProgressIndicator(
            modifier = Modifier.size(32.dp),
            strokeWidth = 3.dp,
            color = c.accent,
        )
        Spacer(Modifier.height(14.dp))
        Text(
            text = text,
            style = MaterialTheme.typography.bodySmall,
            color = c.textSecondary,
        )
    }
}

@Composable
internal fun AppEmptyState(
    icon: ImageVector,
    title: String,
    message: String,
    modifier: Modifier = Modifier,
    actionText: String? = null,
    actionIcon: ImageVector = Icons.Rounded.Refresh,
    onAction: (() -> Unit)? = null,
) {
    val c = LocalAppColors.current
    Column(
        modifier = modifier
            .widthIn(max = 360.dp)
            .padding(28.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier
                .size(84.dp)
                .clip(CircleShape)
                .background(c.surfaceElevated.copy(alpha = if (c.dark) 0.75f else 1f))
                .border(1.dp, c.border, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = c.accent,
                modifier = Modifier.size(34.dp),
            )
        }
        Spacer(Modifier.height(18.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = c.textPrimary,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = message,
            style = MaterialTheme.typography.bodySmall,
            color = c.textSecondary,
            textAlign = TextAlign.Center,
            lineHeight = 20.sp,
        )
        if (actionText != null && onAction != null) {
            Spacer(Modifier.height(20.dp))
            AppSoftButton(
                text = actionText,
                icon = actionIcon,
                onClick = onAction,
            )
        }
    }
}

@Composable
internal fun AppErrorBanner(
    message: String,
    modifier: Modifier = Modifier,
    onRetry: (() -> Unit)? = null,
    retryLabel: String = "重试",
    onDismiss: (() -> Unit)? = null,
) {
    val c = LocalAppColors.current
    val shape = RoundedCornerShape(16.dp)
    Row(
        modifier = modifier
            .clip(shape)
            .background(c.redSoft)
            .border(1.dp, c.red.copy(alpha = 0.28f), shape)
            .padding(
                start = 12.dp,
                end = if (onRetry != null || onDismiss != null) 6.dp else 12.dp,
                top = 8.dp,
                bottom = 8.dp,
            ),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = Icons.Rounded.ErrorOutline,
            contentDescription = null,
            tint = c.red,
            modifier = Modifier.size(18.dp),
        )
        Spacer(Modifier.width(8.dp))
        Text(
            text = message,
            modifier = Modifier.weight(1f),
            style = MaterialTheme.typography.bodySmall,
            color = c.redText,
            lineHeight = 19.sp,
        )
        if (onRetry != null) {
            TextButton(
                onClick = onRetry,
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                colors = ButtonDefaults.textButtonColors(contentColor = c.redText),
            ) {
                Text(
                    text = retryLabel,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        }
        if (onDismiss != null) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .clickable(role = Role.Button, onClick = onDismiss),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = "关闭",
                    tint = c.redText.copy(alpha = 0.8f),
                    modifier = Modifier.size(16.dp),
                )
            }
        }
    }
}

@Composable
internal fun AppChoiceChip(
    text: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val c = LocalAppColors.current
    val shape = RoundedCornerShape(14.dp)
    Box(
        modifier = modifier
            .clip(shape)
            .background(
                when {
                    selected -> c.accentSoft
                    enabled -> c.surfaceMuted
                    else -> c.surfaceMuted.copy(alpha = 0.5f)
                },
            )
            .border(
                width = 1.dp,
                color = when {
                    selected -> c.accent.copy(alpha = 0.55f)
                    else -> c.border
                },
                shape = shape,
            )
            .clickable(enabled = enabled, role = Role.RadioButton, onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            if (selected) {
                Icon(
                    imageVector = Icons.Rounded.Check,
                    contentDescription = null,
                    tint = c.accentText,
                    modifier = Modifier.size(15.dp),
                )
            }
            Text(
                text = text,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                color = when {
                    !enabled -> c.textTertiary
                    selected -> c.accentText
                    else -> c.textSecondary
                },
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
internal fun AppErrorState(
    message: String,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val c = LocalAppColors.current
    AppCard(
        modifier = modifier
            .padding(24.dp)
            .widthIn(max = 360.dp),
        shape = RoundedCornerShape(24.dp),
        padding = PaddingValues(22.dp),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            AppIconTile(
                icon = Icons.Rounded.ErrorOutline,
                tint = c.red,
                container = c.redSoft,
                size = 52.dp,
                corner = 18.dp,
            )
            Spacer(Modifier.height(14.dp))
            Text(
                text = "连接失败",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = c.textPrimary,
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = message,
                style = MaterialTheme.typography.bodySmall,
                color = c.textSecondary,
                textAlign = TextAlign.Center,
                lineHeight = 20.sp,
            )
            Spacer(Modifier.height(16.dp))
            AppSoftButton(
                text = "重试",
                icon = Icons.Rounded.Refresh,
                onClick = onRetry,
                modifier = Modifier.fillMaxWidth(),
                containerColor = c.redSoft,
                contentColor = c.redText,
                borderColor = c.red.copy(alpha = 0.26f),
            )
        }
    }
}

@Composable
internal fun AppNoticeBanner(notice: String?, onDismiss: () -> Unit) {
    if (notice == null) return
    val c = LocalAppColors.current
    val shape = RoundedCornerShape(16.dp)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 4.dp)
            .clip(shape)
            .background(c.greenSoft)
            .border(1.dp, c.green.copy(alpha = 0.26f), shape)
            .clickable(onClick = onDismiss)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = Icons.Rounded.CheckCircle,
            contentDescription = null,
            tint = c.green,
            modifier = Modifier.size(18.dp),
        )
        Spacer(Modifier.width(8.dp))
        Text(
            text = notice,
            modifier = Modifier.weight(1f),
            style = MaterialTheme.typography.bodySmall,
            color = c.greenText,
        )
        Icon(
            imageVector = Icons.Rounded.Close,
            contentDescription = "关闭",
            tint = c.greenText.copy(alpha = 0.7f),
            modifier = Modifier.size(16.dp),
        )
    }
}

internal fun statusLabel(status: String?): String = when (status) {
    "idle" -> "空闲"
    "running" -> "运行中"
    "in_progress" -> "进行中"
    "waiting_interaction" -> "等待交互"
    "pending" -> "等待中"
    "completed" -> "已完成"
    "failed" -> "失败"
    "error" -> "出错"
    "interrupted" -> "已中断"
    else -> status?.takeIf { it.isNotBlank() } ?: "未知"
}

internal fun toolStatusLabel(status: String?): String = when (status) {
    "pending" -> "等待"
    "in_progress" -> "执行中"
    "completed" -> "完成"
    "failed" -> "失败"
    else -> status?.takeIf { it.isNotBlank() } ?: ""
}

internal fun appShortHost(raw: String): String {
    val trimmed = raw.trim().trimEnd('/')
    val withoutScheme = trimmed.substringAfter("://", trimmed)
    return withoutScheme.substringBefore('/').ifBlank { trimmed }
}

internal fun appFormatTime(raw: String?): String {
    if (raw.isNullOrBlank()) return "—"
    return runCatching {
        val instant = Instant.parse(raw)
        val seconds = Duration.between(instant, Instant.now()).seconds
        when {
            seconds in 0..59 -> "刚刚"
            seconds in 60..3_599 -> "${seconds / 60} 分钟前"
            seconds in 3_600..86_399 -> "${seconds / 3_600} 小时前"
            seconds in 86_400..2_591_999 -> "${seconds / 86_400} 天前"
            else -> DateTimeFormatter.ofPattern("MM-dd HH:mm")
                .withZone(ZoneId.systemDefault())
                .format(instant)
        }
    }.getOrDefault(raw)
}
