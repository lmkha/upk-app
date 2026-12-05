package com.example.upk.tutorial.data.local.datastore

import androidx.datastore.core.CorruptionException
import androidx.datastore.core.Serializer
import com.example.upk.tutorial.data.TutorialPreferences
import com.google.protobuf.InvalidProtocolBufferException
import java.io.InputStream
import java.io.OutputStream

object TutorialPreferencesSerializer : Serializer<TutorialPreferences> {
    override val defaultValue: TutorialPreferences = TutorialPreferences.getDefaultInstance()

    override suspend fun readFrom(input: InputStream): TutorialPreferences {
        try {
            return TutorialPreferences.parseFrom(input)
        } catch (exception: InvalidProtocolBufferException) {
            throw CorruptionException("Cannot read tutorial preferences proto.", exception)
        }
    }

    override suspend fun writeTo(t: TutorialPreferences, output: OutputStream) {
        t.writeTo(output)
    }
}
