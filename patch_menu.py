import io

P = "app/src/main/java/com/example/ui/components/MenuAndStorageSheets.kt"
src = io.open(P, encoding="utf-8").read()

def rep(old, new, cnt=1, label=""):
    global src
    n = src.count(old)
    assert n == cnt, "%s: found %d expected %d" % (label or old[:50], n, cnt)
    src = src.replace(old, new) if cnt != 1 else src.replace(old, new, 1)

# imports
rep("""import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Palette""",
"""import androidx.compose.material.icons.filled.Checklist
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.Palette""", 1, "icon imports")

# signature params
rep("""  onOpenAppearance: () -> Unit = {},
  onOpenLineDistances: () -> Unit,""",
"""  onOpenAppearance: () -> Unit = {},
  language: String = "ar",
  onSetLanguage: (String) -> Unit = {},
  onOpenCenterSettings: () -> Unit = {},
  onOpenDistanceSettings: () -> Unit = {},
  onOpenReportContent: () -> Unit = {},
  onOpenLineDistances: () -> Unit,""", 1, "menu sig")

# trim intro + language selector
rep("""      Text("القائمة والتخزين على الهاتف", style = MaterialTheme.typography.titleLarge)
      Text(
        "كل تعديل يُحفظ تلقائيًا في قاعدة بيانات الهاتف المحلية وملف النسخ التلقائي على الهاتف.",
        style = MaterialTheme.typography.bodySmall,
        color = ext.mutedText,
        modifier = Modifier.padding(bottom = 10.dp),
      )
""",
"""      Text("القائمة والإعدادات", style = MaterialTheme.typography.titleLarge)
      Spacer(Modifier.height(8.dp))
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxWidth().padding(bottom = 10.dp),
      ) {
        Text(
          "اللغة",
          style = MaterialTheme.typography.labelLarge,
          fontWeight = FontWeight.Bold,
          modifier = Modifier.weight(1f),
        )
        LanguageChip(
          label = "العربية",
          selected = language != "en",
          onClick = { onSetLanguage("ar") },
          modifier = Modifier.testTag("menu_language_ar"),
        )
        LanguageChip(
          label = "English",
          selected = language == "en",
          onClick = { onSetLanguage("en") },
          modifier = Modifier.testTag("menu_language_en"),
        )
      }
""", 1, "menu header/language")

# insert new settings entries after the appearance item
rep("""        modifier = Modifier.testTag("menu_appearance_item"),
      )
      MenuItemRow(
        icon = Icons.Default.WbSunny,""",
"""        modifier = Modifier.testTag("menu_appearance_item"),
      )
      MenuGroupHeader("البيانات والتقارير")
      MenuItemRow(
        icon = Icons.Default.MyLocation,
        title = "إعداد السنتر",
        subtitle = "افتراضي / بدون سنتر / تعيين أي بايل — للصفوف 1–3",
        onClick = {
          onDismiss()
          onOpenCenterSettings()
        },
        modifier = Modifier.testTag("menu_center_settings"),
      )
      MenuItemRow(
        icon = Icons.Default.Straighten,
        title = "إعدادات المسافات والضبط التلقائي",
        subtitle = "الضبط التلقائي عند الحفظ وكومنتات التحريك",
        onClick = {
          onDismiss()
          onOpenDistanceSettings()
        },
        modifier = Modifier.testTag("menu_distance_settings"),
      )
      MenuItemRow(
        icon = Icons.Default.Checklist,
        title = "محتوى التقارير",
        subtitle = "تحديد الكومنتات التي تُستخرج في التقارير",
        onClick = {
          onDismiss()
          onOpenReportContent()
        },
        modifier = Modifier.testTag("menu_report_content"),
      )
      MenuGroupHeader("العرض والمظهر")
      MenuItemRow(
        icon = Icons.Default.WbSunny,""", 1, "menu entries")

# LanguageChip composable: append before final closing of MenuSheet? instead add top-level at end of file
src += """
@Composable
private fun LanguageChip(
  label: String,
  selected: Boolean,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val ext = LocalPilingColors.current
  Surface(
    onClick = onClick,
    shape = CircleShape,
    color =
      if (selected) AccentTeal.copy(alpha = if (ext.isDark) 0.3f else 0.18f)
      else MaterialTheme.colorScheme.background,
    border = BorderStroke(if (selected) 1.5.dp else 1.dp, if (selected) AccentTeal else ext.lineBorder),
    modifier = modifier.height(34.dp),
  ) {
    Row(
      verticalAlignment = Alignment.CenterVertically,
      modifier = Modifier.padding(horizontal = 14.dp),
    ) {
      Text(
        label,
        style = MaterialTheme.typography.labelMedium,
        fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.SemiBold,
      )
    }
  }
}
"""

io.open(P, "w", encoding="utf-8", newline="\n").write(src)
print("menu patched")
