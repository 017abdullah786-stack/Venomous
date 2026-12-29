package com.venomous.core

class VenomousEngine {

    external fun generatePayload(
        type: String,
        host: String,
        port: Int
    ): ByteArray?

    external fun getArchitecture(): String

    companion object {
        init {
            System.loadLibrary("venomous")
        }
    }
}
