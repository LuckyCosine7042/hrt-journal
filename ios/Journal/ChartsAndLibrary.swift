// SPDX-License-Identifier: GPL-3.0-only
import Charts
import SwiftUI
import UserNotifications

struct IntakeTimeline: View {
    let entry: Experience
    let profiles: [Substance]
    @State private var selected: String?
    @State private var cursor: Date?
    @State private var zoom = 1.0
    @State private var position = 0.0

    private struct Series: Identifiable {
        var intake: Intake
        var curve: TimingCurve?
        var id: UUID { intake.id }
        var end: Date {
            max(intake.end ?? intake.time, intake.time.addingTimeInterval((curve?.endHours ?? 0) * 3600))
        }
    }
    private struct Point: Identifiable {
        var time: Date
        var level: Double
        var id: Date { time }
    }
    private var visible: [Series] {
        entry.intakes.filter { selected == nil || $0.substance == selected }.map { intake in
            let profile = profiles.first { $0.name == intake.substance }
            let curve = intake.end == nil && (intake.dose ?? 1) > 0
                ? TimingCurve(halfLifeHours: profile?.halfLifeHours, peakHours: profile?.peakHours) : nil
            return Series(intake: intake, curve: curve)
        }
    }

    private func points(for series: Series) -> [Point] {
        guard let curve = series.curve else { return [] }
        let hours = ((0...100).map { i in curve.endHours * pow(Double(i) / 100, 2) } + [curve.peakHours]).sorted()
        return Array(Set(hours)).sorted().map {
            Point(time: series.intake.time.addingTimeInterval($0 * 3600), level: curve.relativeLevel(at: $0) * 100)
        }
    }

    var body: some View {
        let series = visible
        let names = Array(Set(entry.intakes.map(\.substance))).sorted()
        let noteTimes = entry.notes.filter(\.onTimeline).map(\.time)
        let ratingTimes = entry.ratings.compactMap(\.time)
        let markers = noteTimes + ratingTimes
        let start = (series.map(\.intake.time) + markers).min() ?? entry.time
        let last = (series.map(\.end) + markers).max() ?? start
        let extent = max(60, last.timeIntervalSince(start) * 1.035)
        let duration = extent / zoom
        let left = start.addingTimeInterval((extent - duration) * position)
        let right = left.addingTimeInterval(duration)
        let hasCurve = series.contains { $0.curve != nil }
        VStack(alignment: .leading, spacing: 10) {
            Picker("Substance", selection: $selected) {
                Text("Together").tag(nil as String?)
                ForEach(names, id: \.self) { name in Text(name).tag(Optional(name)) }
            }
            .onChange(of: selected) { _, _ in cursor = nil; zoom = 1; position = 0 }
            if let cursor {
                Text(cursor, format: .dateTime.month().day().hour().minute().second())
                    .font(.subheadline.monospacedDigit())
            }
            Chart {
                ForEach(series) { item in
                    ForEach(points(for: item)) { point in
                        LineMark(x: .value("Time", point.time), y: .value("Relative peak (%)", point.level),
                            series: .value("Intake", item.id.uuidString))
                            .foregroundStyle(by: .value("Substance", item.intake.substance))
                            .lineStyle(StrokeStyle(lineWidth: 3, lineCap: .round, lineJoin: .round))
                    }
                    PointMark(x: .value("Intake", item.intake.time), y: .value("Baseline", 0))
                        .foregroundStyle(by: .value("Substance", item.intake.substance))
                    if let end = item.intake.end {
                        RectangleMark(xStart: .value("Start", item.intake.time), xEnd: .value("End", end),
                            yStart: .value("Baseline", 0), yEnd: .value("Range", 5))
                            .foregroundStyle(by: .value("Substance", item.intake.substance)).opacity(0.5)
                    }
                }
                ForEach(Array(Set(noteTimes)).sorted(), id: \.self) { time in
                    RuleMark(x: .value("Timed note", time)).lineStyle(StrokeStyle(dash: [3, 4]))
                        .foregroundStyle(.secondary)
                }
                ForEach(Array(Set(ratingTimes)).sorted(), id: \.self) { time in
                    PointMark(x: .value("Rating", time), y: .value("Marker", 12)).symbol(.diamond)
                        .foregroundStyle(.secondary)
                }
                if let cursor {
                    RuleMark(x: .value("Selected time", cursor)).foregroundStyle(.primary.opacity(0.45))
                }
            }
            .chartXScale(domain: left...right)
            .chartYScale(domain: 0.0...105.0)
            .chartYAxis(hasCurve ? .automatic : .hidden)
            .chartXSelection(value: $cursor)
            .chartPlotStyle { $0.clipped() }
            .frame(height: 190)
            HStack {
                Button("Zoom out", systemImage: "minus.magnifyingglass") { cursor = nil; zoom = max(1, zoom / 2) }
                    .labelStyle(.iconOnly).disabled(zoom <= 1)
                Slider(value: $position, in: 0...1).accessibilityLabel("Timeline position").disabled(zoom == 1)
                    .onChange(of: position) { _, _ in cursor = nil }
                Button("Zoom in", systemImage: "plus.magnifyingglass") { cursor = nil; zoom = min(64, zoom * 2) }
                    .labelStyle(.iconOnly).disabled(zoom >= 64)
            }
            .buttonStyle(.borderless)
            if hasCurve {
                Text("The timing model shows a percentage of each dose’s estimated peak. Lab values are recorded separately.")
                    .font(.caption).foregroundStyle(.secondary)
            }
        }
    }
}

