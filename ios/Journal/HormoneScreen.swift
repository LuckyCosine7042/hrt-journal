// SPDX-License-Identifier: GPL-3.0-only
import Charts
import SwiftUI

struct HormoneScreen: View {
    @Environment(JournalStore.self) private var store
    @Environment(\.accessibilityReduceMotion) private var reduceMotion
    @State private var channel = Hormone.estradiol
    @State private var cursor: Date?
    @State private var days = 30
    @State private var adding = false
    @State private var showingConverter = false

    var body: some View {
        let start = Calendar.current.date(byAdding: .day, value: -days, to: .now) ?? .distantPast
        let labs = store.snapshot.labs.filter { $0.channel == channel && $0.time >= start && $0.time <= .now }
            .sorted { $0.time < $1.time }
        let selected = cursor.flatMap { target in labs.min {
            abs($0.time.timeIntervalSince(target)) < abs($1.time.timeIntervalSince(target))
        } } ?? labs.last
        let doses = store.snapshot.experiences.flatMap(\.intakes)
            .filter { $0.consumer == nil && Hormone.journalNames.contains($0.substance.lowercased()) }
            .sorted { $0.time > $1.time }

        List {
            Section("Lab concentration trend") {
                Picker("Hormone", selection: $channel) {
                    ForEach(Hormone.allCases) { item in Text(item.label).tag(item) }
                }
                .pickerStyle(.segmented)
                .onChange(of: channel) { _, _ in cursor = nil }

                VStack(alignment: .leading, spacing: 5) {
                    Text("Lab result").font(.caption.weight(.semibold)).foregroundStyle(.secondary)
                    HStack(alignment: .firstTextBaseline, spacing: 6) {
                        Text(selected?.amount.formatted(.number.precision(.fractionLength(0...2))) ?? "—")
                            .font(.system(.largeTitle, design: .rounded, weight: .bold))
                            .monospacedDigit()
                            .contentTransition(reduceMotion ? .identity : .numericText())
                            .animation(reduceMotion ? nil : JournalStyle.spring, value: selected?.amount)
                        Text(channel.units).font(.subheadline).foregroundStyle(.secondary)
                    }
                    if let selected { Text(selected.time, format: .dateTime.day().month().year().hour().minute()).font(.caption) }
                }
                Chart {
                    if let selected {
                        RuleMark(x: .value("Selected date", selected.time)).foregroundStyle(.secondary.opacity(0.4))
                    }
                    ForEach(labs) { lab in
                        PointMark(x: .value("Date", lab.time), y: .value("Lab value", lab.amount))
                            .symbolSize(lab.id == selected?.id ? 78 : 42)
                            .foregroundStyle(JournalStyle.accent)
                    }
                }
                .chartXScale(domain: start...Date.now)
                .chartYAxisLabel(channel.units)
                .chartXSelection(value: $cursor)
                .frame(height: 180)
                .overlay {
                    if labs.isEmpty {
                        Text("No lab results in this period.").foregroundStyle(.secondary)
                            .padding(8).background(.regularMaterial, in: Capsule()).allowsHitTesting(false)
                    }
                }
                Picker("Period", selection: $days) {
                    Text("7 days").tag(7)
                    Text("30 days").tag(30)
                    Text("90 days").tag(90)
                }
                .pickerStyle(.segmented)
                .onChange(of: days) { _, _ in cursor = nil }
            }
            Section("Tools") {
                Button("Record lab result", systemImage: "plus") { adding = true }
                Button("Hormone unit converter", systemImage: "arrow.left.arrow.right") { showingConverter = true }
            }
            Section("Linked journal intakes") {
                if doses.isEmpty { Text("HRT intakes saved in Journal appear here.").foregroundStyle(.secondary) }
                ForEach(doses) { intake in IntakeRow(intake: intake) }
            }
        }
        .navigationTitle("HRT")
        .sensoryFeedback(.selection, trigger: channel)
        .sheet(isPresented: $adding) { LabEditor(channel: channel) }
        .sheet(isPresented: $showingConverter) { HormoneConverter() }
    }
}

private struct LabEditor: View {
    @Environment(\.dismiss) private var dismiss
    @Environment(JournalStore.self) private var store
    @State var channel: Hormone
    @State private var time = Date.now
    @State private var value: Double?
    @State private var error: String?

    var body: some View {
        NavigationStack {
            Form {
                Picker("Hormone", selection: $channel) {
                    ForEach(Hormone.allCases) { item in Text(item.label).tag(item) }
                }
                TextField(channel.units, value: $value, format: .number).keyboardType(.decimalPad)
                DatePicker("Sample time", selection: $time, in: ...Date.now)
                if let error { Text(error).foregroundStyle(.red) }
            }
            .navigationTitle("Record lab result")
            .toolbar {
                ToolbarItem(placement: .cancellationAction) { Button("Cancel", role: .cancel) { dismiss() } }
                ToolbarItem(placement: .confirmationAction) {
                    Button("Save") {
                        guard let value, value.isFinite, value >= 0 else { return }
                        do {
                            try store.edit { $0.labs.append(Lab(channel: channel, amount: value, time: time)) }
                            dismiss()
                        } catch { self.error = error.localizedDescription }
                    }.disabled(value.map { !$0.isFinite || $0 < 0 } ?? true)
                }
            }
        }
    }
}

private struct HormoneConverter: View {
    @Environment(\.dismiss) private var dismiss
    @State private var channel = Hormone.estradiol
    @State private var amount: Double?
    @State private var inverse = false

    var body: some View {
        NavigationStack {
            Form {
                Picker("Hormone", selection: $channel) {
                    ForEach([Hormone.estradiol, .testosterone]) { item in Text(item.label).tag(item) }
                }
                let other = channel.alternativeUnit ?? channel.units
                let from = inverse ? other : channel.units
                let to = inverse ? channel.units : other
                TextField(from, value: $amount, format: .number).keyboardType(.decimalPad)
                Button("Swap units", systemImage: "arrow.left.arrow.right") { inverse.toggle() }
                if let amount, amount.isFinite, amount >= 0 {
                    let result = inverse ? channel.massValue(amount, units: from) : channel.convertedValue(amount)
                    if let result, result.isFinite {
                        LabeledContent("Result", value: "\(result.formatted(.number.precision(.fractionLength(0...3)))) \(to)")
                    }
                }
            }
            .navigationTitle("Hormone unit converter")
            .toolbar { Button("Done") { dismiss() } }
        }
    }
}
