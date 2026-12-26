# BT-Guardian : Contrôleur et Protection d'Enceinte Bluetooth (20 m)

Boîtier électronique autonome (**ESP32**) + application mobile **Android** (Kotlin)
pour scanner, verrouiller le volume et protéger l'alimentation d'une enceinte
Bluetooth contre toute manipulation non autorisée.

> Ce dossier `BT-Guardian/` est un projet **indépendant** (rien à voir avec le
> projet DSK File Explore présent à la racine de ce dépôt).

## Contenu de ce dossier

| Élément | Description |
|---|---|
| `docs/Cahier_des_Charges_Technique.md` | Spécifications complètes, schéma de câblage et sécurité. |
| `esp32_firmware/bt_guardian.ino` | Firmware Arduino/ESP32 (scan 20 m, verrou volume, relais, PIN BLE). |
| `android_app/` | Code source complet de l'application Android (Kotlin). |
| `.github/workflows/build-apk.yml` (à la racine) | Pipeline GitHub Actions générant l'APK automatiquement. |

---

## Fonctionnalités

1. **Scan & détection** automatique des enceintes Bluetooth dans un rayon d'environ **20 mètres** (filtrage `RSSI >= -80 dBm`).
2. **Verrouillage du volume** à un niveau calibré par l'administrateur (ex. `10/50` = 20 %), avec correction instantanée en cas de manipulation des boutons physiques.
3. **Protection de l'alimentation** (Allumage / Extinction) via un relais piloté uniquement après authentification par **code PIN à 6 chiffres** depuis l'application.
4. **Anti-détournement** : la liaison A2DP/AVRCP active avec l'enceinte cible est maintenue.

## Architecture matérielle

* **MCU** : ESP32-WROOM-32 (Dual-Core, Bluetooth Classic A2DP/AVRCP + BLE 4.2).
* **Relais** : module relais 5 V optocouplé (1 canal) sur `GPIO 26`.
* **Alimentation** : bloc secteur 5 V / 2 A (ou batterie LiPo 3,7 V + boost 5 V).

### Schéma de câblage

| ESP32 | Module relais |
|---|---|
| `GPIO 26` | `IN` |
| `5V` / `VIN` | `VCC` |
| `GND` | `GND` |

Le câble d'alimentation de l'enceinte passe dans les bornes `COM` et `NO`
(Normalement Ouvert) du relais.

---

## Compiler l'application Android (en local)

Prérequis : **JDK 17** + **SDK Android 34** (platform & build-tools).

```bash
cd BT-Guardian/android_app
./gradlew assembleDebug
```

L'APK de debug est produit ici :

```
BT-Guardian/android_app/app/build/outputs/apk/debug/app-debug.apk
```

## Compiler le firmware ESP32

Ouvrez `BT-Guardian/esp32_firmware/bt_guardian.ino` dans l'IDE Arduino :

1. Carte : **ESP32 Dev Module**.
2. Bibliothèques (Gestionnaire de bibliothèques) :
   * `ESP32-A2DP` (pschatzmann) — pile A2DP Source / AVRCP.
   * Le BLE est fourni par le cœur Arduino-ESP32.
3. Adaptez si besoin `TARGET_SPEAKER_NAME` (nom Bluetooth de l'enceinte)
   et `ADMIN_PIN` (code PIN, `123456` par défaut) en tête de fichier.
4. Téléversez.

> Le firmware fait cohabiter la pile Classic (A2DP/AVRCP) et la pile BLE (GATT).
> L'ESP32 se comporte en **source A2DP** : il maintient la commande de volume
> AVRCP vers l'enceinte (flux audio = silence) pour appliquer le verrouillage.

---

## Obtenir l'APK automatiquement sur GitHub (3 étapes)

1. Poussez l'intégralité de ce dépôt (le dossier `BT-Guardian/` + le workflow
   `.github/workflows/build-apk.yml`) sur votre compte GitHub.
2. Allez dans l'onglet **Actions** du dépôt : la compilation démarre
   automatiquement à chaque `push` sur `main`.
3. Une fois le workflow vert (~2 min), ouvrez le run terminé et téléchargez
   **`BT-Guardian-APK`** dans la section **Artifacts** (un ZIP contenant `app-debug.apk`).

### Utilisation de l'application

1. Lancez **BT-Guardian** et appuyez sur **Scanner / Connecter** (autorisez le Bluetooth).
2. Le boîtier est détecté dans un rayon ~20 m (`RSSI >= -80 dBm`).
3. Saisissez le **code PIN** à 6 chiffres puis **S'authentifier**.
4. Réglez le **calibrage du volume** (curseur `0/50` → `50/50`, défaut `10/50`).
5. Activez le **verrou anti-sabotage** et l'**alimentation** de l'enceinte.

Aucune commande critique (volume, relais, déverrouillage) n'est exécutée par
l'ESP32 sans validation préalable du code PIN.

## Sécurité et limites

* **PIN** : `123456` par défaut, modifiable dans le firmware (`ADMIN_PIN`).
* **RSSI** : `-80 dBm` ≈ 20 m en champ libre ; en intérieur (murs épais),
  ajustez entre `-82 dBm` et `-85 dBm`.
* Toute déconnexion BLE révoque la session authentifiée (ré-auth obligatoire).

Voir `docs/Cahier_des_Charges_Technique.md` pour le détail complet.
