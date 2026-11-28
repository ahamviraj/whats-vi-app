package com.ahamviraj.whatsapp.engine

import com.ahamviraj.whatsapp.core.model.ConnectionState

/** Mutable runtime state of the engine, kept inside the :engine process. */
internal data class EngineRuntimeState(
    var state: ConnectionState = ConnectionState.STOPPED,
    var message: String? = null
)
