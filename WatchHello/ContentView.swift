import SwiftUI
import Shared

struct ContentView: View {
    private let sampleDuration = RecordingModelsKt.formatDurationMmSs(seconds: 0)

    var body: some View {
        VStack(spacing: 12) {
            Image(systemName: "applewatch")
                .font(.system(size: 40))
                .foregroundColor(.green)
            Text("Prontuário Voice")
                .font(.title2)
                .fontWeight(.bold)
            Text("Abra o app no Apple Watch para gravar consultas (\(sampleDuration)).")
                .font(.footnote)
                .foregroundColor(.secondary)
                .multilineTextAlignment(.center)
                .padding(.horizontal)
        }
        .padding()
    }
}
