//
//  FormTextField.swift
//  HomePilotiOS
//
//  Created by onegeekypal on 27/03/2025.
//  Copyright © 2025 orgName. All rights reserved.
//

import SwiftUI

struct FormTextField: View {
    let title: String
    @Binding var text: String
    let error: String?
    let keyboardType: UIKeyboardType
    let focused: FocusState<FormFocusableField?>.Binding
    let thisField: FormFocusableField
    let nextField: FormFocusableField?
    let isSecure: Bool

    init(
        title: String,
        text: Binding<String>,
        error: String?,
        keyboardType: UIKeyboardType = .default,
        focused: FocusState<FormFocusableField?>.Binding,
        thisField: FormFocusableField,
        nextField: FormFocusableField?,
        isSecure: Bool = false
    ) {
        self.title = title
        self._text = text
        self.error = error
        self.keyboardType = keyboardType
        self.focused = focused
        self.thisField = thisField
        self.nextField = nextField
        self.isSecure = isSecure
    }

    var body: some View {
        let hasError = !(error ?? "").isEmpty

        VStack(alignment: .leading, spacing: 4) {
            Text(title)
                .font(.headline)
                .foregroundColor(
                    hasError ? Color.red : Asset.appPrimary.swiftUIColor
                )
                .padding(.leading, 4)
                .animation(.easeInOut(duration: 0.6), value: hasError)

            Group {
                if isSecure {
                    SecureField(title, text: $text)
                } else {
                    TextField(title, text: $text)
                }
            }
            .submitLabel(nextField == nil ? .done : .next)
            .onSubmit {
                focused.wrappedValue = nextField
            }
            .focused(focused, equals: thisField)
            .padding(8)
            .keyboardType(keyboardType)
            .textInputAutocapitalization(.never)
            .glassSurfaceBackground(
                cornerRadius: 8,
                interactive: true,
            )
            .shadow(color: hasError ? .red : .clear, radius: hasError ? 1 : 0)
            .animation(.easeInOut(duration: 0.6), value: hasError)

            if (hasError) {
                Text(error!)
                    .padding(.leading, 4)
                    .foregroundColor(.red)
                    .font(.subheadline)
                    .opacity(hasError ? 1 : 0)
                    .offset(y: hasError ? 0 : -8)
                    .animation(.easeInOut(duration: 0.6), value: hasError)
            }

        }
        .animation(.easeInOut(duration: 0.6), value: hasError)
    }
}

struct FormTextFieldPreviewWrapper: View {
    @State var text: String = ""

    @FocusState private var focusedField: FormFocusableField?

    var body: some View {
        VStack(spacing: 20) {
            FormTextField(
                title: "Email",
                text: $text,
                error: nil,
                keyboardType: .emailAddress,
                focused: $focusedField,
                thisField: .email,
                nextField: nil
            )

            FormTextField(
                title: "Email",
                text: $text,
                error: "Invalid email address",
                keyboardType: .emailAddress,
                focused: $focusedField,
                thisField: .email,
                nextField: nil
            )
            
            FormTextField(
                title: "Password",
                text: $text,
                error: nil,
                keyboardType: .default,
                focused: $focusedField,
                thisField: .email,
                nextField: nil,
                isSecure: true
            )
        }
    }
}

struct FormTextField_Previews: PreviewProvider {
    static var previews: some View {
        FormTextFieldPreviewWrapper()
            .padding()
            .previewLayout(.sizeThatFits)
    }
}

