// SPDX-License-Identifier: GPL-3.0-only
import SwiftUI

struct JournalScreen: View {
    @Environment(JournalStore.self) private var store
    @Environment(\.accessibilityReduceMotion) private var reduceMotion
    @Namespace private var dateTile
    @State private var route: [UUID] = []
    @State private var query = ""
    @State private var onlyFavorites = false
    @State private var creating = false

    private var entries: [Experience] {
        store.snapshot.experiences.filter { entry in
            (!onlyFavorites || entry.favorite) && (query.isEmpty ||
                entry.title.localizedCaseInsensitiveContains(query) ||
                entry.intakes.contains { $0.substance.localizedCaseInsensitiveContains(query) })
        }.sorted { $0.time > $1.time }
    }

    var body: some View {
        NavigationStack(path: $route) {
            ScrollView {
                LazyVStack(alignment: .leading, spacing: 12) {
                    if entries.isEmpty {
                        ContentUnavailableView("No experiences", systemImage: "book.closed",
                            description: Text("Record an experience or import your journal in Settings."))
                            .padding(.top, 40)
                    }
                    ForEach(entries) { entry in
                        Button {
                            route.append(entry.id)
                        } label: {
                            entryCard(entry)
                        }
                        .buttonStyle(JournalPress())
                        .accessibilityElement(children: .combine)
                    }
                }
                .padding(.horizontal, 16)
                .padding(.vertical, 10)
            }
            .modifier(JournalBackdrop())
            .navigationTitle("Journal")
            .searchable(text: $query, prompt: "Search experiences or substances")
            .toolbar {
                ToolbarItemGroup(placement: .topBarTrailing) {
                    Button(onlyFavorites ? "Show all" : "Favorites",
                        systemImage: onlyFavorites ? "star.fill" : "star") {
                        withAnimation(reduceMotion ? nil : JournalStyle.spring) { onlyFavorites.toggle() }
                    }
                    Button("Add experience", systemImage: "plus") { creating = true }
                        .accessibilityIdentifier("journal.newExperience")
                }
            }
            .navigationDestination(for: UUID.self) { id in
                if reduceMotion {
                    ExperienceScreen(id: id)
                } else {
                    ExperienceScreen(id: id).navigationTransition(.zoom(sourceID: id, in: dateTile))
                }
            }
            .sheet(isPresented: $creating) { ExperienceEditor(draft: Experience()) }
        }
    }

    private func entryCard(_ entry: Experience) -> some View {
        let names = Array(Set(entry.intakes.map(\.substance))).sorted().joined(separator: " · ")
        let date = entry.time.formatted(.dateTime.weekday(.wide).hour().minute())
        return HStack(spacing: 14) {
            tile(entry)
                .matchedTransitionSource(id: entry.id, in: dateTile) { $0.cornerRadius(18) }
            VStack(alignment: .leading, spacing: 6) {
                Text(entry.title).font(.headline).foregroundStyle(.primary)
                if !names.isEmpty {
                    Text(names).font(.subheadline).foregroundStyle(.secondary).lineLimit(2)
                }
                Text(date).font(.caption).foregroundStyle(.secondary)
            }
            Spacer(minLength: 4)
            if entry.favorite {
                Image(systemName: "star.fill").foregroundStyle(JournalStyle.accent)
            }
        }
        .padding(12)
        .frame(maxWidth: .infinity, alignment: .leading)
        .background(.thinMaterial, in: RoundedRectangle(cornerRadius: 26))
    }

    private func tile(_ entry: Experience) -> some View {
        VStack(spacing: 3) {
            Text(entry.time, format: .dateTime.day()).font(.system(.title2, design: .rounded, weight: .bold))
            Text(entry.time, format: .dateTime.month(.abbreviated)).font(.caption.weight(.semibold))
            Capsule().fill(.white.opacity(0.8)).frame(width: 10, height: 3).padding(.top, 2)
        }
        .frame(minWidth: 58, minHeight: 66)
        .padding(.horizontal, 5)
        .foregroundStyle(.white)
        .background(LinearGradient(colors: [JournalStyle.rose, JournalStyle.violet],
            startPoint: .topLeading, endPoint: .bottomTrailing), in: RoundedRectangle(cornerRadius: 18))
    }
}

