// SPDX-License-Identifier: GPL-3.0-only
import Foundation

struct Experience: Codable, Identifiable, Equatable {
    var id = UUID()
    var title = ""
    var text = ""
    var time = Date()
    var favorite = false
    var location: String?
    var intakes: [Intake] = []
    var notes: [TimedNote] = []
    var ratings: [Rating] = []
}

struct Intake: Codable, Identifiable, Equatable {
    var id = UUID()
    var substance = ""
    var route = "ORAL"
    var time = Date()
    var end: Date?
    var dose: Double?
    var units = "mg"
    var notes = ""
    var consumer: String?
    var estimated = false
    var standardDeviation: Double?
    var releaseForm: String?

    static let routes = ["ORAL", "SUBLINGUAL", "BUCCAL", "INSUFFLATED", "INHALED",
                         "TRANSDERMAL", "INTRAMUSCULAR", "SUBCUTANEOUS", "RECTAL", "OTHER"]
    var amount: String {
        dose.map { (estimated ? "≈" : "") + $0.formatted() + (units.isEmpty ? "" : " " + units) } ?? "—"
    }
}

struct TimedNote: Codable, Identifiable, Equatable {
    var id = UUID()
    var time = Date()
    var text = ""
    var onTimeline = true
}

struct Rating: Codable, Identifiable, Equatable {
    var id = UUID()
    var time: Date?
    var option = "minus"

    static let options = ["minus", "plusMinus", "plus", "twoPlus", "threePlus", "fourPlus"]
    var label: String {
        guard let index = Self.options.firstIndex(of: option) else { return option }
        return ["−", "±", "+", "++", "+++", "++++"][index]
    }
}

struct Substance: Codable, Identifiable, Equatable {
    var id: String { name }
    var name: String
    var units = "mg"
    var notes = ""
    var halfLifeHours: Double?
    var peakHours: Double?
}

struct Reminder: Codable, Identifiable, Equatable {
    var id = UUID()
    var substance: String
    var hour: Int
    var minute: Int
}

struct Lab: Codable, Identifiable, Equatable {
    var id = UUID()
    var channel: Hormone = .estradiol
    var amount: Double
    var time = Date()
}

enum Hormone: String, Codable, CaseIterable, Identifiable {
    case estradiol = "Estradiol", testosterone = "Testosterone", cyproterone = "Cyproterone"
    var id: Self { self }
    var label: String {
        switch self {
        case .estradiol: "E2"
        case .testosterone: "T"
        case .cyproterone: "CPA"
        }
    }
    var units: String {
        switch self {
        case .estradiol: "pg/mL"
        case .testosterone: "ng/dL"
        case .cyproterone: "ng/mL"
        }
    }

    func massValue(_ value: Double, units source: String) -> Double? {
        guard value.isFinite, value >= 0 else { return nil }
        if source == units { return value }
        switch (self, source) {
        case (.estradiol, "pmol/L"): return value * (272.38 / 1000)
        case (.testosterone, "nmol/L"): return value * (288.42 / 10)
        default: return nil
        }
    }

    func convertedValue(_ value: Double) -> Double {
        switch self {
        case .estradiol: value / (272.38 / 1000)
        case .testosterone: value / (288.42 / 10)
        case .cyproterone: value
        }
    }

    var alternativeUnit: String? {
        switch self {
        case .estradiol: "pmol/L"
        case .testosterone: "nmol/L"
        case .cyproterone: nil
        }
    }

    static let journalNames: Set<String> = [
        "estradiol", "estradiol valerate", "estradiol benzoate", "estradiol cypionate",
        "estradiol enanthate", "testosterone", "testosterone cypionate", "testosterone enanthate",
        "progesterone", "cyproterone acetate", "spironolactone", "finasteride", "dutasteride"
    ]
}

struct JournalSnapshot: Codable, Equatable {
    var format = 1
    var experiences: [Experience] = []
    var substances: [Substance] = []
    var labs: [Lab] = []
}

enum JournalError: LocalizedError {
    case unsupportedBackup, tooLarge, invalidContent, invalidPassword, unavailableStore
    var errorDescription: String? {
        switch self {
        case .unsupportedBackup: String(localized: "Unsupported backup format.")
        case .tooLarge: String(localized: "This backup exceeds the 32 MB import limit.")
        case .invalidContent: String(localized: "Some entries in the backup contain invalid data.")
        case .invalidPassword: String(localized: "The password is incorrect or the backup is damaged.")
        case .unavailableStore: String(localized: "The local journal could not be opened. Your existing file has been kept.")
        }
    }
}

extension JournalSnapshot {
    func validate() throws {
        guard format == 1 else { throw JournalError.unsupportedBackup }
        guard Set(experiences.map(\.id)).count == experiences.count,
              Set(labs.map(\.id)).count == labs.count,
              Set(substances.map(\.id)).count == substances.count,
              labs.allSatisfy({ $0.amount.isFinite && $0.amount >= 0 }),
              experiences.allSatisfy({ entry in
                  Set(entry.intakes.map(\.id)).count == entry.intakes.count &&
                  Set(entry.notes.map(\.id)).count == entry.notes.count &&
                  Set(entry.ratings.map(\.id)).count == entry.ratings.count &&
                  entry.intakes.allSatisfy { intake in
                      intake.dose?.isFinite != false && intake.end.map { $0 >= intake.time } != false
                  }
              })
        else { throw JournalError.invalidContent }
    }
}
