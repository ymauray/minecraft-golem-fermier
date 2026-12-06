# Golem fermier

Un mod Fabric pour Minecraft 26.3 qui ajoute un golem fermier. Il récolte le blé mûr autour de chez lui, replante, et range la récolte dans un coffre.

Pour le construire, empilez un bloc de cuivre (n'importe lequel, ciré ou oxydé), un bloc de redstone, puis une meule de foin. Le golem apparaît quand la meule est posée. Un œuf d'apparition est aussi disponible en créatif.

Le golem travaille dans un rayon de 16 blocs autour de son point d'attache, qui est l'endroit où il a été construit. Il porte le blé dans une main et les graines en trop dans l'autre, et les dépose dans un coffre de sa zone, de préférence un coffre qui en contient déjà. Pour le déplacer, menez-le en laisse : il s'installe là où vous le détachez. Contrairement au golem de cuivre, il ne s'oxyde pas.

## Installation

Le mod demande Fabric Loader 0.20 ou plus récent et Fabric API. Il ajoute une créature : il doit donc être installé sur le client et, en multijoueur, sur le serveur.

## Compilation

```
./gradlew build
```

Le jar se trouve dans `build/libs/`. Il faut Java 25.

## Licence

[CC0 1.0](LICENSE).
