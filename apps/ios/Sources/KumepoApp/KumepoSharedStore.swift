import Foundation

/// Shared Local-First Store for Kumepo iOS Main App, Siri AppIntents, Shortcuts, and Dynamic Island Live Activities.
/// Uses App Group `group.app.kumepo.mobile` when signed in Xcode, automatically falling back to `UserDefaults.standard`
/// in unsigned/SPM test environments so data is never lost.
public enum KumepoSharedConfig {
    public static let appGroupId = "group.app.kumepo.mobile"
    public static let storeKey = "kumepo.shared.snapshot.v2"
    public static let pendingVoiceCaptureKey = "kumepo.pending.voice_capture"
    public static let storeDidChangeNotification = Notification.Name("app.kumepo.sharedStoreDidChange")
}

public struct KumepoProject: Identifiable, Codable, Hashable, Sendable {
    public let id: String
    public var name: String
    public var description: String
    public var deadlineISO: String? // yyyy-MM-dd
    public var updatedAt: Date

    public init(
        id: String = "prj_\(UUID().uuidString.replacingOccurrences(of: "-", with: ""))",
        name: String,
        description: String = "",
        deadlineISO: String? = nil,
        updatedAt: Date = Date()
    ) {
        self.id = id
        self.name = name
        self.description = description
        self.deadlineISO = deadlineISO
        self.updatedAt = updatedAt
    }

    public var daysUntilDeadline: Int? {
        guard let iso = deadlineISO else { return nil }
        let fmt = DateFormatter()
        fmt.calendar = Calendar(identifier: .gregorian)
        fmt.locale = Locale(identifier: "en_US_POSIX")
        fmt.dateFormat = "yyyy-MM-dd"
        guard let target = fmt.date(from: iso) else { return nil }
        let cal = Calendar.current
        let startToday = cal.startOfDay(for: Date())
        let startTarget = cal.startOfDay(for: target)
        return cal.dateComponents([.day], from: startToday, to: startTarget).day
    }

    public var isOverdue: Bool {
        guard let d = daysUntilDeadline else { return false }
        return d < 0
    }

    public var isUrgentSoon: Bool {
        guard let d = daysUntilDeadline else { return false }
        return d >= 0 && d <= 3
    }
}

public struct KumepoTaskItem: Identifiable, Codable, Hashable, Sendable {
    public let id: String
    public var projectId: String?
    public var title: String
    public var description: String
    /// "open" | "in_progress" | "ai_suggested" | "done"
    public var status: String
    /// "high" | "medium" | "low" | "none"
    public var priority: String
    public var dueDateISO: String?
    public var version: Int
    public var updatedAt: Date

    public init(
        id: String = "tsk_\(UUID().uuidString.replacingOccurrences(of: "-", with: ""))",
        projectId: String? = nil,
        title: String,
        description: String = "",
        status: String = "open",
        priority: String = "medium",
        dueDateISO: String? = nil,
        version: Int = 1,
        updatedAt: Date = Date()
    ) {
        self.id = id
        self.projectId = projectId
        self.title = title
        self.description = description
        self.status = status
        self.priority = priority
        self.dueDateISO = dueDateISO
        self.version = version
        self.updatedAt = updatedAt
    }
}

public struct KumepoInspirationItem: Identifiable, Codable, Hashable, Sendable {
    public let id: String
    public var projectId: String?
    /// "text" | "voice" | "image"
    public var sourceType: String
    public var text: String
    public var createdAt: Date

    public init(
        id: String = "itm_\(UUID().uuidString.replacingOccurrences(of: "-", with: ""))",
        projectId: String? = nil,
        sourceType: String = "text",
        text: String,
        createdAt: Date = Date()
    ) {
        self.id = id
        self.projectId = projectId
        self.sourceType = sourceType
        self.text = text
        self.createdAt = createdAt
    }
}

public struct KumepoAgentSnapshot: Codable, Hashable, Sendable {
    public var connected: Bool
    public var runnerOnline: Bool
    public var runnerName: String?
    public var activeRunId: String?
    public var activeProjectName: String?
    public var activeRunTitle: String?
    public var activeRunStatus: String?
    public var progress: Double
    public var pendingApprovalId: String?
    public var pendingApprovalTool: String?
    public var pendingApprovalScope: String?
    public var pendingApprovalRisk: String?
    public var updatedAt: Date

