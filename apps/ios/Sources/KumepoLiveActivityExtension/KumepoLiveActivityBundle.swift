#if canImport(WidgetKit) && canImport(ActivityKit) && os(iOS)
import SwiftUI
import WidgetKit

/// WidgetKit Extension Entrypoint registering Kumepo's Dynamic Island & Lock Screen Live Activity.
@main
@available(iOS 17.0, *)
struct KumepoLiveActivityExtensionBundle: WidgetBundle {
    var body: some Widget {
        KumepoLiveActivityWidget()
    }
}
#endif
