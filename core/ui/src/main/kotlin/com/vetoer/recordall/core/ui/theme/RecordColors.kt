package com.vetoer.recordall.core.ui.theme

import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

/**
 * 主题感知的调色板。各 Screen 通过 [LocalRecordColors].current 读取,
 * 从而在浅色/深色之间自动切换。强调色(Accent*)在两套主题中略作调整以保证对比度。
 *
 * 非 Composable 场景(如颜色 key 静态映射)仍使用 [RecordAllColors] 中的浅色常量。
 */
data class RecordColors(
    val SurfaceCanvas: Color,
    val SurfaceBase: Color,
    val SurfaceSubtle: Color,
    val InkPrimary: Color,
    val InkSecondary: Color,
    val InkTertiary: Color,
    val LineSubtle: Color,
    val AccentPrimary: Color,
    val AccentBlue: Color,
    val AccentCoral: Color,
    val AccentAmber: Color,
    val AccentViolet: Color
)

val LightRecordColors = RecordColors(
    SurfaceCanvas = Color(0xFFF6F1E9),
    SurfaceBase = Color(0xFFFFFFFF),
    SurfaceSubtle = Color(0xFFEFE8DC),
    InkPrimary = Color(0xFF241C16),
    InkSecondary = Color(0xFF7A6F64),
    InkTertiary = Color(0xFFA89C8E),
    LineSubtle = Color(0xFFE3DACB),
    AccentPrimary = Color(0xFFDE6238),
    AccentBlue = Color(0xFF6E8CA8),
    AccentCoral = Color(0xFFC9614A),
    AccentAmber = Color(0xFFC9912E),
    AccentViolet = Color(0xFF9080A8)
)

val DarkRecordColors = RecordColors(
    SurfaceCanvas = Color(0xFF15120F),
    SurfaceBase = Color(0xFF221D18),
    SurfaceSubtle = Color(0xFF2C261F),
    InkPrimary = Color(0xFFF2EBE0),
    InkSecondary = Color(0xFFB6A99B),
    InkTertiary = Color(0xFF847868),
    LineSubtle = Color(0xFF3A332B),
    AccentPrimary = Color(0xFFE8794F),
    AccentBlue = Color(0xFF89A6C2),
    AccentCoral = Color(0xFFD9745E),
    AccentAmber = Color(0xFFD9A444),
    AccentViolet = Color(0xFFA899C0)
)

val LocalRecordColors = staticCompositionLocalOf { LightRecordColors }
