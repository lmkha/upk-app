package com.example.upk.core.data.remote.grpc

import javax.inject.Qualifier

@Qualifier
@Retention(AnnotationRetention.BINARY)
annotation class UnauthenticatedGrpcChannel

@Qualifier
@Retention(AnnotationRetention.BINARY)
annotation class AuthenticatedGrpcChannel
