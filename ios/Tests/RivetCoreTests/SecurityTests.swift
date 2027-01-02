import XCTest
#if canImport(FoundationNetworking)
import FoundationNetworking
#endif
@testable import RivetCore

final class SecurityTests: XCTestCase {
    func testDeepLinksRejectLookalikeDigitsAndTrailingNewlines() {
        XCTAssertTrue(DeepLinks.isAllowed("tickets/157"))
        XCTAssertFalse(DeepLinks.isAllowed("tickets/157\n"))
        XCTAssertFalse(DeepLinks.isAllowed("tickets/\u{FF11}\u{FF12}"))
        XCTAssertFalse(DeepLinks.isAllowed("tickets/\u{0663}"))
    }

    func testAPinnedCertificateIsOnlyAcceptedForItsOwnServer() {
        let leaf = Data([1, 2, 3])
        let pin = CertificateFingerprint.sha256(der: leaf)
        XCTAssertTrue(CertificatePin.accepts(host: "Host.example", pinnedHost: "host.example", leaf: leaf, pinned: pin))
        XCTAssertFalse(CertificatePin.accepts(host: "other.example", pinnedHost: "host.example", leaf: leaf, pinned: pin))
        XCTAssertFalse(CertificatePin.accepts(host: "host.example", pinnedHost: nil, leaf: leaf, pinned: pin))
        XCTAssertFalse(CertificatePin.accepts(host: "host.example", pinnedHost: "host.example", leaf: Data([9]), pinned: pin))
        XCTAssertFalse(CertificatePin.accepts(host: "host.example", pinnedHost: "host.example", leaf: leaf, pinned: nil))
    }

    func testAlertTextIsGenericWhenTheAppIsLocked() {
        let open = AlertText(type: "Ticket", message: "Acme: server down", appLocked: false)
        XCTAssertEqual(open.title, "Ticket")
        XCTAssertEqual(open.body, "Acme: server down")
        let locked = AlertText(type: "Ticket", message: "Acme: server down", appLocked: true)
        XCTAssertEqual(locked.title, "RivetMSP")
        XCTAssertEqual(locked.body, "New notification")
    }

    func testATransportRefusesABodyOverTheLimit() async throws {
        struct Big: HTTPTransport {
            func send(_ request: URLRequest) async throws -> (Data, HTTPURLResponse) {
                (Data(count: 11), HTTPURLResponse(url: request.url!, statusCode: 200, httpVersion: nil, headerFields: nil)!)
            }
        }
        let request = URLRequest(url: URL(string: "https://host.example/a")!)
        _ = try await Big().send(request, maxBytes: 11)
        do { _ = try await Big().send(request, maxBytes: 10); XCTFail("accepted an oversize body") } catch {}
    }
}
