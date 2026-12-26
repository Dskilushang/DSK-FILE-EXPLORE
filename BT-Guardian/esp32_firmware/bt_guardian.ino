/*
 * BT-Guardian — Contrôleur et Protection d'Enceinte Bluetooth Anti-Sabotage
 * --------------------------------------------------------------------------
 * Firmware pour ESP32-WROOM-32 (Arduino-ESP32).
 *
 * Fonctions assurées par ce firmware :
 *   1. Pile Bluetooth CLASSIQUE (A2DP Source + AVRCP) :
 *        - Connexion à l'enceinte cible (nom configurable).
 *        - Verrouillage du volume : réécriture immédiate du volume calibré
 *          (0..50) à chaque modification manuelle (anti-sabotage).
 *   2. Pile Bluetooth LOW ENERGY (BLE GATT Server) :
 *        - Canal sécurisé avec l'application Android.
 *        - Authentification par code PIN à 6 chiffres (123456 par défaut).
 *        - Commandes : calibrage du volume, ON/OFF du verrou, relais alimentation.
 *   3. Détection de proximité (~20 m) par scan GAP filtrant RSSI >= -80 dBm.
 *   4. Relais d'alimentation sur GPIO 26 (piloté uniquement après auth PIN).
 *
 * Bibliothèques requises (Gestionnaire de bibliothèques Arduino) :
 *   - "ESP32-A2DP"       (pschatzmann)  -> A2DP Source / AVRCP
 *   - (BLE intégré au cœur Arduino-ESP32)
 *
 * Carte : "ESP32 Dev Module" — Flash 4 MB, partition par défaut.
 *
 * NOTES TECHNIQUES :
 *   - L'ESP32 dispose d'un contrôleur Bluetooth dual-mode ; la pile Classic
 *     (A2DP/AVRCP) et la pile BLE (GATT) peuvent cohabiter.
 *   - L'ESP32 se comporte ici en SOURCE A2DP : il ouvre une liaison AVRCP avec
 *     l'enceinte et en maintient le volume. Le flux audio est du silence
 *     (l'enceinte continue de jouer la musique venant du téléphone) ; seule la
 *     commande de volume AVRCP est utilisée pour le verrouillage.
 */

// ======================================================================
//  CONFIGURATION
// ======================================================================
#define RELAY_PIN            26      // GPIO -> IN du module relais 5V optocouplé
#define RELAY_ACTIVE_LEVEL   HIGH    // relais NO : HIGH = alimentation coupée ou activée (selon câblage)

#define RSSI_THRESHOLD      -80     // dBm : seuil de proximité ~20 m en champ libre
#define PROX_SCAN_SECONDS    5      // durée d'un scan de proximité BLE
#define VOLUME_MAX           50      // calibrage volume exprimé en 0..50 (50 = 100 %)
#define AVRCP_VOLUME_MAX    127     // volume absolu AVRCP (0..127)

// Nom Bluetooth de l'enceinte à piloter (à adapter à votre matériel).
// La connexion A2DP Source se fait vers CE périphérique.
#define TARGET_SPEAKER_NAME "BT-Speaker"

// Code PIN administrateur (6 chiffres par défaut, modifiable ici).
const char* ADMIN_PIN = "123456";

// ======================================================================
//  INCLUDES
// ======================================================================
#include <BLEDevice.h>
#include <BLEServer.h>
#include <BLEUtils.h>
#include <BLE2902.h>
#include <BluetoothA2DPSource.h>

// ======================================================================
//  UUID GATT (partagés avec l'application Android)
// ======================================================================
#define SERVICE_UUID        "4fafc201-1fb5-459e-8fcc-c5c9c331914b"
#define CHAR_PIN_UUID       "beb5483e-36e1-4688-b7f5-ea07361b26a8" // write : "123456"
#define CHAR_VOLUME_UUID    "beb5483f-36e1-4688-b7f5-ea07361b26a9" // read/write : 1 octet 0..50
#define CHAR_LOCK_UUID      "beb54840-36e1-4688-b7f5-ea07361b26aa" // write : 0/1
#define CHAR_RELAY_UUID     "beb54841-36e1-4688-b7f5-ea07361b26ab" // write : 0/1 (après auth)
#define CHAR_STATUS_UUID    "beb54842-36e1-4688-b7f5-ea07361b26ac" // notify : état JSON brut

