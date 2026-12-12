# Golem fermier

[![CI](https://github.com/ymauray/minecraft-golem-fermier/actions/workflows/ci.yml/badge.svg)](https://github.com/ymauray/minecraft-golem-fermier/actions/workflows/ci.yml)
[![Licence : CC0 1.0](https://img.shields.io/badge/licence-CC0%201.0-blue)](LICENSE)
[![Release](https://img.shields.io/github/v/release/ymauray/minecraft-golem-fermier)](https://github.com/ymauray/minecraft-golem-fermier/releases)
[![repocheck](https://img.shields.io/badge/repocheck%201.3.0-100%2F100-brightgreen)](https://github.com/ymauray/repocheck)

Un mod Fabric pour Minecraft 26.3 qui ajoute un golem fermier. Il récolte le blé, les pommes de terre, les carottes, les betteraves, la canne à sucre ou le bambou autour de chez lui et range la récolte dans un coffre.

Pour le construire, empilez un bloc de cuivre (n'importe lequel, ciré ou oxydé), un bloc de redstone, puis une meule de foin. Le golem apparaît quand la meule est posée. Un œuf d'apparition est aussi disponible en créatif.

Le golem travaille dans un rayon de 16 blocs autour de son point d'attache, qui est l'endroit où il a été construit. Il porte la récolte dans une main et les graines en trop dans l'autre, et les dépose dans un coffre de sa zone, de préférence un coffre qui en contient déjà. Pour le déplacer, menez-le en laisse : il s'installe là où vous le détachez. Contrairement au golem de cuivre, il ne s'oxyde pas.

## Spécialisation

Un clic droit sur le golem avec un objet lui donne sa spécialisation :

- **Blé** (blé ou graines de blé, spécialisation par défaut) : il récolte le blé mûr et replante. Son nez est rouge.
- **Pommes de terre** : il récolte les pommes de terre mûres et en replante une. Les pommes de terre empoisonnées vont dans l'autre main et sont rangées aussi. Son nez est brun.
- **Carottes** : il récolte les carottes mûres et en replante une. Son nez est orange.
- **Betteraves** (betterave ou graines de betterave) : il récolte les betteraves mûres et replante. Les graines en trop vont dans l'autre main. Son nez est pourpre.
- **Canne à sucre** : il coupe la canne quand elle atteint 3 blocs de haut, en laissant la base pour qu'elle repousse. Il travaille depuis le bord, la canne poussant au bord de l'eau. Son nez est vert clair.
- **Bambou** : il coupe le bambou quand il atteint 10 blocs de haut, en laissant la base. Son nez est vert vif. Le bambou bloque le passage : le golem ne coupe que les tiges qui ont une case libre à côté (diagonales comprises). Plantez-le en rangées qu'il peut longer.

La canne et le bambou sont aussi coupés plus tôt si un bloc au-dessus les empêche de pousser.

S'il porte encore la récolte de son ancienne spécialisation, il va d'abord la ranger.

Pour le blé, les pommes de terre, les carottes et les betteraves, le golem utilise aussi la poudre d'os. Quand il range sa récolte dans un coffre qui en contient, il en prend ce qu'il faut pour faire mûrir les plants de sa zone (16 au plus par voyage) et l'applique plant par plant. Ce qui reste retourne au coffre. Sans poudre d'os dans ce coffre, il vérifie de nouveau au dépôt suivant.

La culture de sa spécialisation est plantée au bout de son antenne, une brindille. Un coquelicot posé sur l'antenne prend sa place.

Son nom indique sa spécialisation, par exemple « Golem fermier : canne à sucre ». C'est ce nom qu'affichent les mods qui nomment l'entité visée, comme Jade. Un nom donné avec une étiquette reste prioritaire.

## Installation

Le mod demande Fabric Loader 0.20 ou plus récent et Fabric API. Il ajoute une créature : il doit donc être installé sur le client et, en multijoueur, sur le serveur.

## Compilation

```
./gradlew build
```

Le jar se trouve dans `build/libs/`, par exemple `golemfermier-1.1.0+26.3.jar` : la version du mod, puis celle de Minecraft visée. Il faut Java 25.

## Intégration continue et releases

- **CI** (`.github/workflows/ci.yml`) : à chaque push sur `main` et à chaque pull request, GitHub Actions compile le mod avec `./gradlew build` sous Java 25 et garde le jar en artefact. Les tests en jeu (un serveur lancé avec `./gradlew runServer`) se font à la main : la CI ne les lance pas.
- **Release** (`.github/workflows/release.yml`) : pousser un tag `vX.Y.Z` compile le mod et crée la release GitHub avec les jars joints. Le tag doit correspondre à `version` dans `gradle.properties`, sans le suffixe de Minecraft : `v1.1.0` publie `golemfermier-1.1.0+26.3.jar`.
- **Modrinth** : la publication sur Modrinth est manuelle, hors de ce dépôt. Le texte de la page est dans [`docs/modrinth.md`](docs/modrinth.md). La procédure complète est dans [« Publier une version »](CONTRIBUTING.md#publier-une-version).
- **Dependabot** propose chaque semaine les mises à jour de Gradle et des actions.

## Textures

Toutes les textures sont dessinées par programme, sans partir d'aucune image du jeu : le golem de paille (une version par couleur de nez), l'œuf d'apparition et l'icône du mod. Seul le découpage de la texture du golem, c'est-à-dire quelle zone va sur quelle face, suit le modèle du golem de cuivre, que le mod réutilise. Pour les régénérer :

```
java tools/Textures.java src/main/resources/assets/golemfermier docs
```

Le second argument, facultatif, écrit aussi `docs/icon-512.png` : l'icône agrandie quatre fois sans lissage, pour la page Modrinth.

Les couleurs des nez sont réglées dans le tableau `NOSES` du script.

## Licence

[CC0 1.0](LICENSE).
