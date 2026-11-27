import io

P = "app/src/main/java/com/example/ui/components/ReportsSheet.kt"
src = io.open(P, encoding="utf-8").read()

def rep(old, new, cnt=1, label=""):
    global src
    n = src.count(old)
    assert n == cnt, "%s: found %d expected %d" % (label or old[:50], n, cnt)
    src = src.replace(old, new) if cnt != 1 else src.replace(old, new, 1)

rep("""      Spacer(Modifier.width(8.dp))
      Text("تخصيص ألوان P6 والتقارير والخط والعناوين")
    }""",
"""      Spacer(Modifier.width(8.dp))
      Text("تخصيص الألوان والعناوين")
    }
    OutlinedButton(
      onClick = onOpenReportContent,
      shape = RoundedCornerShape(12.dp),
      border = BorderStroke(1.dp, ext.lineBorder),
      modifier = Modifier.fillMaxWidth().padding(bottom = 10.dp).heightIn(min = 48.dp).testTag("report_content_button"),
    ) {
      Icon(
        imageVector = Icons.Default.Checklist,
        contentDescription = null,
        tint = MaterialTheme.colorScheme.onSurface,
      )
      Spacer(Modifier.width(8.dp))
      Text("محتوى التقارير (تحديد الكومنتات)")
    }""", 1, "report content button")

rep("""import androidx.compose.material.icons.filled.Palette""",
"""import androidx.compose.material.icons.filled.Checklist
import androidx.compose.material.icons.filled.Palette""", 1, "checklist import")

io.open(P, "w", encoding="utf-8", newline="\n").write(src)
print("reports button patched")
