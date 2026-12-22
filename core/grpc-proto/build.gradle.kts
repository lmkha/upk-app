plugins {
    alias(libs.plugins.upk.android.library)
    alias(libs.plugins.upk.grpc)
}

android {
    namespace = "com.example.upk.core.grpcproto"
}

dependencies {
    api(platform(libs.grpc.bom))
    api(libs.grpc.protobuf.lite)
    api(libs.grpc.stub)
    api(libs.grpc.kotlin.stub)
    api(libs.protobuf.kotlin.lite)
    api(libs.kotlinx.coroutines.core)
}
