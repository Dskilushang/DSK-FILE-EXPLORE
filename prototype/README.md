# Dossier `prototype/` — dépôt des fichiers de référence

Ce dossier sert à **transmettre les fichiers du prototype d'origine** à l'agent qui développe l'application.

## Que déposer ici ?

| Fichier | Priorité | Pourquoi |
|---|---|---|
| `DSK File Explorer.html` | ⭐⭐⭐ | Design exact : couleurs, disposition, libellés, logo |
| `dsk-explorer.zip` | ⭐⭐ | Ancien projet complet (code Kotlin déjà écrit) |
| `capture-*.png` / `.jpg` | ⭐⭐ | Captures d'écran du prototype, si le HTML n'est pas disponible |
| `logo.png` | ⭐ | Logo DSK pour remplacer l'icône provisoire |

Un fichier par dépôt suffit pour commencer. Le plus utile est le **HTML**.

## Comment déposer depuis GitHub (sans ligne de commande)

1. Ouvrir https://github.com/Dskilushang/DSK-FILE-EXPLORE
2. Vérifier que la branche affichée est **main**
3. Cliquer sur le dossier **`prototype`**
4. Bouton **Add file** → **Upload files**
5. Glisser-déposer le fichier (le `.html` ou le `.zip` — GitHub accepte les deux)
6. Bouton vert **Commit changes**
7. Prévenir l'agent : « le fichier est déposé »

C'est tout. L'agent lit ensuite le fichier directement depuis le dépôt, sans aucune limite de pièce jointe.

## Après exploitation

Une fois le prototype analysé, ces fichiers peuvent être supprimés ou conservés comme archive de référence. Ils n'entrent pas dans la compilation de l'application.
