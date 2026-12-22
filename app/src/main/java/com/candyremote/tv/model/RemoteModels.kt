package com.candyremote.tv.model

enum class ConnectionMode(val label: String) {
    WIFI("Wi-Fi"),
    BLUETOOTH("Bluetooth"),
    IR("IR Blaster")
}

enum class ConnectionState {
    DISCONNECTED,
    DISCOVERING,
    PAIRING_REQUIRED,
    CONNECTING,
    CONNECTED,
    ERROR
}

enum class RemoteLayoutTab(val label: String) {
    DPAD("Remote"),
    TOUCHPAD("Touchpad"),
    NUMPAD("123 & Apps")
}

enum class AppThemeMode(val label: String) {
    AMOLED("AMOLED"),
    DARK("Dark"),
    LIGHT("Light"),
    DYNAMIC("Material You")
}

enum class IrBrandProfile(val displayName: String) {
    CANDY_HAIER_A("Candy / Haier (NEC 1)"),
    CANDY_HAIER_B("Candy / Haier (NEC 2)"),
    CANDY_HAIER_C("Candy / Haier (NEC 3)"),
    TCL_ANDROID("TCL / Android TV"),
    XIAOMI("Xiaomi / Mi TV"),
    SAMSUNG("Samsung"),
    LG("LG"),
    SONY("Sony")
}

enum class RemoteAction {
    POWER,
    MUTE,
    VOL_UP,
    VOL_DOWN,
    CH_UP,
    CH_DOWN,
    DPAD_UP,
    DPAD_DOWN,
    DPAD_LEFT,
    DPAD_RIGHT,
    DPAD_CENTER,
    BACK,
    HOME,
    MENU,
    SETTINGS,
    INPUT,
    PLAY_PAUSE,
    REWIND,
    FAST_FORWARD,
    ASSISTANT,
    SEARCH,
    NUM_0, NUM_1, NUM_2, NUM_3, NUM_4,
    NUM_5, NUM_6, NUM_7, NUM_8, NUM_9,
    YOUTUBE,
    NETFLIX,
    PRIME_VIDEO
}

data class DiscoveredTv(
    val name: String,
    val host: String,
    val port: Int
)

data class PairedBtDevice(
    val name: String,
    val address: String
)