struct ExperienceScreen: View {
    @Environment(JournalStore.self) private var store
    @State private var editing: Experience?
    let id: UUID

    var body: some View {
        if let entry = store.snapshot.experiences.first(where: { $0.id == id }) {
            List {
                Section {
                    Text(entry.time, format: .dateTime.weekday().day().month().year().hour().minute())
                        .foregroundStyle(.secondary)
                    if !entry.text.isEmpty { Text(entry.text) }
                    if let location = entry.location, !location.isEmpty {
                        Label(location, systemImage: "mappin")
                    }
                }
                if !entry.intakes.isEmpty || entry.notes.contains(where: \.onTimeline) ||
                    entry.ratings.contains(where: { $0.time != nil }) {
                    Section("Substance timeline") {
                        IntakeTimeline(entry: entry, profiles: store.snapshot.substances)
                    }
                }
                if !entry.intakes.isEmpty {
                    Section("Intakes") {
                        ForEach(entry.intakes.sorted { $0.time < $1.time }) { intake in
                            IntakeRow(intake: intake)
                        }
                    }
                }
                if !entry.ratings.isEmpty {
                    Section("Ratings") {
                        ForEach(entry.ratings) { rating in
                            LabeledContent(rating.label) {
                                if let time = rating.time { Text(time, format: .dateTime.hour().minute()) }
                            }
                        }
                    }
                }
                if !entry.notes.isEmpty {
                    Section("Timed notes") {
                        ForEach(entry.notes.sorted { $0.time < $1.time }) { note in
                            VStack(alignment: .leading) {
                                Text(note.text)
                                Text(note.time, format: .dateTime.day().month().hour().minute())
                                    .font(.caption).foregroundStyle(.secondary)
                            }
                        }
                    }
                }
            }
            .scrollContentBackground(.hidden)
            .modifier(JournalBackdrop())
            .navigationTitle(entry.title)
            .navigationBarTitleDisplayMode(.inline)
            .toolbar { Button("Edit") { editing = entry } }
            .sheet(item: $editing) { ExperienceEditor(draft: $0) }
        } else {
            ContentUnavailableView("Experience unavailable", systemImage: "book.closed")
        }
    }
}

struct IntakeRow: View {
    let intake: Intake

    var body: some View {
        VStack(alignment: .leading, spacing: 4) {
            LabeledContent(intake.substance, value: intake.amount)
            Text(intake.time, format: .dateTime.day().month().hour().minute())
                .font(.caption.monospacedDigit()).foregroundStyle(.secondary)
            Text(intake.route.replacingOccurrences(of: "_", with: " ").capitalized)
                .font(.caption).foregroundStyle(.secondary)
            if !intake.notes.isEmpty { Text(intake.notes).font(.subheadline) }
        }
    }
}

struct ExperienceEditor: View {
    @Environment(JournalStore.self) private var store
    @Environment(\.dismiss) private var dismiss
    @State var draft: Experience
    @State private var editing: Intake?
    @State private var error: String?

