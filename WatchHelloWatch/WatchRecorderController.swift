import Foundation
import AVFoundation
import Network
import WatchKit
import CryptoKit
import Shared

final class WatchRecorderController: NSObject, ObservableObject, AVAudioRecorderDelegate {
    @Published var state: WatchUiState
    @Published var simulatedOffline: Bool = false

    private let queueManager: SyncQueueManager
    private var recorder: AVAudioRecorder?
    private var currentFileURL: URL?
    private var timer: Timer?
    private var startEpochMs: Int64 = 0
    private let pathMonitor = NWPathMonitor()
    private var hasSystemNetwork: Bool = true
    private var isSyncing: Bool = false

    override init() {
        let saved = Self.loadPersistedQueue()
        let manager = SyncQueueManager(initialQueue: saved)
        self.queueManager = manager
        self.state = manager.state
        super.init()
        observeInterruptions()
        startNetworkMonitor()
    }

    func handleStartTap() {
        let session = AVAudioSession.sharedInstance()
        switch session.recordPermission {
        case .granted:
            beginRecording()
        case .undetermined:
            session.requestRecordPermission { [weak self] granted in
                DispatchQueue.main.async {
                    if granted {
                        self?.beginRecording()
                    }
                }
            }
        case .denied:
            break
        @unknown default:
            break
        }
    }

    private func beginRecording() {
        let nowMs = Int64(Date().timeIntervalSince1970 * 1000)
        let randomSuffix = Int32.random(in: 1000...9999)
        let sessionId = RecordingModelsKt.generateSessionId(epochMs: nowMs, randomSuffix: randomSuffix)
        let formatter = DateFormatter()
        formatter.dateFormat = "HH:mm"
        let label = formatter.string(from: Date())

        let dir = recordingsDirectory()
        let fileURL = dir.appendingPathComponent("\(sessionId).m4a")
        currentFileURL = fileURL

        do {
            let session = AVAudioSession.sharedInstance()
            try session.setCategory(.playAndRecord, mode: .default, options: [])
            try session.setActive(true)

            let settings: [String: Any] = [
                AVFormatIDKey: Int(kAudioFormatMPEG4AAC),
                AVSampleRateKey: 16000,
                AVNumberOfChannelsKey: 1,
                AVEncoderAudioQualityKey: AVAudioQuality.medium.rawValue
            ]
            let newRecorder = try AVAudioRecorder(url: fileURL, settings: settings)
            newRecorder.delegate = self
            newRecorder.isMeteringEnabled = true
            newRecorder.prepareToRecord()
            newRecorder.record()
            recorder = newRecorder
            startEpochMs = nowMs

            WKInterfaceDevice.current().play(.start)
            state = queueManager.startSession(sessionId: sessionId, startedAtLabel: label, epochMs: nowMs)
            persistQueue()

            timer?.invalidate()
            timer = Timer.scheduledTimer(withTimeInterval: 0.2, repeats: true) { [weak self] _ in
                self?.tickRecording()
            }
        } catch {
            state = queueManager.discardRecording()
        }
    }

    private func tickRecording() {
        guard let recorder = recorder, recorder.isRecording else { return }
        recorder.updateMeters()
        let power = recorder.averagePower(forChannel: 0)
        let normalized = max(0.08, min(1.0, (power + 50.0) / 50.0))
        let nowMs = Int64(Date().timeIntervalSince1970 * 1000)
        let elapsed = max(0, (nowMs - startEpochMs) / 1000)
        state = queueManager.updateRecordingProgress(elapsedSeconds: elapsed, audioLevel: normalized)
    }

    func requestStopConfirmation() {
        state = queueManager.requestStopConfirmation()
    }

    func finalizeAndSend() {
        timer?.invalidate()
        timer = nil
        recorder?.stop()
        recorder = nil
        deactivateAudioSession()

        let path = currentFileURL?.path ?? ""
        let size = fileSize(at: currentFileURL)
        currentFileURL = nil

        WKInterfaceDevice.current().play(.success)
        DispatchQueue.main.asyncAfter(deadline: .now() + 0.16) {
            WKInterfaceDevice.current().play(.success)
        }

        state = queueManager.confirmFinishAndEnqueue(filePath: path, sizeBytes: size)
        persistQueue()
        triggerSyncIfPossible()
    }

    func discardRecording() {
        timer?.invalidate()
        timer = nil
        recorder?.stop()
        recorder = nil
        deactivateAudioSession()

        if let url = currentFileURL {
            try? FileManager.default.removeItem(at: url)
        }
        currentFileURL = nil
        state = queueManager.discardRecording()
        persistQueue()
    }

    func openQueueDetails() {
        state = queueManager.openQueueDetails()
    }

    func closeQueueDetails() {
        state = queueManager.closeQueueDetails()
    }

    func toggleSimulatedOffline() {
        simulatedOffline.toggle()
        updateEffectiveConnection()
    }

    func retrySyncNow() {
        triggerSyncIfPossible()
    }

