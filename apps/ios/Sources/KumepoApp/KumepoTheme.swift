import SwiftUI

/// Kumepo Unified Design System Tokens & Original Pepo v6 Mascot for SwiftUI (Section 16.1 - 16.2)
/// v6 "Warm Apricot-Coral & Honey Macaron" — strictly zero purple, zero blue, zero green.
public enum KumepoPalette {
    public static let bgBaseLight = Color(red: 1.0, green: 0.984, blue: 0.965)      // #FFFBF6 Almond Milk Cream
    public static let bgBaseDark = Color(red: 0.090, green: 0.078, blue: 0.071)   // #171412 Dark Roast Cocoa
    public static let surfaceLight = Color.white                                   // #FFFFFF Meringue White
    public static let surfaceDark = Color(red: 0.149, green: 0.129, blue: 0.114)  // #26211D Dark Mocha
    public static let brandPrimary = Color(red: 1.0, green: 0.941, blue: 0.906)   // #FFF0E7 Apricot Milk
    public static let brandStrong = Color(red: 0.761, green: 0.290, blue: 0.169)  // #C24A2B Terracotta Apricot (WCAG AA >= 4.5:1)
    public static let brandBanner = Color(red: 0.894, green: 0.392, blue: 0.259)  // #E46442 Warm Apricot Coral
    public static let brandStrongDepth = Color(red: 0.588, green: 0.212, blue: 0.114) // #96361D 3D Lip Depth
    public static let accentCaramel = Color(red: 0.965, green: 0.925, blue: 0.886) // #F6ECE2 Caramel Biscuit
    public static let accentHoney = Color(red: 1.0, green: 0.965, blue: 0.831)    // #FFF6D4 Honey Butter
    public static let accentPeach = Color(red: 1.0, green: 0.925, blue: 0.886)    // #FFECE2 Peach Sorbet
    public static let accentRose = Color(red: 1.0, green: 0.918, blue: 0.941)     // #FFEAF0 Strawberry Rose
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
            .frame(minHeight: 48)
            .padding(.horizontal, 20)
            .background(
                ZStack {
                    RoundedRectangle(cornerRadius: 18, style: .continuous)
                        .fill(depth)
                        .offset(y: 4)
                    RoundedRectangle(cornerRadius: 18, style: .continuous)
                        .fill(fill)
                        .offset(y: offsetY)
                }
            )
            .offset(y: offsetY)
            .animation(reduceMotion ? nil : .spring(response: 0.22, dampingFraction: 0.65), value: configuration.isPressed)
    }
}

