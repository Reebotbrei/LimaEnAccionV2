package com.limaenaccion.feature_sos.domain.model

enum class SosDeliveryState {
    PREPARANDO,
    ENVIANDO,
    RECIBIDA_SISTEMA,
    // No existe un estado "contactos notificados": el envío a contactos lo hace el propio usuario por SMS
    // y se refleja con SosActiveUiState.smsSentNotice.
    ERROR_ENVIO
}
