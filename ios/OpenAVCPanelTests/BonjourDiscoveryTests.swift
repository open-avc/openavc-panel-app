import Network
import XCTest
@testable import OpenAVCPanel

/// The server list's browse comes back after iOS ends it.
///
/// iOS ends a Bonjour browse while the app is in the background, and a browser
/// it ended reports nothing more, so a server started meanwhile never appeared
/// until the app was closed and opened again.
@MainActor
final class BonjourDiscoveryTests: XCTestCase {

    private var made: [NWBrowser] = []

    private func discovery() -> BonjourDiscovery {
        BonjourDiscovery(browseAgainAfter: 0) { [unowned self] in
            let browser = BonjourDiscovery.newBrowser()
            self.made.append(browser)
            return browser
        }
    }

    private func waitUntil(_ done: () -> Bool) async throws {
        for _ in 0..<100 where !done() {
            try await Task.sleep(nanoseconds: 20_000_000)
        }
    }

    func testComingBackToTheForegroundStartsANewBrowse() {
        let discovery = discovery()
        discovery.start()
        discovery.restart()
        XCTAssertEqual(made.count, 2)
        discovery.stop()
    }

    func testABrowseThatEndedByItselfIsStartedAgain() async throws {
        let discovery = discovery()
        discovery.start()
        made[0].stateUpdateHandler?(.cancelled)
        try await waitUntil { made.count == 2 }
        XCTAssertEqual(made.count, 2)
        XCTAssertTrue(discovery.isSearching)
        discovery.stop()
    }

    func testAListNotOnScreenStartsNoBrowse() async throws {
        let discovery = discovery()
        discovery.restart()
        XCTAssertEqual(made.count, 0)

        discovery.start()
        discovery.stop()
        made[0].stateUpdateHandler?(.cancelled)
        try await Task.sleep(nanoseconds: 200_000_000)
        XCTAssertEqual(made.count, 1)
        XCTAssertFalse(discovery.isSearching)
    }

    func testTheEndOfABrowseAlreadyReplacedChangesNothing() async throws {
        let discovery = discovery()
        discovery.start()
        discovery.restart()
        made[0].stateUpdateHandler?(.cancelled)
        try await Task.sleep(nanoseconds: 200_000_000)
        XCTAssertEqual(made.count, 2)
        XCTAssertTrue(discovery.isSearching)
        discovery.stop()
    }
}
