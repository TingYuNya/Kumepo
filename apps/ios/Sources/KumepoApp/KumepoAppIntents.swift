#if canImport(AppIntents)
import AppIntents
import Foundation
import SwiftUI

/// Kumepo iOS Siri Voice Assistant, Shortcuts, Action Button & Live Activity Intents (iOS 17+, Section 17.2)
///
/// All intents operate against the real `KumepoSharedStore` (App Group `group.app.kumepo.mobile`)
/// and sync cleanly with Dynamic Island Live Activities — never fabricating Agent status or logs.

@available(iOS 17.0, macOS 14.0, *)
public enum KumepoPriorityAppEnum: String, AppEnum {
    case high
    case medium
    case low

    public static var typeDisplayRepresentation: TypeDisplayRepresentation = "任务优先级"
    public static var caseDisplayRepresentations: [KumepoPriorityAppEnum: DisplayRepresentation] = [
        .high: DisplayRepresentation(title: "高优先级", subtitle: "珊瑚红高亮卡片"),
        .medium: DisplayRepresentation(title: "常规优先级", subtitle: "标准实心待办卡片"),
        .low: DisplayRepresentation(title: "低优先级", subtitle: "轻松跟进"),
    ]
}

@available(iOS 17.0, macOS 14.0, *)
public struct KumepoProjectEntity: AppEntity {
    public static var typeDisplayRepresentation: TypeDisplayRepresentation = "Kumepo 项目"
    public static var defaultQuery = KumepoProjectQuery()

    public let id: String
    public let name: String
    public let deadlineISO: String?

    public var displayRepresentation: DisplayRepresentation {
        if let ddl = deadlineISO {
            return DisplayRepresentation(title: "\(name)", subtitle: "DDL · \(ddl)")
        }
        return DisplayRepresentation(title: "\(name)")
    }

    public init(id: String, name: String, deadlineISO: String? = nil) {
        self.id = id
        self.name = name
        self.deadlineISO = deadlineISO
    }
}

@available(iOS 17.0, macOS 14.0, *)
public struct KumepoProjectQuery: EntityStringQuery {
    public init() {}

    public func entities(for identifiers: [String]) async throws -> [KumepoProjectEntity] {
        let projects = KumepoSharedStore.shared.loadSnapshot().projects
        let idSet = Set(identifiers)
        return projects
            .filter { idSet.contains($0.id) }
            .map { KumepoProjectEntity(id: $0.id, name: $0.name, deadlineISO: $0.deadlineISO) }
    }

    public func entities(matching string: String) async throws -> [KumepoProjectEntity] {
        let q = string.trimmingCharacters(in: .whitespacesAndNewlines)
        let projects = KumepoSharedStore.shared.loadSnapshot().projects
        return projects
            .filter { q.isEmpty || $0.name.localizedCaseInsensitiveContains(q) }
            .map { KumepoProjectEntity(id: $0.id, name: $0.name, deadlineISO: $0.deadlineISO) }
    }

    public func suggestedEntities() async throws -> [KumepoProjectEntity] {
        KumepoSharedStore.shared.loadSnapshot().projects
            .map { KumepoProjectEntity(id: $0.id, name: $0.name, deadlineISO: $0.deadlineISO) }
    }
}

// MARK: - 1. 语音记灵感（自动置顶蜂蜜黄虚线卡片）

@available(iOS 17.0, macOS 14.0, *)
public struct CaptureIdeaIntent: AppIntent {
    public static var title: LocalizedStringResource = "在 Kumepo 记一条灵感"
    public static var description = IntentDescription("通过 Siri 或快捷指令快速保存一条蜂蜜黄灵感卡片，自动置顶到项目列表最上方。")

    @Parameter(title: "灵感内容", requestValueDialog: IntentDialog("想记下什么灵感？"))
    public var text: String

    @Parameter(title: "所属项目")
    public var project: KumepoProjectEntity?

    public init() {}

    public init(text: String, project: KumepoProjectEntity? = nil) {
        self.text = text
        self.project = project
    }

