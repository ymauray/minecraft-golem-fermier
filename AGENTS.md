# AGENTS.md

Mod Fabric pour Minecraft 26.3 (mappings Mojang, Java 25) qui ajoute un golem fermier : il récolte et replante une culture, coupe la canne à sucre ou le bambou, utilise la poudre d'os et range la récolte dans un coffre. Le comportement attendu est décrit dans le `README.md`.

## Commandes

```sh
./gradlew build       # compile ; le jar est dans build/libs/
./gradlew runClient   # jeu avec le mod
./gradlew runServer   # serveur de test (dossier run/, non versionné)
java tools/Textures.java src/main/resources/assets/golemfermier docs   # régénère les textures et docs/icon-512.png
```

Il n'y a pas de tests automatisés. Un changement de comportement se vérifie en jeu ou sur un serveur de test (`./gradlew runServer --console=plain`, commandes envoyées sur l'entrée standard). Sur un serveur de test sans joueur, mettre `pause-when-empty-seconds=-1` dans `run/server.properties`, sinon le monde se fige au bout d'une minute.

## Architecture (`src/main/java/fr/golemfermier/`)

- `GolemFermier` / `GolemFermierClient` : enregistrement de l'entité, de l'œuf et du rendu.
- `FarmerGolem` : l'entité, sous-classe du golem de cuivre. Spécialisation synchronisée au client et sauvegardée par son nom, point d'attache, clic droit pour changer de spécialisation, nom affiché.
- `FarmerJob` : les spécialisations. Cultures à maturité (produit, graine, objet de la main gauche) ou tiges coupées à une hauteur donnée (canne, bambou).
- `FarmerGolemAi` : le cerveau (activités et comportements Minecraft).
- `FarmerWork` : tout le travail, une machine à états (récolter, poudre d'os, ranger, flâner, attendre).
- `FarmerGolemBuilder` + `mixin/BlockMixin` : construction cuivre + redstone + meule de foin.
- `FarmerGolemRenderer` : texture par spécialisation et culture dessinée au bout de l'antenne.
- `mixin/CopperGolemAccessor` : empêche l'oxydation.

## Conventions

- Commits au format Conventional Commits, en français.
- Code commenté en français : chaque classe et chaque méthode a sa description.
- Ne jamais versionner de fichier de Minecraft (textures, données, code décompilé) : `tools/vanilla/` est ignoré pour cette raison. Les textures sont générées par `tools/Textures.java` : modifier le script, pas les PNG.
- Tout texte affiché en jeu passe par `en_us.json` et `fr_fr.json`.
- Côté client, ne jamais créer d'`ItemStack` dans un initialiseur statique : les composants ne sont pas encore liés et le jeu plante au démarrage. Les créer à la demande.
- Une nouvelle spécialisation demande : une constante dans `FarmerJob`, sa texture (`NOSES` dans `tools/Textures.java`) et son entrée dans `FarmerGolemRenderer`, ses traductions, puis la mise à jour du README et de `docs/modrinth.md`.
- Publier une version ou passer à une nouvelle version de Minecraft : suivre la section « Publier une version » de `CONTRIBUTING.md`.
- `main` est protégée : toute modification passe par une branche et une pull request, mergée en squash une fois la CI verte.
