import SwiftUI
import Shared

struct ContentView: View {
    @StateObject private var controller = WatchRecorderController()

    private let clinicalBg = Color(red: 0.027, green: 0.051, blue: 0.071)
    private let clinicalSurface = Color(red: 0.059, green: 0.106, blue: 0.141)
    private let clinicalBorder = Color(red: 0.114, green: 0.192, blue: 0.251)
    private let clinicalTeal = Color(red: 0.0, green: 0.824, blue: 0.722)
    private let clinicalRed = Color(red: 0.957, green: 0.247, blue: 0.369)
    private let clinicalAmber = Color(red: 0.961, green: 0.620, blue: 0.043)
    private let clinicalMuted = Color(red: 0.580, green: 0.639, blue: 0.722)

    var body: some View {
        ZStack {
            clinicalBg.ignoresSafeArea()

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
        return VStack(spacing: 8) {
            Button(action: { controller.toggleSimulatedOffline() }) {
                HStack(spacing: 5) {
                    Image(systemName: "cross.case.fill")
                        .font(.system(size: 10))
                        .foregroundColor(clinicalTeal)
                    Circle()
                        .fill(isConnected ? clinicalTeal : clinicalAmber)
                        .frame(width: 6, height: 6)
                    Text(isConnected ? "Online" : "Offline")
                        .font(.system(size: 11, weight: .medium))
                        .foregroundColor(.white)
                }
                .padding(.horizontal, 10)
                .padding(.vertical, 4)
                .background(clinicalSurface)
                .overlay(
                    RoundedRectangle(cornerRadius: 12)
                        .stroke(clinicalBorder, lineWidth: 1)
                )
                .cornerRadius(12)
            }
            .buttonStyle(.plain)

            Spacer()

            ZStack {
                Circle()
                    .fill(clinicalTeal.opacity(0.12))
                    .frame(width: 82, height: 82)
                    .overlay(
                        Circle()
                            .stroke(clinicalTeal.opacity(0.35), lineWidth: 1)
                    )
                Button(action: { controller.handleStartTap() }) {
                    Image(systemName: "mic.fill")
                        .font(.system(size: 26, weight: .bold))
                        .foregroundColor(clinicalBg)
                        .frame(width: 66, height: 66)
                        .background(clinicalTeal)
                        .clipShape(Circle())
                }
                .buttonStyle(.plain)
            }

            Text("Iniciar Consulta")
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
                    .foregroundColor(clinicalAmber)
                    .padding(.horizontal, 10)
                    .padding(.vertical, 4)
                    .background(clinicalAmber.opacity(0.16))
                    .overlay(
                        RoundedRectangle(cornerRadius: 12)
                            .stroke(clinicalAmber.opacity(0.45), lineWidth: 1)
                    )
                    .cornerRadius(12)
                }
                .buttonStyle(.plain)
            } else {
                Text(controller.state.lastStatusMessage ?? "Prontuário Voice")
                    .font(.system(size: 11))
                    .foregroundColor(clinicalMuted)
                    .lineLimit(1)
            }
        }
        .padding(.vertical, 6)
    }

    private var recordingView: some View {
        VStack(spacing: 10) {
            HStack(spacing: 6) {
                Circle()
                    .fill(clinicalRed)
                    .frame(width: 7, height: 7)
                Text("EM CONSULTA")
                    .font(.system(size: 10, weight: .bold))
                    .foregroundColor(clinicalRed)
            }
            .padding(.horizontal, 10)
            .padding(.vertical, 4)
            .background(clinicalRed.opacity(0.14))
            .overlay(
                RoundedRectangle(cornerRadius: 12)
                    .stroke(clinicalRed.opacity(0.35), lineWidth: 1)
            )
            .cornerRadius(12)

            Spacer()

            Text(RecordingModelsKt.formatDurationMmSs(seconds: controller.state.elapsedSeconds))
                .font(.system(size: 34, weight: .bold, design: .monospaced))
                .foregroundColor(.white)

            HStack(spacing: 4) {
                ForEach([0.32, 0.58, 0.85, 1.0, 0.85, 0.58, 0.32], id: \.self) { factor in
                    RoundedRectangle(cornerRadius: 2)
                        .fill(clinicalTeal)
                        .frame(
                            width: 3.5,
                            height: CGFloat(4.0 + 16.0 * Double(controller.state.audioLevel) * factor)
                        )
                }
            }
            .frame(height: 20)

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
                .background(clinicalRed)
                .cornerRadius(20)
            }
            .buttonStyle(.plain)
        }
        .padding(.horizontal, 8)
        .padding(.vertical, 6)
    }

    private var confirmStopView: some View {
        VStack(spacing: 10) {
            VStack(spacing: 2) {
                Text("Encerrar consulta?")
                    .font(.system(size: 11))
                    .foregroundColor(clinicalMuted)
                Text(RecordingModelsKt.formatDurationMmSs(seconds: controller.state.elapsedSeconds))
                    .font(.system(size: 18, weight: .bold, design: .monospaced))
                    .foregroundColor(.white)
            }

            Button(action: { controller.finalizeAndSend() }) {
                HStack(spacing: 6) {
                    Image(systemName: "checkmark")
                    Text("Finalizar e Enviar")
                        .fontWeight(.bold)
                }
                .font(.system(size: 12))
                .foregroundColor(clinicalBg)
                .frame(maxWidth: .infinity)
                .padding(.vertical, 10)
                .background(clinicalTeal)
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
                .foregroundColor(clinicalRed)
                .frame(maxWidth: .infinity)
                .padding(.vertical, 10)
                .background(clinicalSurface)
                .overlay(
                    RoundedRectangle(cornerRadius: 18)
                        .stroke(clinicalBorder, lineWidth: 1)
                )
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
                    Text(controller.simulatedOffline ? "Offline (Simulação)" : "Conexão Ativa")
                        .font(.system(size: 11, weight: .semibold))
                        .foregroundColor(controller.simulatedOffline ? clinicalAmber : clinicalTeal)
                        .frame(maxWidth: .infinity)
                        .padding(.vertical, 8)
                        .background(clinicalSurface)
                        .overlay(
                            RoundedRectangle(cornerRadius: 14)
                                .stroke(clinicalBorder, lineWidth: 1)
                        )
                        .cornerRadius(14)
                }
                .buttonStyle(.plain)

                ForEach(controller.state.pendingItems, id: \.id) { item in
                    VStack(alignment: .leading, spacing: 2) {
                        Text("\(item.startedAtLabel) • \(RecordingModelsKt.formatDurationMmSs(seconds: item.durationSeconds))")
                            .font(.system(size: 11, weight: .semibold))
                            .foregroundColor(.white)
                        Text(item.status == .uploading ? "Enviando áudio..." : "Aguardando envio")
                            .font(.system(size: 10))
                            .foregroundColor(clinicalAmber)
                    }
                    .frame(maxWidth: .infinity, alignment: .leading)
                    .padding(8)
                    .background(clinicalSurface)
                    .overlay(
                        RoundedRectangle(cornerRadius: 10)
                            .stroke(clinicalBorder, lineWidth: 1)
                    )
                    .cornerRadius(10)
                }

                Button(action: { controller.closeQueueDetails() }) {
                    Text("Voltar")
                        .font(.system(size: 12))
                        .foregroundColor(.white)
                        .frame(maxWidth: .infinity)
                        .padding(.vertical, 8)
                        .background(clinicalSurface)
                        .overlay(
                            RoundedRectangle(cornerRadius: 14)
                                .stroke(clinicalBorder, lineWidth: 1)
                        )
                        .cornerRadius(14)
                }
                .buttonStyle(.plain)
            }
            .padding(.horizontal, 6)
        }
    }
}
