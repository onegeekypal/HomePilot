//
//  SignUpSuccessView.swift
//  HomePilotiOS
//
//  Created by onegeekypal on 30/03/2025.
//  Copyright © 2025 orgName. All rights reserved.
//

import SwiftUI

struct SignUpSuccessView: View {
    var action: () -> Void
    
    var body: some View {
        VStack {
            Text("Sign Up Success")
                .font(.title)
            Text("You have successfully signed up")
                .font(.subheadline)
            Button("Go to Log In") {
                action()
            }
        }
    }
}

#Preview {
    SignUpSuccessView(action: {})
}
