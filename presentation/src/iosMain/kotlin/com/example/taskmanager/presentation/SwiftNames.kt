package com.example.taskmanager.presentation

// Swift export drops Kotlin properties named `description` (they clash with
// Swift's CustomStringConvertible), so iOS reads them under another name.

/** [TaskFormState.description] for Swift. */
val TaskFormState.descriptionText: String get() = description
