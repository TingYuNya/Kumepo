import Foundation
import SwiftUI

#if canImport(ActivityKit)
import ActivityKit
#endif

#if canImport(WidgetKit)
import WidgetKit
#endif

#if canImport(AppIntents)
import AppIntents
#endif

/// Kumepo iOS Dynamic Island & Lock Screen Live Activity (iOS 17+)
///
/// Covers all real-time states in Warm Apricot-Coral & Honey Macaron palette (zero purple/blue/green):
/// - `.recording`: On-device voice capture with live timer + interactive stop-and-save button
/// - `.aiReviewing`: Cloud AI project inspection & inspiration cleanup progress
/// - `.agentRunning`: Paired PC Kumepo Runner active coding run with live progress bar
/// - `.awaitingApproval`: High-risk tool approval request with direct Dynamic Island approve/deny buttons
/// - `.ddlUrgent`: Project DDL sprint countdown (`D-X` / `今天截止`) with completion bar
/// - `.completed`: Brief celebratory Pepo V2 banner before auto-dismissal
public enum KumepoLiveActivityMode: String, Codable, Hashable, Sendable {
    case recording
    case aiReviewing
    case agentRunning
    case awaitingApproval
    case ddlUrgent
    case completed

    public var badgeTitle: String {
        switch self {
        case .recording: return "录音速记"
        case .aiReviewing: return "AI 巡检"
        case .agentRunning: return "Agent 执行中"
        case .awaitingApproval: return "待审批"
        case .ddlUrgent: return "DDL 冲刺"
        case .completed: return "已完成"
        }
    }

    public var defaultPepoState: PepoState {
        switch self {
        case .recording: return .recording
        case .aiReviewing: return .organizing
        case .agentRunning: return .coding
        case .awaitingApproval: return .approval
        case .ddlUrgent: return .verifying
        case .completed: return .celebrating
        }
    }
}

#if canImport(ActivityKit) && os(iOS)
@available(iOS 16.2, *)
public struct KumepoActivityAttributes: ActivityAttributes {
    public struct ContentState: Codable, Hashable, Sendable {
        public var mode: KumepoLiveActivityMode
        public var projectName: String
        public var title: String
        public var detail: String
        public var progress: Double
        public var startedAt: Date
        public var ddlDaysRemaining: Int?
        public var pendingApprovalId: String?
        public var riskLevel: String?
        public var pepoState: PepoState

        public init(
            mode: KumepoLiveActivityMode,
            projectName: String,
            title: String,
            detail: String = "",
            progress: Double = 0,
            startedAt: Date = Date(),
            ddlDaysRemaining: Int? = nil,
            pendingApprovalId: String? = nil,
            riskLevel: String? = nil,
            pepoState: PepoState? = nil
        ) {
            self.mode = mode
            self.projectName = projectName
            self.title = title
            self.detail = detail
            self.progress = min(max(progress, 0), 1)
            self.startedAt = startedAt
            self.ddlDaysRemaining = ddlDaysRemaining
            self.pendingApprovalId = pendingApprovalId
            self.riskLevel = riskLevel
            self.pepoState = pepoState ?? mode.defaultPepoState
        }
    }

    public var activityId: String
    public var workspaceName: String

    public init(activityId: String = UUID().uuidString, workspaceName: String = "Kumepo") {
        self.activityId = activityId
        self.workspaceName = workspaceName
    }
}

/// Lifecycle coordinator managing Dynamic Island & Lock Screen Live Activity transitions cleanly.
@available(iOS 16.2, *)
@MainActor
public final class KumepoLiveActivityManager: ObservableObject {
    public static let shared = KumepoLiveActivityManager()

    @Published public private(set) var activeMode: KumepoLiveActivityMode?
    @Published public private(set) var isActivityActive: Bool = false

    private var currentActivity: Activity<KumepoActivityAttributes>?

    public init() {
        self.currentActivity = Activity<KumepoActivityAttributes>.activities.first
        self.isActivityActive = currentActivity != nil
        self.activeMode = currentActivity?.content.state.mode
    }

    public var isSupportedBySystem: Bool {
        ActivityAuthorizationInfo().areActivitiesEnabled
    }

    public func startRecording(projectName: String) {
        let state = KumepoActivityAttributes.ContentState(
            mode: .recording,
            projectName: projectName,
            title: "正在离线录音速记",
            detail: "松开或轻点灵动岛即可保存为灵感卡片",
            progress: 0,
            startedAt: Date()
        )
        startOrUpdate(state: state, staleAfterSeconds: 1800)
    }

