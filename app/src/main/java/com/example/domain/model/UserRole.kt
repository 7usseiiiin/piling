package com.example.domain.model

/** Worker roles used by the on-site sign-in gate. */
enum class UserRole(
  val storageKey: String,
  val arabicLabel: String,
  val englishLabel: String,
) {
  TECHNICIAN("technician", "فني", "Technician"),
  SUPERVISOR("supervisor", "مشرف", "Supervisor"),
  ENGINEER("engineer", "مهندس", "Engineer");

  /** Clearing a whole row is a destructive action reserved for supervision and engineering. */
  val canWipeRows: Boolean
    get() = this != TECHNICIAN

  /** Report appearance / content configuration. */
  val canManageReportSettings: Boolean
    get() = this != TECHNICIAN

  /** Project geometry, data restore and slope imports. */
  val canManageProjectSettings: Boolean
    get() = this == ENGINEER

  companion object {
    /** Unknown keys fall back to the least-privileged role. */
    fun fromKey(key: String?): UserRole = entries.firstOrNull { it.storageKey == key } ?: TECHNICIAN
  }
}

data class UserSession(val name: String, val role: UserRole)