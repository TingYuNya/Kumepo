import Foundation
import Security
import SwiftUI

/// Kumepo iOS Native Core: Shared App Group Store, Keychain Vault, Pluggable On-Device ASR,
/// Project-First Banner + Compact DDL, Pinned Swipeable Inspirations, Siri Shortcuts & Dynamic Island Sync.

public protocol SpeechTranscriberProtocol: Sendable {
    var isOfflineCapable: Bool { get }
    func transcribe(wavURL: URL, languageHint: String) async throws -> String
}

/// Pluggable whisper.cpp C-bridge target for iOS offline airplane-mode transcription (CAP-02).
public struct WhisperCppTranscriberStub: SpeechTranscriberProtocol {
    public let isOfflineCapable = true
    public init() {}

    public func transcribe(wavURL: URL, languageHint: String) async throws -> String {
        throw NSError(
            domain: "app.kumepo.asr",
            code: 1001,
            userInfo: [
                NSLocalizedDescriptionKey: "Link whisper.xcframework on macOS/Xcode and download a SHA-256 verified ggml model to enable local Whisper transcription."
            ]
        )
    }
}

public enum KeychainVault {
    public static func save(key: String, value: String, service: String = "app.kumepo.mobile") {
        let data = Data(value.utf8)
        let query: [String: Any] = [
            kSecClass as String: kSecClassGenericPassword,
            kSecAttrService as String: service,
            kSecAttrAccount as String: key,
        ]
        SecItemDelete(query as CFDictionary)
        var addQuery = query
        addQuery[kSecValueData as String] = data
        addQuery[kSecAttrAccessible as String] = kSecAttrAccessibleAfterFirstUnlockThisDeviceOnly
        SecItemAdd(addQuery as CFDictionary, nil)
    }

    public static func load(key: String, service: String = "app.kumepo.mobile") -> String? {
        let query: [String: Any] = [
            kSecClass as String: kSecClassGenericPassword,
            kSecAttrService as String: service,
            kSecAttrAccount as String: key,
            kSecReturnData as String: true,
            kSecMatchLimit as String: kSecMatchLimitOne,
        ]
        var item: CFTypeRef?
        let status = SecItemCopyMatching(query as CFDictionary, &item)
        guard status == errSecSuccess, let data = item as? Data else { return nil }
        return String(data: data, encoding: .utf8)
    }
}

@MainActor
public final class KumepoStore: ObservableObject {
    @Published public var snapshot: KumepoWorkspaceSnapshot
    @Published public var pepoState: PepoState = .idle
    @Published public var isRecordingVoice: Bool = false

    private let sharedStore: KumepoSharedStore
    private var observer: NSObjectProtocol?

    public init(sharedStore: KumepoSharedStore = .shared) {
        self.sharedStore = sharedStore
        self.snapshot = sharedStore.loadSnapshot()
        self.observer = NotificationCenter.default.addObserver(
            forName: KumepoSharedConfig.storeDidChangeNotification,
            object: nil,
            queue: .main
        ) { [weak self] _ in
            Task { @MainActor in
                self?.reload()
            }
        }
    }

    deinit {
        if let observer {
            NotificationCenter.default.removeObserver(observer)
        }
    }

    public var activeProject: KumepoProject? {
        snapshot.projects.first(where: { $0.id == snapshot.selectedProjectId }) ?? snapshot.projects.first
    }

    public var scopedTasks: [KumepoTaskItem] {
        guard let pid = activeProject?.id else { return snapshot.tasks }
        return snapshot.tasks.filter { $0.projectId == pid || $0.projectId == nil }
    }

    public var scopedInspirations: [KumepoInspirationItem] {
        guard let pid = activeProject?.id else { return snapshot.inspirations }
        return snapshot.inspirations.filter { $0.projectId == pid || $0.projectId == nil }
    }

    public func reload() {
        snapshot = sharedStore.loadSnapshot()
        syncPepoState()
    }

    public func selectProject(_ id: String) {
        snapshot = sharedStore.mutate { $0.selectedProjectId = id }
    }

    public func addTask(title: String, priority: String = "medium") {
        let trimmed = title.trimmingCharacters(in: .whitespacesAndNewlines)
        guard !trimmed.isEmpty else { return }
        _ = sharedStore.createTodo(title: trimmed, priority: priority, projectId: activeProject?.id)
        reload()
    }

    public func addInspiration(text: String, sourceType: String = "text") {
        let trimmed = text.trimmingCharacters(in: .whitespacesAndNewlines)
        guard !trimmed.isEmpty else { return }
        _ = sharedStore.captureInspiration(text: trimmed, sourceType: sourceType, projectId: activeProject?.id)
        reload()
    }

