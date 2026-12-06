// swift-tools-version: 5.10
import PackageDescription

let package = Package(
    name: "KumepoIOS",
    platforms: [
        .iOS(.v17),
        .macOS(.v14),
    ],
    products: [
        .library(name: "KumepoCore", targets: ["KumepoCore"]),
    ],
    targets: [
        .target(
            name: "KumepoCore",
            path: "Sources/KumepoApp"
        ),
    ]
)
