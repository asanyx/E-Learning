package com.example.elearning.domain.notifications

sealed interface DeepLinkAction {
    data class OpenCourse(val id: String) : DeepLinkAction
    data object WaitForLogin : DeepLinkAction
    data object ShowUnavailable : DeepLinkAction
    data object None : DeepLinkAction
}

fun resolveDeepLink(pendingCourseId: String?, isLoggedIn: Boolean, courseExists: Boolean): DeepLinkAction = when {
    pendingCourseId == null -> DeepLinkAction.None
    !isLoggedIn -> DeepLinkAction.WaitForLogin
    courseExists -> DeepLinkAction.OpenCourse(pendingCourseId)
    else -> DeepLinkAction.ShowUnavailable
}
