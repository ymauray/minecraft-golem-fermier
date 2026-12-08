# Golem fermier

Un mod Fabric pour Minecraft 26.3 qui ajoute un golem fermier. Il récolte le blé mûr, la canne à sucre ou le bambou autour de chez lui et range la récolte dans un coffre.

Pour le construire, empilez un bloc de cuivre (n'importe lequel, ciré ou oxydé), un bloc de redstone, puis une meule de foin. Le golem apparaît quand la meule est posée. Un œuf d'apparition est aussi disponible en créatif.

Le golem travaille dans un rayon de 16 blocs autour de son point d'attache, qui est l'endroit où il a été construit. Il porte le blé dans une main et les graines en trop dans l'autre, et les dépose dans un coffre de sa zone, de préférence un coffre qui en contient déjà. Pour le déplacer, menez-le en laisse : il s'installe là où vous le détachez. Contrairement au golem de cuivre, il ne s'oxyde pas.

## Spécialisation

Un clic droit sur le golem avec un objet lui donne sa spécialisation :

- **Blé** (blé ou graines de blé, spécialisation par défaut) : il récolte le blé mûr et replante. Son nez est rouge.
- **Canne à sucre** : il coupe la canne quand elle atteint 3 blocs de haut, en laissant la base pour qu'elle repousse. Il travaille depuis le bord, la canne poussant au bord de l'eau. Son nez est vert clair.
- **Bambou** : il coupe le bambou quand il atteint 10 blocs de haut, en laissant la base. Son nez est vert vif. Le bambou bloque le passage : le golem ne coupe que les tiges qui ont une case libre à côté (diagonales comprises). Plantez-le en rangées qu'il peut longer.

La canne et le bambou sont aussi coupés plus tôt si un bloc au-dessus les empêche de pousser.

S'il porte encore la récolte de son ancienne spécialisation, il va d'abord la ranger.

## Installation

Le mod demande Fabric Loader 0.20 ou plus récent et Fabric API. Il ajoute une créature : il doit donc être installé sur le client et, en multijoueur, sur le serveur.

## Compilation

```
./gradlew build
```

Le jar se trouve dans `build/libs/`. Il faut Java 25.

## Licence

[CC0 1.0](LICENSE).
