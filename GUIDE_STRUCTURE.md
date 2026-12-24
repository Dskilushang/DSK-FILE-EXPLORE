# Guide de structure du dépôt — DSK Explorer

Ce document explique **où se trouve chaque dossier** et **où placer chaque nouveau fichier**.
Le projet Android est à la **racine du dépôt** : il n'y a pas de sous-dossier `dsk-explorer/` à créer.

## Arbre complet du dépôt

```text
DSK-FILE-EXPLORE/                          ← racine du dépôt = racine du projet Android
│
├── README.md                              ← présentation, compilation, premier lancement
├── GUIDE_STRUCTURE.md                     ← ce guide (où placer les fichiers)
├── .gitignore                             ← fichiers à ne jamais committer (build/, .idea/…)
├── settings.gradle.kts                    ← déclare le module :app, nom du projet
├── build.gradle.kts                       ← versions AGP 8.7.3 + Kotlin 2.0.21
├── gradle.properties                      ← options Gradle / AndroidX
├── gradlew                                ← lanceur Gradle (Linux/macOS)
├── gradlew.bat                            ← lanceur Gradle (Windows)
│
├── gradle/
│   └── wrapper/
│       ├── gradle-wrapper.jar             ← moteur du wrapper (ne pas modifier)
│       └── gradle-wrapper.properties      ← version Gradle 8.9
│
├── .github/
│   └── workflows/
│       └── android-ci.yml                 ← compilation automatique GitHub Actions
│
└── app/                                   ← module Android (l'application)
    ├── build.gradle.kts                   ← compileSdk 35, minSdk 26, dépendances
    ├── proguard-rules.pro                 ← règles d'obfuscation (release)
    └── src/main/
        ├── AndroidManifest.xml            ← activités, icône, thème (pas de permission stockage)
        ├── java/com/dsk/explorer/         ← CODE KOTLIN
        │   ├── MainActivity.kt            ← écran principal, navigation, actions
        │   ├── FileAdapter.kt             ← liste RecyclerView des fichiers
        │   └── Models.kt                  ← FileEntry, presse-papiers, limites recherche
        └── res/                           ← RESSOURCES (interface)
            ├── layout/                    ← écrans XML
            │   ├── activity_main.xml
            │   ├── item_file.xml
            │   ├── dialog_input.xml
            │   └── dialog_properties.xml
            ├── values/                    ← textes, couleurs, thème
            │   ├── strings.xml            ← toutes les chaînes en français
            │   ├── colors.xml
            │   └── themes.xml
            ├── drawable/                  ← icônes vectorielles
            │   ├── ic_folder.xml
            │   ├── ic_file.xml
            │   ├── ic_image.xml
            │   └── ic_launcher_foreground.xml
            ├── menu/
            │   └── main_menu.xml
            └── mipmap-anydpi-v26/
                └── ic_launcher.xml        ← icône adaptative du lanceur
```

## Où placer chaque type de fichier

| Vous voulez ajouter… | Placez-le dans… | Exemple |
|---|---|---|
| Un nouvel écran / une nouvelle classe Kotlin | `app/src/main/java/com/dsk/explorer/` | `SettingsActivity.kt` |
| Un modèle de données | `app/src/main/java/com/dsk/explorer/Models.kt` (ou nouveau fichier dans le même dossier) | `data class …` |
| Un nouvel écran visuel | `app/src/main/res/layout/` | `activity_settings.xml` |
| Un texte affiché à l'utilisateur | `app/src/main/res/values/strings.xml` | `<string name="…">…</string>` |
| Une couleur | `app/src/main/res/values/colors.xml` | `<color name="…">…</color>` |
| Un style / thème | `app/src/main/res/values/themes.xml` | `<style …>` |
| Une icône vectorielle | `app/src/main/res/drawable/` | `ic_*.xml` |
| Un menu | `app/src/main/res/menu/` | `*.xml` |
| Une dépendance (bibliothèque) | `app/build.gradle.kts` → bloc `dependencies` | `implementation("…")` |
| Une version de plugin | `build.gradle.kts` (racine) | `id("…") version "…"` |
| Une étape de compilation auto | `.github/workflows/` | `*.yml` |
| De la documentation | Racine du dépôt | `*.md` |

## Règles à respecter

1. **Ne créez pas de sous-dossier `dsk-explorer/`** : le projet est déjà à la racine.
2. **Ne placez pas de fichiers `.kt` à la racine** : tout le code va dans `app/src/main/java/com/dsk/explorer/`.
3. **Ne placez pas de layouts à la racine** : tout va dans `app/src/main/res/layout/`.
4. **Ne commitez jamais** : `app/build/`, `.gradle/`, `.idea/`, `local.properties`, les fichiers `.apk` (déjà dans `.gitignore`).
5. **Ne modifiez pas** `gradle/wrapper/gradle-wrapper.jar` ni `gradlew` / `gradlew.bat` (générés par Gradle).
6. **Textes en français** : ajoutez-les dans `strings.xml`, jamais en dur dans le code Kotlin.

## Vérifier que tout est à sa place

```bash
# Lister tous les fichiers du projet (hors .git)
find . -type f -not -path "./.git/*" | sort

# Compiler
./gradlew assembleDebug
# → app/build/outputs/apk/debug/app-debug.apk
```

## En cas de doute

- **Code qui ne compile pas ?** Vérifiez d'abord le chemin du fichier (voir le tableau ci-dessus).
- **Écran qui ne s'affiche pas ?** Vérifiez `AndroidManifest.xml` (activité déclarée) et `res/layout/` (nom exact).
- **Texte manquant ?** Vérifiez `res/values/strings.xml` (nom exact de la ressource).
