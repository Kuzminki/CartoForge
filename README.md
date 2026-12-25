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

Prérequis : macOS et JDK 21. Le Makefile utilise Gradle installé sur la machine
ou, à défaut, télécharge Gradle 8.10.2 via le wrapper. Si JDK 21 vient de
Homebrew (`openjdk@21`), le Makefile le sélectionne automatiquement ; sinon,
indique son chemin avec `JAVA_HOME`.
Pour le paquetage Compose avec le JDK Homebrew, les cibles `app` et `package`
activent l’option de compatibilité demandée par Compose Desktop.

Depuis la racine du dépôt :

```sh
make help
make run
make app
make package
```

`make app` crée l’application `.app`, tandis que `make package` construit et
range le DMG dans `dist/macos/`.

Ouvre un fichier `.map` depuis l’application. Les fichiers de cartes ne sont
pas embarqués dans le paquet.

## Thèmes existants

Les fichiers Elevate conservent leurs mentions de licence et d’attribution.
Vérifie les conditions propres au thème et à ses ressources avant toute
redistribution du paquet.