    public func perform() async throws -> some IntentResult & ProvidesDialog & ShowsSnippetView {
        let saved = KumepoSharedStore.shared.captureInspiration(
            text: text,
            sourceType: "voice",
            projectId: project?.id,
            projectNameHint: project?.name
        )
        let projLabel = saved.projectName ?? "当前项目"
        return .result(
            dialog: IntentDialog("已将灵感置顶到「\(projLabel)」：\(saved.item.text)"),
            view: SiriInspirationSnippetView(projectName: projLabel, text: saved.item.text)
        )
    }
}

// MARK: - 2. 语音新建待办卡片

@available(iOS 17.0, macOS 14.0, *)
public struct CreateTodoIntent: AppIntent {
    public static var title: LocalizedStringResource = "在 Kumepo 新建待办"
    public static var description = IntentDescription("通过 Siri 语音或快捷指令直接向指定项目添加一张正式待办卡片。")

    @Parameter(title: "待办标题", requestValueDialog: IntentDialog("这条待办要做什么？"))
    public var title: String

    @Parameter(title: "所属项目")
    public var project: KumepoProjectEntity?

    @Parameter(title: "优先级", default: .medium)
    public var priority: KumepoPriorityAppEnum

    public init() {}

    public func perform() async throws -> some IntentResult & ProvidesDialog & ShowsSnippetView {
        let created = KumepoSharedStore.shared.createTodo(
            title: title,
            priority: priority.rawValue,
            projectId: project?.id,
            projectNameHint: project?.name
        )
        let projLabel = created.projectName ?? "默认项目"
        return .result(
            dialog: IntentDialog("已在「\(projLabel)」新建待办：\(created.task.title)"),
            view: SiriTodoSnippetView(projectName: projLabel, title: created.task.title, isHighPriority: priority == .high)
        )
    }
}

// MARK: - 3. 一键启动端侧语音速记（支持 Action Button / 锁屏 / 灵动岛）

@available(iOS 17.0, macOS 14.0, *)
public struct StartVoiceCaptureIntent: AppIntent {
    public static var title: LocalizedStringResource = "开始 Kumepo 语音速记"
    public static var description = IntentDescription("立刻打开 Kumepo 离线录音并点亮灵动岛录音状态。")
    public static var openAppWhenRun: Bool = true

    public init() {}

    @MainActor
    public func perform() async throws -> some IntentResult & ProvidesDialog {
        KumepoSharedStore.shared.setPendingVoiceCaptureRequested(true)
        #if canImport(ActivityKit) && os(iOS)
        let snap = KumepoSharedStore.shared.loadSnapshot()
        let projectName = snap.projects.first(where: { $0.id == snap.selectedProjectId })?.name ?? "Kumepo"
        KumepoLiveActivityManager.shared.startRecording(projectName: projectName)
        #endif
        return .result(dialog: IntentDialog("已开始 Kumepo 离线语音速记。"))
    }
}

// MARK: - 4. 灵动岛交互意图：停止录音并保存

@available(iOS 17.0, macOS 14.0, *)
public struct StopVoiceCaptureIntent: LiveActivityIntent {
    public static var title: LocalizedStringResource = "停止 Kumepo 语音速记"
    public static var description = IntentDescription("从灵动岛或锁屏实时活动直接结束录音并保存灵感。")

    public init() {}

    @MainActor
    public func perform() async throws -> some IntentResult {
        KumepoSharedStore.shared.setPendingVoiceCaptureRequested(false)
        #if canImport(ActivityKit) && os(iOS)
        let snap = KumepoSharedStore.shared.loadSnapshot()
        let projectName = snap.projects.first(where: { $0.id == snap.selectedProjectId })?.name ?? "Kumepo"
        KumepoLiveActivityManager.shared.completeAndDismiss(
            projectName: projectName,
            title: "语音灵感已保存",
            detail: "已置顶至项目卡片顶部"
        )
        #endif
        return .result()
    }
}

// MARK: - 5. 语音查询项目待办、灵感与 DDL 倒计时

