# DSK Explorer — application Android native

Application Android native en **Kotlin**, construite à partir de l'interface du prototype `DSK File Explorer.html` fourni. Le prototype HTML n'est **pas** chargé dans une WebView et ses données de démonstration ne sont pas utilisées.

## Correspondance avec le prototype

L'interface reprend celle du prototype `prototype/explor.html` :

| Élément du prototype | Implémentation Android |
|---|---|
| Thème sombre (`#0f172a`, cartes `#1e293b`, primaire `#2563eb`) | `res/values/colors.xml` + `themes.xml` |
| Barre de navigation basse : Accueil / Fichiers / Outils / Réseau | `activity_main.xml`, 4 sections réelles |
| Cartes « Stockage interne » + « Catégories rapides » | Accueil, avec l'espace **réellement** occupé (StatFs) |
| Onglets « Stockage », « Téléchargements », « + Onglet » | Onglets réels, chacun avec son dossier et son historique |
| Boutons d'en-tête : Cachés, Grille/Liste, + Dossier | Mêmes boutons, fonctionnels |
| Lignes de fichiers arrondies, sélection bleue | `item_file.xml` / `item_file_grid.xml` |
| Icônes dossiers, archives, APK, images, documents | Emojis 📁 🗜️ 📦 🖼️ 📄, comme le prototype |
| Barre d'actions Copier / Couper / Coller / Renommer | Idem, plus Corbeille, Supprimer, Propriétés |
| Corbeille avec « Restaurer » | Dossier `.corbeille` réel à la racine autorisée |

## Feuille de route

Voir [ROADMAP.md](ROADMAP.md) : comparaison fonction par fonction avec EX File Explorer, avec ce qui est fait, ce qui est faisable et ce qui est impossible sans root.

## Fonctionnalités incluses

- navigation réelle dans un dossier autorisé par Android, par onglets ;
- ouverture d'un dossier et retour au dossier précédent ;
- recherche récursive dans le dossier courant (300 résultats max, 1 500 dossiers visités) ;
- création de dossiers ;
- ouverture des fichiers avec une application compatible, ou affichage des propriétés ;
- sélection multiple par appui long ou par le bouton `•••` ;
- copie, déplacement (couper/coller), renommage, corbeille et suppression définitive ;
- corbeille réelle (`.corbeille`) avec restauration et vidage ;
- affichage en liste ou en grille ;
- affichage/masquage des fichiers commençant par un point ;
- tri dossiers d'abord, puis nom ;
- accueil avec cartes Stockage / Analyseur et 16 tuiles de catégories ;
- catégories réelles par type : Images, Vidéos, Audio, APP, Documents, Compressé ;
- conservation de l'autorisation de dossier entre les lancements lorsque le fournisseur Android la propose.

## Technologies et configuration

- Kotlin 2.0.21 ;
- Android Gradle Plugin 8.7.3 ;
- Gradle 8.9 ;
- `compileSdk` / `targetSdk` 35 ;
- `minSdk` 26 (Android 8.0) ;
- Jetpack `DocumentFile` pour le Storage Access Framework ;
- aucune WebView, aucune donnée fictive, aucune permission large de stockage.

## Compiler sur votre ordinateur

Ouvrez ce dossier dans Android Studio, laissez Gradle synchroniser le projet, puis lancez l'application sur un téléphone ou un émulateur Android 8.0 ou plus récent.

Ou, avec un JDK 17 et le SDK Android 35 configurés :

```bash
./gradlew assembleDebug
```

L'APK de debug sera généré ici :

```text
app/build/outputs/apk/debug/app-debug.apk
```

## Mettre le projet sur GitHub

Le projet doit être déposé **en entier**, jamais fichier par fichier. Le fichier `MainActivity.kt` seul ne suffit pas : il se trouve dans `app/src/main/java/com/dsk/explorer/` et a besoin de tout le projet autour de lui.

1. Créez un dépôt **vide** sur GitHub.
2. Ouvrez ce dossier sur votre ordinateur (le dossier qui contient `app/`, `gradle/`, `settings.gradle.kts`).
3. Depuis ce dossier, exécutez :

```bash
git init
git add .
git commit -m "DSK Explorer : explorateur de fichiers Android natif"
git branch -M main
git remote add origin https://github.com/VOTRE_COMPTE/VOTRE_DEPOT.git
git push -u origin main
```

Remplacez `VOTRE_COMPTE` et `VOTRE_DEPOT` par vos vraies valeurs GitHub.

### À vérifier après l'envoi

À la racine du dépôt, vous devez voir **directement** :

```text
app/
gradle/
.github/
settings.gradle.kts
build.gradle.kts
gradle.properties
gradlew
gradlew.bat
README.md
```

⚠️ **Erreurs à éviter :**

- déposer `MainActivity.kt` seul à la racine ;
- créer un second dossier `dsk-explorer/` **à l'intérieur** du dépôt (structure `dsk-explorer/dsk-explorer/app/` = faux) ;
- oublier les fichiers cachés `.github/` et `.gitignore` ;
- envoyer le dossier `app/build/` ou `.gradle/` (inutiles, déjà ignorés par `.gitignore`).

## Compilation automatique sur GitHub

Le fichier `.github/workflows/android-ci.yml` compile l'APK de debug à chaque push et pull request. Après l'exécution du workflow, l'APK est disponible dans les **Artifacts** de GitHub Actions sous le nom `dsk-explorer-debug-apk`.