// ======================================================================
//  ÉTAT GLOBAL
// ======================================================================
BluetoothA2DPSource a2dp_source;

bool     g_authenticated = false;     // session BLE authentifiée ?
bool     g_relayOn       = false;     // état relais alimentation
bool     g_lockEnabled   = true;      // verrou anti-sabotage actif ?
uint8_t  g_calibVolume   = 10;        // calibrage par défaut 10/50 (20 %)
uint32_t g_lastEnforce   = 0;         // horodatage dernière réécriture volume
uint32_t g_lastProxScan  = 0;         // horodatage dernier scan de proximité
uint32_t g_lastStatus    = 0;         // horodatage dernier envoi de statut

BLEServer*        g_pServer    = nullptr;
BLECharacteristic* g_pPinChar   = nullptr;
BLECharacteristic* g_pVolChar   = nullptr;
BLECharacteristic* g_pLockChar  = nullptr;
BLECharacteristic* g_pRelayChar = nullptr;
BLECharacteristic* g_pStatusChar= nullptr;

// ======================================================================
//  HELPERS
// ======================================================================
// Convertit le calibrage 0..50 en volume absolu AVRCP 0..127.
static uint8_t mapCalibToAvrcp(uint8_t calib) {
  if (calib > VOLUME_MAX) calib = VOLUME_MAX;
  return (uint8_t)((uint32_t)calib * AVRCP_VOLUME_MAX / VOLUME_MAX);
}

// Applique l'état physique du relais.
static void applyRelay() {
  digitalWrite(RELAY_PIN, g_relayOn ? RELAY_ACTIVE_LEVEL : !RELAY_ACTIVE_LEVEL);
}

// Envoie l'état courant vers l'application (caractéristique de notification).
static void notifyStatus() {
  if (!g_pStatusChar) return;
  if (!(g_pStatusChar->getProperties() & BLECharacteristic::PROPERTY_NOTIFY)) return;
  char buf[96];
  snprintf(buf, sizeof(buf),
           "{\"auth\":%d,\"relay\":%d,\"lock\":%d,\"vol\":%d,\"a2dp\":%d}",
           g_authenticated ? 1 : 0,
           g_relayOn ? 1 : 0,
           g_lockEnabled ? 1 : 0,
           g_calibVolume,
           a2dp_source.is_connected() ? 1 : 0);
  g_pStatusChar->setValue((uint8_t*)buf, strlen(buf));
  g_pStatusChar->notify();
}

// ======================================================================
//  A2DP SOURCE (pile Classic) — verrouillage du volume
// ======================================================================
// Flux audio : silence. On ne transporte pas de son, on maintient
// uniquement la commande de volume AVRCP vers l'enceinte.
int32_t audio_data_callback(uint8_t* data, int32_t len) {
  // Remplir avec du silence (16-bit little-endian = 0).
  memset(data, 0, len);
  return len;
}

// L'enceinte signale un changement de volume (boutons physiques, etc.).
void volume_change_callback(int newVolumeAvrcp) {
  if (!g_lockEnabled) return;                 // verrou désactivé : on laisse faire
  uint8_t target = mapCalibToAvrcp(g_calibVolume);
  if (newVolumeAvrcp != target) {
    // Correction instantanée : on force le volume calibré.
    a2dp_source.set_volume(target);
    Serial.printf("[A2DP] volume modifié (%d) -> correction sur %d\n",
                  newVolumeAvrcp, target);
  }
}

// Notification d'état de connexion A2DP.
void a2dp_state_callback(esp_a2d_connection_state_t state, void* /*ptr*/) {
  if (state == ESP_A2D_CONNECTION_STATE_CONNECTED) {
    Serial.println("[A2DP] enceinte connectée");
    // Applique immédiatement le volume calibré à la connexion.
    a2dp_source.set_volume(mapCalibToAvrcp(g_calibVolume));
  } else if (state == ESP_A2D_CONNECTION_STATE_DISCONNECTED) {
    Serial.println("[A2DP] enceinte déconnectée");
  }
}

