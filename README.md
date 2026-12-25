# CartoForge

Application de bureau macOS pour parcourir des cartes Mapsforge et modifier des
thèmes de rendu.

## Arborescence

- `app/` contient le code Kotlin et la configuration de l’application.
- `maps/local/` accueille les cartes `.map` locales. Les cartes ne sont pas
  suivies par Git.
- `styles/base/` et `styles/custom/` contiennent les thèmes XML suivis par Git.
- `styles/legends/` contient les légendes HTML.
- `dist/macos/` reçoit le DMG généré ; les fichiers compilés ne sont pas suivis.

Les thèmes Elevate de ce dépôt référencent des symboles sous `ele-res/`. Ce
répertoire de ressources n’est pas présent dans le dépôt initial ; ajoute les
ressources correspondantes à côté du XML concerné pour obtenir le rendu complet
des symboles.

## Développement

Prérequis : macOS, JDK 21 et Gradle 8.10.x.

Depuis la racine du dépôt :

```sh
gradle :app:run
```

Pour construire puis ranger un DMG dans `dist/macos/` :

```sh
gradle :app:stageMacDmg
```

Ouvre un fichier `.map` depuis l’application. Les fichiers de cartes ne sont
pas embarqués dans le paquet.

## Thèmes existants

Les fichiers Elevate conservent leurs mentions de licence et d’attribution.
Vérifie les conditions propres au thème et à ses ressources avant toute
redistribution du paquet.