/// Pepo v6 — Flat-vector Honey-Caramel Mochi Bear (mirrors packages/mascot SVG)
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
            let halo = Color(red: 1.0, green: 0.941, blue: 0.902)
            let fur = Color(red: 0.949, green: 0.780, blue: 0.600)       // #F2C799
            let furShade = Color(red: 0.878, green: 0.659, blue: 0.451)  // #E0A873
            let earInner = Color(red: 0.980, green: 0.706, blue: 0.627)  // #FAB4A0
            let snout = Color(red: 1.0, green: 0.973, blue: 0.937)       // #FFF8EF
            let cheek = Color(red: 1.0, green: 0.573, blue: 0.510).opacity(0.62) // #FF9282
            let ink = Color(red: 0.169, green: 0.118, blue: 0.090)       // #2B1E17
            let scarf = Color(red: 0.910, green: 0.416, blue: 0.290)     // #E86A4A
            let scarfShade = Color(red: 0.784, green: 0.310, blue: 0.196)

            // Soft backdrop halo
            ctx.fill(Path(ellipseIn: CGRect(x: 16 * u, y: 18 * u, width: 88 * u, height: 88 * u)), with: .color(halo))

            // Ground shadow
            ctx.fill(Path(ellipseIn: CGRect(x: 34 * u, y: 103 * u, width: 52 * u, height: 8 * u)), with: .color(furShade.opacity(0.28)))

            // Round ears (no wireframe stroke)
            for cx in [31.5, 88.5] {
                ctx.fill(Path(ellipseIn: CGRect(x: (cx - 12.5) * u, y: 17 * u, width: 25 * u, height: 25 * u)), with: .color(furShade))
                ctx.fill(Path(ellipseIn: CGRect(x: (cx - 11.5) * u, y: 18 * u, width: 23 * u, height: 23 * u)), with: .color(fur))
                ctx.fill(Path(ellipseIn: CGRect(x: (cx - 6.5) * u, y: 23 * u, width: 13 * u, height: 13 * u)), with: .color(earInner))
            }

            // Plump mochi body + belly
            ctx.fill(Path(roundedRect: CGRect(x: 35 * u, y: 74 * u, width: 50 * u, height: 32 * u), cornerRadius: 16 * u), with: .color(furShade))
            ctx.fill(Path(roundedRect: CGRect(x: 36 * u, y: 74 * u, width: 48 * u, height: 29 * u), cornerRadius: 15 * u), with: .color(fur))
            ctx.fill(Path(ellipseIn: CGRect(x: 46 * u, y: 81 * u, width: 28 * u, height: 18 * u)), with: .color(snout))

            // Apricot-coral scarf
            ctx.fill(Path(roundedRect: CGRect(x: 36 * u, y: 72 * u, width: 48 * u, height: 11 * u), cornerRadius: 5.5 * u), with: .color(scarf))
            ctx.fill(Path(roundedRect: CGRect(x: 68 * u, y: 79 * u, width: 10 * u, height: 14 * u), cornerRadius: 4.5 * u), with: .color(scarfShade))

            // Squishy mochi head
            ctx.fill(Path(roundedRect: CGRect(x: 24 * u, y: 26 * u, width: 72 * u, height: 54 * u), cornerRadius: 27 * u), with: .color(fur))

            // Cream snout + rosy cheeks
            ctx.fill(Path(ellipseIn: CGRect(x: 45 * u, y: 53 * u, width: 30 * u, height: 21 * u)), with: .color(snout))
            ctx.fill(Path(ellipseIn: CGRect(x: 29 * u, y: 55 * u, width: 13 * u, height: 8 * u)), with: .color(cheek))
            ctx.fill(Path(ellipseIn: CGRect(x: 78 * u, y: 55 * u, width: 13 * u, height: 8 * u)), with: .color(cheek))

            // Expressive eyes
            switch state {
            case .celebrating:
                for ex in [45.0, 75.0] {
                    var arc = Path()
                    arc.move(to: CGPoint(x: (ex - 5) * u, y: 50 * u))
                    arc.addQuadCurve(to: CGPoint(x: (ex + 5) * u, y: 50 * u), control: CGPoint(x: ex * u, y: 42 * u))
                    ctx.stroke(arc, with: .color(ink), style: StrokeStyle(lineWidth: 3.2 * u, lineCap: .round))
                }
            case .offline:
                for ex in [45.0, 75.0] {
                    var arc = Path()
                    arc.move(to: CGPoint(x: (ex - 5) * u, y: 49 * u))
                    arc.addQuadCurve(to: CGPoint(x: (ex + 5) * u, y: 49 * u), control: CGPoint(x: ex * u, y: 54 * u))
                    ctx.stroke(arc, with: .color(ink), style: StrokeStyle(lineWidth: 3 * u, lineCap: .round))
                }
            default:
                for ex in [45.0, 75.0] {
                    ctx.fill(Path(ellipseIn: CGRect(x: (ex - 5) * u, y: 43 * u, width: 10 * u, height: 11 * u)), with: .color(ink))
                    ctx.fill(Path(ellipseIn: CGRect(x: (ex - 3.2) * u, y: 45 * u, width: 3.4 * u, height: 3.4 * u)), with: .color(.white))
                }
            }

            // Nose + cute bear smile
            ctx.fill(Path(ellipseIn: CGRect(x: 55.5 * u, y: 56 * u, width: 9 * u, height: 6.2 * u)), with: .color(ink))
            var smile = Path()
            smile.move(to: CGPoint(x: 54.5 * u, y: 65 * u))
            smile.addQuadCurve(to: CGPoint(x: 60 * u, y: 66.5 * u), control: CGPoint(x: 57 * u, y: 68.5 * u))
            smile.addQuadCurve(to: CGPoint(x: 65.5 * u, y: 65 * u), control: CGPoint(x: 63 * u, y: 68.5 * u))
            ctx.stroke(smile, with: .color(ink), style: StrokeStyle(lineWidth: 2.4 * u, lineCap: .round, lineJoin: .round))
        }
        .frame(width: size, height: size)
        .accessibilityLabel("Pepo \(state.localizedLabel)")
    }
}
