import FirebaseCore
import GoogleSignIn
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
                // Google's page hands the sign-in back through the app's URL scheme.
                .onOpenURL { GIDSignIn.sharedInstance.handle($0) }
        }
    }
}

private struct ComposeView: UIViewControllerRepresentable {
    func makeUIViewController(context: Context) -> UIViewController {
        MainViewControllerKt.MainViewController(googleIdTokens: GoogleSignInSheet(), apple: AppleSignInSheet())
    }

    func updateUIViewController(_ controller: UIViewController, context: Context) {}
}
