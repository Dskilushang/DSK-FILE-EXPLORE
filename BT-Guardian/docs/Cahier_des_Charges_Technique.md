# Cahier des Charges Technique (CCT)
## Projet : BT-Guardian — Contrôleur et Protection d'Enceinte Bluetooth Anti-Sabotage

### 1. Objectif du Système
Concevoir un système complet composé d'un boîtier électronique autonome (ESP32) et d'une application mobile Android (compilable automatiquement en APK via GitHub Actions) permettant de :
1. **Scanner et détecter** automatiquement les enceintes Bluetooth dans un rayon d'environ **20 mètres** (filtrage par puissance de signal RSSI >= -80 dBm).
2. **Verrouiller le volume sonore** à un niveau calibré par l'administrateur (ex. `10/50`, soit 20 %) avec correction instantanée en cas de manipulation manuelle des boutons physiques de l'enceinte.
3. **Protéger l'alimentation (Allumage / Extinction)** via un relais piloté uniquement après authentification par **code PIN à 6 chiffres** depuis l'application Android.
4. **Empêcher le détournement Bluetooth** en maintenant une liaison active exclusive avec l'enceinte cible.

---

### 2. Architecture Matérielle (Boîtier ESP32)
* **Microcontrôleur :** ESP32-WROOM-32 (Dual-Core, Bluetooth Classic A2DP/AVRCP + BLE 4.2).
* **Module Relais :** Relais 5V optocouplé (1 canal) pour couper ou activer l'alimentation de l'enceinte.
* **Alimentation :** Bloc secteur 5V / 2A ou batterie LiPo 3.7V avec module élévateur (Boost 5V).
* **Schéma de câblage :**
  * `GPIO 26` (ESP32) -> Broche `IN` du Module Relais.
  * `5V / VIN` (ESP32) -> `VCC` du Module Relais.
  * `GND` (ESP32) -> `GND` du Module Relais.
  * Câble d'alimentation de l'enceinte -> Bornes `COM` et `NO` (Normalement Ouvert) du Relais.

---

### 3. Architecture Logicielle
#### A. Firmware ESP32 (`esp32_firmware/bt_guardian.ino`)
* **Double pile Bluetooth :**
  * **Bluetooth Classic (A2DP + AVRCP) :** Connexion à l'enceinte, surveillance continue de l'événement `on_volume_change`, et réécriture immédiate du volume calibré.
  * **Bluetooth Low Energy (BLE GATT Server) :** Canal sécurisé avec l'application Android pour recevoir le code PIN, modifier le calibrage du volume (0 à 50), activer/désactiver le verrouillage et commander le relais d'alimentation.
* **Détection de proximité (20 m) :** Scan GAP filtrant les périphériques dont le `RSSI >= -80 dBm`.

#### B. Application Mobile Android (`android_app/`)
* **Langage :** Kotlin (Android SDK 34, minSdk 26).
* **Interface utilisateur :**
  * Champ d'authentification par Code PIN.
  * Bouton de scan et connexion BLE au boîtier ESP32 (rayon 20 m).
  * Curseur de calibrage du volume (`0/50` à `50/50`, défaut `10/50`).
  * Interrupteur de verrouillage anti-sabotage (`ON/OFF`).
  * Interrupteur d'alimentation générale (`Allumer / Éteindre l'enceinte`).

#### C. Compilation Automatique APK sur GitHub (`build-apk.yml`)
* Utilisation de **GitHub Actions** sur environnement `ubuntu-latest` avec **JDK 17** et **Gradle**.
* À chaque `push` sur la branche `main`, GitHub compile automatiquement le projet Android et génère un fichier `app-debug.apk` téléchargeable dans l'onglet **Actions -> Artifacts**.

---

### 4. Sécurité et Limites Techniques
* **Protection PIN :** Aucune commande BLE (volume, relais, déverrouillage) n'est exécutée par l'ESP32 sans validation préalable du code PIN administrateur (`123456` par défaut, modifiable dans le firmware).
* **Calibration RSSI :** Le seuil `-80 dBm` correspond à environ 20 mètres en champ libre. En intérieur (murs épais), ajuster entre `-82 dBm` et `-85 dBm`.
