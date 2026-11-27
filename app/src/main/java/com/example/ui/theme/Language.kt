package com.example.ui.theme

import androidx.compose.runtime.staticCompositionLocalOf

enum class AppLanguage(val code: String) {
  AR("ar"),
  EN("en");

  companion object {
    fun from(code: String?): AppLanguage = if (code == "en") EN else AR
  }
}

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
  )

val LocalAppStrings = staticCompositionLocalOf { ArabicStrings }

fun stringsFor(language: String?): AppStrings =
  when (AppLanguage.from(language)) {
    AppLanguage.EN -> EnglishStrings
    AppLanguage.AR -> ArabicStrings
  }
