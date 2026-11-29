package com.example.ui.theme

internal object ReportTranslations {
  val values: Map<String, String> =
    mapOf(
      // Units, spreadsheet headings, and table labels
      "m" to "م",
      "cm" to "سم",
      "Line" to "الخط",
      "Slope" to "الميل",
      "Direction" to "الاتجاه",
      "E" to "E",
      "Ext" to "خارجي",
      "EXT" to "EXT",
      "Symbol key" to "مفتاح الرموز",
      "Row / line" to "الصف / الخط",
      "Distance between" to "المسافة بين",
      "Value" to "القيمة",
      "Allowed range" to "النطاق المسموح",
      "Status" to "الحالة",
      "Fixed slope" to "الميل الثابت",
      "Actual slope" to "الميل الفعلي",
      "Pile" to "البايل",
      "Type" to "النوع",
      "Note" to "الملاحظة",
      "Above limit" to "أعلى من الحد",
      "Below limit" to "أقل من الحد",
      "Reversed direction" to "اتجاه معكوس",
      "Row %1\$d" to "الصف %1\$d",
      "Page %1\$d" to "الصفحة %1\$d",
      "Page %1\$d of %2\$d" to "الصفحة %1\$d من %2\$d",
      "Circle sheet · Distances in meters" to "ورقة المخطط الدائري · المسافات بالمتر",

      // Report sections and status labels
      "Actual" to "فعلي",
      "Center slope" to "ميل المركز",
      "Center slope tasks" to "مهام ميل المركز",
      "Distance and pile movement tasks" to "مهام المسافات وتحريك البايلات",
      "Distance compliance" to "الامتثال لحدود المسافات",
      "Distance limit warning" to "تحذير من حدود المسافات",
      "Distances are within limits" to "المسافات ضمن الحدود",
      "Distances after movement" to "المسافات بعد الحركة",
      "Distances after movement:" to "المسافات بعد الحركة:",
      "Distances outside limits" to "مسافات خارج الحدود",
      "Distances recorded without limits" to "مسافات مسجلة بدون حدود",
      "Fully ready lines" to "خطوط جاهزة بالكامل",
      "Quick insights" to "ملاحظات سريعة",
      "Non-conformance" to "عدم المطابقة",
      "Non-conformance report" to "تقرير عدم المطابقة",
      "Reversed center slope" to "ميل مركز معكوس",
      "Reversed slope" to "ميل معكوس",
      "Missing signatures" to "توقيعات ناقصة",
      "Limits not configured" to "الحدود غير مضبوطة",
      "Matching" to "مطابق",
      "Reversed" to "معكوس",
      "Low" to "منخفض",
      "High" to "مرتفع",
      "No limit" to "لا يوجد حد",
      "No actual" to "لا يوجد ميل فعلي",
      "Fixed recorded" to "الميل الثابت مسجل",
      "Not recorded" to "غير مسجل",
      "Not checked" to "لم يُفحص",
      "Not started" to "لم يبدأ",
      "In progress" to "قيد التنفيذ",
      "Ready for handover status" to "جاهز للتسليم",
      "Open points" to "نقاط مفتوحة",
      "Requires action" to "يتطلب إجراءً",
      "Total items" to "إجمالي البنود",
      "Result" to "النتيجة",
      "cases" to "حالات",
      "continued" to "متابعة",
      "distance" to "مسافة",
      "line" to "خط",
      "pile" to "بايل",

      // Counts, summaries, and compliance messages
      "%1\$d points" to "%1\$d نقطة",
      "%1\$d piles" to "%1\$d بايل",
      "%1\$d lines" to "%1\$d خط",
      "%1\$d distances" to "%1\$d مسافة",
      "%1\$d actual slopes" to "%1\$d ميل فعلي",
      "%1\$d fixed slopes" to "%1\$d ميل ثابت",
      "%1\$d cases" to "%1\$d حالة",
      "%1\$d items" to "%1\$d بند",
      "%1\$d / %2\$d distances recorded" to "%1\$d / %2\$d مسافة مسجلة",
      "%1\$s of %2\$d piles" to "%1\$s من %2\$d بايل",
      "%1\$s of %2\$d lines" to "%1\$s من %2\$d خط",
      "out of %1\$d piles" to "من أصل %1\$d بايل",
      "Total %1\$d notes" to "إجمالي %1\$d ملاحظة",
      "0 %1\$s" to "0 %1\$s",
      "Recorded distances: %1\$d" to "المسافات المسجلة: %1\$d",
      "Recorded distances: %1\$d · Movement comments: %2\$d" to
        "المسافات المسجلة: %1\$d · تعليقات الحركة: %2\$d",
      "Non-adjacent distances: %1\$s" to "المسافات غير المتجاورة: %1\$s",
      "%1\$s: P%2\$d→P%3\$d = %4\$s %5\$s" to "%1\$s: P%2\$d→P%3\$d = %4\$s %5\$s",
      "Distances %1\$d · Slope %2\$d · Signature %3\$d" to
        "المسافات %1\$d · الميل %2\$d · التوقيع %3\$d",
      "Actual slope %1\$d / %2\$d lines" to "الميل الفعلي %1\$d / %2\$d خط",
      "Handover readiness %1\$s — %2\$d piles ready out of %3\$d." to
        "جاهزية التسليم %1\$s — %2\$d بايل جاهز من أصل %3\$d.",
      "Lowest readiness: R%1\$d at %2\$s (%3\$d/%4\$d)." to
        "أقل جاهزية: R%1\$d عند %2\$s (%3\$d/%4\$d).",
      "Most frequent comment: %1\$s (%2\$d)." to "التعليق الأكثر تكرارًا: %1\$s (%2\$d).",
      "Items requiring action: %1\$d (%2\$d distances · %3\$d slope · %4\$d signatures)." to
        "بنود تتطلب إجراءً: %1\$d (مسافات: %2\$d · ميل: %3\$d · توقيعات: %4\$d).",
      "All distances are within limits" to "جميع المسافات ضمن الحدود",
      "All recorded distances are within limits" to "جميع المسافات المسجلة ضمن الحدود",
      "All recorded distances are within limits." to "جميع المسافات المسجلة ضمن الحدود.",
      "No distances recorded" to "لا توجد مسافات مسجلة",
      "No distances are recorded yet." to "لا توجد مسافات مسجلة بعد.",
      "No non-conformance items are recorded." to "لا توجد بنود عدم مطابقة مسجلة.",
      "No comments are recorded in this block yet." to "لا توجد تعليقات مسجلة في هذا البلوك بعد.",
      "No comments are recorded in this scope." to "لا توجد تعليقات مسجلة في هذا النطاق.",
      "No instructions or tasks are recorded for this line." to
        "لا توجد تعليمات أو مهام مسجلة لهذا الخط.",
      "No reversed center slopes" to "لا توجد ميول مركزية معكوسة",
      "No missing signatures" to "لا توجد توقيعات ناقصة",
      "Distance limits are not configured for compliance checking" to
        "حدود المسافات غير مضبوطة للتحقق من الامتثال",
      "Distance limits are not configured — compliance checking is unavailable." to
        "حدود المسافات غير مضبوطة — يتعذر التحقق من الامتثال.",
      "%1\$d distances are outside the allowed limits." to
        "%1\$d من المسافات خارج الحدود المسموح بها.",
      "%1\$d distances are not recorded yet." to "%1\$d من المسافات لم تُسجّل بعد.",
      "%1\$d recorded distances have no configured limits." to
        "%1\$d من المسافات المسجلة بلا حدود مضبوطة.",
      "%1\$d distances outside limits" to "%1\$d مسافة خارج الحدود",
      "Automatic report from site data — every item below requires action or approval." to
        "تقرير تلقائي من بيانات الموقع — كل بند أدناه يتطلب إجراءً أو اعتمادًا.",
      "Automatic report from site data — there are no open items; the block is ready for approval." to
        "تقرير تلقائي من بيانات الموقع — لا توجد بنود مفتوحة؛ البلوك جاهز للاعتماد.",

      // Slope legends and adjustment instructions
      "Slope degrees — %1\$s beside the line number and %2\$s beside the center (P7 Ext / P6)" to
        "درجات الميل — %1\$s بجانب رقم الخط و%2\$s بجانب المركز (P7 خارجي / P6)",
      "Center · %1\$s" to "المركز · %1\$s",
      "Slope Degrees (%1\$d)" to "درجات الميل (%1\$d)",
      "Fixed %1\$s" to "الثابت %1\$s",
      "Center slope matches (Fixed %1\$s)" to "ميل المركز مطابق (الثابت %1\$s)",
      "The actual reading =%1\$s° matches and needs no adjustment." to
        "القراءة الفعلية =%1\$s° مطابقة؛ لا حاجة إلى تعديل.",
      "Adjust center slope (Fixed %1\$s / Actual %2\$s°)" to
        "اضبط ميل المركز (الثابت %1\$s / الفعلي %2\$s°)",
      "Slope difference %1\$s°" to "فرق الميل %1\$s°",
      "Actual center slope is not entered for this line (from point P%1\$d)." to
        "لم يُدخل ميل المركز الفعلي لهذا الخط (من النقطة P%1\$d).",
      "There is no fixed slope for this line to compare." to
        "لا يوجد ميل ثابت لهذا الخط لإجراء المقارنة.",
      "✓ Center slope matches: no adjustment needed." to
        "✓ ميل المركز مطابق: لا حاجة إلى تعديل.",
      "Center slope %1\$s with difference %2\$s° ≈ %3\$s cm. To adjust it without moving P%4\$d:\n" to
        "ميل المركز %1\$s بفرق %2\$s° ≈ %3\$s سم. لضبطه دون تحريك P%4\$d:\n",
      "Center slope %1\$s with difference %2\$s° — enter distances P%3\$d→P%4\$d and P%4\$d→P%5\$d to calculate the adjustment in cm." to
        "ميل المركز %1\$s بفرق %2\$s° — أدخل المسافتين P%3\$d→P%4\$d وP%4\$d→P%5\$d لحساب مقدار الضبط بالسم.",
      "Increase P%1\$d–P%2\$d by %3\$s cm and decrease P%2\$d–P%4\$d by the same amount" to
        "زد المسافة P%1\$d–P%2\$d بمقدار %3\$s سم وقلّل المسافة P%2\$d–P%4\$d بالمقدار نفسه",
      "Decrease P%1\$d–P%2\$d by %3\$s cm and increase P%2\$d–P%4\$d by the same amount" to
        "قلّل المسافة P%1\$d–P%2\$d بمقدار %3\$s سم وزد المسافة P%2\$d–P%4\$d بالمقدار نفسه",
      "⚠ Adjusting distances is not enough (center slope %1\$s with difference %2\$s°): move P%3\$d only by %4\$s cm, with %5\$s" to
        "⚠ ضبط المسافات وحده لا يكفي (ميل المركز %1\$s بفرق %2\$s°): حرّك P%3\$d فقط بمقدار %4\$s سم، و%5\$s",
      "or the reverse" to "أو العكس",
      "✓ Within limits." to "✓ ضمن الحدود.",

      // Movement and distance instructions
      " (Center — worst case)" to " (المركز — أسوأ حالة)",
      "away from P%1\$d" to "بعيدًا عن P%1\$d",
      "toward P%1\$d" to "نحو P%1\$d",
      "• Move %1\$s cm P%2\$d (%3\$s · %4\$s)%5\$s" to
        "• حرّك %1\$s سم P%2\$d (%3\$s · %4\$s)%5\$s",
      "Move %1\$s cm P%2\$d (%3\$s %4\$s)" to "حرّك %1\$s سم P%2\$d (%3\$s %4\$s)",
      "Move %1\$s %2\$s %3\$s %4\$s" to "حرّك %1\$s %2\$s %3\$s %4\$s",
      "Move toward %1\$s%2\$s %3\$s" to "تحريك لل%1\$s%2\$s %3\$s",
      "Movement direction: %1\$s%2\$s" to "اتجاه الحركة: %1\$s%2\$s",
      "Movement instructions (automatically added to the report):" to
        "تعليمات الحركة (تُضاف تلقائيًا إلى التقرير):",
      "Automatically calculated movement from the recorded distances" to
        "حركة محسوبة تلقائيًا من المسافات المسجلة",
      "Movement recorded manually on the pile" to "حركة مسجلة يدويًا على البايل",
      "Enter at least one distance to show movement instructions and add them automatically to reports." to
        "أدخل مسافة واحدة على الأقل لعرض تعليمات الحركة وإضافتها تلقائيًا إلى التقارير.",
      "Set fixed limits from ⚙ Limits to show movement instructions and add them automatically." to
        "اضبط الحدود الثابتة من ⚙ الحدود لعرض تعليمات الحركة وإضافتها تلقائيًا.",
      "Set fixed limits from ⚙ Limits to calculate movement instructions in cm." to
        "اضبط الحدود الثابتة من ⚙ الحدود لحساب تعليمات الحركة بالسم.",
      "✓ Entered distances (%1\$d of %2\$d) are within limits." to
        "✓ المسافات المدخلة (%1\$d من %2\$d) ضمن الحدود.",
      "All entered distances (%1\$d of %2\$d) are within limits and need no movement." to
        "جميع المسافات المدخلة (%1\$d من %2\$d) ضمن الحدود ولا تحتاج إلى حركة.",
      "✓ Entered distances are within limits." to "✓ المسافات المدخلة ضمن الحدود.",
      "⚠ Distances are too far from the limits; review the measurements." to
        "⚠ المسافات بعيدة جدًا عن الحدود؛ راجع القياسات.",
      "Entered distances are too far from the allowed limits (±30 cm) — review the measurements." to
        "المسافات المدخلة بعيدة جدًا عن الحدود المسموح بها (±30 سم) — راجع القياسات.",
      "P%1\$d → P%2\$d: %3\$s %4\$s ⇐ %5\$s %4\$s" to
        "P%1\$d → P%2\$d: %3\$s %4\$s ⇐ %5\$s %4\$s",

      // Pile tasks and note details
      "Shift" to "إزاحة",
      "Drill down" to "احفر لأسفل",
      "Drill down with DTH" to "احفر لأسفل باستخدام DTH",
      "Drill with DTH" to "احفر باستخدام DTH",
      "Shift pile (DTH drilling)" to "حرّك البايل (الحفر بطريقة DTH)",
      "Auger drilling" to "احفر بالمثقاب",
      "Sign pile" to "وقّع البايل",
      "Shift alignment" to "اضبط المحاذاة",
      "Adjust level" to "اضبط المستوى",
      "Prepare pile for concrete" to "جهّز البايل للخرسانة",
      "Shift pile (distance)" to "حرّك البايل (وفق المسافة)",
      "Ready for handover" to "جهّز البايل للتسليم",
      "Ready for Handover (Auto) (%1\$d)" to "جاهز للتسليم (تلقائي) (%1\$d)",
      "Signed" to "تم التوقيع",
      "Unsigned" to "غير موقّع",
      "Awaiting supervisor signature" to "بانتظار توقيع المشرف",
      "Active without additional details" to "نشط بدون تفاصيل إضافية",
      "Recorded without an additional note" to "مسجل بدون ملاحظة إضافية",
      "Instructions %1\$s" to "تعليمات %1\$s",
      "Instructions for %1\$s" to "تعليمات %1\$s",

      // Sign-off
      "Prepared by" to "أعدّه",
      "Reviewed by" to "راجعه",
      "Approved by" to "اعتمده",
      "Name / signature / date" to "الاسم / التوقيع / التاريخ",
    )
}
