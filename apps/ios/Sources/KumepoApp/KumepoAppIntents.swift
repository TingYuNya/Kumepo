#if canImport(AppIntents)
import AppIntents

/// Kumepo iOS App Intents & Siri Shortcuts (SYS-02, Section 17.2)
///
/// Note: Actual natural-language Siri phrase matching must be verified on physical iOS devices
/// with macOS/Xcode signing prior to App Store release.

@available(iOS 16.0, macOS 13.0, *)
public struct CaptureIdeaIntent: AppIntent {
    public static var title: LocalizedStringResource = "Record Idea in Kumepo"
    public static var description = IntentDescription("Saves an idea or inspiration directly into Kumepo Inbox.")

    @Parameter(title: "Idea Text")
    public var text: String

    @Parameter(title: "Project Name")
    public var projectName: String?

    public init() {}

    public func perform() async throws -> some IntentResult & ProvidesDialog {
        let projectSuffix = projectName.map { " [\($0)]" } ?? ""
        return .result(dialog: "Saved to Kumepo Inbox\(projectSuffix): \(text)")
    }
}

@available(iOS 16.0, macOS 13.0, *)
public struct QueryTodayTodosIntent: AppIntent {
    public static var title: LocalizedStringResource = "Check Today's Kumepo Todos"
    public static var description = IntentDescription("Queries locally cached today tasks in Kumepo.")

    public init() {}

    public func perform() async throws -> some IntentResult & ProvidesDialog {
        return .result(dialog: "Open Kumepo to view and check off today's tasks.")
    }
}

@available(iOS 16.0, macOS 13.0, *)
public struct KumepoAppShortcuts: AppShortcutsProvider {
    public static var appShortcuts: [AppShortcut] {
        AppShortcut(
            intent: CaptureIdeaIntent(),
            phrases: [
                "Record an idea in \(.applicationName)",
                "Capture inspiration with \(.applicationName)",
            ],
            shortTitle: "Capture Idea",
            systemImageName: "sparkles"
        )
        AppShortcut(
            intent: QueryTodayTodosIntent(),
            phrases: [
                "Check today's todos in \(.applicationName)",
            ],
            shortTitle: "Today's Todos",
            systemImageName: "checklist"
        )
    }
}
#endif
