import SwiftUI
import ComposeApp

/// English until someone chooses. iOS picks the language and the direction before the first screen,
/// so this has to come before the app itself.
@main
enum Start {
    static func main() {
        let defaults = UserDefaults.standard
        let hasChosen = defaults.dictionaryRepresentation().keys.contains { $0.hasPrefix("selected_app_language") }
        if !hasChosen { defaults.set(["en"], forKey: "AppleLanguages") }
        iOSApp.main()
    }
}

struct iOSApp: App {
    @UIApplicationDelegateAdaptor(OrientationLockAppDelegate.self) private var appDelegate

    var body: some Scene {
        WindowGroup {
            ContentView()
                .preferredColorScheme(.dark)
                .onOpenURL { url in
                    AppUrlBridgeKt.handleAppUrl(url: url.absoluteString)
                }
        }
    }
}