// ======================================================================
//  BLE SCAN — détection de proximité (~20 m, RSSI >= -80 dBm)
// ======================================================================
class ProxScanCallbacks : public BLEAdvertisedDeviceCallbacks {
  void onResult(BLEAdvertisedDevice advertisedDevice) override {
    if (advertisedDevice.haveRSSI()) {
      int rssi = advertisedDevice.getRSSI();
      if (rssi >= RSSI_THRESHOLD) {
        String addr = advertisedDevice.getAddress().toString().c_str();
        String name = advertisedDevice.haveName() ? advertisedDevice.getName().c_str() : "(inconnu)";
        Serial.printf("[PROX] %s  %s  RSSI=%d dBm (~20 m)\n",
                      name.c_str(), addr.c_str(), rssi);
      }
    }
  }
};

void startProximityScan() {
  // On ne scanne que si aucun client Android n'est connecté (sinon on
  // interromprait le service GATT). La connexion d'un client stoppe le scan.
  if (g_pServer && g_pServer->getConnectedCount() > 0) return;

  BLEScan* pScan = BLEDevice::getScan();
  if (!pScan) return;
  pScan->setActiveScan(true);
  pScan->setInterval(100);
  pScan->setWindow(99);
  pScan->setAdvertisedDeviceCallbacks(new ProxScanCallbacks(), false);
  Serial.println("[PROX] scan de proximité (RSSI >= -80 dBm)...");
  pScan->start(PROX_SCAN_SECONDS, false);
}

// ======================================================================
//  BLE GATT SERVER — callbacks de caractéristiques
// ======================================================================
class GuardCallbacks : public BLECharacteristicCallbacks {
  void onWrite(BLECharacteristic* pChar) override {
    String value = pChar->getValue();
    const char* raw = value.c_str();
    size_t len = value.length();

    // --- Authentification PIN ---
    if (pChar == g_pPinChar) {
      if (len == strlen(ADMIN_PIN) && strncmp(raw, ADMIN_PIN, len) == 0) {
        g_authenticated = true;
        pChar->setValue("OK");
        Serial.println("[BLE] authentification PIN réussie");
      } else {
        g_authenticated = false;
        pChar->setValue("BAD");
        Serial.println("[BLE] authentification PIN échouée");
      }
      pChar->notify();
      notifyStatus();
      return;
    }

    // --- Toute commande suivante exige une session authentifiée ---
    if (!g_authenticated) {
      pChar->setValue("AUTH");
      pChar->notify();
      Serial.println("[BLE] commande refusée : non authentifié");
      return;
    }

    // --- Calibrage du volume (0..50) ---
    if (pChar == g_pVolChar) {
      if (len >= 1) {
        int v = raw[0];
        if (v < 0) v = 0;
        if (v > VOLUME_MAX) v = VOLUME_MAX;
        g_calibVolume = (uint8_t)v;
        if (g_lockEnabled && a2dp_source.is_connected()) {
          a2dp_source.set_volume(mapCalibToAvrcp(g_calibVolume));
        }
        pChar->setValue(&g_calibVolume, 1);
        Serial.printf("[BLE] calibrage volume -> %d/50\n", g_calibVolume);
      }
      pChar->notify();
      notifyStatus();
      return;
    }

    // --- Verrou anti-sabotage ON/OFF ---
    if (pChar == g_pLockChar) {
      if (len >= 1) {
        g_lockEnabled = (raw[0] != 0);
        Serial.printf("[BLE] verrou anti-sabotage -> %s\n",
                      g_lockEnabled ? "ON" : "OFF");
      }
      pChar->notify();
      notifyStatus();
      return;
    }

    // --- Relais d'alimentation (commande critique, après auth) ---
    if (pChar == g_pRelayChar) {
      if (len >= 1) {
        g_relayOn = (raw[0] != 0);
        applyRelay();
        Serial.printf("[BLE] relais alimentation -> %s\n",
                      g_relayOn ? "ON" : "OFF");
      }
      pChar->notify();
      notifyStatus();
      return;
    }
  }

  void onRead(BLECharacteristic* pChar) override {
    if (pChar == g_pVolChar) {
      pChar->setValue(&g_calibVolume, 1);
    }
  }
};

// Déconnexion client -> on révoque l'authentification (sécurité).
class ServerCallbacks : public BLEServerCallbacks {
  void onConnect(BLEServer* /*pServer*/) override {
    Serial.println("[BLE] client connecté");
  }
  void onDisconnect(BLEServer* /*pServer*/) override {
    Serial.println("[BLE] client déconnecté -> révocation auth");
    g_authenticated = false;
    // Redémarre l'advertising pour accepter une nouvelle connexion.
    BLEDevice::startAdvertising();
  }
};

