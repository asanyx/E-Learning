package com.example.elearning.domain.notifications

private val courseIdPattern = Regex("[A-Za-z0-9_-]{1,64}")

fun parseCourseDeepLink(courseId: String?): String? = courseId?.takeIf(courseIdPattern::matches)

fun shouldRequestNotificationPermission(sdkInt: Int, isGranted: Boolean, alreadyAsked: Boolean) =
    sdkInt >= 33 && !isGranted && !alreadyAsked

fun truncate(text: String, maxLength: Int): String {
    require(maxLength >= 0)
    if (text.length <= maxLength) return text
    val end = if (maxLength > 0 && text[maxLength - 1].isHighSurrogate()) maxLength - 1 else maxLength
    return text.substring(0, end)
}
