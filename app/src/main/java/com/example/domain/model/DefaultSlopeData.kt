package com.example.domain.model

object DefaultSlopeData {
  val B85_ROWS: Map<Int, SlopeRowData> =
    mapOf(
      1 to
        SlopeRowData(
          values =
            listOf(
              88.5221, 88.6445, 88.7183, 88.7740, 88.8976, 88.9503, 89.0664, 89.0072, 88.8015,
              88.6990, 88.5461, 88.3856, 88.3118, 88.2714, 88.3487, 88.4846, 88.5051, 88.6580,
              88.9638, 89.2404, 89.3939, 89.7069, 89.7954, 89.9584, 89.9578, 89.9443, 89.9349,
              89.9074, 89.9179, 89.9232, 89.8335, 89.9437, 89.9795, 89.8441, 89.7398, 89.6430,
              89.4332, 89.1554, 89.0476, 88.9251, 88.7160, 88.5924, 88.7470, 88.8490, 88.9333,
              89.0001, 89.5774, 89.4133, 89.5504, 89.7228, 89.7532, 89.8329, 89.9109, 89.9168,
            ),
          directions = "NNNNNNNNNNNNNNNNNNNNNNNNSNNNNNNNSSSSSSSSSSSSSSSSSSSSSN",
        ),
      2 to
        SlopeRowData(
          values =
            listOf(
              89.8769, 89.9449, 89.9209, 89.7626, 89.6782, 89.6970, 89.6407, 89.5610, 89.5909,
              89.5375, 89.4572, 89.5504, 89.5258, 89.4666, 89.2299, 88.7869, 88.3932, 88.3598,
              88.4155, 88.2808, 88.0635, 87.8153, 87.7585, 87.9710, 88.4131, 88.9240, 89.2480,
              89.3893, 89.4191, 89.3494, 89.3435, 89.1425, 89.0482, 89.0259, 89.0160, 89.0617,
              89.1191, 89.1853, 89.3646, 89.4660, 89.5024, 89.8083, 89.6794, 89.4754, 89.5452,
              89.7609, 89.8593, 89.8605, 89.8869, 89.9027, 89.9261, 89.7444, 89.6448, 89.7204,
            ),
          directions = "SSNNNNNNNNNNNNNNNNNNNNNNNNNNNNNNNNNNNNNNNNSSSSSSSSNNNN",
        ),
      3 to
        SlopeRowData(
          values =
            listOf(
              89.8664, 89.9977, 89.7609, 89.4824, 89.3676, 89.3752, 89.3529, 89.2386, 89.3828,
              89.4379, 89.5200, 89.8031, 89.9859, 89.8611, 89.8453, 89.9853, 89.8640, 89.9062,
              89.9478, 89.8113, 89.7620, 89.6800, 89.6858, 89.9449, 89.6143, 89.0710, 88.8085,
              88.8695, 88.9169, 88.9193, 88.8771, 88.8800, 88.8783, 88.9538, 88.9814, 89.2222,
              89.4326, 89.6003, 89.7990, 89.9039, 89.6360, 89.6794, 89.9713, 89.9261, 89.7679,
              89.2287, 88.9070, 88.5074, 87.9886, 87.4549, 86.9537, 86.6184, 86.4227, 86.4221,
            ),
          directions = "NSSSSSSSSSSSNNNSSSSSSSSSNNNNNNNNNNNNNNNSSSNNSSSSSSSSSS",
        ),
    )

  fun merge(userImported: Map<String, Map<Int, SlopeRowData>>): Map<String, Map<Int, SlopeRowData>> {
    val result = mutableMapOf<String, MutableMap<Int, SlopeRowData>>()
    result["B85"] = B85_ROWS.toMutableMap()
    userImported.forEach { (block, rows) ->
      val existing = result.getOrPut(block) { mutableMapOf() }
      rows.forEach { (row, data) -> existing[row] = data }
    }
    return result
  }
}
