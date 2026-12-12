# Contribuer au Golem fermier

Merci de vous intéresser au Golem fermier ! Ce document résume comment proposer une contribution.

## Avant de commencer

Pour une nouvelle fonctionnalité ou un changement important, ouvrez d'abord une issue ou une [discussion](https://github.com/ymauray/minecraft-golem-fermier/discussions) pour en parler avec le mainteneur.

## Environnement de développement

Il faut Java 25. Gradle est fourni par le wrapper du dépôt, et Loom télécharge Minecraft 26.3 au premier build.

```sh
./gradlew build       # compile le mod ; le jar est dans build/libs/
./gradlew runClient   # lance le jeu avec le mod
./gradlew runServer   # lance un serveur de test avec le mod
```

Il n'y a pas de tests automatisés : vérifiez le comportement en jeu, sur une ferme de la spécialisation concernée. Le dossier `run/` (monde et réglages de test) n'est pas versionné.

## Proposer une modification

1. Créez une branche dédiée depuis `main` (ex. `fix/...`, `feat/...`).
2. Faites des commits atomiques, au format [Conventional Commits](https://www.conventionalcommits.org/fr/) et en français (`feat: ...`, `fix: ...`, `docs: ...`).
3. Vérifiez que `./gradlew build` passe et que le golem se comporte comme prévu en jeu.
4. Ouvrez une pull request vers `main` en remplissant le modèle fourni. Les PR sont mergées en squash.

## Conventions du projet

- Le code est commenté en français, comme l'existant : chaque classe et chaque méthode a sa description.
- Aucun fichier de Minecraft (textures, sons, données) ne doit entrer dans le dépôt. Les textures sont dessinées par `tools/Textures.java` : modifiez le script plutôt que les PNG, puis régénérez-les avec `java tools/Textures.java src/main/resources/assets/golemfermier`.
- Un nouveau texte affiché en jeu passe par les fichiers de traduction, en anglais (`en_us.json`) et en français (`fr_fr.json`).
