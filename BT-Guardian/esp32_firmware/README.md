# Firmware ESP32 — BT-Guardian

Fichier : `bt_guardian.ino` (Arduino pour ESP32-WROOM-32).

## Ce que fait ce firmware

1. **Pile Bluetooth Classic (A2DP Source + AVRCP)**
   * Connexion à l'enceinte cible (nom configurable via `TARGET_SPEAKER_NAME`).
   * Verrouillage du volume : à chaque changement signalé par l'enceinte
     (`on_volume_change`), le volume calibré (0..50) est réécrit
     immédiatement (anti-sabotage). Une réécriture périodique renforce la protection.

2. **Pile BLE (GATT Server)** — canal sécurisé avec l'app Android
   * Authentification par code PIN à 6 chiffres (`ADMIN_PIN`, `123456` par défaut).
   * Commandes (toutes protégées par le PIN) :
     * calibrage du volume (1 octet, 0..50) ;
     * verrou anti-sabotage ON/OFF ;
     * relais d'alimentation ON/OFF.
   * Caractéristique de notification diffusant l'état courant (JSON).

3. **Détection de proximité (~20 m)** par scan BLE filtrant `RSSI >= -80 dBm`.

4. **Relais** sur `GPIO 26` (piloté uniquement après authentification).

## Prérequis (IDE Arduino)

* Carte : **ESP32 Dev Module** (Flash 4 Mo).
* Bibliothèques (Gestionnaire de bibliothèques) :
  * **ESP32-A2DP** (pschatzmann) — A2DP Source / AVRCP.
  * Le BLE (GATT) est fourni par le cœur **Arduino-ESP32**.
* Le dual-mode Bluetooth (Classic + BLE) est géré nativement par l'ESP32.

## Personnalisation (en tête de fichier)

| Constante | Rôle | Défaut |
|---|---|---|
| `TARGET_SPEAKER_NAME` | Nom Bluetooth de l'enceinte à piloter | `"BT-Speaker"` |
| `ADMIN_PIN` | Code PIN administrateur (6 chiffres) | `"123456"` |
| `RELAY_PIN` | Broche du relais | `26` |
| `RSSI_THRESHOLD` | Seuil de proximité (dBm) | `-80` |
| `VOLUME_MAX` | Valeur max du calibrage | `50` |

## Câblage

| ESP32 | Module relais 5V optocouplé |
|---|---|
| `GPIO 26` | `IN` |
| `5V` | `VCC` |
| `GND` | `GND` |

Le câble d'alimentation de l'enceinte passe dans `COM` et `NO`.

## Note sur le rôle A2DP

L'ESP32 se comporte ici en **source A2DP** : il ouvre une liaison AVRCP avec
l'enceinte et n'envoie qu'un flux silence, ce qui suffit à maintenir le contrôle
du volume (l'enceinte continue de jouer la musique venant du téléphone). Le
verrouillage s'appuie uniquement sur la commande de volume AVRCP absolue.
