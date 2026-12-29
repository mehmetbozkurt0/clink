import AuthenticationServices
import CryptoKit
import FirebaseAuth
import Shared
import UIKit

/// Sign in with Apple: opens the system sheet and returns the token for Firebase.
final class AppleSignInSheet: NSObject, AppleSignIn {
    private var nonce = ""
    private var reply: ((AppleIdToken?, Error?) -> Void)?

    func request(completionHandler: @escaping (AppleIdToken?, Error?) -> Void) {
        // Apple signs the nonce's hash into the token and Firebase compares it, so a stolen token can't be used again.
        nonce = UUID().uuidString + UUID().uuidString
        reply = completionHandler
        let request = ASAuthorizationAppleIDProvider().createRequest()
        request.requestedScopes = [.fullName, .email]
        request.nonce = SHA256.hash(data: Data(nonce.utf8)).map { String(format: "%02x", $0) }.joined()
        let controller = ASAuthorizationController(authorizationRequests: [request])
        controller.delegate = self
        controller.presentationContextProvider = self
        controller.performRequests()
    }

    func revoke(authorizationCode: String) async throws -> KotlinBoolean {
        do {
            try await Auth.auth().revokeToken(withAuthorizationCode: authorizationCode)
            return true
        } catch {
            return false
        }
    }

    private func finish(_ token: AppleIdToken) {
        reply?(token, nil)
        reply = nil
    }
}

extension AppleSignInSheet: ASAuthorizationControllerDelegate {
    func authorizationController(controller: ASAuthorizationController, didCompleteWithAuthorization authorization: ASAuthorization) {
        guard let credential = authorization.credential as? ASAuthorizationAppleIDCredential,
              let idToken = credential.identityToken.flatMap({ String(data: $0, encoding: .utf8) }),
              let code = credential.authorizationCode.flatMap({ String(data: $0, encoding: .utf8) })
        else { return finish(AppleIdTokenFailed(message: "Incomplete Apple credential")) }
        let name = credential.fullName.map { PersonNameComponentsFormatter().string(from: $0) }
        finish(AppleIdTokenOk(idToken: idToken, rawNonce: nonce, authorizationCode: code, name: name))
    }

    func authorizationController(controller: ASAuthorizationController, didCompleteWithError error: Error) {
        let cancelled = (error as? ASAuthorizationError)?.code == .canceled
        finish(cancelled ? AppleIdTokenCancelled.shared : AppleIdTokenFailed(message: error.localizedDescription))
    }
}

extension AppleSignInSheet: ASAuthorizationControllerPresentationContextProviding {
    func presentationAnchor(for controller: ASAuthorizationController) -> ASPresentationAnchor {
        UIApplication.shared.keyWindow ?? ASPresentationAnchor()
    }
}
