import SwiftUI

/// Kumepo Unified Design System Tokens & Official Pepo V2.0 Mascot for SwiftUI (Section 16.1 - 16.2)
/// Warm Apricot-Coral & Honey Macaron — strictly zero purple, zero blue, zero green, zero button shadows.
public enum KumepoPalette {
    public static let bgBaseLight = Color(red: 1.0, green: 0.984, blue: 0.965)        // #FFFBF6 Almond Milk Cream
    public static let bgBaseDark = Color(red: 0.090, green: 0.078, blue: 0.071)     // #171412 Dark Roast Cocoa
    public static let surfaceLight = Color.white                                     // #FFFFFF Meringue White
    public static let surfaceDark = Color(red: 0.149, green: 0.129, blue: 0.114)    // #26211D Dark Mocha
    public static let hairlineLight = Color(red: 0.918, green: 0.878, blue: 0.835)  // #EAE0D5
    public static let hairlineDark = Color(red: 0.227, green: 0.200, blue: 0.176)   // #3A332D
    public static let brandPrimary = Color(red: 1.0, green: 0.941, blue: 0.906)     // #FFF0E7 Apricot Milk
    public static let brandStrong = Color(red: 0.761, green: 0.290, blue: 0.169)    // #C24A2B Terracotta Apricot
    public static let brandCoral = Color(red: 0.867, green: 0.459, blue: 0.329)     // #DD7554 Official Pepo V2 Coral
    public static let brandBanner = Color(red: 0.894, green: 0.392, blue: 0.259)    // #E46442 Warm Apricot Coral
    public static let brandStrongDepth = Color(red: 0.588, green: 0.212, blue: 0.114)
    public static let accentCaramel = Color(red: 0.965, green: 0.925, blue: 0.886)  // #F6ECE2 Caramel Biscuit
    public static let accentHoney = Color(red: 1.0, green: 0.976, blue: 0.894)      // #FFF9E4 Inspiration Honey
    public static let accentHoneyBorder = Color(red: 0.851, green: 0.639, blue: 0.227) // #D9A33A Dashed Honey
    public static let accentHoneyInk = Color(red: 0.549, green: 0.365, blue: 0.0)   // #8C5D00
    public static let accentPeach = Color(red: 1.0, green: 0.949, blue: 0.894)      // #FFF2E4 AI Suggestion Wash
    public static let accentUrgentBg = Color(red: 1.0, green: 0.945, blue: 0.933)   // #FFF1EE Urgent Card Fill
    public static let accentUrgentBorder = Color(red: 0.878, green: 0.392, blue: 0.306) // #E0644E
    public static let dangerRose = Color(red: 0.788, green: 0.220, blue: 0.322)     // #C93852 Strawberry Rose
    public static let pepoCream = Color(red: 0.996, green: 0.965, blue: 0.941)      // #FEF6F0 Pepo V2 Cream
    public static let pepoBlush = Color(red: 0.980, green: 0.690, blue: 0.565)      // #FAB090 Pepo V2 Blush
    public static let pepoInk = Color(red: 0.192, green: 0.102, blue: 0.082)        // #311A15 Pepo V2 Ink
}

public enum PepoState: String, CaseIterable, Codable, Hashable, Sendable {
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

/// Clean flat zero-shadow rounded button style aligned with Kumepo's latest visual spec.
public struct KumepoTactileButtonStyle: ButtonStyle {
    @Environment(\.accessibilityReduceMotion) private var reduceMotion
    public var fill: Color = KumepoPalette.brandStrong
    public var foreground: Color = .white
    public var compact: Bool = false

    public init(
        fill: Color = KumepoPalette.brandStrong,
        foreground: Color = .white,
        compact: Bool = false
    ) {
        self.fill = fill
        self.foreground = foreground
        self.compact = compact
    }

    public func makeBody(configuration: Configuration) -> some View {
        configuration.label
            .font(.system(compact ? .subheadline : .body, design: .rounded).weight(.bold))
            .foregroundStyle(foreground)
            .frame(minHeight: compact ? 38 : 46)
            .padding(.horizontal, compact ? 14 : 20)
            .background(
                RoundedRectangle(cornerRadius: compact ? 12 : 15, style: .continuous)
                    .fill(configuration.isPressed ? fill.opacity(0.84) : fill)
            )
            .scaleEffect(configuration.isPressed && !reduceMotion ? 0.97 : 1.0)
            .animation(reduceMotion ? nil : .easeOut(duration: 0.14), value: configuration.isPressed)
    }
}

/// Official Pepo V2.0 — Hibernating Cream Bear (`#FEF6F0`) on Coral (`#DD7554`) or frameless for banners/Dynamic Island.
public struct PepoMascotView: View {
    public var state: PepoState
    public var size: CGFloat = 72
    public var frameless: Bool = false

    public init(state: PepoState, size: CGFloat = 72, frameless: Bool = false) {
        self.state = state
        self.size = size
        self.frameless = frameless
    }

