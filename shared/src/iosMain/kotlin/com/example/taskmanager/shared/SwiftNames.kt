package com.example.taskmanager.shared

// Swift export drops Kotlin properties named `description` (they clash with
// Swift's CustomStringConvertible), so iOS reads them under another name.

/** [TaskItem.description] for Swift. */
val TaskItem.descriptionText: String? get() = description
