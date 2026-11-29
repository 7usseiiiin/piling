package com.example.ui.auth

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.domain.model.UserRole
import com.example.ui.components.BrandEmblem
import com.example.ui.theme.AccentIndigo
import com.example.ui.theme.AccentIndigoSoft
import com.example.ui.theme.AppStrings
import com.example.ui.theme.LocalAppStrings
import com.example.ui.theme.LocalPilingColors
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private val BackdropTop = Color(0xFF0B0A1E)
private val BackdropMid = Color(0xFF171142)
private val BackdropBottom = Color(0xFF241F4F)
private val HeroMuted = Color(0xFFC9C2F0)

@Composable
fun LoginScreen(
  language: String,
  onToggleLanguage: () -> Unit,
  onSignIn: (String, UserRole) -> Unit,
) {
  val strings = LocalAppStrings.current
  var selectedRole by rememberSaveable { mutableStateOf<UserRole?>(null) }
  var name by rememberSaveable { mutableStateOf("") }
  var password by remember { mutableStateOf("") }
  var passwordVisible by rememberSaveable { mutableStateOf(false) }
  var error by remember { mutableStateOf<String?>(null) }
  var submitting by remember { mutableStateOf(false) }
  val scope = rememberCoroutineScope()
  val focusManager = LocalFocusManager.current

  fun submit() {
    if (submitting) return
    val role = selectedRole
    val problem =
      when {
        role == null -> strings["Choose a role to continue"]
        name.trim().length < 2 -> strings["Name is required"]
        password.length < 4 -> strings["Password must be at least 4 characters"]
        else -> null
      }
    error = problem
    if (problem != null || role == null) return
    focusManager.clearFocus()
    submitting = true
    scope.launch {
      delay(380)
      onSignIn(name.trim(), role)
    }
  }

  Box(
    modifier =
      Modifier.fillMaxSize()
        .background(Brush.verticalGradient(listOf(BackdropTop, BackdropMid, BackdropBottom)))
  ) {
    BlueprintBackdrop()

    Column(
      horizontalAlignment = Alignment.CenterHorizontally,
      modifier =
        Modifier.fillMaxSize()
          .verticalScroll(rememberScrollState())
          .statusBarsPadding()
          .navigationBarsPadding()
          .imePadding()
          .padding(horizontal = 20.dp, vertical = 14.dp)
          .testTag("login_screen"),
    ) {
      Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
        LanguagePill(language = language, onClick = onToggleLanguage)
      }

      Spacer(Modifier.height(20.dp))
      LoginHero(strings)
      Spacer(Modifier.height(22.dp))

      Surface(
        shape = RoundedCornerShape(28.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        shadowElevation = 14.dp,
        modifier = Modifier.widthIn(max = 480.dp).fillMaxWidth(),
      ) {
        Column(modifier = Modifier.padding(horizontal = 18.dp, vertical = 20.dp)) {
          Text(
            text = strings["Sign in"],
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.ExtraBold,
            color = MaterialTheme.colorScheme.onSurface,
          )
          Spacer(Modifier.height(4.dp))
          Text(
            text = strings["Choose your role to continue"],
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )

          Spacer(Modifier.height(18.dp))
          Text(
            text = strings["Role"],
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Bold,
          )
          Spacer(Modifier.height(8.dp))
          Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth().selectableGroup(),
          ) {
            UserRole.entries.forEach { role ->
              RoleCard(
                role = role,
                selected = selectedRole == role,
                onClick = {
                  selectedRole = role
                  if (error != null) error = null
                },
                modifier = Modifier.weight(1f),
              )
            }
          }

          Spacer(Modifier.height(16.dp))
          OutlinedTextField(
            value = name,
            onValueChange = {
              name = it
              if (error != null) error = null
            },
            label = { Text(strings["Full name"]) },
            placeholder = { Text(strings["Enter your full name"]) },
            leadingIcon = { Icon(Icons.Default.Person, contentDescription = null) },
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            colors = loginFieldColors(),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
            keyboardActions = KeyboardActions(onNext = { focusManager.moveFocus(FocusDirection.Down) }),
            modifier = Modifier.fillMaxWidth().testTag("login_name"),
          )

          Spacer(Modifier.height(12.dp))
          OutlinedTextField(
            value = password,
            onValueChange = {
              password = it
              if (error != null) error = null
            },
            label = { Text(strings["Password"]) },
            placeholder = { Text(strings["4 characters minimum"]) },
            leadingIcon = { Icon(Icons.Default.Lock, contentDescription = null) },
            trailingIcon = {
              IconButton(
                onClick = { passwordVisible = !passwordVisible },
                modifier = Modifier.testTag("login_password_visibility"),
              ) {
                Icon(
                  imageVector =
                    if (passwordVisible) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                  contentDescription =
                    strings[if (passwordVisible) "Hide password" else "Show password"],
                )
              }
            },
            visualTransformation =
              if (passwordVisible) VisualTransformation.None
              else PasswordVisualTransformation(),
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            colors = loginFieldColors(),
            keyboardOptions =
              KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { submit() }),
            modifier = Modifier.fillMaxWidth().testTag("login_password"),
          )

          error?.let { message ->
            Spacer(Modifier.height(10.dp))
            Surface(
              shape = RoundedCornerShape(12.dp),
              color = MaterialTheme.colorScheme.error.copy(alpha = 0.10f),
              border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.35f)),
              modifier = Modifier.fillMaxWidth().testTag("login_error"),
            ) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
              ) {
                Icon(
                  imageVector = Icons.Default.ErrorOutline,
                  contentDescription = null,
                  tint = MaterialTheme.colorScheme.error,
                  modifier = Modifier.size(16.dp),
                )
                Spacer(Modifier.width(8.dp))
                Text(
                  text = message,
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.error,
                  modifier = Modifier.weight(1f),
                )
              }
            }
          }

          Spacer(Modifier.height(18.dp))
          SignInButton(submitting = submitting, onClick = { submit() })

          Spacer(Modifier.height(14.dp))
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
            modifier = Modifier.fillMaxWidth(),
          ) {
            Icon(
              imageVector = Icons.Default.Lock,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.onSurfaceVariant,
              modifier = Modifier.size(13.dp),
            )
            Spacer(Modifier.width(6.dp))
            Text(
              text = strings["Your session stays on this device"],
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              textAlign = TextAlign.Center,
            )
          }
        }
      }

      Spacer(Modifier.height(16.dp))
      Text(
        text = strings["Offline workspace · data stays on your phone"],
        style = MaterialTheme.typography.labelSmall,
        color = Color.White.copy(alpha = 0.55f),
        textAlign = TextAlign.Center,
      )
      Spacer(Modifier.height(6.dp))
    }
  }
}

