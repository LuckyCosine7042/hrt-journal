// SPDX-License-Identifier: GPL-3.0-only
import CommonCrypto
import CryptoKit
import Foundation
import Security

enum JournalBackup {
    private static let nativeMagic = Data("JIOS1".utf8)
    private static let androidMagic = Data("JENC1".utf8)
    private static let maxBytes = 32 * 1024 * 1024

    static func isEncrypted(_ data: Data) -> Bool {
        data.starts(with: nativeMagic) || data.starts(with: androidMagic)
    }

    static func readFile(_ url: URL) throws -> Data {
        let opened = url.startAccessingSecurityScopedResource()
        defer { if opened { url.stopAccessingSecurityScopedResource() } }
        let handle = try FileHandle(forReadingFrom: url)
        defer { try? handle.close() }
        let data = try handle.read(upToCount: maxBytes + 1) ?? Data()
        guard data.count <= maxBytes else { throw JournalError.tooLarge }
        return data
    }

    static func decode(_ file: Data, password: String = "") throws -> JournalSnapshot {
        guard file.count <= maxBytes else { throw JournalError.tooLarge }
        let isNative = file.starts(with: nativeMagic)
        let data: Data
        if isEncrypted(file) { data = try decrypt(file, password: password, native: isNative) }
        else { data = file }
        let decoder = JSONDecoder()
        if isNative {
            let snapshot = try decoder.decode(JournalSnapshot.self, from: data)
            try snapshot.validate()
            return snapshot
        }
        let snapshot = try decoder.decode(AndroidExport.self, from: data).snapshot()
        try snapshot.validate()
        return snapshot
    }

    static func encode(_ snapshot: JournalSnapshot, password: String) throws -> Data {
        try snapshot.validate()
        var salt = Data(count: 16)
        let status = salt.withUnsafeMutableBytes { bytes in
            SecRandomCopyBytes(kSecRandomDefault, bytes.count, bytes.baseAddress!)
        }
        guard status == errSecSuccess else { throw JournalError.invalidContent }
        let key = try derive(password, salt: salt, rounds: 600_000)
        let header = nativeMagic + salt
        let payload = try JSONEncoder().encode(snapshot)
        guard payload.count <= maxBytes - 49 else { throw JournalError.tooLarge }
        let box = try AES.GCM.seal(payload, using: key, authenticating: header)
        guard let combined = box.combined else { throw JournalError.invalidContent }
        return header + combined
    }

    private static func decrypt(_ data: Data, password: String, native: Bool) throws -> Data {
        let saltStart = native ? 5 : 6
        let headerEnd = saltStart + 16
        guard data.count >= headerEnd + 28, native || data[5] == 16 else { throw JournalError.invalidContent }
        let salt = Data(data[saltStart..<headerEnd])
        let key = try derive(password, salt: salt, rounds: native ? 600_000 : 100_000)
        do {
            let box = try AES.GCM.SealedBox(combined: Data(data.dropFirst(headerEnd)))
            return try AES.GCM.open(box, using: key, authenticating: native ? Data(data.prefix(headerEnd)) : Data())
        } catch {
            throw JournalError.invalidPassword
        }
    }

    private static func derive(_ password: String, salt: Data, rounds: UInt32) throws -> SymmetricKey {
        guard !password.isEmpty else { throw JournalError.invalidPassword }
        let passwordBytes = Array(password.utf8)
        var output = [UInt8](repeating: 0, count: 32)
        defer { for i in output.indices { output[i] = 0 } }
        let count = output.count
        let status = passwordBytes.withUnsafeBytes { pass in
            salt.withUnsafeBytes { saltBytes in
                CCKeyDerivationPBKDF(CCPBKDFAlgorithm(kCCPBKDF2),
                    pass.baseAddress!.assumingMemoryBound(to: CChar.self), pass.count,
                    saltBytes.baseAddress!.assumingMemoryBound(to: UInt8.self), saltBytes.count,
                    CCPseudoRandomAlgorithm(kCCPRFHmacAlgSHA256), rounds, &output, count)
            }
        }
        guard status == kCCSuccess else { throw JournalError.invalidPassword }
        return SymmetricKey(data: output)
    }
}