    public func updateRecordingPreview(projectName: String, partialTranscript: String) {
        let existingStart = currentActivity?.content.state.startedAt ?? Date()
        let state = KumepoActivityAttributes.ContentState(
            mode: .recording,
            projectName: projectName,
            title: "端侧转写中…",
            detail: partialTranscript.isEmpty ? "正在聆听你的灵感" : partialTranscript,
            progress: 0,
            startedAt: existingStart
        )
        startOrUpdate(state: state, staleAfterSeconds: 1800)
    }

    public func startAiProjectReview(projectName: String) {
        let state = KumepoActivityAttributes.ContentState(
            mode: .aiReviewing,
            projectName: projectName,
            title: "AI 正在巡检项目与灵感",
            detail: "核对待办缺口并清理已落地的灵感卡片",
            progress: 0.45,
            startedAt: Date()
        )
        startOrUpdate(state: state, staleAfterSeconds: 180)
    }

    public func syncAgentRun(
        projectName: String,
        title: String,
        detail: String,
        progress: Double
    ) {
        let existingStart = currentActivity?.content.state.startedAt ?? Date()
        let state = KumepoActivityAttributes.ContentState(
            mode: .agentRunning,
            projectName: projectName,
            title: title,
            detail: detail,
            progress: progress,
            startedAt: existingStart
        )
        startOrUpdate(state: state, staleAfterSeconds: 3600)
    }

    public func showApprovalRequired(
        approvalId: String,
        projectName: String,
        toolName: String,
        scope: String,
        riskLevel: String
    ) {
        let state = KumepoActivityAttributes.ContentState(
            mode: .awaitingApproval,
            projectName: projectName,
            title: "需要审批 · \(toolName)",
            detail: scope,
            progress: 0.5,
            startedAt: Date(),
            pendingApprovalId: approvalId,
            riskLevel: riskLevel
        )
        startOrUpdate(state: state, staleAfterSeconds: 900)
    }

    public func startProjectDdlSprint(
        projectName: String,
        daysRemaining: Int,
        doneCount: Int,
        totalCount: Int
    ) {
        let ratio = totalCount > 0 ? Double(doneCount) / Double(totalCount) : 0
        let ddlTitle = daysRemaining < 0 ? "项目 DDL 已逾期 \(-daysRemaining) 天" :
            (daysRemaining == 0 ? "项目 DDL 今天截止" : "项目 DDL 仅剩 \(daysRemaining) 天")
        let state = KumepoActivityAttributes.ContentState(
            mode: .ddlUrgent,
            projectName: projectName,
            title: ddlTitle,
            detail: "已完成 \(doneCount) / \(totalCount) 项待办",
            progress: ratio,
            startedAt: Date(),
            ddlDaysRemaining: daysRemaining
        )
        startOrUpdate(state: state, staleAfterSeconds: 14400)
    }

    public func completeAndDismiss(projectName: String, title: String, detail: String = "") {
        guard let activity = currentActivity else { return }
        let finalState = KumepoActivityAttributes.ContentState(
            mode: .completed,
            projectName: projectName,
            title: title,
            detail: detail,
            progress: 1.0,
            startedAt: activity.content.state.startedAt
        )
        activeMode = .completed
        let content = ActivityContent(state: finalState, staleDate: Date().addingTimeInterval(10))
        Task {
            await activity.end(content, dismissalPolicy: .after(Date().addingTimeInterval(4)))
            await MainActor.run {
                self.currentActivity = nil
                self.isActivityActive = false
                self.activeMode = nil
            }
        }
    }

    public func endAllActivities() {
        Task {
            for act in Activity<KumepoActivityAttributes>.activities {
                await act.end(nil, dismissalPolicy: .immediate)
            }
            await MainActor.run {
                self.currentActivity = nil
                self.isActivityActive = false
                self.activeMode = nil
            }
        }
    }

    private func startOrUpdate(state: KumepoActivityAttributes.ContentState, staleAfterSeconds: TimeInterval) {
        guard isSupportedBySystem else { return }
        let content = ActivityContent(
            state: state,
            staleDate: Date().addingTimeInterval(staleAfterSeconds)
        )
        activeMode = state.mode

        if let existing = currentActivity {
            isActivityActive = true
            Task {
                await existing.update(content)
            }
            return
        }

        let attrs = KumepoActivityAttributes(workspaceName: "Kumepo")
        do {
            let created = try Activity<KumepoActivityAttributes>.request(
                attributes: attrs,
                content: content,
                pushType: nil
            )
            currentActivity = created
            isActivityActive = true
        } catch {
            isActivityActive = false
        }
    }
}

#if canImport(WidgetKit)
@available(iOS 17.0, *)
public struct KumepoLiveActivityWidget: Widget {
    public init() {}

