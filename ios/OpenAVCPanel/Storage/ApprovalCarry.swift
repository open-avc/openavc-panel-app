import Foundation
import Security
import WebKit

/// A panel paired again with the same system at a new address keeps its
/// approval, instead of showing the waiting screen until the Programmer
/// approves it a second time.
///
/// The approval is a cookie the system set for the address the panel opened
/// it at (`openavc_panel_<instance id>`), and a WebView sends a cookie only to
/// the address it came from. When the system the panel is paired with is the
/// one it was paired with before (the same instance id) at another address,
/// the cookie is copied to the new address before the panel opens it.
///
/// Only to an address that is the same system and no less safe: plain HTTP to
/// plain HTTP, where the approval crosses the network as readable text either
/// way; or HTTPS where the new address presented the very certificate pinned
/// for the old one, which only that system can do. Android's
/// `ApprovalCarry.kt` follows the same rule.
enum ApprovalCarry {

    /// How long the system's own approval cookie lasts, re-issued on use.
    static let cookieLifetime: TimeInterval = 34_560_000

    /// The approval cookie's name, as the system names it: its prefix and the
    /// instance id's letters and digits.
    static func cookieName(instanceId: String) -> String {
        "openavc_panel_" + String(instanceId.unicodeScalars.filter {
            CharacterSet.alphanumerics.contains($0) && $0.isASCII
        }.map(Character.init))
    }

    /// Whether the approval held for `previous` may go with the panel to
    /// `next`. `previousPin` and `nextPin` are the certificates pinned for
    /// each address (DER), nil where none is.
    static func carries(
        from previous: ServerInfo?, to next: ServerInfo, previousPin: Data?, nextPin: Data?
    ) -> Bool {
        guard let previous, !next.instanceId.isEmpty, previous.instanceId == next.instanceId,
              previous.host.lowercased() != next.host.lowercased()
        else { return false }
        if next.scheme == "https" {
            guard let previousPin, let nextPin else { return false }
            return previousPin == nextPin
        }
        return previous.scheme == "http"
    }

    /// The approval cookie `value` as `next` would have set it.
    static func cookie(_ value: String, for next: ServerInfo, now: Date = Date()) -> HTTPCookie? {
        var properties: [HTTPCookiePropertyKey: Any] = [
            .name: cookieName(instanceId: next.instanceId),
            .value: value,
            .domain: next.host,
            .path: "/",
            .expires: now.addingTimeInterval(cookieLifetime),
            HTTPCookiePropertyKey("HttpOnly"): "TRUE",
            .sameSitePolicy: HTTPCookieStringPolicy.sameSiteLax,
        ]
        if next.scheme == "https" {
            properties[.secure] = "TRUE"
        }
        return HTTPCookie(properties: properties)
    }

    /// The approval cookie the panel holds for `server`'s address, if any.
    static func held(for server: ServerInfo, in cookies: [HTTPCookie]) -> HTTPCookie? {
        let name = cookieName(instanceId: server.instanceId)
        let host = server.host.lowercased()
        return cookies.first { cookie in
            cookie.name == name && cookie.domain.lowercased().trimmingCharacters(in: ["."]) == host
        }
    }

    /// Copies the approval to `next` when :func:`carries` allows it. Runs
    /// before the panel opens `next`.
    @MainActor
    static func carry(
        from previous: ServerInfo?,
        to next: ServerInfo,
        cookieStore: WKHTTPCookieStore? = nil,
        trustStore: CertTrustStore = CertTrustStore()
    ) async {
        guard let previous else { return }
        let cookieStore = cookieStore ?? WKWebsiteDataStore.default().httpCookieStore
        let allowed = carries(
            from: previous, to: next,
            previousPin: pinned(previous, in: trustStore), nextPin: pinned(next, in: trustStore)
        )
        guard allowed else { return }
        let cookies = await withCheckedContinuation { done in
            cookieStore.getAllCookies { done.resume(returning: $0) }
        }
        guard let held = held(for: previous, in: cookies),
              let copy = cookie(held.value, for: next)
        else { return }
        await withCheckedContinuation { (done: CheckedContinuation<Void, Never>) in
            cookieStore.setCookie(copy) { done.resume() }
        }
    }

    /// The certificate pinned for `server`'s own address, as DER.
    private static func pinned(_ server: ServerInfo, in trustStore: CertTrustStore) -> Data? {
        guard server.scheme == "https",
              let certificate = trustStore.lookup(
                  instanceId: nil,
                  hostPort: CertTrustStore.hostPortKey(host: server.host, port: server.port)
              )
        else { return nil }
        return SecCertificateCopyData(certificate) as Data
    }
}