@Composable
private fun loginFieldColors() =
  OutlinedTextFieldDefaults.colors(
    focusedBorderColor = MaterialTheme.colorScheme.primary,
    unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
    cursorColor = MaterialTheme.colorScheme.primary,
  )

@Composable
private fun LanguagePill(language: String, onClick: () -> Unit) {
  val strings = LocalAppStrings.current
  Surface(
    onClick = onClick,
    shape = CircleShape,
    color = Color.White.copy(alpha = 0.08f),
    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.16f)),
    modifier = Modifier.heightIn(min = 36.dp).testTag("login_language_toggle"),
  ) {
    Row(
      verticalAlignment = Alignment.CenterVertically,
      modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
    ) {
      Icon(
        imageVector = Icons.Default.Translate,
        contentDescription = null,
        tint = Color.White,
        modifier = Modifier.size(14.dp),
      )
      Spacer(Modifier.width(6.dp))
      Text(
        text = if (language == "en") strings["العربية"] else strings["English"],
        style = MaterialTheme.typography.labelSmall,
        fontWeight = FontWeight.Bold,
        color = Color.White,
      )
    }
  }
}

@Composable
private fun LoginHero(strings: AppStrings) {
  Column(horizontalAlignment = Alignment.CenterHorizontally) {
    Surface(
      shape = RoundedCornerShape(24.dp),
      color = Color.White.copy(alpha = 0.07f),
      border = BorderStroke(1.dp, Color.White.copy(alpha = 0.14f)),
    ) {
      BrandEmblem(modifier = Modifier.padding(12.dp).size(62.dp))
    }
    Spacer(Modifier.height(12.dp))
    Text(
      text = strings["Piling Notes"],
      style = MaterialTheme.typography.displaySmall,
      fontWeight = FontWeight.ExtraBold,
      color = Color.White,
      textAlign = TextAlign.Center,
    )
    Spacer(Modifier.height(4.dp))
    Text(
      text = strings["Engineering site workspace"],
      style = MaterialTheme.typography.bodyMedium,
      color = HeroMuted,
      textAlign = TextAlign.Center,
    )
  }
}

