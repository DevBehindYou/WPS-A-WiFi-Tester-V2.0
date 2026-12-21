package com.wpsa.tester.wps

enum class WpsState {
    IDLE,
    PREPARING,
    WAITING_FOR_ROUTER,
    AUTHENTICATING,
    ASSOCIATING,
    OBTAINING_IP,
    CONNECTED,
    UNCONFIRMED,
    FAILED,
    TIMED_OUT,
    CANCELLED,
    UNSUPPORTED
}