    public var body: some WidgetConfiguration {
        ActivityConfiguration(for: KumepoActivityAttributes.self) { context in
            KumepoLockScreenActivityView(state: context.state)
                .activityBackgroundTint(Color(red: 0.122, green: 0.098, blue: 0.086)) // #1F1916 Warm Cocoa
                .activitySystemActionForegroundColor(KumepoPalette.pepoCream)
        } dynamicIsland: { context in
            let st = context.state
            return DynamicIsland {
                DynamicIslandExpandedRegion(.leading) {
                    PepoMascotView(state: st.pepoState, size: 38, frameless: false)
                        .padding(.leading, 4)
                }
                DynamicIslandExpandedRegion(.trailing) {
                    KumepoIslandTrailingBadge(state: st)
                        .padding(.trailing, 4)
                }
                DynamicIslandExpandedRegion(.center) {
                    VStack(alignment: .leading, spacing: 2) {
                        Text(st.projectName)
                            .font(.system(size: 11, weight: .bold, design: .rounded))
                            .foregroundStyle(KumepoPalette.pepoBlush)
                            .lineLimit(1)
                        Text(st.title)
                            .font(.system(size: 14, weight: .bold, design: .rounded))
                            .foregroundStyle(KumepoPalette.pepoCream)
                            .lineLimit(1)
                    }
                    .frame(maxWidth: .infinity, alignment: .leading)
                }
                DynamicIslandExpandedRegion(.bottom) {
                    KumepoIslandExpandedBottom(state: st)
                }
            } compactLeading: {
                HStack(spacing: 4) {
                    PepoMascotView(state: st.pepoState, size: 22, frameless: true)
                    if st.mode == .recording || st.mode == .awaitingApproval {
                        Circle()
                            .fill(st.mode == .awaitingApproval ? KumepoPalette.dangerRose : KumepoPalette.brandBanner)
                            .frame(width: 6, height: 6)
                    }
                }
                .padding(.leading, 2)
            } compactTrailing: {
                KumepoIslandCompactTrailing(state: st)
                    .padding(.trailing, 2)
            } minimal: {
                ZStack {
                    Circle()
                        .stroke(accentColor(for: st.mode), lineWidth: 1.8)
                    PepoMascotView(state: st.pepoState, size: 18, frameless: true)
                }
            }
            .widgetURL(URL(string: st.mode == .awaitingApproval || st.mode == .agentRunning ? "kumepo://agent" : "kumepo://plan"))
            .keylineTint(accentColor(for: st.mode))
        }
    }
}

@available(iOS 17.0, *)
private func accentColor(for mode: KumepoLiveActivityMode) -> Color {
    switch mode {
    case .recording: return KumepoPalette.brandBanner
    case .aiReviewing: return KumepoPalette.accentHoneyBorder
    case .agentRunning: return KumepoPalette.brandCoral
    case .awaitingApproval: return KumepoPalette.dangerRose
    case .ddlUrgent: return KumepoPalette.brandBanner
    case .completed: return KumepoPalette.accentHoneyBorder
    }
}

@available(iOS 17.0, *)
private struct KumepoIslandCompactTrailing: View {
    let state: KumepoActivityAttributes.ContentState

    var body: some View {
        switch state.mode {
        case .recording:
            Text(state.startedAt, style: .timer)
                .font(.system(size: 12, weight: .bold, design: .rounded))
                .monospacedDigit()
                .foregroundStyle(KumepoPalette.brandBanner)
                .frame(maxWidth: 48)
        case .awaitingApproval:
            Text("待审批")
                .font(.system(size: 11, weight: .heavy, design: .rounded))
                .foregroundStyle(.white)
                .padding(.horizontal, 6)
                .padding(.vertical, 2)
                .background(Capsule().fill(KumepoPalette.dangerRose))
        case .agentRunning, .aiReviewing:
            Text("\(Int(state.progress * 100))%")
                .font(.system(size: 12, weight: .bold, design: .rounded))
                .monospacedDigit()
                .foregroundStyle(KumepoPalette.pepoBlush)
        case .ddlUrgent:
            let d = state.ddlDaysRemaining ?? 0
            Text(d < 0 ? "逾期\(-d)天" : (d == 0 ? "今天" : "D-\(d)"))
                .font(.system(size: 11, weight: .heavy, design: .rounded))
                .foregroundStyle(d < 0 ? KumepoPalette.dangerRose : KumepoPalette.accentHoney)
        case .completed:
            Image(systemName: "checkmark.circle.fill")
                .foregroundStyle(KumepoPalette.accentHoneyBorder)
        }
    }
}

@available(iOS 17.0, *)
private struct KumepoIslandTrailingBadge: View {
    let state: KumepoActivityAttributes.ContentState