@available(iOS 17.0, macOS 14.0, *)
public struct QueryTodayTodosIntent: AppIntent {
    public static var title: LocalizedStringResource = "查看 Kumepo 待办与项目 DDL"
    public static var description = IntentDescription("播报本地缓存的待办数量、置顶灵感条数及临近项目 DDL。")

    @Parameter(title: "指定项目")
    public var project: KumepoProjectEntity?

    public init() {}

    public func perform() async throws -> some IntentResult & ProvidesDialog & ShowsSnippetView {
        let snap = KumepoSharedStore.shared.loadSnapshot()
        let activeProj = project.flatMap { p in snap.projects.first(where: { $0.id == p.id }) }
            ?? snap.projects.first(where: { $0.id == snap.selectedProjectId })
            ?? snap.projects.first

        let scopedTasks = snap.tasks.filter { activeProj == nil || $0.projectId == activeProj?.id }
        let openTasks = scopedTasks.filter { $0.status != "done" }
        let scopedInspirations = snap.inspirations.filter { activeProj == nil || $0.projectId == activeProj?.id }

        let projName = activeProj?.name ?? "Kumepo"
        var ddlPart = ""
        if let days = activeProj?.daysUntilDeadline {
            if days < 0 {
                ddlPart = "，项目 DDL 已逾期 \(-days) 天"
            } else if days == 0 {
                ddlPart = "，项目 DDL 今天截止"
            } else {
                ddlPart = "，距离 DDL 还剩 \(days) 天"
            }
        }
        let spoken = "「\(projName)」当前有 \(openTasks.count) 项待办、\(scopedInspirations.count) 条置顶灵感\(ddlPart)。"
        return .result(
            dialog: IntentDialog("\(spoken)"),
            view: SiriSummarySnippetView(
                projectName: projName,
                openCount: openTasks.count,
                inspirationCount: scopedInspirations.count,
                ddlDays: activeProj?.daysUntilDeadline,
                topTitles: Array(openTasks.prefix(3).map(\.title))
            )
        )
    }
}

// MARK: - 6. 语音查询电脑 Runner / Agent 状态（严格反映真实快照，绝不造假）

@available(iOS 17.0, macOS 14.0, *)
public struct QueryAgentStatusIntent: AppIntent {
    public static var title: LocalizedStringResource = "查询 Kumepo Agent 状态"
    public static var description = IntentDescription("播报已配对电脑 Runner 的真实运行状态与待审批操作。")

    public init() {}

    public func perform() async throws -> some IntentResult & ProvidesDialog {
        let agent = KumepoSharedStore.shared.loadSnapshot().agent
        if !agent.connected {
            return .result(dialog: IntentDialog("当前处于本地离线模式，尚未连接自托管实例和电脑 Runner。"))
        }
        if let tool = agent.pendingApprovalTool {
            return .result(dialog: IntentDialog("电脑 Agent 正在等待审批：\(tool)。请在灵动岛或 Kumepo Agent 页面处理。"))
        }
        if let runTitle = agent.activeRunTitle, agent.activeRunStatus == "running" {
            let pct = Int(agent.progress * 100)
            return .result(dialog: IntentDialog("电脑 Runner 正在执行「\(runTitle)」，当前进度约 \(pct)%。"))
        }
        if agent.runnerOnline {
            return .result(dialog: IntentDialog("电脑 Runner（\(agent.runnerName ?? "已配对设备")）在线待命，暂无运行中的任务。"))
        }
        return .result(dialog: IntentDialog("已连接实例，但电脑 Runner 当前离线。请在电脑端运行 kumepo start 或打开桌面伴侣。"))
    }
}

// MARK: - 7. 灵动岛 / Siri 快捷审批电脑 Agent 高风险操作

@available(iOS 17.0, macOS 14.0, *)
public struct ApproveAgentActionIntent: LiveActivityIntent {
    public static var title: LocalizedStringResource = "处理 Kumepo Agent 审批"
    public static var description = IntentDescription("从灵动岛或锁屏实时活动批准一次或拒绝高风险工具调用。")

