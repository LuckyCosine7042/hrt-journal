// SPDX-License-Identifier: GPL-3.0-only
import Foundation

enum CheckError: Error { case failed(String) }

func check(_ condition: @autoclosure () -> Bool, _ description: String) throws {
    if !condition() { throw CheckError.failed(description) }
}

let android = Data("""
{
  "experiences":[{"title":"Simulator sample","text":"Synthesized for testing","sortDate":1785000000000,"isFavorite":true,
    "ingestions":[{"substanceName":"Test substance","time":1785000000000,"administrationRoute":"ORAL","dose":1.5,"units":"mg","isDoseAnEstimate":true}],
    "ratings":[{"option":"twoPlus","time":1785000060000}],
    "timedNotes":[{"time":1785000120000,"note":"Sample note","isPartOfTimeline":true}]}],
  "customSubstances":[{"name":"Test substance","units":"mg","description":"Test profile","halfLifeHours":2,"peakHours":0.5}]
}
""".utf8)
let decoded = try JournalBackup.decode(android)
try check(decoded.experiences.count == 1 && decoded.substances.count == 1, "Journal and profile import")
let entry = decoded.experiences[0]
try check(entry.intakes[0].dose == 1.5 && entry.ratings[0].label == "++" &&
          entry.notes[0].text == "Sample note" && entry.favorite, "Android field mapping")
try check(entry.time.timeIntervalSince1970 == 1785000000, "Epoch milliseconds")
let repeated = try JournalBackup.decode(android)
try check(repeated.experiences[0].id == entry.id, "Stable import ID")
let sealed = try JournalBackup.encode(decoded, password: "Smoke-test-only")
try check(JournalBackup.isEncrypted(sealed), "Encrypted envelope")
let roundTrip = try JournalBackup.decode(sealed, password: "Smoke-test-only")
try check(roundTrip == decoded, "Lossless encrypted round trip")
do {
    _ = try JournalBackup.decode(sealed, password: "Wrong-test-password")
    throw CheckError.failed("Wrong password accepted")
} catch JournalError.invalidPassword {}
var damaged = sealed
damaged[damaged.index(before: damaged.endIndex)] ^= 1
do {
    _ = try JournalBackup.decode(damaged, password: "Smoke-test-only")
    throw CheckError.failed("Damaged backup accepted")
} catch JournalError.invalidPassword {}
let curve = TimingCurve(halfLifeHours: 2, peakHours: 0.5)!
try check(abs(curve.relativeLevel(at: 0.5) - 1) < 1e-10, "Specified Tmax")
try check(curve.relativeLevel(at: 0) == 0 && curve.relativeLevel(at: 12) < 0.05, "Curve rise and decay")
try check(TimingCurve(halfLifeHours: 1, peakHours: 2) == nil, "Unsupported timing rejected")
print("Android backup, encryption, validation, and timing checks passed.")
