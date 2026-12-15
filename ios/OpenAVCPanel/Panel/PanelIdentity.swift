import Foundation

/// What the app adds to its WebView's user agent: `OpenAVCPanel/<version>
/// (iOS; <model>)`. The server reads it to call an iPad an iPad (its WebView
/// otherwise reports a Mac) and to show the app's version beside the panel in
/// the Programmer. Android's `PanelIdentity.kt` writes the same tag.
enum PanelIdentity {

    /// The tag for this app on this device.
    static var userAgentTag: String {
        let version = Bundle.main.object(forInfoDictionaryKey: "CFBundleShortVersionString") as? String
        return tag(version: version ?? "", model: modelIdentifier())
    }

    /// The tag, in plain ASCII (a user agent is a header), with the characters
    /// that would end it taken out of each part.
    static func tag(version: String, model: String) -> String {
        "OpenAVCPanel/\(clean(version, keeping: versionCharacters)) (iOS; \(clean(model, keeping: nil)))"
    }

    /// The hardware model, such as `iPad13,16`; in the Simulator, the model it
    /// stands in for.
    static func modelIdentifier() -> String {
        if let simulated = ProcessInfo.processInfo.environment["SIMULATOR_MODEL_IDENTIFIER"] {
            return simulated
        }
        var system = utsname()
        uname(&system)
        return withUnsafeBytes(of: &system.machine) { raw in
            String(decoding: raw.prefix(while: { $0 != 0 }), as: UTF8.self)
        }
    }

    private static let versionCharacters = CharacterSet(
        charactersIn: "abcdefghijklmnopqrstuvwxyzABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789.+-"
    )

    private static func clean(_ text: String, keeping allowed: CharacterSet?) -> String {
        let kept = text.unicodeScalars.filter { scalar in
            if let allowed { return allowed.contains(scalar) }
            return (0x20...0x7E).contains(scalar.value) && !"();".unicodeScalars.contains(scalar)
        }
        return String(String.UnicodeScalarView(kept)).trimmingCharacters(in: .whitespaces)
    }
}
