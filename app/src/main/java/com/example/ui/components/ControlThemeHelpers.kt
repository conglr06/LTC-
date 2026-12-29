package com.example.ui.components

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AdsClick
import androidx.compose.material.icons.outlined.AutoAwesomeMotion
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material.icons.outlined.ControlCamera
import androidx.compose.material.icons.outlined.CropFree
import androidx.compose.material.icons.outlined.Gamepad
import androidx.compose.material.icons.outlined.Mouse
import androidx.compose.material.icons.outlined.OpenInFull
import androidx.compose.material.icons.outlined.Repeat
import androidx.compose.material.icons.outlined.RotateRight
import androidx.compose.material.icons.outlined.ScreenRotation
import androidx.compose.material.icons.outlined.Swipe
import androidx.compose.material.icons.outlined.TouchApp
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import com.example.model.ControlType
import com.example.model.SimColorRole
import com.example.ui.theme.CrimsonError
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.SignalEmerald
import com.example.ui.theme.TacticalAmber
import com.example.ui.theme.VioletMacro

fun ControlType.iconVector(): ImageVector = when (this) {
    ControlType.TAP -> Icons.Outlined.TouchApp
    ControlType.REPEATED_TAP -> Icons.Outlined.Repeat
    ControlType.DPAD -> Icons.Outlined.Gamepad
    ControlType.AIM_PAN_SHOOT -> Icons.Outlined.AdsClick
    ControlType.FREE_LOOK -> Icons.Outlined.Visibility
    ControlType.MOBA_DPAD -> Icons.Outlined.ControlCamera
    ControlType.MOBA_SKILL -> Icons.Outlined.AutoAwesomeMotion
    ControlType.SWIPE -> Icons.Outlined.Swipe
    ControlType.ZOOM -> Icons.Outlined.OpenInFull
    ControlType.EDGE_SCROLL -> Icons.Outlined.CropFree
    ControlType.SCROLL -> Icons.Outlined.Mouse
    ControlType.ROTATE -> Icons.Outlined.RotateRight
    ControlType.TILT -> Icons.Outlined.ScreenRotation
    ControlType.SCRIPT -> Icons.Outlined.Code
}

@Composable
fun ControlType.accentColor(): Color = when (this) {
    ControlType.TAP, ControlType.REPEATED_TAP, ControlType.DPAD, ControlType.MOBA_DPAD -> ElectricCyan
    ControlType.AIM_PAN_SHOOT, ControlType.FREE_LOOK, ControlType.TILT -> TacticalAmber
    ControlType.MOBA_SKILL, ControlType.SWIPE, ControlType.ZOOM, ControlType.EDGE_SCROLL, ControlType.SCROLL, ControlType.ROTATE -> SignalEmerald
    ControlType.SCRIPT -> VioletMacro
}

fun SimColorRole.toColor(): Color = when (this) {
    SimColorRole.CYAN -> ElectricCyan
    SimColorRole.AMBER -> TacticalAmber
    SimColorRole.EMERALD -> SignalEmerald
    SimColorRole.VIOLET -> VioletMacro
    SimColorRole.CRIMSON -> CrimsonError
}
