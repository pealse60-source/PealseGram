package com.pealsegram.app.data.telegram

/** Human friendly mapping of TDLib error codes/messages. */
enum class TdErrorKind {
    NETWORK,
    PHONE_INVALID,
    CODE_INVALID,
    CODE_EXPIRED,
    PASSWORD_INVALID,
    FLOOD_WAIT,
    UNAUTHORIZED,
    PROXY,
    NATIVE_UNAVAILABLE,
    UNKNOWN
}

data class TdError(
    val kind: TdErrorKind,
    val code: Int,
    val message: String,
    val floodWaitSeconds: Int = 0
) {
    val isRetryable: Boolean
        get() = kind == TdErrorKind.NETWORK || kind == TdErrorKind.FLOOD_WAIT
}

object TdErrorMapper {

    fun fromCode(code: Int, message: String): TdError {
        val normalized = message.uppercase()
        val flood = Regex("FLOOD_WAIT_(\\d+)").find(normalized)?.groupValues?.getOrNull(1)?.toIntOrNull()
        val kind = when {
            flood != null -> TdErrorKind.FLOOD_WAIT
            "PHONE_NUMBER_INVALID" in normalized -> TdErrorKind.PHONE_INVALID
            "PHONE_CODE_INVALID" in normalized -> TdErrorKind.CODE_INVALID
            "PHONE_CODE_EXPIRED" in normalized -> TdErrorKind.CODE_EXPIRED
            "PASSWORD_HASH_INVALID" in normalized -> TdErrorKind.PASSWORD_INVALID
            "PHONE_NUMBER_BANNED" in normalized -> TdErrorKind.PHONE_INVALID
            "PROXY" in normalized -> TdErrorKind.PROXY
            code == 401 || "UNAUTHORIZED" in normalized -> TdErrorKind.UNAUTHORIZED
            code == 0 || code >= 500 -> TdErrorKind.NETWORK
            else -> TdErrorKind.UNKNOWN
        }
        return TdError(kind, code, message, flood ?: 0)
    }

    fun fromThrowable(t: Throwable): TdError {
        val message = t.message ?: t.javaClass.simpleName
        return TdError(TdErrorKind.NETWORK, 0, message)
    }

    fun userMessage(error: TdError): String = when (error.kind) {
        TdErrorKind.PHONE_INVALID -> "Этот номер не принят Telegram. Проверьте формат (+код страны)."
        TdErrorKind.CODE_INVALID -> "Неверный код. Попробуйте ещё раз."
        TdErrorKind.CODE_EXPIRED -> "Код истёк. Запросите новый."
        TdErrorKind.PASSWORD_INVALID -> "Неверный пароль двухэтапной проверки."
        TdErrorKind.FLOOD_WAIT -> "Слишком много попыток. Подождите ${error.floodWaitSeconds} с."
        TdErrorKind.NETWORK -> "Нет соединения с Telegram. Проверьте сеть."
        TdErrorKind.PROXY -> "Прокси недоступен. Проверьте настройки соединения."
        TdErrorKind.UNAUTHORIZED -> "Сессия истекла. Войдите снова."
        TdErrorKind.NATIVE_UNAVAILABLE ->
            "Нативная TDLib не загружена. Переустановите APK или проверьте сборку."
        TdErrorKind.UNKNOWN -> error.message.ifBlank { "Неизвестная ошибка входа." }
    }
}