    public func promoteInspiration(_ item: KumepoInspirationItem) {
        snapshot = sharedStore.mutate { snap in
            snap.inspirations.removeAll { $0.id == item.id }
            snap.tasks.insert(
                KumepoTaskItem(projectId: item.projectId ?? activeProject?.id, title: item.text),
                at: 0
            )
        }
        syncPepoState()
    }

    public func deleteInspiration(_ item: KumepoInspirationItem) {
        snapshot = sharedStore.mutate { snap in
            snap.inspirations.removeAll { $0.id == item.id }
        }
    }

    public func restoreInspiration(_ item: KumepoInspirationItem) {
        snapshot = sharedStore.mutate { snap in
            if !snap.inspirations.contains(where: { $0.id == item.id }) {
                snap.inspirations.insert(item, at: 0)
            }
        }
    }

    public func toggleTask(_ task: KumepoTaskItem) {
        snapshot = sharedStore.mutate { snap in
            guard let idx = snap.tasks.firstIndex(where: { $0.id == task.id }) else { return }
            snap.tasks[idx].status = snap.tasks[idx].status == "done" ? "open" : "done"
            snap.tasks[idx].version += 1
            snap.tasks[idx].updatedAt = Date()
        }
        syncPepoState()
    }

    public func toggleVoiceCapture() {
        isRecordingVoice.toggle()
        pepoState = isRecordingVoice ? .recording : .idle
        #if canImport(ActivityKit) && os(iOS)
        if #available(iOS 16.2, *) {
            let projName = activeProject?.name ?? "Kumepo"
            if isRecordingVoice {
                KumepoLiveActivityManager.shared.startRecording(projectName: projName)
            } else {
                KumepoLiveActivityManager.shared.completeAndDismiss(
                    projectName: projName,
                    title: "语音录音已结束",
                    detail: "可在灵感列表中查看或转待办"
                )
            }
        }
        #endif
    }

    private func syncPepoState() {
        if isRecordingVoice {
            pepoState = .recording
        } else if snapshot.agent.pendingApprovalId != nil {
            pepoState = .approval
        } else if snapshot.agent.activeRunStatus == "running" {
            pepoState = .coding
        } else if !scopedTasks.isEmpty && scopedTasks.allSatisfy({ $0.status == "done" }) {
            pepoState = .celebrating
        } else {
            pepoState = .idle
        }
    }
}

public struct KumepoRootView: View {
    @StateObject private var store = KumepoStore()
    @StateObject private var toast = KumepoToastCenter()
    @State private var draftInput = ""
    @State private var captureAsIdea = false

    public init() {}

