// SPDX-License-Identifier: GPL-3.0-only
import Foundation
import Observation

@MainActor
@Observable
final class JournalStore {
    private(set) var snapshot = JournalSnapshot()
    private(set) var problem: String?
    private var file: URL?

    init() {
        do {
            let manager = FileManager.default
            var folder = try manager.url(for: .applicationSupportDirectory, in: .userDomainMask,
                appropriateFor: nil, create: true).appendingPathComponent("Journal", isDirectory: true)
            try manager.createDirectory(at: folder, withIntermediateDirectories: true)
            var properties = URLResourceValues()
            properties.isExcludedFromBackup = true
            try folder.setResourceValues(properties)
            let file = folder.appendingPathComponent("journal.json")
            if manager.fileExists(atPath: file.path) {
                let snapshot = try JSONDecoder().decode(JournalSnapshot.self, from: Data(contentsOf: file))
                try snapshot.validate()
                self.snapshot = snapshot
            }
            self.file = file
        } catch {
            problem = JournalError.unavailableStore.localizedDescription
        }
    }

    func edit(_ transform: (inout JournalSnapshot) -> Void) throws {
        guard let file else { throw JournalError.unavailableStore }
        var updated = snapshot
        transform(&updated)
        guard updated != snapshot else { return }
        try updated.validate()
        try JSONEncoder().encode(updated).write(to: file, options: [.atomic, .completeFileProtection])
        snapshot = updated
    }

    func save(_ experience: Experience) throws {
        try edit { data in
            if let index = data.experiences.firstIndex(where: { $0.id == experience.id }) {
                data.experiences[index] = experience
            } else {
                data.experiences.append(experience)
            }
        }
    }

    func merge(_ imported: JournalSnapshot) throws {
        try edit { data in
            let knownEntries = Set(data.experiences.map(\.id))
            let knownLabs = Set(data.labs.map(\.id))
            let knownSubstances = Set(data.substances.map(\.id))
            data.experiences += imported.experiences.filter { !knownEntries.contains($0.id) }
            data.labs += imported.labs.filter { !knownLabs.contains($0.id) }
            data.substances += imported.substances.filter { !knownSubstances.contains($0.id) }
        }
    }

    var substanceNames: [String] {
        Set(snapshot.substances.map(\.name) + snapshot.experiences.flatMap { $0.intakes.map(\.substance) })
            .sorted { $0.localizedStandardCompare($1) == .orderedAscending }
    }
}
