# Golem fermier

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

Son nom indique sa spécialisation, par exemple « Golem fermier : canne à sucre ». C'est ce nom qu'affichent les mods qui nomment l'entité visée, comme Jade. Un nom donné avec une étiquette reste prioritaire.

## Installation

Le mod demande Fabric Loader 0.20 ou plus récent et Fabric API. Il ajoute une créature : il doit donc être installé sur le client et, en multijoueur, sur le serveur.

## Compilation

```
./gradlew build
```

Le jar se trouve dans `build/libs/`. Il faut Java 25.

## Textures

Les textures du golem sont dérivées de celle du golem de cuivre, qui n'est pas incluse dans le dépôt. Copiez `copper_golem.png` (dans `assets/minecraft/textures/entity/copper_golem/` du jar client de Minecraft) dans `tools/vanilla/`, puis lancez :

```
java tools/Recolor.java tools/vanilla/copper_golem.png farmer_golem.png 56,0,63,4
```

Le dernier argument délimite le nez. On peut ajouter la teinte du nez en degrés, puis `clair` ou `fonce` :

| Texture | Arguments après `56,0,63,4` |
|---|---|
| `farmer_golem.png` (blé) | aucun |
| `farmer_golem_potato.png` | `30 fonce` |
| `farmer_golem_carrot.png` | `28` |
| `farmer_golem_beetroot.png` | `330` |
| `farmer_golem_sugar_cane.png` | `100 clair` |
| `farmer_golem_bamboo.png` | `140` |

## Licence

[CC0 1.0](LICENSE).