    @Parameter(title: "审批 ID")
    public var approvalId: String

    @Parameter(title: "是否批准")
    public var approve: Bool

    public init() {
        self.approvalId = ""
        self.approve = false
    }

    public init(approvalId: String, approve: Bool) {
        self.approvalId = approvalId
        self.approve = approve
    }

    @MainActor
    public func perform() async throws -> some IntentResult & ProvidesDialog {
        guard !approvalId.isEmpty else {
            return .result(dialog: IntentDialog("没有待处理的审批请求。"))
        }
        let decision = approve ? "approve_once" : "deny"
        KumepoSharedStore.shared.queueApprovalDecision(approvalId: approvalId, decision: decision)
        #if canImport(ActivityKit) && os(iOS)
        let snap = KumepoSharedStore.shared.loadSnapshot()
        let projectName = snap.agent.activeProjectName ?? "Kumepo"
        if approve {
            KumepoLiveActivityManager.shared.syncAgentRun(
                projectName: projectName,
                title: snap.agent.activeRunTitle ?? "Agent 继续执行中",
                detail: "已批准一次操作，电脑 Runner 恢复执行",
                progress: max(snap.agent.progress, 0.55)
            )
        } else {
            KumepoLiveActivityManager.shared.completeAndDismiss(
                projectName: projectName,
                title: "已拒绝该高风险操作",
                detail: "已通知电脑 Runner 终止本次调用"
            )
        }
        #endif
        return .result(dialog: IntentDialog(approve ? "已批准本次操作，电脑 Agent 将继续执行。" : "已拒绝该高风险操作。"))
    }
}

// MARK: - Siri App Shortcuts Provider（中英双语自然口令）

@available(iOS 17.0, macOS 14.0, *)
public struct KumepoAppShortcuts: AppShortcutsProvider {
    public static var shortcutTileColor: ShortcutTileColor = .orange

    public static var appShortcuts: [AppShortcut] {
        AppShortcut(
            intent: CaptureIdeaIntent(),
            phrases: [
                "用 \(.applicationName) 记灵感",
                "在 \(.applicationName) 记一条灵感",
                "Record an idea in \(.applicationName)",
                "Capture inspiration with \(.applicationName)",
            ],
            shortTitle: "记灵感",
            systemImageName: "lightbulb.fill"
        )
        AppShortcut(
            intent: StartVoiceCaptureIntent(),
            phrases: [
                "用 \(.applicationName) 语音速记",
                "打开 \(.applicationName) 录音",
                "Start voice capture in \(.applicationName)",
            ],
            shortTitle: "语音速记",
            systemImageName: "mic.fill"
        )
        AppShortcut(
            intent: CreateTodoIntent(),
            phrases: [
                "用 \(.applicationName) 新建待办",
                "在 \(.applicationName) 添加任务",
                "Add a todo in \(.applicationName)",
            ],
            shortTitle: "新建待办",
            systemImageName: "plus.circle.fill"
        )
        AppShortcut(
            intent: QueryTodayTodosIntent(),
            phrases: [
                "问 \(.applicationName) 今天有什么待办",
                "查看 \(.applicationName) 项目进度",
                "Check today's todos in \(.applicationName)",
            ],
            shortTitle: "待办与 DDL",
            systemImageName: "checklist"
        )
        AppShortcut(
            intent: QueryAgentStatusIntent(),
            phrases: [
                "问 \(.applicationName) Agent 状态",
                "看看 \(.applicationName) 电脑跑完了吗",
                "Check Agent status in \(.applicationName)",
            ],
            shortTitle: "Agent 状态",
            systemImageName: "desktopcomputer"
        )
    }
}

// MARK: - Siri Compact Snippet Views（严格暖杏珊瑚 & 蜂蜜黄视觉语言）

@available(iOS 17.0, macOS 14.0, *)
private struct SiriInspirationSnippetView: View {
    let projectName: String
    let text: String