    public init(
        connected: Bool = false,
        runnerOnline: Bool = false,
        runnerName: String? = nil,
        activeRunId: String? = nil,
        activeProjectName: String? = nil,
        activeRunTitle: String? = nil,
        activeRunStatus: String? = nil,
        progress: Double = 0,
        pendingApprovalId: String? = nil,
        pendingApprovalTool: String? = nil,
        pendingApprovalScope: String? = nil,
        pendingApprovalRisk: String? = nil,
        updatedAt: Date = Date()
    ) {
        self.connected = connected
        self.runnerOnline = runnerOnline
        self.runnerName = runnerName
        self.activeRunId = activeRunId
        self.activeProjectName = activeProjectName
        self.activeRunTitle = activeRunTitle
        self.activeRunStatus = activeRunStatus
        self.progress = progress
        self.pendingApprovalId = pendingApprovalId
        self.pendingApprovalTool = pendingApprovalTool
        self.pendingApprovalScope = pendingApprovalScope
        self.pendingApprovalRisk = pendingApprovalRisk
        self.updatedAt = updatedAt
    }
}

public struct KumepoPendingApprovalDecision: Codable, Hashable, Sendable {
    public let approvalId: String
    public let decision: String // "approve_once" | "deny"
    public let decidedAt: Date

    public init(approvalId: String, decision: String, decidedAt: Date = Date()) {
        self.approvalId = approvalId
        self.decision = decision
        self.decidedAt = decidedAt
    }
}

public struct KumepoWorkspaceSnapshot: Codable, Hashable, Sendable {
    public var planViewMode: String // "project" | "time"
    public var onboardingDone: Bool
    public var selectedProjectId: String?
    public var projects: [KumepoProject]
    public var tasks: [KumepoTaskItem]
    public var inspirations: [KumepoInspirationItem]
    public var agent: KumepoAgentSnapshot
    public var queuedApprovalDecisions: [KumepoPendingApprovalDecision]

    public init(
        planViewMode: String = "project",
        onboardingDone: Bool = false,
        selectedProjectId: String? = nil,
        projects: [KumepoProject] = [],
        tasks: [KumepoTaskItem] = [],
        inspirations: [KumepoInspirationItem] = [],
        agent: KumepoAgentSnapshot = KumepoAgentSnapshot(),
        queuedApprovalDecisions: [KumepoPendingApprovalDecision] = []
    ) {
        self.planViewMode = planViewMode
        self.onboardingDone = onboardingDone
        self.selectedProjectId = selectedProjectId
        self.projects = projects
        self.tasks = tasks
        self.inspirations = inspirations
        self.agent = agent
        self.queuedApprovalDecisions = queuedApprovalDecisions
    }
}

/// Thread-safe persistence bridge usable from App, AppIntents (Siri/Shortcuts), and Live Activity intents.
public final class KumepoSharedStore: @unchecked Sendable {
    public static let shared = KumepoSharedStore()

    private let lock = NSLock()
    private let defaults: UserDefaults
    private let encoder = JSONEncoder()
    private let decoder = JSONDecoder()

    public init(suiteName: String = KumepoSharedConfig.appGroupId) {
        self.defaults = UserDefaults(suiteName: suiteName) ?? UserDefaults.standard
        encoder.dateEncodingStrategy = .iso8601
        decoder.dateDecodingStrategy = .iso8601
    }

    public func loadSnapshot() -> KumepoWorkspaceSnapshot {
        lock.lock()
        defer { lock.unlock() }
        if let data = defaults.data(forKey: KumepoSharedConfig.storeKey),
           let snap = try? decoder.decode(KumepoWorkspaceSnapshot.self, from: data)
        {
            return ensureDefaultProject(in: snap)
        }
        return ensureDefaultProject(in: KumepoWorkspaceSnapshot())
    }

    @discardableResult
    public func mutate(_ transform: (inout KumepoWorkspaceSnapshot) -> Void) -> KumepoWorkspaceSnapshot {
        lock.lock()
        var snap: KumepoWorkspaceSnapshot
        if let data = defaults.data(forKey: KumepoSharedConfig.storeKey),
           let existing = try? decoder.decode(KumepoWorkspaceSnapshot.self, from: data)
        {
            snap = ensureDefaultProject(in: existing)
        } else {
            snap = ensureDefaultProject(in: KumepoWorkspaceSnapshot())
        }
        transform(&snap)
        snap = ensureDefaultProject(in: snap)
        if let encoded = try? encoder.encode(snap) {
            defaults.set(encoded, forKey: KumepoSharedConfig.storeKey)
        }
        lock.unlock()
        NotificationCenter.default.post(name: KumepoSharedConfig.storeDidChangeNotification, object: nil)
        return snap
    }

    public func setPendingVoiceCaptureRequested(_ requested: Bool) {
        lock.lock()
        defaults.set(requested, forKey: KumepoSharedConfig.pendingVoiceCaptureKey)
        lock.unlock()
    }

    public func consumePendingVoiceCaptureRequest() -> Bool {
        lock.lock()
        defer { lock.unlock() }
        let flag = defaults.bool(forKey: KumepoSharedConfig.pendingVoiceCaptureKey)
        if flag {
            defaults.set(false, forKey: KumepoSharedConfig.pendingVoiceCaptureKey)
        }
        return flag
    }

