package com.example.elearning.domain.admin

fun shouldShowDevTools(isDebuggable: Boolean, isAdmin: Boolean) = isDebuggable && isAdmin

fun shouldShowAdminSection(isAdmin: Boolean) = isAdmin
