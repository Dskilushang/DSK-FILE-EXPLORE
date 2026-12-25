# DSK Explorer — application Android native

Application Android native en **Kotlin**, construite à partir de l'interface du prototype `DSK File Explorer.html` fourni. Le prototype HTML n'est **pas** chargé dans une WebView et ses données de démonstration ne sont pas utilisées.

## Fonctionnalités incluses

- navigation réelle dans un dossier autorisé par Android ;
- ouverture d'un dossier et retour au dossier précédent ;
- recherche récursive dans le dossier racine choisi (300 résultats maximum) ;
- création de dossiers ;
- ouverture des fichiers avec une application compatible, ou affichage de leurs propriétés ;
- sélection multiple par appui long ;
- copie, déplacement (couper/coller), renommage et suppression définitive ;
- affichage/masquage des fichiers commençant par un point ;
- tri dossiers d'abord, puis nom ;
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

## Compilation automatique sur GitHub

Le fichier `.github/workflows/android-ci.yml` compile l'APK de debug à chaque push et pull request. Après l'exécution du workflow, l'APK est disponible dans les **Artifacts** de GitHub Actions sous le nom `dsk-explorer-debug-apk`.

## Premier lancement

1. Appuyez sur **Ouvrir le stockage**.
2. Choisissez le dossier à explorer dans le sélecteur Android et autorisez l'accès.
3. Naviguez dans ce dossier et ses sous-dossiers.

Android ne permet pas toujours à une application de choisir la racine `/` du stockage partagé. Si le sélecteur ne propose que certains emplacements, choisissez par exemple **Stockage interne**, **Téléchargements** ou un dossier personnel. Pour explorer un autre emplacement, appuyez à nouveau sur **Ouvrir le stockage**.

## Limites de cette première version

- Les opérations portent uniquement sur le dossier racine autorisé et ses sous-dossiers.
- La suppression est définitive : il n'y a pas encore de corbeille.
- La copie et le déplacement peuvent dépendre des capacités du fournisseur de documents Android. Un repli par copie de flux est prévu.
- Les fonctions du prototype HTML concernant le FTP/LAN, les APK, le ZIP, l'analyseur de stockage et la corbeille simulée ne sont pas incluses dans cette version.
- La recherche est limitée à 1 500 dossiers visités et 300 résultats pour rester réactive.
- L'application ne demande pas root et ne contourne pas les restrictions de stockage d'Android.

## Structure

Le projet Android est à la **racine du dépôt** (pas de sous-dossier `dsk-explorer/`).

```text
.
├── app/src/main/java/com/dsk/explorer/
│   ├── MainActivity.kt       # interface et interactions
│   ├── FileAdapter.kt        # liste native des fichiers
│   └── Models.kt             # modèles de navigation et de presse-papiers
├── app/src/main/res/         # layouts, thème, icônes et chaînes françaises
├── .github/workflows/        # compilation GitHub Actions
├── gradle/                   # wrapper Gradle
├── README.md
└── GUIDE_STRUCTURE.md        # où placer chaque fichier (guide détaillé)
```

Pour savoir **où placer chaque nouveau fichier**, consultez [GUIDE_STRUCTURE.md](GUIDE_STRUCTURE.md).