    var body: some View {
        NavigationStack {
            Form {
                Section("Experience") {
                    TextField("Title", text: $draft.title).accessibilityIdentifier("experience.title")
                    DatePicker("Time", selection: $draft.time)
                    Toggle("Favorite", isOn: $draft.favorite)
                    TextField("Experience notes", text: $draft.text, axis: .vertical).lineLimit(3...8)
                }
                Section("Intakes") {
                    ForEach(draft.intakes) { intake in
                        Button { editing = intake } label: { IntakeRow(intake: intake) }.tint(.primary)
                    }
                    .onDelete { draft.intakes.remove(atOffsets: $0) }
                    Button("Add intake", systemImage: "plus") { editing = Intake(time: draft.time) }
                        .accessibilityIdentifier("experience.newIntake")
                }
                Section("Timed notes") {
                    ForEach($draft.notes) { $note in
                        VStack {
                            TextField("Note", text: $note.text, axis: .vertical)
                            DatePicker("Time", selection: $note.time)
                            Toggle("Show on timeline", isOn: $note.onTimeline)
                        }
                    }
                    .onDelete { draft.notes.remove(atOffsets: $0) }
                    Button("Add timed note", systemImage: "plus") { draft.notes.append(TimedNote(time: draft.time)) }
                }
                Section("Ratings") {
                    ForEach($draft.ratings) { $rating in
                        Picker("Rating", selection: $rating.option) {
                            ForEach(Rating.options, id: \.self) { option in
                                Text(Rating(option: option).label).tag(option)
                            }
                        }
                        DatePicker("Time", selection: Binding(
                            get: { rating.time ?? draft.time }, set: { rating.time = $0 }))
                    }
                    .onDelete { draft.ratings.remove(atOffsets: $0) }
                    Button("Add rating", systemImage: "plus") { draft.ratings.append(Rating(time: draft.time)) }
                }
                if let error { Section { Text(error).foregroundStyle(.red) } }
            }
            .scrollDismissesKeyboard(.immediately)
            .navigationTitle("Experience")
            .toolbar {
                ToolbarItem(placement: .cancellationAction) { Button("Cancel", role: .cancel) { dismiss() } }
                ToolbarItem(placement: .confirmationAction) {
                    Button("Save") {
                        do { try store.save(draft); dismiss() } catch { self.error = error.localizedDescription }
                    }
                    .accessibilityIdentifier("experience.save")
                    .disabled(draft.title.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty)
                }
            }
            .sheet(item: $editing) { value in
                IntakeEditor(draft: value, names: store.substanceNames) { updated in
                    if let index = draft.intakes.firstIndex(where: { $0.id == updated.id }) { draft.intakes[index] = updated }
                    else { draft.intakes.append(updated) }
                }
            }
        }
    }
}

private struct IntakeEditor: View {
    @Environment(\.dismiss) private var dismiss
    @State var draft: Intake
    let names: [String]
    let save: (Intake) -> Void

    private var routes: [String] {
        Intake.routes.contains(draft.route) ? Intake.routes : Intake.routes + [draft.route]
    }

    var body: some View {
        NavigationStack {
            Form {
                TextField("Substance", text: $draft.substance).accessibilityIdentifier("intake.substance")
                if !names.isEmpty {
                    Menu("Previously recorded") {
                        ForEach(names, id: \.self) { name in Button(name) { draft.substance = name } }
                    }
                }
                DatePicker("Time", selection: $draft.time)
                Picker("Route", selection: $draft.route) {
                    ForEach(routes, id: \.self) { value in Text(value.capitalized).tag(value) }
                }
                TextField("Dose", value: $draft.dose, format: .number).keyboardType(.decimalPad)
                TextField("Unit", text: $draft.units)
                Toggle("Estimated dose", isOn: $draft.estimated)
                TextField("Notes", text: $draft.notes, axis: .vertical)
            }
            .navigationTitle("Intake")
            .toolbar {
                ToolbarItem(placement: .cancellationAction) { Button("Cancel", role: .cancel) { dismiss() } }
                ToolbarItem(placement: .confirmationAction) {
                    Button("Save") {
                        draft.substance = draft.substance.trimmingCharacters(in: .whitespacesAndNewlines)
                        save(draft)
                        dismiss()
                    }
                    .accessibilityIdentifier("intake.save")
                    .disabled(draft.substance.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty ||
                              draft.dose.map { !$0.isFinite || $0 < 0 } == true)
                }
            }
        }
    }
}