struct StatisticsScreen: View {
    @Environment(JournalStore.self) private var store
    @Environment(\.accessibilityReduceMotion) private var reduceMotion
    @State private var days = 30

    var body: some View {
        let start = Calendar.current.date(byAdding: .day, value: -days, to: .now) ?? .distantPast
        let entries = store.snapshot.experiences.filter { $0.time >= start }
        let intakes = store.snapshot.experiences.flatMap(\.intakes).filter { $0.time >= start }
        let totals = Dictionary(grouping: intakes, by: \.substance).mapValues(\.count)
        let order = totals.keys.sorted { a, b in
            totals[a] == totals[b] ? a.localizedStandardCompare(b) == .orderedAscending : (totals[a] ?? 0) > (totals[b] ?? 0)
        }
        List {
            Picker("Period", selection: $days) {
                Text("7 days").tag(7)
                Text("30 days").tag(30)
                Text("90 days").tag(90)
            }
            .pickerStyle(.segmented)
            Section("Overview") {
                LabeledContent("Experiences", value: entries.count.formatted())
                LabeledContent("Intakes", value: intakes.count.formatted())
            }
            if !order.isEmpty {
                Section("By substance") {
                    Chart(Array(order.prefix(8)), id: \.self) { name in
                        BarMark(x: .value("Intakes", totals[name] ?? 0), y: .value("Substance", name))
                            .foregroundStyle(JournalStyle.accent.gradient).cornerRadius(5)
                    }
                    .frame(height: CGFloat(min(order.count, 8)) * 29 + 35)
                    .animation(reduceMotion ? nil : JournalStyle.spring, value: days)
                    ForEach(order, id: \.self) { name in LabeledContent(name, value: (totals[name] ?? 0).formatted()) }
                }
            }
        }
        .navigationTitle("Statistics")
        .sensoryFeedback(.selection, trigger: days)
    }
}

struct LibraryScreen: View {
    @Environment(JournalStore.self) private var store
    @State private var query = ""
    @State private var editing: Substance?
    @State private var adding = false

    var body: some View {
        List {
            ForEach(store.substanceNames.filter { query.isEmpty || $0.localizedCaseInsensitiveContains(query) },
                   id: \.self) { name in
                NavigationLink(name) { SubstanceScreen(name: name) }
            }
            if store.substanceNames.isEmpty {
                ContentUnavailableView("No substances", systemImage: "pill",
                    description: Text("Add a custom substance or import an existing journal."))
            }
        }
        .navigationTitle("Substances")
        .searchable(text: $query)
        .toolbar { Button("Add substance", systemImage: "plus") { adding = true } }
        .sheet(isPresented: $adding) { SubstanceEditor(draft: Substance(name: "")) }
    }
}

private struct SubstanceScreen: View {
    @Environment(JournalStore.self) private var store
    @State private var profile: Substance?
    @State private var showingReminder = false
    let name: String

