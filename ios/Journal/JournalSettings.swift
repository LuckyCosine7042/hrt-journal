// SPDX-License-Identifier: GPL-3.0-only
import SwiftUI
import UniformTypeIdentifiers

private struct ProtectedBackupFile: FileDocument {
    static var readableContentTypes: [UTType] { [.data] }
    var contents: Data

    init(contents: Data) { self.contents = contents }
    init(configuration: ReadConfiguration) throws {
        guard let data = configuration.file.regularFileContents else { throw JournalError.invalidContent }
        contents = data
    }
    func fileWrapper(configuration: WriteConfiguration) throws -> FileWrapper {
        FileWrapper(regularFileWithContents: contents)
    }
}

struct JournalSettings: View {
    @Environment(JournalStore.self) private var store
    @AppStorage("journalTheme") private var appearance = "system"
    @State private var importing = false
    @State private var exporting = false
    @State private var prompting = false
    @State private var password = ""
    @State private var importingData: Data?
    @State private var preview: JournalSnapshot?
    @State private var confirming = false
    @State private var working = false
    @State private var error: String?
    @State private var export: ProtectedBackupFile?

    var body: some View {
        List {
            Section("Appearance") {
                Picker("Theme", selection: $appearance) {
                    Text("System").tag("system")
                    Text("Light").tag("light")
                    Text("Dark").tag("dark")
                }
            }
            Section("Local backups") {
                Button("Import backup", systemImage: "tray.and.arrow.down") { importing = true }
                Button("Export encrypted backup", systemImage: "lock.doc") {
                    importingData = nil
                    password = ""
                    prompting = true
                }
                if working { ProgressView() }
                if let problem = store.problem { Text(problem).foregroundStyle(.red) }
                if let error { Text(error).foregroundStyle(.red) }
            }
            .disabled(working)
            Section("About") {
                LabeledContent("Version", value: Bundle.main.object(forInfoDictionaryKey: "CFBundleShortVersionString") as? String ?? "1.9.0")
                Link("Source and licenses", destination: URL(string: "https://github.com/LuckyCosine7042/hrt-journal")!)
                Link("Feedback", destination:
                    URL(string: "https://qm.qq.com/cgi-bin/qm/qr?k=6Mn8fyuAffcYrzNVFY2THJ9st3LPioM3")!)
                Link("Telegram", destination: URL(string: "https://t.me/TOYO8964")!)
            }
        }
        .navigationTitle("Settings")
        .fileImporter(isPresented: $importing, allowedContentTypes: [.data]) { result in
            do {
                let file = try result.get()
                working = true
                error = nil
                Task {
                    defer { working = false }
                    do {
                        let contents = try await Task.detached { try JournalBackup.readFile(file) }.value
                        if JournalBackup.isEncrypted(contents) {
                            importingData = contents
                            password = ""
                            prompting = true
                        } else { decode(contents, password: "") }
                    } catch { self.error = error.localizedDescription }
                }
            } catch { self.error = error.localizedDescription }
        }
        .fileExporter(isPresented: $exporting, document: export, contentType: .data,
                      defaultFilename: "Journal.jios") { result in
            if case let .failure(failure) = result { error = failure.localizedDescription }
            export = nil
        }
        .alert(importingData == nil ? "Encrypt backup" : "Unlock backup", isPresented: $prompting) {
            SecureField("Password", text: $password)
            Button("Continue") {
                let secret = password
                password = ""
                if let contents = importingData {
                    importingData = nil
                    decode(contents, password: secret)
                } else {
                    let snapshot = store.snapshot
                    working = true
                    error = nil
                    Task {
                        defer { working = false }
                        do {
                            let contents = try await Task.detached { try JournalBackup.encode(snapshot, password: secret) }.value
                            export = ProtectedBackupFile(contents: contents)
                            exporting = true
                        } catch { self.error = error.localizedDescription }
                    }
                }
            }.disabled(password.isEmpty || (importingData == nil && password.count < 8))
            Button("Cancel", role: .cancel) { importingData = nil; password = "" }
        } message: {
            if importingData == nil { Text("Choose a password of at least eight characters.") }
        }
        .confirmationDialog("Merge backup into Journal?", isPresented: $confirming, titleVisibility: .visible,
                            presenting: preview) { snapshot in
            Button("Merge records") {
                do { try store.merge(snapshot) } catch { self.error = error.localizedDescription }
                preview = nil
            }
            Button("Cancel", role: .cancel) { preview = nil }
        } message: { snapshot in
            Text("\(snapshot.experiences.count) experiences, \(snapshot.substances.count) custom substances and \(snapshot.labs.count) lab results. Existing records are retained. Android plans, stock and preferences are skipped.")
        }
    }

    private func decode(_ contents: Data, password: String) {
        working = true
        error = nil
        Task {
            defer { working = false }
            do {
                preview = try await Task.detached { try JournalBackup.decode(contents, password: password) }.value
                confirming = true
            } catch { self.error = error.localizedDescription }
        }
    }
}