private struct AndroidExport: Codable {
    struct Item: Codable {
        var substanceName: String
        var time: Int64
        var endTime: Int64?
        var administrationRoute: String
        var dose: Double?
        var isDoseAnEstimate: Bool?
        var estimatedDoseStandardDeviation: Double?
        var units: String?
        var notes: String?
        var consumerName: String?
        var releaseForm: String?
        var customUnitId: Int?
    }

    struct Entry: Codable {
        struct Note: Codable {
            var time: Int64
            var note: String
            var isPartOfTimeline: Bool?
        }
        struct Score: Codable {
            var time: Int64?
            var option: String
        }
        struct Location: Codable { var name: String }
        var title: String
        var text: String?
        var sortDate: Int64
        var isFavorite: Bool?
        var ingestions: [Item]?
        var timedNotes: [Note]?
        var ratings: [Score]?
        var location: Location?
    }

    struct Custom: Codable {
        var name: String
        var units: String
        var description: String
        var halfLifeHours: Double?
        var peakHours: Double?
    }

    struct Preferences: Codable { var stringValues: [String: String]? }
    struct LabExport: Codable {
        var id: String
        var channel: Hormone
        var amount: Double
        var units: String
        var time: Int64
    }
    struct HRTExport: Codable { var labs: [LabExport]? }

    var experiences: [Entry]?
    var customSubstances: [Custom]?
    var preferences: Preferences?

    func snapshot() throws -> JournalSnapshot {
        guard experiences != nil || customSubstances != nil || preferences?.stringValues?["key_hrt_state"] != nil
        else { throw JournalError.unsupportedBackup }
        let encoder = JSONEncoder()
        encoder.outputFormatting = .sortedKeys
        var occurrences: [Data: Int] = [:]
        let entries = try (experiences ?? []).map { entry in
            let encoded = try encoder.encode(entry)
            let occurrence = occurrences[encoded, default: 0]
            occurrences[encoded] = occurrence + 1
            var result = Experience(id: stableID(encoded + Data("#\(occurrence)".utf8)),
                title: entry.title, text: entry.text ?? "", time: date(entry.sortDate),
                favorite: entry.isFavorite ?? false, location: entry.location?.name)
            result.intakes = (entry.ingestions ?? []).map {
                Intake(substance: $0.substanceName, route: $0.administrationRoute, time: date($0.time),
                    end: $0.endTime.map(date), dose: $0.dose, units: $0.units ?? "", notes: $0.notes ?? "",
                    consumer: $0.consumerName, estimated: $0.isDoseAnEstimate ?? false,
                    standardDeviation: $0.estimatedDoseStandardDeviation, releaseForm: $0.releaseForm)
            }
            result.notes = (entry.timedNotes ?? []).map {
                TimedNote(time: date($0.time), text: $0.note, onTimeline: $0.isPartOfTimeline ?? true)
            }
            result.ratings = (entry.ratings ?? []).map { Rating(time: $0.time.map(date), option: $0.option) }
            return result
        }
        let substances = (customSubstances ?? []).map {
            Substance(name: $0.name, units: $0.units, notes: $0.description,
                halfLifeHours: $0.halfLifeHours, peakHours: $0.peakHours)
        }
        var labs: [Lab] = []
        if let embedded = preferences?.stringValues?["key_hrt_state"] {
            let hrt = try JSONDecoder().decode(HRTExport.self, from: Data(embedded.utf8))
            labs = try (hrt.labs ?? []).map {
                guard let amount = $0.channel.massValue($0.amount, units: $0.units) else { throw JournalError.invalidContent }
                return Lab(id: stableID(Data("android-lab:\($0.id)".utf8)),
                    channel: $0.channel, amount: amount, time: date($0.time))
            }
        }
        return JournalSnapshot(experiences: entries, substances: substances, labs: labs)
    }
}

private func date(_ milliseconds: Int64) -> Date {
    Date(timeIntervalSince1970: Double(milliseconds) / 1000)
}

private func stableID(_ data: Data) -> UUID {
    let b = Array(SHA256.hash(data: data).prefix(16))
    return UUID(uuid: (b[0], b[1], b[2], b[3], b[4], b[5], (b[6] & 15) | 128, b[7],
        (b[8] & 63) | 128, b[9], b[10], b[11], b[12], b[13], b[14], b[15]))
}
