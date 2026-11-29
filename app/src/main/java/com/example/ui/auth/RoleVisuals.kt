package com.example.ui.auth

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.FactCheck
import androidx.compose.material.icons.outlined.Construction
import androidx.compose.material.icons.outlined.Engineering
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import com.example.domain.model.UserRole
import com.example.ui.theme.AccentIndigo
import com.example.ui.theme.AccentIndigoSoft
import com.example.ui.theme.AlignmentBlue
import com.example.ui.theme.LevelTeal

fun roleDescriptionKey(role: UserRole): String =
  when (role) {
    UserRole.TECHNICIAN -> "Field data entry"
    UserRole.SUPERVISOR -> "Review and approvals"
    UserRole.ENGINEER -> "Full control and settings"
  }

fun roleIcon(role: UserRole): ImageVector =
  when (role) {
    UserRole.TECHNICIAN -> Icons.Outlined.Construction
    UserRole.SUPERVISOR -> Icons.AutoMirrored.Outlined.FactCheck
    UserRole.ENGINEER -> Icons.Outlined.Engineering
  }

fun roleAccent(role: UserRole, dark: Boolean = false): Color =
  when (role) {
    UserRole.TECHNICIAN -> if (dark) Color(0xFF4FD1C5) else LevelTeal
    UserRole.SUPERVISOR -> if (dark) Color(0xFF7EA6FF) else AlignmentBlue
    UserRole.ENGINEER -> if (dark) AccentIndigoSoft else AccentIndigo
  }