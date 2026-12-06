import SwiftUI

/// Kumepo Unified Design System Tokens & Original Pepo Mascot for SwiftUI (Section 16.1 - 16.2)
public enum KumepoPalette {
    public static let bgBaseLight = Color(red: 1.0, green: 0.976, blue: 0.945) // #FFF9F1
    public static let bgBaseDark = Color(red: 0.141, green: 0.137, blue: 0.188) // #242330
    public static let brandPrimary = Color(red: 0.718, green: 0.647, blue: 0.929) // #B7A5ED
    public static let brandStrong = Color(red: 0.420, green: 0.314, blue: 0.690) // #6B50B0
    public static let brandStrongDepth = Color(red: 0.302, green: 0.208, blue: 0.549) // #4D358C
    public static let accentBlue = Color(red: 0.659, green: 0.835, blue: 0.937)
    public static let accentGreen = Color(red: 0.741, green: 0.898, blue: 0.788)
    public static let accentPeach = Color(red: 0.961, green: 0.780, blue: 0.702)
    public static let accentYellow = Color(red: 0.969, green: 0.898, blue: 0.647)
}

public enum PepoState: String, CaseIterable, Sendable {
    case idle, recording, organizing, coding, verifying, approval, celebrating, offline

    public var localizedLabel: String {
        switch self {
        case .idle: return "待机中"
        case .recording: return "正在录音"
        case .organizing: return "整理灵感"
        case .coding: return "Agent 开发中"
        case .verifying: return "复现验证中"
        case .approval: return "等待审批"
        case .celebrating: return "已完成"
        case .offline: return "离线休眠"
        }
    }
}

public struct KumepoTactileButtonStyle: ButtonStyle {
    @Environment(\.accessibilityReduceMotion) private var reduceMotion
    public var fill: Color = KumepoPalette.brandStrong
    public var depth: Color = KumepoPalette.brandStrongDepth
    public var foreground: Color = .white

    public init(
        fill: Color = KumepoPalette.brandStrong,
        depth: Color = KumepoPalette.brandStrongDepth,
        foreground: Color = .white
    ) {
        self.fill = fill
        self.depth = depth
        self.foreground = foreground
    }

    public func makeBody(configuration: Configuration) -> some View {
        let offsetY: CGFloat = (configuration.isPressed && !reduceMotion) ? 3 : 0
        configuration.label
            .font(.system(.body, design: .rounded).weight(.bold))
            .foregroundStyle(foreground)
            .frame(minHeight: 44) // iOS 44pt minimum touch target (Section 16.1)
            .padding(.horizontal, 18)
            .background(
                ZStack {
                    RoundedRectangle(cornerRadius: 20, style: .continuous)
                        .fill(depth)
                        .offset(y: 4)
                    RoundedRectangle(cornerRadius: 20, style: .continuous)
                        .fill(fill)
                        .offset(y: offsetY)
                }
            )
            .offset(y: offsetY)
            .animation(reduceMotion ? nil : .spring(response: 0.22, dampingFraction: 0.65), value: configuration.isPressed)
    }
}

public struct PepoMascotView: View {
    public var state: PepoState
    public var size: CGFloat = 76

    public init(state: PepoState, size: CGFloat = 76) {
        self.state = state
        self.size = size
    }

    public var body: some View {
        Canvas { ctx, canvasSize in
            let u = min(canvasSize.width, canvasSize.height) / 120.0
            let fur = Color(red: 0.961, green: 0.902, blue: 0.827)
            let earInner = KumepoPalette.accentPeach
            let ink = Color(red: 0.18, green: 0.17, blue: 0.224)

            // Ears
            for cx in [34.0, 86.0] {
                let earRect = CGRect(x: (cx - 12) * u, y: 21 * u, width: 24 * u, height: 24 * u)
                ctx.fill(Path(ellipseIn: earRect), with: .color(fur))
                ctx.stroke(Path(ellipseIn: earRect), with: .color(ink), lineWidth: 3 * u)
                let innerRect = CGRect(x: (cx - 6) * u, y: 27 * u, width: 12 * u, height: 12 * u)
                ctx.fill(Path(ellipseIn: innerRect), with: .color(earInner))
            }

            // Plump mochi body
            let bodyRect = CGRect(x: 34 * u, y: 72 * u, width: 52 * u, height: 34 * u)
            let bodyPath = Path(roundedRect: bodyRect, cornerRadius: 18 * u)
            ctx.fill(bodyPath, with: .color(fur))
            ctx.stroke(bodyPath, with: .color(ink), lineWidth: 3 * u)

            // Squishy rounded head
            let headRect = CGRect(x: 26 * u, y: 29 * u, width: 68 * u, height: 54 * u)
            let headPath = Path(roundedRect: headRect, cornerRadius: 27 * u)
            ctx.fill(headPath, with: .color(fur))
            ctx.stroke(headPath, with: .color(ink), lineWidth: 3 * u)

            // Snout
            let snoutRect = CGRect(x: 47 * u, y: 54.5 * u, width: 26 * u, height: 19 * u)
            ctx.fill(Path(ellipseIn: snoutRect), with: .color(.white))
            ctx.stroke(Path(ellipseIn: snoutRect), with: .color(ink), lineWidth: 2.2 * u)

            // Eyes
            for ex in [47.0, 73.0] {
                let eyeRect = CGRect(x: (ex - 3.5) * u, y: 52.5 * u, width: 7 * u, height: 7 * u)
                ctx.fill(Path(ellipseIn: eyeRect), with: .color(ink))
            }
        }
        .frame(width: size, height: size)
        .accessibilityLabel("Pepo \(state.localizedLabel)")
    }
}
