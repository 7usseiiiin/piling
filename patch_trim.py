import io

P = "app/src/main/java/com/example/ui/components/LineDistancesSheet.kt"
src = io.open(P, encoding="utf-8").read()

def rep(old, new, cnt=1, label=""):
    global src
    n = src.count(old)
    assert n == cnt, "%s: found %d expected %d" % (label or old[:50], n, cnt)
    src = src.replace(old, new) if cnt != 1 else src.replace(old, new, 1)

rep("""    Text(
      "أدخل أي مسافة بالمتر (لا يلزم ملء الخط كاملًا) لتظهر تعليمات التحريك وتُضاف تلقائيًا للتقارير عند الحفظ. تبقى النافذة مفتوحة حتى «حفظ وإغلاق».",
      style = MaterialTheme.typography.bodySmall,""",
"""    Text(
      "أدخل المسافات بالمتر — تُضاف للتقارير عند الحفظ.",
      style = MaterialTheme.typography.bodySmall,""", 1, "dist intro")

rep("""  Text(
    text =
      "يحسب أقل تحريك ممكن للجزء المدخل حتى تصبح المسافات ضمن الحدود، ويضيف تعليق تحريك تلقائي يظهر في التقارير.",
    style = MaterialTheme.typography.bodySmall,
    color = ext.mutedText,
    textAlign = TextAlign.Center,
    modifier = Modifier.fillMaxWidth().padding(top = 6.dp, bottom = 10.dp),
  )
""", "", 1, "auto adjust caption")

# Caption above auto adjust is verbose too: trim it. Find its text.
io.open(P, "w", encoding="utf-8", newline="\n").write(src)
print("distances trimmed")