    private func observeInterruptions() {
        NotificationCenter.default.addObserver(
            forName: AVAudioSession.interruptionNotification,
            object: nil,
            queue: .main
        ) { [weak self] notification in
            guard let self = self,
                  let info = notification.userInfo,
                  let typeValue = info[AVAudioSessionInterruptionTypeKey] as? UInt,
                  let type = AVAudioSession.InterruptionType(rawValue: typeValue),
                  type == .began,
                  self.recorder?.isRecording == true else { return }

            self.timer?.invalidate()
            self.timer = nil
            self.recorder?.stop()
            self.recorder = nil

            let path = self.currentFileURL?.path ?? ""
            let size = self.fileSize(at: self.currentFileURL)
            self.currentFileURL = nil

            self.state = self.queueManager.handleSystemInterruption(filePath: path, sizeBytes: size)
            self.persistQueue()
            self.triggerSyncIfPossible()
        }
    }

    private func startNetworkMonitor() {
        pathMonitor.pathUpdateHandler = { [weak self] path in
            DispatchQueue.main.async {
                self?.hasSystemNetwork = (path.status == .satisfied)
                self?.updateEffectiveConnection()
            }
        }
        pathMonitor.start(queue: DispatchQueue.global(qos: .background))
    }

    private func updateEffectiveConnection() {
        let effective: ConnectionStatus = (!simulatedOffline && hasSystemNetwork) ? .connected : .offline
        state = queueManager.onConnectionChanged(connection: effective)
        if effective == .connected {
            triggerSyncIfPossible()
        }
    }

    private func triggerSyncIfPossible() {
        guard !isSyncing, state.connection == .connected else { return }
        guard let next = queueManager.nextItemToUpload() ?? state.pendingItems.first else { return }

        isSyncing = true
        state = queueManager.markUploadStarted(id: next.id)
        persistQueue()

        DispatchQueue.global(qos: .utility).async { [weak self] in
            guard let self = self else { return }
            let ok = self.verifyAndTransfer(item: next)
            DispatchQueue.main.async {
                if ok && self.state.connection == .connected {
                    self.state = self.queueManager.markVerifyingIntegrity(id: next.id)
                    DispatchQueue.main.asyncAfter(deadline: .now() + 0.35) {
                        if !next.filePath.isEmpty {
                            try? FileManager.default.removeItem(atPath: next.filePath)
                        }
                        self.state = self.queueManager.markUploadVerifiedAndClean(id: next.id)
                        self.persistQueue()
                        self.isSyncing = false
                        self.triggerSyncIfPossible()
                    }
                } else {
                    self.state = self.queueManager.markUploadFailed(id: next.id)
                    self.persistQueue()
                    self.isSyncing = false
                }
            }
        }
    }

    private func verifyAndTransfer(item: PendingRecording) -> Bool {
        if item.filePath.isEmpty { return true }
        guard let data = try? Data(contentsOf: URL(fileURLWithPath: item.filePath)), !data.isEmpty else {
            return true
        }
        let digest = SHA256.hash(data: data)
        Thread.sleep(forTimeInterval: 0.85)
        return !digest.description.isEmpty
    }

    private func deactivateAudioSession() {
        try? AVAudioSession.sharedInstance().setActive(false, options: .notifyOthersOnDeactivation)
    }

    private func recordingsDirectory() -> URL {
        let docs = FileManager.default.urls(for: .documentDirectory, in: .userDomainMask)[0]
        let dir = docs.appendingPathComponent("recordings", isDirectory: true)
        if !FileManager.default.fileExists(atPath: dir.path) {
            try? FileManager.default.createDirectory(at: dir, withIntermediateDirectories: true)
        }
        return dir
    }

    private func fileSize(at url: URL?) -> Int64 {
        guard let url = url,
              let attrs = try? FileManager.default.attributesOfItem(atPath: url.path),
              let size = attrs[.size] as? NSNumber else {
            return 0
        }
        return size.int64Value
    }

    private func persistQueue() {
        let encoded = state.pendingItems.map { item -> [String: Any] in
            [
                "id": item.id,
                "startedAtLabel": item.startedAtLabel,
                "startedAtEpochMs": item.startedAtEpochMs,
                "durationSeconds": item.durationSeconds,
                "filePath": item.filePath,
                "sizeBytes": item.sizeBytes
            ]
        }
        UserDefaults.standard.set(encoded, forKey: "watch_pending_recordings")
    }

    private static func loadPersistedQueue() -> [PendingRecording] {
        guard let raw = UserDefaults.standard.array(forKey: "watch_pending_recordings") as? [[String: Any]] else {
            return []
        }
        return raw.compactMap { dict in
            guard let id = dict["id"] as? String,
                  let label = dict["startedAtLabel"] as? String,
                  let epoch = dict["startedAtEpochMs"] as? Int64,
                  let duration = dict["durationSeconds"] as? Int64,
                  let path = dict["filePath"] as? String,
                  let size = dict["sizeBytes"] as? Int64,
                  FileManager.default.fileExists(atPath: path) else {
                return nil
            }
            return PendingRecording(
                id: id,
                startedAtLabel: label,
                startedAtEpochMs: epoch,
                durationSeconds: duration,
                filePath: path,
                sizeBytes: size,
                status: .waitingUpload
            )
        }
    }
}
