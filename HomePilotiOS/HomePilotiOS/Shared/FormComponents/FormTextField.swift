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

    var body: some View {
        VStack(alignment: .leading, spacing: 4) {
            Text(title)
                .font(.subheadline)
                .foregroundColor(error != nil ? Color.red : Color.blue)
                .padding(.leading, 4)

            TextField(title, text: $text)
                .submitLabel(nextField == nil ? .done : .next)
                .onSubmit {
                    focused.wrappedValue = nextField
                }
                .focused(focused, equals: thisField)
                .padding(8)
                .keyboardType(keyboardType)
                .autocapitalization(.none)
                .background(
                    RoundedRectangle(cornerRadius: 8).fill(.gray).opacity(0.1)
                )
                .overlay(
                    RoundedRectangle(cornerRadius: 4)
                        .stroke(
                            error != nil ? Color.red : Color.clear,
                            lineWidth: 2
                        )
                        .opacity(0.5)
                )

            Text(error ?? "")
                .padding(.leading, 4)
                .foregroundColor(.red)
                .font(.caption)
        }
    }
}

struct FormTextFieldPreviewWrapper: View {
    @State var text: String = ""

    @FocusState private var focusedField: FormFocusableField?

    var body: some View {
        FormTextField(
            title: "Email",
            text: $text,
            error: "Invalid email address",
            keyboardType: .emailAddress,
            focused: $focusedField,
            thisField: .email,
            nextField: nil
        )
    }
}

struct FormTextField_Previews: PreviewProvider {
    static var previews: some View {
        FormTextFieldPreviewWrapper()
            .padding()
            .previewLayout(.sizeThatFits)
    }
}
