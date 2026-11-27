import SwiftUI
import Shared

struct ContentView: View {
    @StateObject private var controller = WatchRecorderController()

    private let emerald = Color(red: 0.0, green: 0.90, blue: 0.64)
    private let recordRed = Color(red: 1.0, green: 0.30, blue: 0.35)
    private let offlineAmber = Color(red: 1.0, green: 0.69, blue: 0.13)
    private let cardDark = Color(red: 0.09, green: 0.12, blue: 0.16)

    var body: some View {
        ZStack {
            Color(red: 0.04, green: 0.06, blue: 0.08).ignoresSafeArea()

            switch controller.state.screen {
            case .standby:
                standbyView
            case .recording:
                recordingView
            case .confirmStop:
                confirmStopView
            case .queueDetails:
                queueDetailsView
            default:
                standbyView
            }
        }
    }

    private var standbyView: some View {
        let isConnected = controller.state.connection == .connected
        return VStack(spacing: 10) {
            Button(action: { controller.toggleSimulatedOffline() }) {
                HStack(spacing: 6) {
                    Circle()
                        .fill(isConnected ? emerald : offlineAmber)
                        .frame(width: 7, height: 7)
                    Text(isConnected ? "Conectado" : "Offline")
                        .font(.system(size: 11, weight: .medium))
                        .foregroundColor(.white)
                }
                .padding(.horizontal, 10)
                .padding(.vertical, 4)
                .background(cardDark)
                .cornerRadius(12)
            }
            .buttonStyle(.plain)

            Spacer()

            Button(action: { controller.handleStartTap() }) {
                Image(systemName: "mic.fill")
                    .font(.system(size: 28, weight: .bold))
                    .foregroundColor(.black)
                    .frame(width: 70, height: 70)
                    .background(emerald)
                    .clipShape(Circle())
            }
            .buttonStyle(.plain)

            Text("Iniciar Gravação")
                .font(.system(size: 13, weight: .semibold))
                .foregroundColor(.white)

            Spacer()

            if !controller.state.pendingItems.isEmpty {
                Button(action: { controller.openQueueDetails() }) {
                    HStack(spacing: 4) {
                        Image(systemName: "arrow.triangle.2.circlepath")
                            .font(.system(size: 11))
                        Text("\(controller.state.pendingItems.count) na fila")
                            .font(.system(size: 11, weight: .semibold))
                    }
                    .foregroundColor(offlineAmber)
                    .padding(.horizontal, 10)
                    .padding(.vertical, 4)
                    .background(offlineAmber.opacity(0.2))
                    .cornerRadius(12)
                }
                .buttonStyle(.plain)
            } else {
                Text(controller.state.lastStatusMessage ?? "Pronto para consulta")
                    .font(.system(size: 11))
                    .foregroundColor(.gray)
                    .lineLimit(1)
            }
        }
        .padding(.vertical, 6)
    }

    private var recordingView: some View {
        VStack(spacing: 10) {
            HStack(spacing: 6) {
                Circle()
                    .fill(recordRed)
                    .frame(width: 8, height: 8)
                Text("GRAVANDO")
                    .font(.system(size: 11, weight: .bold))
                    .foregroundColor(recordRed)
            }

            Spacer()

            Text(RecordingModelsKt.formatDurationMmSs(seconds: controller.state.elapsedSeconds))
                .font(.system(size: 32, weight: .bold, design: .monospaced))
                .foregroundColor(.white)

            HStack(spacing: 4) {
                ForEach([0.4, 0.75, 1.0, 0.7, 0.45], id: \.self) { factor in
                    RoundedRectangle(cornerRadius: 2)
                        .fill(emerald)
                        .frame(
                            width: 4,
                            height: CGFloat(4.0 + 14.0 * Double(controller.state.audioLevel) * factor)
                        )
                }
            }
            .frame(height: 18)

            Spacer()

            Button(action: { controller.requestStopConfirmation() }) {
                HStack(spacing: 6) {
                    Image(systemName: "stop.fill")
                    Text("Encerrar")
                        .fontWeight(.bold)
                }
                .font(.system(size: 13))
                .foregroundColor(.white)
                .frame(maxWidth: .infinity)
                .padding(.vertical, 10)
                .background(recordRed)
                .cornerRadius(20)
            }
            .buttonStyle(.plain)
        }
        .padding(.horizontal, 8)
        .padding(.vertical, 6)
    }

    private var confirmStopView: some View {
        VStack(spacing: 10) {
            Text("Consulta \(RecordingModelsKt.formatDurationMmSs(seconds: controller.state.elapsedSeconds))")
                .font(.system(size: 13, weight: .semibold))
                .foregroundColor(.white)

            Button(action: { controller.finalizeAndSend() }) {
                HStack(spacing: 6) {
                    Image(systemName: "checkmark")
                    Text("Finalizar e Enviar")
                        .fontWeight(.bold)
                }
                .font(.system(size: 12))
                .foregroundColor(.black)
                .frame(maxWidth: .infinity)
                .padding(.vertical, 10)
                .background(emerald)
                .cornerRadius(18)
            }
            .buttonStyle(.plain)

            Button(action: { controller.discardRecording() }) {
                HStack(spacing: 6) {
                    Image(systemName: "trash")
                    Text("Descartar")
                        .fontWeight(.semibold)
                }
                .font(.system(size: 12))
                .foregroundColor(recordRed)
                .frame(maxWidth: .infinity)
                .padding(.vertical, 10)
                .background(cardDark)
                .cornerRadius(18)
            }
            .buttonStyle(.plain)
        }
        .padding(.horizontal, 8)
    }

    private var queueDetailsView: some View {
        ScrollView {
            VStack(spacing: 8) {
                Text("Fila de Envio")
                    .font(.system(size: 13, weight: .bold))
                    .foregroundColor(.white)

                Button(action: { controller.toggleSimulatedOffline() }) {
                    Text(controller.simulatedOffline ? "Modo Offline (Teste)" : "Rede Ativa")
                        .font(.system(size: 11, weight: .semibold))
                        .foregroundColor(controller.simulatedOffline ? offlineAmber : emerald)
                        .frame(maxWidth: .infinity)
                        .padding(.vertical, 8)
                        .background(cardDark)
                        .cornerRadius(14)
                }
                .buttonStyle(.plain)

                ForEach(controller.state.pendingItems, id: \.id) { item in
                    VStack(alignment: .leading, spacing: 2) {
                        Text("\(item.startedAtLabel) • \(RecordingModelsKt.formatDurationMmSs(seconds: item.durationSeconds))")
                            .font(.system(size: 11, weight: .semibold))
                            .foregroundColor(.white)
                        Text(item.status == .uploading ? "Enviando..." : "Aguardando envio")
                            .font(.system(size: 10))
                            .foregroundColor(offlineAmber)
                    }
                    .frame(maxWidth: .infinity, alignment: .leading)
                    .padding(8)
                    .background(cardDark)
                    .cornerRadius(10)
                }

                Button(action: { controller.closeQueueDetails() }) {
                    Text("Voltar")
                        .font(.system(size: 12))
                        .foregroundColor(.white)
                        .frame(maxWidth: .infinity)
                        .padding(.vertical, 8)
                        .background(cardDark)
                        .cornerRadius(14)
                }
                .buttonStyle(.plain)
            }
            .padding(.horizontal, 6)
        }
    }
}
