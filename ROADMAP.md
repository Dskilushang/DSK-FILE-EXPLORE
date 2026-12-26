# Feuille de route — vers un clone d'EX File Explorer

Comparaison entre les fonctions d'**EX File Explorer** (captures fournies) et l'application actuelle.
Trois catégories : **fait**, **faisable** (je peux le coder), **impossible** (techniquement bloqué sur Android).

## Déjà fait

| Fonction EX | État dans DSK Explorer |
|---|---|
| Accueil avec cartes « Stockage interne » (%, Go utilisés) | ✅ chiffres réels via `StatFs` |
| Carte « Analyseur de fichiers » | ✅ détail réel utilisé / libre / total |
| Grille de catégories colorées | ✅ 16 tuiles, couleurs reprises |
| Images / Vidéos / Audio / APP / Documents / Compressé | ✅ analyse récursive réelle par extension |
| Corbeille + Restaurer + Vider | ✅ dossier `.corbeille` réel |
| Afficher / masquer les fichiers cachés | ✅ bouton d'en-tête |
| Vue liste / vue grille | ✅ bouton d'en-tête |
| Recherche récursive | ✅ 300 résultats max |
| Copier / couper / coller / renommer / supprimer / propriétés | ✅ |
| Onglets de dossiers | ✅ |
| Thème sombre | ✅ |
| Accès à tout le stockage (mode 2) | ✅ `MANAGE_EXTERNAL_STORAGE` volontaire |

## Faisable — je peux le coder

| Fonction EX | Effort | Note |
|---|---|---|
| Tiroir latéral (menu ☰) | Moyen | Stockage, Réseau, Signet, Type, Outils |
| Signets / favoris | Faible | `SharedPreferences` |
| Éditeur de texte intégré | Faible | `openInputStream` + `EditText` |
| Paramètres (thème clair/sombre, options) | Moyen | Écran + `AppCompatDelegate` |
| Compresser en ZIP | Faible | `java.util.zip` sur les flux SAF |
| Fichiers « déguisés » (extension masquée) | Moyen | Comparaison en-tête binaire |
| Nettoyeur (fichiers temporaires) | Moyen | Limité aux dossiers autorisés |
| EX Downloader (téléchargement HTTP) | Moyen | Permission `INTERNET` |
| Serveur FTP Wi-Fi | **Élevé** | Sockets + `INTERNET`, `ACCESS_WIFI_STATE` |
| Accès depuis un PC par navigateur (HTTP) | Élevé | Serveur HTTP local |
| Réseau local SMB / partage Windows | Élevé | Bibliothèque externe type jcifs |

## Impossible sur Android sans root

| Fonction EX | Pourquoi |
|---|---|
| Explorateur **root** (`/`, `/system`, `/data`) | Android interdit l'accès hors stockage partagé |
| Extraction des **APK installés** | Possible partiellement : `QUERY_ALL_PACKAGES` + `applicationInfo.sourceDir` **et** `splitSourceDirs` (APK divisés). Non garanti selon les ROM, restreint par Play. Non implémenté ici. |
| Nettoyage profond des données des autres apps | Isolation applicative (sandbox) |
| Lecteur Cloud (Drive, OneDrive) | Nécessite OAuth + SDK de chaque service, pas seulement du code local |

## Ce que le Storage Access Framework interdit

Même avec toutes les permissions demandées précédemment (`MANAGE_EXTERNAL_STORAGE`, etc.), l'application ne peut pas :

- lire `/data/data` des autres applications ;
- lire le cache interne des autres applications ;
- remplacer la restauration d'un vrai service système.

**Nuance importante** : le mode « Accès à tous les fichiers » (`MANAGE_EXTERNAL_STORAGE`) est
maintenant intégré. Il débloque l'exploration de tout `/storage/emulated/0` sans sélecteur de
dossier. Il ne débloque **pas** `/system`, `/data/data` ni les APK : cela exige le root.

Ces limites sont celles d'Android, pas celles du code.

## Ordre de travail proposé

1. **Tiroir latéral** + signets → donne l'ossature d'EX
2. **Éditeur de texte** → utilitaire immédiatement utile
3. **Compresser en ZIP** → promesse du prototype, aucune permission
4. **Paramètres** (thème clair/sombre)
5. **FTP** → la plus grosse fonction, à traiter séparément
