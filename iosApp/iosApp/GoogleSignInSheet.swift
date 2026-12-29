import FirebaseCore
import GoogleSignIn
import Shared
import UIKit

/// Google sign-in on iOS: opens Google's page and returns the tokens for Firebase.
final class GoogleSignInSheet: GoogleIdTokenProvider {
    @MainActor
    func request() async throws -> GoogleIdToken {
        guard let clientID = FirebaseApp.app()?.options.clientID, let screen = UIApplication.shared.topScreen else {
            return GoogleIdTokenFailed(message: "Google sign-in is not set up")
        }
        let google = GIDSignIn.sharedInstance
        google.configuration = GIDConfiguration(clientID: clientID)
        // Firebase keeps the session, so Google's own copy of it is not needed.
        defer { google.signOut() }
        do {
            let user = try await google.signIn(withPresenting: screen).user
            guard let idToken = user.idToken?.tokenString else { return GoogleIdTokenFailed(message: "No ID token") }
            return GoogleIdTokenOk(idToken: idToken, accessToken: user.accessToken.tokenString)
        } catch let error as GIDSignInError where error.code == .canceled {
            return GoogleIdTokenCancelled.shared
        } catch let error as NSError {
            return error.domain == NSURLErrorDomain ? GoogleIdTokenNoNetwork.shared : GoogleIdTokenFailed(message: error.localizedDescription)
        }
    }
}

extension UIApplication {
    /// The window on screen.
    var keyWindow: UIWindow? {
        connectedScenes.compactMap { ($0 as? UIWindowScene)?.windows.first(where: \.isKeyWindow) }.first
    }

    /// The view controller a sheet can open over.
    var topScreen: UIViewController? {
        var screen = keyWindow?.rootViewController
        while let next = screen?.presentedViewController { screen = next }
        return screen
    }
}