    @discardableResult
    public func captureInspiration(
        text: String,
        sourceType: String = "text",
        projectId: String? = nil,
        projectNameHint: String? = nil
    ) -> (item: KumepoInspirationItem, projectName: String?) {
        let cleaned = text.trimmingCharacters(in: .whitespacesAndNewlines)
        var resolvedProjectId = projectId
        var resolvedProjectName: String?
        var createdItem = KumepoInspirationItem(projectId: nil, sourceType: sourceType, text: cleaned)

        _ = mutate { snap in
            if resolvedProjectId == nil, let hint = projectNameHint?.trimmingCharacters(in: .whitespacesAndNewlines), !hint.isEmpty {
                if let match = snap.projects.first(where: { $0.name.localizedCaseInsensitiveContains(hint) }) {
                    resolvedProjectId = match.id
                    resolvedProjectName = match.name
                }
            }
            if resolvedProjectId == nil {
                resolvedProjectId = snap.selectedProjectId ?? snap.projects.first?.id
            }
            if let pid = resolvedProjectId {
                resolvedProjectName = snap.projects.first(where: { $0.id == pid })?.name
            }
            createdItem = KumepoInspirationItem(
                projectId: resolvedProjectId,
                sourceType: sourceType,
                text: cleaned
            )
            snap.inspirations.insert(createdItem, at: 0)
        }
        return (createdItem, resolvedProjectName)
    }

    @discardableResult
    public func createTodo(
        title: String,
        description: String = "",
        priority: String = "medium",
        dueDateISO: String? = nil,
        projectId: String? = nil,
        projectNameHint: String? = nil
    ) -> (task: KumepoTaskItem, projectName: String?) {
        let cleaned = title.trimmingCharacters(in: .whitespacesAndNewlines)
        var resolvedProjectId = projectId
        var resolvedProjectName: String?
        var createdTask = KumepoTaskItem(title: cleaned)

        _ = mutate { snap in
            if resolvedProjectId == nil, let hint = projectNameHint?.trimmingCharacters(in: .whitespacesAndNewlines), !hint.isEmpty {
                if let match = snap.projects.first(where: { $0.name.localizedCaseInsensitiveContains(hint) }) {
                    resolvedProjectId = match.id
                    resolvedProjectName = match.name
                }
            }
            if resolvedProjectId == nil {
                resolvedProjectId = snap.selectedProjectId ?? snap.projects.first?.id
            }
            if let pid = resolvedProjectId {
                resolvedProjectName = snap.projects.first(where: { $0.id == pid })?.name
            }
            createdTask = KumepoTaskItem(
                projectId: resolvedProjectId,
                title: cleaned,
                description: description,
                status: "open",
                priority: priority,
                dueDateISO: dueDateISO
            )
            snap.tasks.insert(createdTask, at: 0)
        }
        return (createdTask, resolvedProjectName)
    }

    public func queueApprovalDecision(approvalId: String, decision: String) {
        _ = mutate { snap in
            snap.queuedApprovalDecisions.removeAll { $0.approvalId == approvalId }
            snap.queuedApprovalDecisions.append(KumepoPendingApprovalDecision(approvalId: approvalId, decision: decision))
            if snap.agent.pendingApprovalId == approvalId {
                snap.agent.pendingApprovalId = nil
                snap.agent.pendingApprovalTool = nil
                snap.agent.pendingApprovalScope = nil
                snap.agent.pendingApprovalRisk = nil
                snap.agent.activeRunStatus = decision == "deny" ? "canceled" : "running"
                snap.agent.updatedAt = Date()
            }
        }
    }

    private func ensureDefaultProject(in snapshot: KumepoWorkspaceSnapshot) -> KumepoWorkspaceSnapshot {
        var copy = snapshot
        if copy.projects.isEmpty {
            let fmt = DateFormatter()
            fmt.calendar = Calendar(identifier: .gregorian)
            fmt.locale = Locale(identifier: "en_US_POSIX")
            fmt.dateFormat = "yyyy-MM-dd"
            let sampleDdl = Calendar.current.date(byAdding: .day, value: 5, to: Date()).map { fmt.string(from: $0) }
            let defaultProj = KumepoProject(
                id: "prj_local_main",
                name: "默认项目",
                description: "离线优先本地项目，可随时修改名称与 DDL",
                deadlineISO: sampleDdl
            )
            copy.projects = [defaultProj]
            copy.selectedProjectId = defaultProj.id
        } else if copy.selectedProjectId == nil {
            copy.selectedProjectId = copy.projects.first?.id
        }
        return copy
    }
}
