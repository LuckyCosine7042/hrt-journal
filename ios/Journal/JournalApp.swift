// SPDX-License-Identifier: GPL-3.0-only
import SwiftUI
import UIKit

@main
@MainActor
struct HrtJournalApp: App {
    @State private var store = JournalStore()
    @State private var activeTab = 1
    @AppStorage("journalTheme") private var appearance = "system"

    var body: some Scene {
        WindowGroup {
            TabView(selection: $activeTab) {
                Tab("Statistics", systemImage: "chart.bar", value: 0) {
                    NavigationStack { StatisticsScreen() }
                }
                Tab("Journal", systemImage: "book.closed", value: 1) { JournalScreen() }
                Tab("Substances", systemImage: "pill", value: 2) {
                    NavigationStack { LibraryScreen() }
                }
                Tab("HRT", systemImage: "waveform.path", value: 3) {
                    NavigationStack { HormoneScreen() }
                }
                Tab("Settings", systemImage: "gearshape", value: 4) {
                    NavigationStack { JournalSettings() }
                }
            }
            .environment(store)
            .tint(JournalStyle.accent)
            .preferredColorScheme(appearance == "light" ? .light : appearance == "dark" ? .dark : nil)
        }
    }
}

enum JournalStyle {
    static let accent = Color(red: 0.75, green: 0.17, blue: 0.38)
    static let rose = Color(red: 0.51, green: 0.20, blue: 0.37)
    static let violet = Color(red: 0.23, green: 0.19, blue: 0.42)
    static let spring = Animation.spring(response: 0.42, dampingFraction: 0.84)
}

struct JournalBackdrop: ViewModifier {
    @Environment(\.colorScheme) private var scheme

    func body(content: Content) -> some View {
        content.background {
            ZStack(alignment: .topTrailing) {
                Color(uiColor: .systemGroupedBackground)
                RadialGradient(colors: [JournalStyle.accent.opacity(scheme == .dark ? 0.24 : 0.12), .clear],
                    center: .topTrailing, startRadius: 0, endRadius: 420)
            }
            .ignoresSafeArea()
        }
    }
}

struct JournalPress: ButtonStyle {
    @Environment(\.accessibilityReduceMotion) private var reduceMotion

    func makeBody(configuration: Configuration) -> some View {
        configuration.label
            .opacity(configuration.isPressed ? 0.85 : 1)
            .scaleEffect(!reduceMotion && configuration.isPressed ? 0.96 : 1)
            .animation(reduceMotion ? nil : JournalStyle.spring, value: configuration.isPressed)
    }
}
