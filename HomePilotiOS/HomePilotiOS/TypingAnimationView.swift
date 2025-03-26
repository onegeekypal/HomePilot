import SwiftUI

struct TypingAnimationView: View {
    var textToType = "typing...."
    var onCompletion: (() -> Void) = {}
    @State private var animatedText: String = ""

    var body: some View {
        VStack {
            Text(animatedText)
        }
        .onAppear {
            animatedText = ""  // Reset the text
            animateText()
        }
    }

    func animateText() {
        for (index, character) in textToType.enumerated() {
            DispatchQueue.main.asyncAfter(
                deadline: .now() + Double(index) * 0.1
            ) {
                animatedText.append(character)
                if animatedText == textToType {
                    onCompletion()
                }
                UIImpactFeedbackGenerator(style: .light).impactOccurred()
            }
        }
    }
}

struct TypingAnimationView_Previews: PreviewProvider {
    static var previews: some View {
        TypingAnimationView()
    }
}