    public var body: some View {
        NavigationStack {
            ScrollView {
                VStack(spacing: 12) {
                    // Top Coral Banner with frameless Pepo V2 + Compact DDL Strip
                    VStack(spacing: 10) {
                        HStack(spacing: 12) {
                            VStack(alignment: .leading, spacing: 3) {
                                Text("项目推进 · Siri & 灵动岛已就绪")
                                    .font(.system(.caption, design: .rounded).weight(.bold))
                                    .foregroundStyle(.white.opacity(0.85))
                                Text(store.activeProject?.name ?? "默认项目")
                                    .font(.system(.title2, design: .rounded).weight(.heavy))
                                    .foregroundStyle(.white)
                                let openCount = store.scopedTasks.filter { $0.status != "done" }.count
                                Text("待办 \(openCount) · 置顶灵感 \(store.scopedInspirations.count)")
                                    .font(.system(.subheadline, design: .rounded).weight(.medium))
                                    .foregroundStyle(.white.opacity(0.92))
                            }
                            Spacer()
                            PepoMascotView(state: store.pepoState, size: 62, frameless: true)
                        }

                        if let proj = store.activeProject {
                            Divider().overlay(.white.opacity(0.2))
                            HStack(spacing: 8) {
                                let d = proj.daysUntilDeadline
                                let ddlLabel = d == nil ? "设 DDL" : (d! < 0 ? "逾期 \(-d!) 天" : (d! == 0 ? "今天截止" : "剩 \(d!) 天"))
                                Label(ddlLabel, systemImage: "calendar")
                                    .font(.system(.caption, design: .rounded).weight(.bold))
                                    .foregroundStyle(proj.isOverdue ? .white : (proj.isUrgentSoon ? KumepoPalette.brandStrong : KumepoPalette.accentHoneyInk))
                                    .padding(.horizontal, 9)
                                    .padding(.vertical, 4)
                                    .background(
                                        Capsule().fill(
                                            proj.isOverdue ? KumepoPalette.dangerRose :
                                                (proj.isUrgentSoon ? .white : KumepoPalette.accentHoney)
                                        )
                                    )

                                let total = store.scopedTasks.count
                                let done = store.scopedTasks.filter { $0.status == "done" }.count
                                ProgressView(value: total > 0 ? Double(done) / Double(total) : 0)
                                    .tint(.white)

                                Text("\(done)/\(total)")
                                    .font(.system(.caption, design: .rounded).weight(.bold))
                                    .foregroundStyle(.white.opacity(0.92))

                                Button {
                                    let wasRecording = store.isRecordingVoice
                                    store.toggleVoiceCapture()
                                    if wasRecording {
                                        toast.show("语音速记已结束", kind: .info)
                                    }
                                } label: {
                                    Image(systemName: store.isRecordingVoice ? "stop.circle.fill" : "mic.fill")
                                        .foregroundStyle(.white)
                                        .padding(6)
                                        .background(Circle().fill(.white.opacity(0.22)))
                                }
                                .accessibilityLabel(store.isRecordingVoice ? "停止录音" : "离线语音速记")
                            }
                        }
                    }
                    .padding(14)
                    .background(
                        RoundedRectangle(cornerRadius: 18, style: .continuous)
                            .fill(KumepoPalette.brandCoral)
                    )

                    // Project Switcher Strip
                    ScrollView(.horizontal, showsIndicators: false) {
                        HStack(spacing: 8) {
                            ForEach(store.snapshot.projects) { proj in
                                let selected = proj.id == store.activeProject?.id
                                Button {
                                    store.selectProject(proj.id)
                                } label: {
                                    Text(proj.name)
                                        .font(.system(.subheadline, design: .rounded).weight(selected ? .bold : .semibold))
                                        .foregroundStyle(selected ? KumepoPalette.brandStrong : KumepoPalette.pepoInk)
                                        .padding(.horizontal, 12)
                                        .padding(.vertical, 7)
                                        .background(
                                            Capsule()
                                                .fill(selected ? KumepoPalette.brandPrimary : KumepoPalette.surfaceLight)
                                                .overlay(
                                                    Capsule().strokeBorder(selected ? KumepoPalette.brandStrong : KumepoPalette.hairlineLight, lineWidth: 1.5)
                                                )
                                        )
                                }
                                .buttonStyle(.plain)
                            }
                        }
                    }

                    // Pinned Top Honey-Yellow Dashed Inspiration Cards (one-tap promote / strike-off)
                    ForEach(store.scopedInspirations) { item in
                        VStack(alignment: .leading, spacing: 8) {
                            HStack(spacing: 6) {
                                Image(systemName: item.sourceType == "voice" ? "mic.fill" : "lightbulb.fill")
                                    .font(.caption)
                                    .foregroundStyle(KumepoPalette.accentHoneyInk)
                                Text("灵感")
                                    .font(.system(.caption, design: .rounded).weight(.bold))
                                    .foregroundStyle(KumepoPalette.accentHoneyInk)
                                Spacer()
                                Button {
                                    store.deleteInspiration(item)
                                    toast.show("已删除灵感", kind: .delete, actionLabel: "撤销", duration: 4.5) {
                                        store.restoreInspiration(item)
                                    }
                                } label: {
                                    Image(systemName: "xmark")
                                        .font(.caption.bold())
                                        .foregroundStyle(KumepoPalette.accentHoneyInk)
                                        .frame(width: 26, height: 26)
                                        .background(Circle().fill(KumepoPalette.accentHoneyBorder.opacity(0.22)))
                                }
                                .buttonStyle(.plain)

                                Button {
                                    store.promoteInspiration(item)
                                    toast.show("灵感已转为待办", kind: .done)
                                } label: {
                                    Label("待办", systemImage: "checkmark")
                                        .font(.system(.caption, design: .rounded).weight(.bold))
                                        .foregroundStyle(.white)
                                        .padding(.horizontal, 9)
                                        .padding(.vertical, 5)
                                        .background(Capsule().fill(KumepoPalette.brandBanner))
                                }
                                .buttonStyle(.plain)
                            }
                            Text(item.text)
                                .font(.system(.subheadline, design: .rounded).weight(.semibold))
                                .foregroundStyle(KumepoPalette.pepoInk)
                        }
                        .padding(14)
                        .background(
                            RoundedRectangle(cornerRadius: 18, style: .continuous)
                                .fill(KumepoPalette.accentHoney)
                                .overlay(
                                    RoundedRectangle(cornerRadius: 18, style: .continuous)
                                        .strokeBorder(KumepoPalette.accentHoneyBorder, style: StrokeStyle(lineWidth: 1.6, dash: [8, 5]))
                                )
                        )
                    }

                    // Solid Todo Cards (color & opacity express priority/done state)
                    ForEach(store.scopedTasks) { task in
                        let isDone = task.status == "done"
                        let isUrgent = !isDone && task.priority == "high"
                        NavigationLink(value: task) {
                            HStack(spacing: 10) {
                                Button {
                                    let wasDone = isDone
                                    store.toggleTask(task)
                                    if !wasDone {
                                        toast.show("已完成「\(task.title)」", kind: .done, actionLabel: "撤销", duration: 4.2) {
                                            store.toggleTask(task)
                                        }
                                    }
                                } label: {
                                    Image(systemName: isDone ? "checkmark.circle.fill" : "circle")
                                        .foregroundStyle(isUrgent ? KumepoPalette.accentUrgentBorder : KumepoPalette.brandStrong)
                                }
                                .buttonStyle(.plain)
                                Text(task.title)
                                    .font(.system(.body, design: .rounded).weight(.bold))
                                    .foregroundStyle(isDone ? .secondary : KumepoPalette.pepoInk)
                                    .strikethrough(isDone)
                                    .frame(maxWidth: .infinity, alignment: .leading)
                            }
                            .padding(14)
                            .background(
                                RoundedRectangle(cornerRadius: 18, style: .continuous)
                                    .fill(isUrgent ? KumepoPalette.accentUrgentBg : KumepoPalette.surfaceLight)
                                    .overlay(
                                        RoundedRectangle(cornerRadius: 18, style: .continuous)
                                            .strokeBorder(isUrgent ? KumepoPalette.accentUrgentBorder : KumepoPalette.hairlineLight, lineWidth: 1.5)
                                    )
                            )
                            .opacity(isDone ? 0.56 : 1.0)
                        }
                        .buttonStyle(.plain)
                    }

                    // Minimal Quick Capture Row (Todo / Inspiration)
                    HStack(spacing: 8) {
                        TextField(captureAsIdea ? "记一条蜂蜜黄灵感…" : "新建待办卡片…", text: $draftInput)
                            .padding(.horizontal, 12)
                            .padding(.vertical, 10)
                            .background(
                                RoundedRectangle(cornerRadius: 14, style: .continuous)
                                    .fill(KumepoPalette.surfaceLight)
                                    .overlay(RoundedRectangle(cornerRadius: 14, style: .continuous).strokeBorder(KumepoPalette.hairlineLight, lineWidth: 1.5))
                            )
                        Button(captureAsIdea ? "灵感" : "待办") {
                            captureAsIdea.toggle()
                        }
                        .buttonStyle(KumepoTactileButtonStyle(fill: KumepoPalette.accentCaramel, foreground: KumepoPalette.pepoInk, compact: true))
                        Button("添加") {
                            let trimmed = draftInput.trimmingCharacters(in: .whitespacesAndNewlines)
                            guard !trimmed.isEmpty else { return }
                            if captureAsIdea {
                                store.addInspiration(text: trimmed)
                                toast.show("已记录灵感", kind: .info)
                            } else {
                                store.addTask(title: trimmed)
                                toast.show("已添加待办", kind: .info)
                            }
                            draftInput = ""
                        }
                        .buttonStyle(KumepoTactileButtonStyle(compact: true))
                    }
                    .padding(.top, 4)
                }
                .padding(.horizontal, 16)
                .padding(.vertical, 12)
            }
            .background(KumepoPalette.bgBaseLight.ignoresSafeArea())
            .navigationTitle("kumepo.")
            .onOpenURL { url in
                if url.host == "capture-voice" && !store.isRecordingVoice {
                    store.toggleVoiceCapture()
                }
            }
            .onAppear {
                if KumepoSharedStore.shared.consumePendingVoiceCaptureRequest() && !store.isRecordingVoice {
                    store.toggleVoiceCapture()
                }
            }
            .navigationDestination(for: KumepoTaskItem.self) { task in
                VStack(alignment: .leading, spacing: 12) {
                    Text(task.title).font(.system(.title2, design: .rounded).weight(.bold))
                    Text(task.description.isEmpty ? "离线优先待办卡片 · v\(task.version)" : task.description)
                        .foregroundStyle(.secondary)
                    Spacer()
                }
                .padding()
                .navigationTitle("任务详情")
            }
        }
        .overlay(alignment: .top) {
            KumepoTopToastHost(center: toast)
        }
    }
}
