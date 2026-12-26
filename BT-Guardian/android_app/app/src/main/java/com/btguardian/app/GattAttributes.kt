package com.btguardian.app

import java.util.UUID

/**
 * Constantes GATT partagées avec le firmware ESP32 (bt_guardian.ino).
 * Les UUID doivent être identiques des deux côtés.
 */
object GattAttributes {
    val SERVICE_UUID: UUID = UUID.fromString("4fafc201-1fb5-459e-8fcc-c5c9c331914b")

    // write : code PIN (ex. "123456")
    val CHAR_PIN: UUID    = UUID.fromString("beb5483e-36e1-4688-b7f5-ea07361b26a8")
    // read/write : 1 octet, calibrage volume 0..50
    val CHAR_VOLUME: UUID = UUID.fromString("beb5483f-36e1-4688-b7f5-ea07361b26a9")
    // write : 0/1 (verrou anti-sabotage)
    val CHAR_LOCK: UUID   = UUID.fromString("beb54840-36e1-4688-b7f5-ea07361b26aa")
    // write : 0/1 (relais d'alimentation, après authentification)
    val CHAR_RELAY: UUID  = UUID.fromString("beb54841-36e1-4688-b7f5-ea07361b26ab")
    // notify : état courant du boîtier (JSON)
    val CHAR_STATUS: UUID = UUID.fromString("beb54842-36e1-4688-b7f5-ea07361b26ac")

    // Descripteur CCCD standard (notifications)
    val CCCD_UUID: UUID = UUID.fromString("00002902-0000-1000-8000-00805f9b34fb")

    const val DEFAULT_PIN = "123456"
    const val VOLUME_MAX = 50
    const val DEFAULT_VOLUME = 10
}