    var body: some View {
        VStack(alignment: .leading, spacing: 8) {
            HStack(spacing: 8) {
                PepoMascotView(state: .organizing, size: 30, frameless: false)
                Text("已置顶灵感 · \(projectName)")
                    .font(.system(.subheadline, design: .rounded).weight(.bold))
                    .foregroundStyle(KumepoPalette.accentHoneyInk)
                Spacer()
            }
            Text(text)
                .font(.system(.body, design: .rounded).weight(.semibold))
                .foregroundStyle(KumepoPalette.pepoInk)
                .lineLimit(3)
        }
        .padding(14)
        .background(
            RoundedRectangle(cornerRadius: 16, style: .continuous)
                .fill(KumepoPalette.accentHoney)
                .overlay(
                    RoundedRectangle(cornerRadius: 16, style: .continuous)
                        .strokeBorder(KumepoPalette.accentHoneyBorder, style: StrokeStyle(lineWidth: 1.5, dash: [7, 5]))
                )
        )
        .padding(8)
    }
}

@available(iOS 17.0, macOS 14.0, *)
private struct SiriTodoSnippetView: View {
    let projectName: String
    let title: String
    let isHighPriority: Bool

    var body: some View {
        HStack(spacing: 10) {
            PepoMascotView(state: .idle, size: 34, frameless: false)
            VStack(alignment: .leading, spacing: 3) {
                Text(projectName)
                    .font(.system(.caption, design: .rounded).weight(.bold))
                    .foregroundStyle(KumepoPalette.brandStrong)
                Text(title)
                    .font(.system(.body, design: .rounded).weight(.bold))
                    .foregroundStyle(KumepoPalette.pepoInk)
                    .lineLimit(2)
            }
            Spacer()
        }
        .padding(14)
        .background(
            RoundedRectangle(cornerRadius: 16, style: .continuous)
                .fill(isHighPriority ? KumepoPalette.accentUrgentBg : KumepoPalette.surfaceLight)
                .overlay(
                    RoundedRectangle(cornerRadius: 16, style: .continuous)
                        .strokeBorder(isHighPriority ? KumepoPalette.accentUrgentBorder : KumepoPalette.hairlineLight, lineWidth: 1.5)
                )
        )
        .padding(8)
    }
}

@available(iOS 17.0, macOS 14.0, *)
private struct SiriSummarySnippetView: View {
    let projectName: String
    let openCount: Int
    let inspirationCount: Int
    let ddlDays: Int?
    let topTitles: [String]

    var body: some View {
        VStack(alignment: .leading, spacing: 8) {
            HStack {
                PepoMascotView(state: .idle, size: 32, frameless: false)
                VStack(alignment: .leading, spacing: 2) {
                    Text(projectName)
                        .font(.system(.headline, design: .rounded).weight(.heavy))
                        .foregroundStyle(KumepoPalette.pepoInk)
                    Text("待办 \(openCount) · 置顶灵感 \(inspirationCount)")
                        .font(.system(.caption, design: .rounded).weight(.semibold))
                        .foregroundStyle(.secondary)
                }
                Spacer()
                if let d = ddlDays {
                    Text(d < 0 ? "逾期\(-d)天" : (d == 0 ? "今天截止" : "剩 \(d) 天"))
                        .font(.system(.caption, design: .rounded).weight(.bold))
                        .foregroundStyle(.white)
                        .padding(.horizontal, 8)
                        .padding(.vertical, 4)
                        .background(Capsule().fill(d < 0 ? KumepoPalette.dangerRose : KumepoPalette.brandBanner))
                }
            }
            ForEach(topTitles, id: \.self) { t in
                Text("• \(t)")
                    .font(.system(.subheadline, design: .rounded))
                    .foregroundStyle(KumepoPalette.pepoInk)
                    .lineLimit(1)
            }
        }
        .padding(14)
        .background(
            RoundedRectangle(cornerRadius: 16, style: .continuous)
                .fill(KumepoPalette.bgBaseLight)
        )
        .padding(8)
    }
}
#endif
