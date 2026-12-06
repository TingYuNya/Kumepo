import Foundation
import Security
import SwiftUI

/// Kumepo iOS Native Core: Local-first Store, Keychain Vault, Pluggable On-Device ASR,
/// and SwiftUI NavigationStack respecting native iOS interactive edge-back swipe (Section 16.3).

public struct KumepoTaskItem: Identifiable, Codable, Hashable, Sendable {
    public let id: String
    public var title: String
    public var description: String
    public var status: String
    public var priority: String
    public var version: Int

    public init(
        id: String = "tsk_\(UUID().uuidString.replacingOccurrences(of: "-", with: ""))",
        title: String,
        description: String = "",
        status: String = "open",
        priority: String = "medium",
        version: Int = 1
    ) {
        self.id = id
        self.title = title
        self.description = description
        self.status = status
        self.priority = priority
        self.version = version
    }
}

public protocol SpeechTranscriberProtocol: Sendable {
    var isOfflineCapable: Bool { get }
    func transcribe(wavURL: URL, languageHint: String) async throws -> String
}

/// Pluggable whisper.cpp C-bridge target for iOS offline airplane-mode transcription (CAP-02).
public struct WhisperCppTranscriberStub: SpeechTranscriberProtocol {
    public let isOfflineCapable = true
    public init() {}

    public func transcribe(wavURL: URL, languageHint: String) async throws -> String {
        // Links to ggml-org/whisper.cpp XCFramework when built on macOS/Xcode.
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
    @Published public var tasks: [KumepoTaskItem] = []
    @Published public var pepoState: PepoState = .idle

    public init() {}

    public func addTask(title: String) {
        guard !title.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty else { return }
        tasks.insert(KumepoTaskItem(title: title), at: 0)
    }

    public func toggleTask(_ task: KumepoTaskItem) {
        guard let idx = tasks.firstIndex(where: { $0.id == task.id }) else { return }
        tasks[idx].status = tasks[idx].status == "done" ? "open" : "done"
        tasks[idx].version += 1
        pepoState = tasks.allSatisfy { $0.status == "done" } ? .celebrating : .idle
    }
}

public struct KumepoRootView: View {
    @StateObject private var store = KumepoStore()
    @State private var draftTitle = ""

    public init() {}

    public var body: some View {
        NavigationStack {
            List {
                Section {
                    HStack(spacing: 14) {
                        PepoMascotView(state: store.pepoState, size: 68)
                        VStack(alignment: .leading, spacing: 4) {
                            Text("kumepo.")
                                .font(.system(.title2, design: .rounded).weight(.heavy))
                                .foregroundStyle(KumepoPalette.brandStrong)
                            Text("Pepo · \(store.pepoState.localizedLabel)")
                                .font(.subheadline)
                                .foregroundStyle(.secondary)
                        }
                    }
                    .padding(.vertical, 4)
                }

                Section("快速添加待办") {
                    HStack {
                        TextField("输入今天的待办或灵感…", text: $draftTitle)
                        Button("添加") {
                            store.addTask(title: draftTitle)
                            draftTitle = ""
                        }
                        .buttonStyle(KumepoTactileButtonStyle())
                    }
                }

                Section("今日任务 (\(store.tasks.count))") {
                    ForEach(store.tasks) { task in
                        NavigationLink(value: task) {
                            HStack {
                                Button {
                                    store.toggleTask(task)
                                } label: {
                                    Image(systemName: task.status == "done" ? "checkmark.circle.fill" : "circle")
                                        .foregroundStyle(KumepoPalette.brandStrong)
                                }
                                .buttonStyle(.plain)
                                Text(task.title)
                                    .strikethrough(task.status == "done")
                            }
                        }
                    }
                }
            }
            .navigationTitle("今天")
            .navigationDestination(for: KumepoTaskItem.self) { task in
                VStack(alignment: .leading, spacing: 12) {
                    Text(task.title).font(.title2.bold())
                    Text(task.description.isEmpty ? "离线优先待办卡片 · v\(task.version)" : task.description)
                        .foregroundStyle(.secondary)
                    Spacer()
                }
                .padding()
                .navigationTitle("任务详情")
            }
        }
    }
}
