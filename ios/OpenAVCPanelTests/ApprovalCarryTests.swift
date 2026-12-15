import XCTest
@testable import OpenAVCPanel

/// Mirrors `ApprovalCarryTest.kt` case for case: the two apps decide the same
/// way whether a panel paired again keeps its approval.
final class ApprovalCarryTests: XCTestCase {

    private let pin = Data([0x30, 0x82, 0x01, 0x0a])
    private let otherPin = Data([0x30, 0x82, 0x02, 0x0b])

    private func server(
        host: String, port: Int = 8080, scheme: String = "http", instanceId: String = "1a2b-3c4d"
    ) -> ServerInfo {
        ServerInfo(
            name: "Lobby", instanceId: instanceId, host: host, port: port, version: "0.42.0",
            panelUrl: "\(scheme)://\(host):\(port)/panel", scheme: scheme
        )
    }

    func testTheCookieIsNamedAsTheSystemNamesIt() {
        XCTAssertEqual(ApprovalCarry.cookieName(instanceId: "1a2b-3c4d_é"), "openavc_panel_1a2b3c4d")
    }

    func testPlainHttpToPlainHttpCarriesForTheSameSystem() {
        XCTAssertTrue(ApprovalCarry.carries(
            from: server(host: "10.0.0.5"), to: server(host: "10.0.0.9"), previousPin: nil, nextPin: nil
        ))
    }

    func testHttpsCarriesOnlyWhenTheNewAddressShowsTheSameCertificate() {
        let old = server(host: "10.0.0.5", port: 8443, scheme: "https")
        let new = server(host: "10.0.0.9", port: 8443, scheme: "https")
        XCTAssertTrue(ApprovalCarry.carries(from: old, to: new, previousPin: pin, nextPin: pin))
        XCTAssertFalse(ApprovalCarry.carries(from: old, to: new, previousPin: pin, nextPin: otherPin))
        XCTAssertFalse(ApprovalCarry.carries(from: old, to: new, previousPin: nil, nextPin: pin))
    }

    func testNothingCarriesFromPlainHttpToHttpsOrBack() {
        let http = server(host: "10.0.0.5")
        let https = server(host: "10.0.0.9", port: 8443, scheme: "https")
        XCTAssertFalse(ApprovalCarry.carries(from: http, to: https, previousPin: nil, nextPin: pin))
        XCTAssertFalse(ApprovalCarry.carries(
            from: server(host: "10.0.0.5", port: 8443, scheme: "https"), to: server(host: "10.0.0.9"),
            previousPin: pin, nextPin: nil
        ))
    }

    func testNothingCarriesToAnotherSystemTheSameAddressOrFromNothing() {
        let old = server(host: "10.0.0.5")
        XCTAssertFalse(ApprovalCarry.carries(
            from: old, to: server(host: "10.0.0.9", instanceId: "9f9f"), previousPin: nil, nextPin: nil
        ))
        XCTAssertFalse(ApprovalCarry.carries(
            from: server(host: "10.0.0.5", instanceId: ""), to: server(host: "10.0.0.9", instanceId: ""),
            previousPin: nil, nextPin: nil
        ))
        XCTAssertFalse(ApprovalCarry.carries(
            from: old, to: server(host: "10.0.0.5", port: 9090), previousPin: nil, nextPin: nil
        ))
        XCTAssertFalse(ApprovalCarry.carries(
            from: nil, to: server(host: "10.0.0.9"), previousPin: nil, nextPin: nil
        ))
    }

    func testTheCopyIsTheCookieTheSystemWouldHaveSet() throws {
        // Now: the system keeps a cookie at most 400 days from now, whatever
        // date it is given.
        let now = Date()
        let https = try XCTUnwrap(ApprovalCarry.cookie(
            "pd_abc.secret", for: server(host: "10.0.0.9", port: 8443, scheme: "https"), now: now
        ))
        XCTAssertEqual(https.name, "openavc_panel_1a2b3c4d")
        XCTAssertEqual(https.value, "pd_abc.secret")
        XCTAssertEqual(https.domain, "10.0.0.9")
        XCTAssertEqual(https.path, "/")
        XCTAssertTrue(https.isHTTPOnly)
        XCTAssertTrue(https.isSecure)
        XCTAssertEqual(https.sameSitePolicy, .sameSiteLax)
        let expires = try XCTUnwrap(https.expiresDate)
        XCTAssertEqual(expires.timeIntervalSince(now), 34_560_000, accuracy: 5)

        let http = try XCTUnwrap(ApprovalCarry.cookie("pd_abc.secret", for: server(host: "10.0.0.9"), now: now))
        XCTAssertFalse(http.isSecure)
    }

    func testTheHeldCookieIsTheOneForTheOldAddress() throws {
        let old = server(host: "10.0.0.5")
        let mine = try XCTUnwrap(ApprovalCarry.cookie("pd_old.secret", for: old))
        let elsewhere = try XCTUnwrap(ApprovalCarry.cookie("pd_x.secret", for: server(host: "10.0.0.7")))
        XCTAssertEqual(ApprovalCarry.held(for: old, in: [elsewhere, mine])?.value, "pd_old.secret")
        XCTAssertNil(ApprovalCarry.held(for: old, in: [elsewhere]))
    }

    func testTheUserAgentTagNamesTheAppAndTheDevice() {
        XCTAssertEqual(
            PanelIdentity.tag(version: "0.1.2", model: "iPad13,16"),
            "OpenAVCPanel/0.1.2 (iOS; iPad13,16)"
        )
        XCTAssertEqual(
            PanelIdentity.tag(version: "0.1 (2)", model: "iPad;(x)"),
            "OpenAVCPanel/0.12 (iOS; iPadx)"
        )
    }

    func testTheUserAgentTagIsPlainASCII() {
        XCTAssertEqual(
            PanelIdentity.tag(version: "0.1.2\u{03B2}", model: "iPad13,16\u{00E9}\u{00B2}"),
            "OpenAVCPanel/0.1.2 (iOS; iPad13,16)"
        )
    }
}