    public var body: some View {
        Canvas { ctx, canvasSize in
            let s = min(canvasSize.width, canvasSize.height)
            let u = s / 100.0

            if !frameless {
                ctx.fill(
                    Path(roundedRect: CGRect(x: 0, y: 0, width: s, height: s), cornerRadius: 24 * u),
                    with: .color(KumepoPalette.brandCoral)
                )
            }

            let cream = KumepoPalette.pepoCream
            let blush = KumepoPalette.pepoBlush
            let ink = KumepoPalette.pepoInk

            // Hibernating cream bear silhouette (rounded ears + soft dome body + tiny curled tail bump)
            let leftEar = Path(ellipseIn: CGRect(x: 22 * u, y: 27 * u, width: 14 * u, height: 14 * u))
            let rightEar = Path(ellipseIn: CGRect(x: 64 * u, y: 27 * u, width: 14 * u, height: 14 * u))
            ctx.fill(leftEar, with: .color(cream))
            ctx.fill(rightEar, with: .color(cream))

            var bodyPath = Path()
            bodyPath.move(to: CGPoint(x: 17 * u, y: 72 * u))
            bodyPath.addCurve(
                to: CGPoint(x: 50 * u, y: 28 * u),
                control1: CGPoint(x: 16 * u, y: 45 * u),
                control2: CGPoint(x: 31 * u, y: 28 * u)
            )
            bodyPath.addCurve(
                to: CGPoint(x: 84 * u, y: 71 * u),
                control1: CGPoint(x: 70 * u, y: 28 * u),
                control2: CGPoint(x: 83 * u, y: 45 * u)
            )
            bodyPath.addQuadCurve(
                to: CGPoint(x: 76 * u, y: 77 * u),
                control: CGPoint(x: 87 * u, y: 77 * u)
            )
            bodyPath.addLine(to: CGPoint(x: 24 * u, y: 77 * u))
            bodyPath.addQuadCurve(
                to: CGPoint(x: 17 * u, y: 72 * u),
                control: CGPoint(x: 17 * u, y: 77 * u)
            )
            bodyPath.closeSubpath()
            ctx.fill(bodyPath, with: .color(cream))

            // Rosy cheeks
            ctx.fill(Path(ellipseIn: CGRect(x: 26 * u, y: 58 * u, width: 11 * u, height: 6.2 * u)), with: .color(blush))
            ctx.fill(Path(ellipseIn: CGRect(x: 61 * u, y: 58 * u, width: 11 * u, height: 6.2 * u)), with: .color(blush))

            // State-specific expressions (sleepy V2 default, alert eyes for recording/approval, happy arcs for celebrating)
            switch state {
            case .celebrating, .organizing:
                for cx in [37.0, 61.0] {
                    var arc = Path()
                    arc.move(to: CGPoint(x: (cx - 4.5) * u, y: 56 * u))
                    arc.addQuadCurve(to: CGPoint(x: (cx + 4.5) * u, y: 56 * u), control: CGPoint(x: cx * u, y: 49.5 * u))
                    ctx.stroke(arc, with: .color(ink), style: StrokeStyle(lineWidth: 2.6 * u, lineCap: .round))
                }
            case .recording, .coding, .verifying, .approval:
                ctx.fill(Path(ellipseIn: CGRect(x: 34.5 * u, y: 51 * u, width: 4.8 * u, height: 4.8 * u)), with: .color(ink))
                ctx.fill(Path(ellipseIn: CGRect(x: 58.5 * u, y: 51 * u, width: 4.8 * u, height: 4.8 * u)), with: .color(ink))
            case .idle, .offline:
                var leftEye = Path()
                leftEye.move(to: CGPoint(x: 33 * u, y: 55 * u))
                leftEye.addLine(to: CGPoint(x: 41 * u, y: 55 * u))
                var rightEye = Path()
                rightEye.move(to: CGPoint(x: 57 * u, y: 55 * u))
                rightEye.addLine(to: CGPoint(x: 65 * u, y: 55 * u))
                ctx.stroke(leftEye, with: .color(ink), style: StrokeStyle(lineWidth: 2.5 * u, lineCap: .round))
                ctx.stroke(rightEye, with: .color(ink), style: StrokeStyle(lineWidth: 2.5 * u, lineCap: .round))
            }

            // Tiny rounded nose
            ctx.fill(Path(ellipseIn: CGRect(x: 46.8 * u, y: 55.2 * u, width: 4.6 * u, height: 3.2 * u)), with: .color(ink))

            // Subtle state accents (waves for recording, sparkle for organizing, alert dot for approval)
            if state == .recording {
                var wave = Path()
                wave.move(to: CGPoint(x: 82 * u, y: 31 * u))
                wave.addQuadCurve(to: CGPoint(x: 82 * u, y: 46 * u), control: CGPoint(x: 89 * u, y: 38.5 * u))
                ctx.stroke(wave, with: .color(cream), style: StrokeStyle(lineWidth: 2.4 * u, lineCap: .round))
            } else if state == .approval {
                ctx.fill(Path(ellipseIn: CGRect(x: 74 * u, y: 15 * u, width: 12 * u, height: 12 * u)), with: .color(KumepoPalette.dangerRose))
            }
        }
        .frame(width: size, height: size)
        .accessibilityLabel("Pepo \(state.localizedLabel)")
    }
}