    var body: some View {
        let stored = store.snapshot.substances.first { $0.name == name }
        List {
            Section("Custom information") {
                if let stored, !stored.notes.isEmpty { Text(stored.notes) }
                if let halfLife = stored?.halfLifeHours { LabeledContent("Half-life (h)", value: halfLife.formatted()) }
                if let peak = stored?.peakHours { LabeledContent("Tmax (h)", value: peak.formatted()) }
                Button("Edit profile") { profile = stored ?? Substance(name: name) }
                Button("Daily reminder", systemImage: "bell") { showingReminder = true }
            }
            Section("Recent intakes") {
                ForEach(store.snapshot.experiences.flatMap(\.intakes).filter { $0.substance == name }
                    .sorted { $0.time > $1.time }.prefix(20)) { intake in
                    IntakeRow(intake: intake)
                }
            }
        }
        .navigationTitle(name)
        .sheet(item: $profile) { SubstanceEditor(draft: $0, lockedName: true) }
        .sheet(isPresented: $showingReminder) { ReminderEditor(substance: name) }
    }
}

private struct SubstanceEditor: View {
    @Environment(JournalStore.self) private var store
    @Environment(\.dismiss) private var dismiss
    @State var draft: Substance
    var lockedName = false
    @State private var error: String?

    var body: some View {
        let name = draft.name.trimmingCharacters(in: .whitespacesAndNewlines)
        let hasInputs = draft.halfLifeHours != nil || draft.peakHours != nil
        let valid = !hasInputs || TimingCurve(halfLifeHours: draft.halfLifeHours, peakHours: draft.peakHours) != nil
        NavigationStack {
            Form {
                TextField("Name", text: $draft.name).disabled(lockedName)
                TextField("Unit", text: $draft.units)
                TextField("Notes", text: $draft.notes, axis: .vertical)
                Section("Custom timing") {
                    TextField("Half-life (h)", value: $draft.halfLifeHours, format: .number).keyboardType(.decimalPad)
                    TextField("Tmax (h)", value: $draft.peakHours, format: .number).keyboardType(.decimalPad)
                    if !valid {
                        Text("Enter both positive times. Tmax must be shorter than half-life ÷ ln(2).")
                            .foregroundStyle(.red)
                    }
                }
                if let error { Text(error).foregroundStyle(.red) }
            }
            .navigationTitle("Substance")
            .toolbar {
                ToolbarItem(placement: .cancellationAction) { Button("Cancel", role: .cancel) { dismiss() } }
                ToolbarItem(placement: .confirmationAction) {
                    Button("Save") {
                        do {
                            draft.name = name
                            try store.edit { data in
                                if let index = data.substances.firstIndex(where: { $0.name == name }) {
                                    data.substances[index] = draft
                                } else { data.substances.append(draft) }
                            }
                            dismiss()
                        } catch { self.error = error.localizedDescription }
                    }.disabled(name.isEmpty || !valid)
                }
            }
        }
    }
}

private struct ReminderEditor: View {
    @Environment(\.dismiss) private var dismiss
    @State private var time = Date.now
    @State private var error: String?
    @State private var working = false
    let substance: String

    private var identifier: String { "journal.daily." + substance }

    var body: some View {
        NavigationStack {
            Form {
                Text(substance).font(.headline)
                DatePicker("Time", selection: $time, displayedComponents: .hourAndMinute)
                Button("Schedule daily reminder") {
                    working = true
                    Task {
                        defer { working = false }
                        let notifications = UNUserNotificationCenter.current()
                        do {
                            guard try await notifications.requestAuthorization(options: [.alert, .sound]) else {
                                error = String(localized: "Allow notifications in iOS Settings to schedule a reminder.")
                                return
                            }
                            let content = UNMutableNotificationContent()
                            content.title = String(localized: "Journal reminder")
                            content.body = String(localized: "Open Journal to review your scheduled reminder.")
                            content.sound = .default
                            let trigger = UNCalendarNotificationTrigger(dateMatching:
                                Calendar.current.dateComponents([.hour, .minute], from: time), repeats: true)
                            try await notifications.add(UNNotificationRequest(identifier: identifier, content: content, trigger: trigger))
                            dismiss()
                        } catch { self.error = error.localizedDescription }
                    }
                }
                Button("Remove daily reminder", role: .destructive) {
                    UNUserNotificationCenter.current().removePendingNotificationRequests(withIdentifiers: [identifier])
                    dismiss()
                }
                if let error { Text(error).foregroundStyle(.red) }
            }
            .disabled(working)
            .navigationTitle("Daily reminder")
            .toolbar { Button("Done") { dismiss() } }
            .task {
                let pending = await UNUserNotificationCenter.current().pendingNotificationRequests()
                if let trigger = pending.first(where: { $0.identifier == identifier })?.trigger as? UNCalendarNotificationTrigger,
                   let date = Calendar.current.date(from: trigger.dateComponents) { time = date }
            }
        }
    }
}
