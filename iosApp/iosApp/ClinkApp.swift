import FirebaseCore
import GoogleSignIn
import Shared
import SwiftUI

@main
struct ClinkApp: App {
    private let links = IncomingLinks()

    init() {
        // The shared UI reads Firestore and Auth as soon as it starts.
        FirebaseApp.configure()
    }

    var body: some Scene {
        WindowGroup {
            // Compose keeps clear of the notch, the home indicator and the keyboard itself.
            ComposeView(links: links).ignoresSafeArea()
                // Google's page handing the sign-in back, or an invite link, whether it starts the app or finds it running.
                .onOpenURL { url in
                    if !GIDSignIn.sharedInstance.handle(url) { links.receive(url: url.absoluteString) }
                }
        }
    }
}

private struct ComposeView: UIViewControllerRepresentable {
    let links: IncomingLinks

    func makeUIViewController(context: Context) -> UIViewController {
        MainViewControllerKt.MainViewController(googleIdTokens: GoogleSignInSheet(), apple: AppleSignInSheet(), incomingLinks: links)
    }

    func updateUIViewController(_ controller: UIViewController, context: Context) {}
}
