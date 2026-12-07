import SwiftUI
#if os(iOS)
import UIKit
#endif

public enum KumepoToastKind: Equatable, Sendable {
    case done
    case delete
    case info
}

public struct KumepoToastItem: Identifiable, Equatable {
    public let id: UUID
    public let message: String
    public let kind: KumepoToastKind
    public let actionLabel: String?
    public let duration: TimeInterval
    public let onAction: (() -> Void)?

    public init(
        id: UUID = UUID(),
        message: String,
        kind: KumepoToastKind = .info,
        actionLabel: String? = nil,
        duration: TimeInterval? = nil,
        onAction: (() -> Void)? = nil
    ) {
        self.id = id
        self.message = message
        self.kind = kind
        self.actionLabel = actionLabel
        self.duration = duration ?? (actionLabel != nil ? 4.2 : 2.6)
        self.onAction = onAction
    }

    public static func == (lhs: KumepoToastItem, rhs: KumepoToastItem) -> Bool {
        lhs.id == rhs.id
    }
}

@MainActor
public final class KumepoToastCenter: ObservableObject {
    @Published public private(set) var current: KumepoToastItem?
    private var dismissTask: Task<Void, Never>?

    public init() {}

    public func show(
        _ message: String,
        kind: KumepoToastKind = .info,
        actionLabel: String? = nil,
        duration: TimeInterval? = nil,
        onAction: (() -> Void)? = nil
    ) {
        dismissTask?.cancel()
        let item = KumepoToastItem(
            message: message,
            kind: kind,
            actionLabel: actionLabel,
            duration: duration,
            onAction: onAction
        )
        withAnimation(.easeOut(duration: 0.24)) {
            current = item
        }
        dismissTask = Task { [weak self] in
            let nanos = UInt64(max(0.4, item.duration) * 1_000_000_000)
            try? await Task.sleep(nanoseconds: nanos)
            guard !Task.isCancelled else { return }
            self?.dismiss(id: item.id)
        }
    }

    public func dismiss(id: UUID? = nil) {
        guard id == nil || current?.id == id else { return }
        dismissTask?.cancel()
        dismissTask = nil
        withAnimation(.easeOut(duration: 0.19)) {
            current = nil
        }
    }

    public func performAction(for item: KumepoToastItem) {
        guard current?.id == item.id else { return }
        dismiss(id: item.id)
        item.onAction?()
    }
}

/// Kumepo iOS Top Floating Cream Pill Toast (Option 1 + subtle circular countdown ring).
///
/// - Strictly zero drop shadow; uses clean 1.5pt warm border + Light/Dark adaptive cream/mocha fill.
/// - Safe-area aware (floats cleanly beneath the status bar / Dynamic Island).
/// - Displays a fine 2pt circular countdown ring around the left status icon when an Undo action is present.
/// - Supports upward swipe-to-dismiss and auto-shrinks horizontally for brief messages.
public struct KumepoTopToastHost: View {
    @ObservedObject public var center: KumepoToastCenter

    public init(center: KumepoToastCenter) {
        self.center = center
    }

    public var body: some View {
        ZStack(alignment: .top) {
            if let item = center.current {
                KumepoTopToastPill(
                    item: item,
                    onAction: { center.performAction(for: item) },
                    onDismiss: { center.dismiss(id: item.id) }
                )
                .id(item.id)
                .transition(.move(edge: .top).combined(with: .opacity))
            }
        }
        .frame(maxWidth: .infinity, alignment: .top)
        .padding(.horizontal, 16)
        .padding(.top, 6)
        .allowsHitTesting(center.current != nil)
    }
}

private struct KumepoTopToastPill: View {
    @Environment(\.colorScheme) private var colorScheme
    @Environment(\.accessibilityReduceMotion) private var reduceMotion

    let item: KumepoToastItem
    let onAction: () -> Void
    let onDismiss: () -> Void

    @State private var remaining: CGFloat = 1.0
    @State private var iconScale: CGFloat = 0.78
    @State private var dragOffsetY: CGFloat = 0

    private var isDark: Bool { colorScheme == .dark }
    private var hasAction: Bool {
        if let label = item.actionLabel, !label.isEmpty, item.onAction != nil {
            return true
        }
        return false
    }

    private var pillBackground: Color {
        isDark
            ? Color(red: 0.184, green: 0.153, blue: 0.133) // #2F2722
            : Color.white
    }

    private var pillBorder: Color {
        isDark
            ? Color(red: 0.353, green: 0.271, blue: 0.220) // #5A4538
            : Color(red: 0.922, green: 0.827, blue: 0.765) // #EBD3C3
    }

    private var inkPrimary: Color {
        isDark
            ? Color(red: 0.973, green: 0.949, blue: 0.925) // #F8F2EC
            : Color(red: 0.169, green: 0.133, blue: 0.118) // #2B221E
    }