@Composable
private fun RoleCard(
  role: UserRole,
  selected: Boolean,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val strings = LocalAppStrings.current
  val ext = LocalPilingColors.current
  val accent = roleAccent(role, ext.isDark)
  Surface(
    onClick = onClick,
    shape = RoundedCornerShape(16.dp),
    color =
      if (selected) accent.copy(alpha = 0.12f) else MaterialTheme.colorScheme.background,
    border =
      BorderStroke(
        width = if (selected) 1.5.dp else 1.dp,
        color = if (selected) accent else MaterialTheme.colorScheme.outlineVariant,
      ),
    modifier =
      modifier
        .heightIn(min = 104.dp)
        .semantics { this.selected = selected }
        .testTag("login_role_${role.storageKey}"),
  ) {
    Column(
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.Center,
      modifier = Modifier.fillMaxWidth().padding(horizontal = 5.dp, vertical = 10.dp),
    ) {
      Box(
        contentAlignment = Alignment.Center,
        modifier =
          Modifier.size(32.dp)
            .clip(CircleShape)
            .background(accent.copy(alpha = if (selected) 0.20f else 0.10f)),
      ) {
        Icon(
          imageVector = roleIcon(role),
          contentDescription = null,
          tint = accent,
          modifier = Modifier.size(18.dp),
        )
      }
      Spacer(Modifier.height(6.dp))
      Text(
        text = strings[role.englishLabel],
        style = MaterialTheme.typography.labelLarge,
        fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.Bold,
        color = MaterialTheme.colorScheme.onSurface,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
      Spacer(Modifier.height(2.dp))
      Text(
        text = strings[roleDescriptionKey(role)],
        style = MaterialTheme.typography.labelSmall,
        color = if (selected) accent else MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis,
        lineHeight = 13.sp,
      )
    }
  }
}

@Composable
private fun SignInButton(submitting: Boolean, onClick: () -> Unit) {
  val strings = LocalAppStrings.current
  Box(
    contentAlignment = Alignment.Center,
    modifier =
      Modifier.fillMaxWidth()
        .height(54.dp)
        .clip(RoundedCornerShape(16.dp))
        .background(Brush.horizontalGradient(listOf(AccentIndigo, AccentIndigoSoft)))
        .clickable(enabled = !submitting, onClick = onClick)
        .testTag("login_submit"),
  ) {
    Row(
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.Center,
    ) {
      if (submitting) {
        CircularProgressIndicator(
          modifier = Modifier.size(18.dp),
          strokeWidth = 2.dp,
          color = Color.White,
        )
        Spacer(Modifier.width(10.dp))
        Text(
          text = strings["Signing in…"],
          style = MaterialTheme.typography.titleSmall,
          fontWeight = FontWeight.Bold,
          color = Color.White,
        )
      } else {
        Text(
          text = strings["Sign in"],
          style = MaterialTheme.typography.titleSmall,
          fontWeight = FontWeight.ExtraBold,
          color = Color.White,
        )
        Spacer(Modifier.width(8.dp))
        Icon(
          imageVector = Icons.AutoMirrored.Filled.ArrowForward,
          contentDescription = null,
          tint = Color.White,
          modifier = Modifier.size(18.dp),
        )
      }
    }
  }
}

@Composable
private fun BlueprintBackdrop() {
  Canvas(modifier = Modifier.fillMaxSize()) {
    drawCircle(
      brush =
        Brush.radialGradient(
          colors = listOf(AccentIndigoSoft.copy(alpha = 0.30f), Color.Transparent),
          center = Offset(size.width * 0.15f, size.height * 0.05f),
          radius = size.width * 0.9f,
        ),
      radius = size.width * 0.9f,
      center = Offset(size.width * 0.15f, size.height * 0.05f),
    )
    drawCircle(
      brush =
        Brush.radialGradient(
          colors = listOf(Color(0xFF0E8F8A).copy(alpha = 0.16f), Color.Transparent),
          center = Offset(size.width * 0.95f, size.height * 0.72f),
          radius = size.width * 0.75f,
        ),
      radius = size.width * 0.75f,
      center = Offset(size.width * 0.95f, size.height * 0.72f),
    )

    val step = 32.dp.toPx()
    val lineColor = Color.White.copy(alpha = 0.045f)
    var x = 0f
    while (x <= size.width) {
      drawLine(lineColor, Offset(x, 0f), Offset(x, size.height), strokeWidth = 1f)
      x += step
    }
    var y = 0f
    while (y <= size.height) {
      drawLine(lineColor, Offset(0f, y), Offset(size.width, y), strokeWidth = 1f)
      y += step
    }
  }
}