// swift-format-ignore-file: AvoidRetroactiveConformances

import Presentation

// Swift export marks every Kotlin class non-Sendable, so the main actor can't await a ViewModel's
// `suspend` function (exported as a nonisolated `async` function) without a "sending ... risks
// causing data races" error. Kotlin ViewModels are safe to call from any thread: their state is in
// StateFlows and their work runs in viewModelScope on the main dispatcher. Only ViewModels go here.
// The conformances are retroactive by necessity (the types come from the Kotlin module), hence
// the swift-format exception above.
extension TaskListViewModel: @retroactive @unchecked Sendable {}
extension TaskDetailViewModel: @retroactive @unchecked Sendable {}
extension TaskFormViewModel: @retroactive @unchecked Sendable {}
extension AuthViewModel: @retroactive @unchecked Sendable {}
