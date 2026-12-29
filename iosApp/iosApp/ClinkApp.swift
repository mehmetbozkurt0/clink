import FirebaseCore
import Shared
import SwiftUI

@main
struct ClinkApp: App {
    init() {
        // The shared UI reads Firestore and Auth as soon as it starts.
        FirebaseApp.configure()
    }

    var body: some Scene {
        WindowGroup {
            // Compose keeps clear of the notch, the home indicator and the keyboard itself.
            ComposeView().ignoresSafeArea()
        }
    }
}

private struct ComposeView: UIViewControllerRepresentable {
    func makeUIViewController(context: Context) -> UIViewController {
        MainViewControllerKt.MainViewController()
    }

    func updateUIViewController(_ controller: UIViewController, context: Context) {}
}
