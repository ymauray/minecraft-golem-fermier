# Contribuer au Golem fermier

Merci de vous intéresser au Golem fermier ! Ce document résume comment proposer une contribution.

## Avant de commencer

Pour une nouvelle fonctionnalité ou un changement important, ouvrez d'abord une issue ou une [discussion](https://github.com/ymauray/minecraft-golem-fermier/discussions) pour en parler avec le mainteneur.

## Environnement de développement

Il faut Java 25. Gradle est fourni par le wrapper du dépôt, et Loom télécharge Minecraft 26.4 au premier build.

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

## Publier une version

Réservé au mainteneur. `main` est protégée : chaque changement de fichier passe par une PR.

1. **Choisir le numéro**, en versionnage sémantique :
   - un correctif : `1.1.0` → `1.1.1` ;
   - une nouvelle fonctionnalité, par exemple une nouvelle culture : `1.1.0` → `1.2.0` ;
   - un changement qui casse les mondes existants (golems perdus, spécialisations renommées) : `1.1.0` → `2.0.0`.
2. **Ouvrir une PR** qui change `version` dans `gradle.properties`, sans suffixe (`version=1.2.0`). Si le comportement du golem change, mettre à jour dans la même PR le `README.md` et `docs/modrinth.md`. La merger en squash une fois la CI verte.
3. **Pousser le tag** depuis `main` à jour :

   ```sh
   git checkout main && git pull
   git tag v1.2.0 && git push origin v1.2.0
   ```

   Le workflow `release.yml` compile le mod et crée la [release GitHub](https://github.com/ymauray/minecraft-golem-fermier/releases) avec le jar, par exemple `golemfermier-1.2.0+26.4.jar`. Il refuse un tag qui ne correspond pas à `gradle.properties`.
4. **Publier sur Modrinth**, à la main : nouvelle version du projet, avec
   - le fichier `golemfermier-X.Y.Z+26.4.jar` de la release (pas le jar `-sources`) ;
   - le numéro de version `X.Y.Z+26.4` ;
   - la version de Minecraft visée, le chargeur Fabric et la dépendance Fabric API, obligatoire ;
   - le canal *Release* ;
   - un journal des modifications, repris des notes de la release GitHub.

   Si `docs/modrinth.md` a changé, recopier aussi la description de la page.

### Passer à une nouvelle version de Minecraft

Dans une PR :

1. Dans `gradle.properties`, changer `minecraft_version`, `fabric_api_version` et, si besoin, `loader_version` et `loom_version`, d'après [fabricmc.net/develop](https://fabricmc.net/develop).
2. Corriger le code si le jeu a changé, puis vérifier le golem en jeu.
3. Mettre à jour la version visée dans `src/main/resources/fabric.mod.json` (`"minecraft": "~26.4"`), le `README.md` et `docs/modrinth.md`.
4. Monter la version du mod, puis publier comme ci-dessus. Un simple portage, sans changement de jeu, ne monte que le dernier chiffre. Le suffixe du jar suit tout seul : `+26.4`.

Sur Modrinth, une version publiée pour l'ancien Minecraft reste disponible pour les joueurs qui y sont restés.

### Versions de Minecraft suivies

`main` ne suit que la dernière version de Minecraft. Les nouvelles fonctionnalités n'arrivent que là. Une ancienne version de Minecraft ne reçoit que des correctifs, et seulement si un joueur en a besoin.

Pour corriger une ancienne version, par exemple la 26.3 :

1. Créer, si elle n'existe pas encore, la branche de maintenance `mc/26.3` à partir du dernier tag publié pour la 26.3, puis la pousser.
2. Faire le correctif dans une branche tirée de `mc/26.3`, et ouvrir la PR vers `mc/26.3`. La CI tourne aussi sur ces branches.
3. Monter la version : elle prend le prochain numéro libre, toutes versions de Minecraft confondues, puisqu'un tag ne sert qu'une fois.
4. Une fois la PR mergée, pousser le tag depuis `mc/26.3`, puis publier sur Modrinth comme d'habitude. La release GitHub sort marquée *Latest* : rendre ce statut à la dernière release de `main` avec `gh release edit vX.Y.Z --latest`.
5. Reporter le correctif sur `main` s'il s'y applique, avec sa propre PR et sa propre version.
