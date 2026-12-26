package com.candyremote.tv.model

enum class ConnectionMode(val label: String) {
    WIFI("Wi-Fi"),
    BLUETOOTH("Bluetooth"),
    IR("IR")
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
    DPAD("Clickpad"),
    TOUCHPAD("Touch"),
    NUMPAD("123")
}

enum class AppThemeMode(val label: String) {
    DARK("Tesla Obsidian"),
    AMOLED("Pure Black"),
    LIGHT("Apple Ceramic"),
    DYNAMIC("Material You")
}

enum class IrBrandProfile(val displayName: String, val regionHint: String) {
    HAIER_CANDY_A("Haier / Candy (Code 1)", "Global / Asia"),
    HAIER_CANDY_B("Haier / Candy (Code 2)", "Global / Asia"),
    HAIER_CANDY_C("Haier / Candy (Code 3)", "Global / Asia"),
    SAMSUNG("Samsung", "Global / US / EU"),
    LG("LG", "Global / US / EU"),
    SONY("Sony", "Global / US / EU"),
    TCL("TCL / Android TV", "Global / US / EU"),
    HISENSE("Hisense", "Global / US / EU"),
    XIAOMI("Xiaomi / Mi TV", "Global / EU / Asia"),
    PHILIPS("Philips (RC5)", "Europe / Global"),
    SHARP("Sharp", "US / Europe / Japan"),
    ARCELIK("Arçelik / Beko / Grundig", "Europe / Turkey"),
    VESTEL("Vestel (Telefunken / Finlux / Bush)", "Europe / UK"),
    VESTEL_NEC("Vestel / Toshiba / JVC (EU)", "Europe"),
    PANASONIC("Panasonic", "Europe / US / Japan"),
    VIZIO("Vizio", "USA / North America"),
    ROKU_TV("Roku TV (TCL / Onn / Hisense)", "USA / UK"),
    TOSHIBA_INSIGNIA("Toshiba / Insignia / Element", "USA / North America"),
    BOE("BOE Technology", "OEM / Commercial"),
    EXPRESS_LUCK("Express Luck", "OEM / Europe / US"),
    HKC("HKC", "OEM / Europe / Asia"),
    KTC("KTC", "OEM / Global"),
    SHENZHEN_MTC("Shenzhen MTC", "OEM / Global"),
    SPPL("SPPL (Thomson / Kodak / Blaupunkt)", "Europe / India")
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
