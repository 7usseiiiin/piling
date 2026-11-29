package com.example.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import java.util.Locale

enum class AppLanguage(val code: String) {
  AR("ar"),
  EN("en");

  companion object {
    fun from(code: String?): AppLanguage = if (code == "en") EN else AR
  }
}

@Immutable
data class AppStrings(
  val navDashboard: String,
  val navRow: String,
  val navReports: String,
  val dashboardTitle: String,
  val heroReadyTitle: String,
  val ofTotal: String,
  val pileUnit: String,
  val rowsProgress: String,
  val notesTitle: String,
  val readySuffix: String,
  val menuTitle: String,
  val welcome: String,
  val blockLabel: String,
  val rowLabel: String,
  val reportsRegistered: String,
  val completedToday: String,
  val notesRegistered: String,
  val remaining: String,
  val handoverReadiness: String,
  val notesDistribution: String,
  val noNotesYet: String,
  val addNoteType: String,
  val renameNotes: String,
  val delivered: String,
  val incomplete: String,
  val typesLogged: String,
  val scopeAllRows: String,
  val exteriorLinesTitle: String,
  val exteriorLinesIncluded: String,
  val exteriorLinesExcluded: String,
  val language: String = "ar",
  private val translations: Map<String, String> = emptyMap(),
) {
  operator fun get(source: String): String = translations[source] ?: source

  fun format(source: String, vararg arguments: Any?): String =
    String.format(Locale.US, get(source), *arguments)
}

private val baseArabicTranslations =
  mapOf(
    "Home" to "الرئيسية",
    "Row" to "الصف",
    "Reports" to "التقارير",
    "Dashboard" to "لوحة التحكم",
    "Piles Ready for Handover" to "البايلات الجاهزة للتسليم",
    "of" to "من",
    "piles" to "بايل",
    "Rows progress" to "تقدم الصفوف",
    "Notes" to "الملاحظات",
    "ready" to "جاهز",
    "Menu & phone storage" to "القائمة والتخزين على الهاتف",
    "Welcome back" to "أهلاً بك",
    "Block" to "بلوك",
    "Saved reports" to "تقارير مسجلة",
    "Done today" to "مكتمل اليوم",
    "Recorded notes" to "ملاحظات مسجلة",
    "remaining" to "متبقٍ",
    "Handover readiness" to "جاهزية التسليم",
    "Notes distribution" to "توزيع الملاحظات",
    "No notes recorded yet" to "لا ملاحظات مسجلة بعد",
    "New note type" to "كومنت جديد",
    "Rename notes" to "تعديل الأسماء",
    "Delivered" to "مسلَّم",
    "Incomplete" to "غير مكتمل",
    "types logged" to "أنواع مسجلة",
    "All rows" to "كل الصفوف",
    "Exterior lines 1–3" to "الخطوط الخارجية 1–3",
    "Included in totals" to "داخل الحساب",
    "Excluded from totals" to "خارج الحساب",
  )

val ArabicStrings =
  AppStrings(
    navDashboard = "الرئيسية",
    navRow = "الصف",
    navReports = "التقارير",
    dashboardTitle = "لوحة التحكم",
    heroReadyTitle = "البايلات الجاهزة للتسليم",
    ofTotal = "من",
    pileUnit = "بايل",
    rowsProgress = "تقدم الصفوف",
    notesTitle = "الملاحظات",
    readySuffix = "جاهز",
    menuTitle = "القائمة والتخزين على الهاتف",
    welcome = "أهلاً بك",
    blockLabel = "بلوك",
    rowLabel = "الصف",
    reportsRegistered = "تقارير مسجلة",
    completedToday = "مكتمل اليوم",
    notesRegistered = "ملاحظات مسجلة",
    remaining = "متبقٍ",
    handoverReadiness = "جاهزية التسليم",
    notesDistribution = "توزيع الملاحظات",
    noNotesYet = "لا ملاحظات مسجلة بعد",
    addNoteType = "كومنت جديد",
    renameNotes = "تعديل الأسماء",
    delivered = "مسلَّم",
    incomplete = "غير مكتمل",
    typesLogged = "أنواع مسجلة",
    scopeAllRows = "كل الصفوف",
    exteriorLinesTitle = "الخطوط الخارجية 1–3",
    exteriorLinesIncluded = "داخل الحساب",
    exteriorLinesExcluded = "خارج الحساب",
    translations =
      baseArabicTranslations + UiTranslations.values + AppTranslations.values + ReportTranslations.values +
        WorkforceTranslations.values,
  )

val EnglishStrings =
  AppStrings(
    navDashboard = "Home",
    navRow = "Row",
    navReports = "Reports",
    dashboardTitle = "Dashboard",
    heroReadyTitle = "Piles Ready for Handover",
    ofTotal = "of",
    pileUnit = "piles",
    rowsProgress = "Rows progress",
    notesTitle = "Notes",
    readySuffix = "ready",
    menuTitle = "Menu & phone storage",
    welcome = "Welcome back",
    blockLabel = "Block",
    rowLabel = "Row",
    reportsRegistered = "Saved reports",
    completedToday = "Done today",
    notesRegistered = "Recorded notes",
    remaining = "remaining",
    handoverReadiness = "Handover readiness",
    notesDistribution = "Notes distribution",
    noNotesYet = "No notes recorded yet",
    addNoteType = "New note type",
    renameNotes = "Rename notes",
    delivered = "Delivered",
    incomplete = "Incomplete",
    typesLogged = "types logged",
    scopeAllRows = "All rows",
    exteriorLinesTitle = "Exterior lines 1–3",
    exteriorLinesIncluded = "Included in totals",
    exteriorLinesExcluded = "Excluded from totals",
    language = "en",
  )

val LocalAppStrings = staticCompositionLocalOf { ArabicStrings }

fun stringsFor(language: String?): AppStrings =
  when (AppLanguage.from(language)) {
    AppLanguage.EN -> EnglishStrings
    AppLanguage.AR -> ArabicStrings
  }

fun localizedAppearanceText(
  value: String,
  arabicDefault: String,
  englishDefault: String,
  strings: AppStrings,
): String =
  when (value.trim()) {
    "", arabicDefault, englishDefault ->
      if (strings.language == "en") englishDefault else arabicDefault
    else -> value
  }