    var body: some View {
        VStack(alignment: .trailing, spacing: 2) {
            Text(state.mode.badgeTitle)
                .font(.system(size: 11, weight: .heavy, design: .rounded))
                .foregroundStyle(.white)
                .padding(.horizontal, 8)
                .padding(.vertical, 3)
                .background(Capsule().fill(accentColor(for: state.mode)))

            if state.mode == .recording {
                Text(state.startedAt, style: .timer)
                    .font(.system(size: 11, weight: .semibold, design: .rounded))
                    .monospacedDigit()
                    .foregroundStyle(KumepoPalette.pepoCream.opacity(0.85))
            } else if state.mode == .agentRunning || state.mode == .ddlUrgent {
                Text("\(Int(state.progress * 100))%")
                    .font(.system(size: 11, weight: .bold, design: .rounded))
                    .monospacedDigit()
                    .foregroundStyle(KumepoPalette.pepoBlush)
            }
        }
    }
}

@available(iOS 17.0, *)
private struct KumepoIslandExpandedBottom: View {
    let state: KumepoActivityAttributes.ContentState

    var body: some View {
        VStack(alignment: .leading, spacing: 8) {
            if !state.detail.isEmpty {
                Text(state.detail)
                    .font(.system(size: 12, design: .rounded))
                    .foregroundStyle(KumepoPalette.pepoCream.opacity(0.82))
                    .lineLimit(2)
            }

            if state.mode == .agentRunning || state.mode == .aiReviewing || state.mode == .ddlUrgent {
                GeometryReader { geo in
                    ZStack(alignment: .leading) {
                        Capsule().fill(Color.white.opacity(0.16))
                        Capsule()
                            .fill(accentColor(for: state.mode))
                            .frame(width: max(8, geo.size.width * state.progress))
                    }
                }
                .frame(height: 5)
            }

            #if canImport(AppIntents)
            if state.mode == .recording {
                HStack(spacing: 8) {
                    Button(intent: StopVoiceCaptureIntent()) {
                        Label("停止并保存灵感", systemImage: "stop.circle.fill")
                            .font(.system(size: 12, weight: .bold, design: .rounded))
                            .frame(maxWidth: .infinity)
                            .padding(.vertical, 6)
                    }
                    .tint(KumepoPalette.brandBanner)
                    .buttonStyle(.borderedProminent)
                }
            } else if state.mode == .awaitingApproval, let approvalId = state.pendingApprovalId {
                HStack(spacing: 8) {
                    Button(intent: ApproveAgentActionIntent(approvalId: approvalId, approve: false)) {
                        Label("拒绝", systemImage: "xmark")
                            .font(.system(size: 12, weight: .bold, design: .rounded))
                            .frame(maxWidth: .infinity)
                            .padding(.vertical, 5)
                    }
                    .tint(KumepoPalette.dangerRose)
                    .buttonStyle(.borderedProminent)

                    Button(intent: ApproveAgentActionIntent(approvalId: approvalId, approve: true)) {
                        Label("批准一次", systemImage: "checkmark")
                            .font(.system(size: 12, weight: .bold, design: .rounded))
                            .frame(maxWidth: .infinity)
                            .padding(.vertical, 5)
                    }
                    .tint(KumepoPalette.brandBanner)
                    .buttonStyle(.borderedProminent)
                }
            }
            #endif
        }
        .padding(.horizontal, 4)
        .padding(.bottom, 2)
    }
}

@available(iOS 17.0, *)
private struct KumepoLockScreenActivityView: View {
    let state: KumepoActivityAttributes.ContentState

    var body: some View {
        VStack(alignment: .leading, spacing: 10) {
            HStack(spacing: 12) {
                PepoMascotView(state: state.pepoState, size: 42, frameless: false)
                VStack(alignment: .leading, spacing: 2) {
                    HStack(spacing: 6) {
                        Text(state.projectName)
                            .font(.system(size: 12, weight: .bold, design: .rounded))
                            .foregroundStyle(KumepoPalette.pepoBlush)
                        Text("· \(state.mode.badgeTitle)")
                            .font(.system(size: 12, weight: .semibold, design: .rounded))
                            .foregroundStyle(KumepoPalette.pepoCream.opacity(0.75))
                    }
                    Text(state.title)
                        .font(.system(size: 15, weight: .heavy, design: .rounded))
                        .foregroundStyle(KumepoPalette.pepoCream)
                        .lineLimit(1)
                }
                Spacer()
                KumepoIslandCompactTrailing(state: state)
            }
            KumepoIslandExpandedBottom(state: state)
        }
        .padding(14)
    }
}
#endif
#endif
