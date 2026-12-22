import com.google.protobuf.gradle.ProtobufExtension
import org.gradle.api.artifacts.VersionCatalogsExtension

plugins {
    id("com.google.protobuf")
}

val libs = extensions
    .getByType(VersionCatalogsExtension::class.java)
    .named("libs")

val protobufVersion = libs
    .findVersion("protobufKotlinLite")
    .get()
    .requiredVersion

val grpcVersion = libs
    .findVersion("grpc")
    .get()
    .requiredVersion

val grpcKotlinVersion = libs
    .findVersion("grpcKotlin")
    .get()
    .requiredVersion

extensions.configure<ProtobufExtension> {
    protoc {
        artifact = "com.google.protobuf:protoc:$protobufVersion"
    }

    plugins {
        create("grpc") {
            artifact = "io.grpc:protoc-gen-grpc-java:$grpcVersion"
        }
        create("grpckt") {
            artifact = "io.grpc:protoc-gen-grpc-kotlin:$grpcKotlinVersion:jdk8@jar"
        }
    }

    generateProtoTasks {
        all().forEach { task ->
            task.builtins {
                create("java") {
                    option("lite")
                }
                create("kotlin") {
                    option("lite")
                }
            }
            task.plugins {
                create("grpc") {
                    option("lite")
                    option("@generated=omit")
                }
                create("grpckt") {
                    option("lite")
                }
            }
        }
    }
}
