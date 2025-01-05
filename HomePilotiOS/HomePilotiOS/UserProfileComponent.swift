//import SwiftUI
//
//struct UserProfileComponent: View {
////    @State var userData = Auth.auth().currentUser
//    var imageSize: CGFloat = 46
//
//    var body: some View {
//        if let userPhoto = userData?.photoURL {
//            AsyncImage(url: userPhoto, content: {
//                phase in
//                if let image = phase.image {
//                    image
//                        .resizable()
//                } else {
//                    ProgressView()
//                        .frame(width: imageSize, height: imageSize)
//                        .background(.gray)
//                }
//            })
//            .frame(width: imageSize, height: imageSize)
//            .aspectRatio(contentMode: .fit)
//            .clipShape(.circle)
//            .padding(.all, 5)
//            .shadow(radius: 10)
//
//        } else {
//            Image(systemName: "person.circle.fill")
//                .resizable()
//                .frame(width: imageSize, height: imageSize)
//                .scaledToFill()
//                .foregroundColor(.gray)
//                .shadow(radius: 10)
//        }
//    }
//}
//
//struct UserProfileComponent_Previews: PreviewProvider {
//    static var previews: some View {
//        UserProfileComponent()
//            .padding()
//            .previewLayout(.sizeThatFits)
//    }
//}