État actuel : **build vert**, APK de 4,7 Mo produit.

### Télécharger l'APK

1. Onglet **Actions** du dépôt
2. Dernier run « Android CI » marqué d'une coche verte
3. Section **Artifacts** en bas de la page
4. Télécharger **`dsk-explorer-debug-apk`** (fichier ZIP contenant `app-debug.apk`)
5. Décompresser, transférer sur le téléphone, installer (autoriser les sources inconnues)

## Permissions et modes d'accès

L'application propose **deux modes**, comme les gestionnaires de fichiers professionnels.

### Mode 1 — Dossier autorisé (par défaut, aucune permission)

L'utilisateur choisit un dossier avec le sélecteur Android (Storage Access Framework).
L'application n'accède qu'à ce dossier et à ses sous-dossiers. Aucune permission n'est demandée.

### Mode 2 — Accès à tous les fichiers (optionnel)

L'utilisateur active lui-même **« Accès à tous les fichiers »** depuis les réglages Android
(Accueil → carte « Accès à tous les fichiers » → bouton). C'est le mécanisme qu'utilise
EX File Explorer.

| Permission | Rôle |
|---|---|
| `MANAGE_EXTERNAL_STORAGE` | Mode 2 uniquement : voir tout `/storage/emulated/0` sans choisir de dossier |
| `READ_EXTERNAL_STORAGE` (`maxSdkVersion 32`) | Android 9 et moins : lecture du stockage |
| `WRITE_EXTERNAL_STORAGE` (`maxSdkVersion 29`) | Android 10 et moins : écriture du stockage |

**Conséquences du mode 2 :**

- Rien n'est automatique : Android ouvre un écran de réglage et l'utilisateur décide.
- En installation directe (APK), aucune restriction.
- Sur Google Play, `MANAGE_EXTERNAL_STORAGE` est une **permission sensible** : formulaire de
  justification obligatoire. Un gestionnaire de fichiers est un cas légitime, mais la revue
  reste manuelle.
- Même avec cette permission, Android **interdit toujours** l'accès à `/data/data` des autres
  applications et à `/system` : seul le root le permet.
- Le `FileProvider` (`authorities = <applicationId>.fileprovider`) sert à ouvrir un fichier
  trouvé en mode 2 : Android refuse les URI `file://` entre applications.

Une application **Capacitor** (HTML dans une WebView) n'a pas été retenue : elle contredit l'exigence « aucune WebView » et remplacerait le code Kotlin natif.

## Premier lancement

1. Appuyez sur **Ouvrir le stockage**.
2. Choisissez le dossier à explorer dans le sélecteur Android et autorisez l'accès.
3. Naviguez dans ce dossier et ses sous-dossiers.

Android ne permet pas toujours à une application de choisir la racine `/` du stockage partagé. Si le sélecteur ne propose que certains emplacements, choisissez par exemple **Stockage interne**, **Téléchargements** ou un dossier personnel. Pour explorer un autre emplacement, appuyez à nouveau sur **Ouvrir le stockage**.

## Limites de cette version

- Les opérations portent uniquement sur le dossier racine autorisé et ses sous-dossiers.
- **Serveur FTP Wi-Fi : non implémenté.** Il demande un vrai serveur réseau (sockets, authentification, transferts). Le bouton « Réseau » affiche l'adresse IP réelle et explique cette absence : aucun faux bouton n'a été ajouté.
- **Extraction des APK installés : impossible sans root.** Android interdit la lecture de `/data/app` pour les autres applications. Le bouton « Extraire un APK » affiche cette explication.
- **Création de ZIP : pas encore implémentée.**
- La restauration depuis la corbeille replace l'élément à la racine du dossier autorisé (le chemin d'origine n'est pas mémorisé).
- La suppression définitive (bouton « Supprimer ») ne passe pas par la corbeille : elle est irréversible.
- La copie et le déplacement dépendent des capacités du fournisseur de documents Android.
- La recherche est limitée à 1 500 dossiers visités et 300 résultats pour rester réactive.
- L'application ne demande pas root et ne contourne pas les restrictions de stockage d'Android.

## Structure

Le projet Android est à la **racine du dépôt** (pas de sous-dossier `dsk-explorer/`).

```text
.
├── app/src/main/java/com/dsk/explorer/
│   ├── MainActivity.kt       # 4 sections, onglets, SAF, corbeille, recherche
│   ├── FileAdapter.kt        # liste / grille + liste de la corbeille
│   └── Models.kt             # FileEntry, onglets, presse-papiers, limites
├── app/src/main/res/
│   ├── layout/               # activity_main, item_file, item_file_grid, item_trash
│   ├── values/               # strings (français), colors (thème sombre), themes
│   └── drawable/             # fonds arrondis (cartes, boutons, puces)
├── prototype/
│   ├── explor.html           # prototype d'origine (référence visuelle)
│   └── README.md             # comment y déposer d'autres fichiers
├── .github/workflows/        # compilation GitHub Actions
├── gradle/                   # wrapper Gradle
├── README.md
└── GUIDE_STRUCTURE.md        # où placer chaque fichier (guide détaillé)
```

Pour savoir **où placer chaque nouveau fichier**, consultez [GUIDE_STRUCTURE.md](GUIDE_STRUCTURE.md).
