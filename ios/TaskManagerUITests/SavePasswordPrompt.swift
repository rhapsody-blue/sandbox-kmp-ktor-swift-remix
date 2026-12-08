import XCTest

extension XCUIApplication {
    /// After a sign-in, iOS may offer to save the password in a system sheet (in the simulator's own
    /// language, whatever the app's), which covers the app until it is answered. Taps "Not Now" if it
    /// shows up within `timeout`.
    func dismissSavePasswordPrompt(timeout: TimeInterval = 5) {
        let labels = ["Not Now", "今はしない"]
        let springboard = XCUIApplication(bundleIdentifier: "com.apple.springboard")
        let deadline = Date().addingTimeInterval(timeout)
        repeat {
            for container in [self, springboard] {
                let button = container.buttons.matching(NSPredicate(format: "label IN %@", labels)).firstMatch
                if button.exists {
                    // The sheet is a remote view: an element tap doesn't reach it, a tap at its position does.
                    let frame = button.frame
                    container.coordinate(withNormalizedOffset: .zero)
                        .withOffset(CGVector(dx: frame.midX, dy: frame.midY))
                        .tap()
                    // Taps during the sheet's dismissal are lost.
                    _ = button.waitForNonExistence(timeout: 5)
                    return
                }
            }
            Thread.sleep(forTimeInterval: 0.25)
        } while Date() < deadline
    }
}