void initBle() {
  BLEDevice::init("BT-Guardian-ESP32");
  g_pServer = BLEDevice::createServer();
  g_pServer->setCallbacks(new ServerCallbacks());

  BLEService* pService = g_pServer->createService(SERVICE_UUID);

  GuardCallbacks* pCb = new GuardCallbacks();

  g_pPinChar = pService->createCharacteristic(
      CHAR_PIN_UUID,
      BLECharacteristic::PROPERTY_WRITE | BLECharacteristic::PROPERTY_NOTIFY);
  g_pPinChar->setCallbacks(pCb);

  g_pVolChar = pService->createCharacteristic(
      CHAR_VOLUME_UUID,
      BLECharacteristic::PROPERTY_READ | BLECharacteristic::PROPERTY_WRITE | BLECharacteristic::PROPERTY_NOTIFY);
  g_pVolChar->setCallbacks(pCb);
  g_pVolChar->setValue(&g_calibVolume, 1);

  g_pLockChar = pService->createCharacteristic(
      CHAR_LOCK_UUID,
      BLECharacteristic::PROPERTY_WRITE | BLECharacteristic::PROPERTY_NOTIFY);
  g_pLockChar->setCallbacks(pCb);
  g_pLockChar->setValue(g_lockEnabled ? 1 : 0);

  g_pRelayChar = pService->createCharacteristic(
      CHAR_RELAY_UUID,
      BLECharacteristic::PROPERTY_WRITE | BLECharacteristic::PROPERTY_NOTIFY);
  g_pRelayChar->setCallbacks(pCb);
  g_pRelayChar->setValue(g_relayOn ? 1 : 0);

  g_pStatusChar = pService->createCharacteristic(
      CHAR_STATUS_UUID,
      BLECharacteristic::PROPERTY_NOTIFY);
  g_pStatusChar->addDescriptor(new BLE2902());

  pService->start();

  BLEAdvertising* pAdv = BLEDevice::getAdvertising();
  pAdv->addServiceUUID(SERVICE_UUID);
  pAdv->setScanResponse(true);
  pAdv->setMinPreferred(0x06);  // iPhone : indique 0x06 ou 0x12
  BLEDevice::startAdvertising();
  Serial.println("[BLE] GATT server démarré (BT-Guardian-ESP32)");
}

void initA2dp() {
  a2dp_source.set_volume_step(5);
  a2dp_source.set_on_volumechange(volume_change_callback);
  a2dp_source.set_connection_state_callback(a2dp_state_callback);
  // Connexion à l'enceinte cible + flux silence.
  a2dp_source.start(TARGET_SPEAKER_NAME, audio_data_callback);
  Serial.printf("[A2DP] tentative de connexion à l'enceinte '%s'...\n",
                TARGET_SPEAKER_NAME);
}

// ======================================================================
//  SETUP / LOOP
// ======================================================================
void setup() {
  Serial.begin(115200);
  Serial.println("\n=== BT-Guardian : démarrage ===");

  pinMode(RELAY_PIN, OUTPUT);
  applyRelay();  // relais coupé par défaut

  initBle();
  initA2dp();

  g_lastProxScan = millis();
  g_lastEnforce = millis();
  g_lastStatus  = millis();
}

void loop() {
  uint32_t now = millis();

  // 1) Réécriture périodique du volume calibré (sécurité anti-sabotage).
  if (g_lockEnabled && a2dp_source.is_connected() &&
      (now - g_lastEnforce > 2000)) {
    g_lastEnforce = now;
    a2dp_source.set_volume(mapCalibToAvrcp(g_calibVolume));
  }

  // 2) Scan de proximité (~20 m) toutes les PROX_SCAN_SECONDS.
  if ((now - g_lastProxScan) > (PROX_SCAN_SECONDS * 1000UL)) {
    g_lastProxScan = now;
    startProximityScan();
  }

  // 3) Envoi périodique de l'état vers l'application.
  if ((now - g_lastStatus) > 3000) {
    g_lastStatus = now;
    notifyStatus();
  }

  delay(200);
}