    private var accentColor: Color {
        isDark
            ? Color(red: 1.0, green: 0.580, blue: 0.439)   // #FF9470
            : KumepoPalette.brandStrong                     // #C24A2B
    }

    private var accentSoft: Color {
        isDark
            ? Color(red: 0.243, green: 0.141, blue: 0.106) // #3E241B
            : KumepoPalette.brandPrimary                    // #FFF0E7
    }

    private var dangerColor: Color {
        isDark
            ? Color(red: 1.0, green: 0.490, blue: 0.588)   // #FF7D96
            : KumepoPalette.dangerRose                      // #C93852
    }

    private var dangerSoft: Color {
        isDark
            ? Color(red: 0.231, green: 0.106, blue: 0.141) // #3B1B24
            : Color(red: 1.0, green: 0.918, blue: 0.941)   // #FFEAF0
    }

    private var honeyColor: Color {
        isDark
            ? Color(red: 1.0, green: 0.831, blue: 0.400)   // #FFD466
            : Color(red: 0.561, green: 0.373, blue: 0.0)   // #8F5F00
    }

    private var honeySoft: Color {
        isDark
            ? Color(red: 0.200, green: 0.161, blue: 0.078) // #332914
            : Color(red: 1.0, green: 0.957, blue: 0.851)   // #FFF4D9
    }

    private var badgeFill: Color {
        switch item.kind {
        case .done: return accentSoft
        case .delete: return dangerSoft
        case .info: return honeySoft
        }
    }

    private var badgeTint: Color {
        switch item.kind {
        case .done: return accentColor
        case .delete: return dangerColor
        case .info: return honeyColor
        }
    }

    private var ringTint: Color {
        switch item.kind {
        case .done:
            return isDark
                ? accentColor
                : Color(red: 0.867, green: 0.416, blue: 0.282) // #DD6A48
        case .delete:
            return dangerColor
        case .info:
            return honeyColor
        }
    }

    private var symbolName: String {
        switch item.kind {
        case .done: return "checkmark"
        case .delete: return "exclamationmark"
        case .info: return "sparkle"
        }
    }

    var body: some View {
        HStack(spacing: 9) {
            ZStack {
                Circle()
                    .fill(badgeFill)
                    .frame(width: hasAction ? 22 : 26, height: hasAction ? 22 : 26)

                Image(systemName: symbolName)
                    .font(.system(size: 11.5, weight: .bold))
                    .foregroundStyle(badgeTint)

                if hasAction {
                    Circle()
                        .stroke(ringTint.opacity(0.22), lineWidth: 2.0)
                    Circle()
                        .trim(from: 0, to: max(0, min(1, remaining)))
                        .stroke(ringTint, style: StrokeStyle(lineWidth: 2.0, lineCap: .round))
                        .rotationEffect(.degrees(-90))
                }
            }
            .frame(width: 28, height: 28)
            .scaleEffect(iconScale)

            Text(item.message)
                .font(.system(.footnote, design: .rounded).weight(.semibold))
                .foregroundStyle(inkPrimary)
                .lineLimit(1)
                .truncationMode(.tail)
                .layoutPriority(1)

            if hasAction, let label = item.actionLabel {
                Button {
                    #if os(iOS)
                    UIImpactFeedbackGenerator(style: .light).impactOccurred()
                    #endif
                    onAction()
                } label: {
                    Text(label)
                        .font(.system(.caption, design: .rounded).weight(.bold))
                        .foregroundStyle(item.kind == .delete ? dangerColor : accentColor)
                        .padding(.horizontal, 11)
                        .padding(.vertical, 5)
                        .background(
                            Capsule().fill(item.kind == .delete ? dangerSoft : accentSoft)
                        )
                }
                .buttonStyle(.plain)
            }
        }
        .padding(.leading, 7)
        .padding(.trailing, hasAction ? 7 : 14)
        .padding(.vertical, 6)
        .background(
            Capsule()
                .fill(pillBackground)
                .overlay(
                    Capsule().strokeBorder(pillBorder, lineWidth: 1.5)
                )
        )
        .frame(maxWidth: 420)
        .offset(y: min(0, dragOffsetY))
        .gesture(
            DragGesture(minimumDistance: 8)
                .onChanged { value in
                    if value.translation.height < 0 {
                        dragOffsetY = value.translation.height
                    }
                }
                .onEnded { value in
                    if value.translation.height <= -22 {
                        onDismiss()
                    } else {
                        withAnimation(.easeOut(duration: 0.16)) {
                            dragOffsetY = 0
                        }
                    }
                }
        )
        .accessibilityElement(children: .combine)
        .onAppear {
            if reduceMotion {
                iconScale = 1.0
                remaining = 1.0
            } else {
                withAnimation(.easeOut(duration: 0.28)) {
                    iconScale = 1.0
                }
                if hasAction {
                    remaining = 1.0
                    withAnimation(.linear(duration: item.duration)) {
                        remaining = 0.0
                    }
                }
            }
        }
    }
}
