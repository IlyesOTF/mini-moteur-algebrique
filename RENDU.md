# RENDU : Mini Moteur Algébrique étendu

## Ce que j'ai fait

| Demande | Réalisation |
|---|---|
| Opérateurs ensemblistes | `UNION`, `INTERSECTION`, `DIFFERENCE` (dans `Operators.java`). Même schéma obligatoire, résultat sans doublons, sinon `IllegalArgumentException : schémas incompatibles` |
| Agrégation | `SUM` avec `GROUP BY` (classe `Sum`), par exemple le total des commandes par client |
| Tests | 25 tests JUnit 5 (au départ il n'y avait qu'un `assertTrue(true)`) |
| Intégration | Les 4 opérateurs sont reconnus par `PlanBuilder` et utilisables dans un plan JSON (exemples dans `plans/`) |
| Git | Travail sur la branche `feature/mma-etendu`, un commit par étape, puis merge dans `master` |

## Architecture

En lisant le code, la première chose qui bloquait c'était `Row` : pas de `equals`/`hashCode`, donc deux lignes identiques étaient vues comme différentes (Java comparait les adresses mémoire). Impossible d'enlever des doublons comme ça. J'ai ajouté les deux méthodes en comparant les listes de valeurs, ce qui permet d'utiliser `distinct()` et des `Set<Row>`.

Ensuite, en écrivant les trois opérateurs ensemblistes, je me suis rendu compte qu'ils faisaient tous la même chose sauf le calcul : exécuter les deux entrées, vérifier que les colonnes sont les mêmes, enlever les doublons. Plutôt que copier ce code trois fois, j'ai fait une classe abstraite `SetOperator` qui s'occupe de la partie commune dans `execute()`, et chaque sous-classe donne juste sa méthode `combine()` (patron Template Method) :

- `Union` : `Stream.concat(gauche, droite)`
- `Intersection` : `gauche.filter(droite::contains)`
- `Difference` : `gauche.filter(r -> !droite.contains(r))`

Du coup, ajouter un autre opérateur ensembliste = une petite classe, sans retoucher la vérification du schéma.

Enfin, `PlanBuilder` choisissait l'opérateur avec un gros `switch` : pour chaque nouvel opérateur il fallait modifier `build()`. Je l'ai remplacé par un registre, une `Map<String, Function<JsonObject, Operator>>` qui associe chaque type JSON à une lambda qui construit l'opérateur. `build()` fait juste `registre.get(type).apply(node)`. Ajouter un opérateur = une ligne `registre.put(...)`, sans toucher à `build()` (principe ouvert/fermé).

Les nouveaux opérateurs sont écrits avec des streams (`filter`, `distinct`, `Collectors.groupingBy` + `summingDouble` pour `SUM`) pour rester sur l'approche fonctionnelle demandée.

## Difficultés rencontrées

- **`DIFFERENCE`** : pour `INTERSECTION` j'écris `filter(droite::contains)`, mais pour la différence on ne peut pas mettre `!droite::contains`, une référence de méthode ne s'inverse pas. Il faut passer par une lambda : `filter(r -> !droite.contains(r))`.
- **`SUM`** : `summingDouble` renvoie un `double`, donc le total sortait sous la forme `300.0` dans le CSV alors que les montants sont entiers. Quand la somme est entière je la convertis en `long` pour écrire `300`.
- **Renommage `CSVUtils` → `CsvUtils`** (exigé par checkstyle) : sous Windows le système de fichiers ne fait pas la différence entre majuscules et minuscules, donc Git ne voyait pas le renommage et gardait `CSVUtils.java`. Sur une machine Linux ça n'aurait pas compilé (classe `CsvUtils` dans un fichier `CSVUtils.java`). Réglé avec `git mv -f`.
- **Checkstyle** : en l'activant, il y avait 557 avertissements, surtout parce que le code d'origine est indenté à 4 espaces au lieu de 2. Pour les corriger : reformatage automatique avec google-java-format (la version fournie par le plugin Maven ne marchait pas avec Java 25, il a fallu une version plus récente), puis corrections à la main (accolades, noms, Javadoc).

## Lancer

```
mvn package
java -jar target/td4_alg-1.0-SNAPSHOT-jar-with-dependencies.jar plans/union.json
```

(à lancer depuis le dossier du projet ; `./mvnw package` marche aussi sans Maven installé)

## Preuves

Données (`data/`) :

```
users.csv          orders.csv
id,name,age        id,user_id,amount
1,Alice,22         10,2,100
2,Bob,30           11,1,150
3,Charlie,27       12,2,200
4,David,19         13,3,50
```

Résultats obtenus (`results/`), avec gauche = `age < 28` et droite = `age > 20` :

| `plans/union.json` | `plans/intersection.json` | `plans/difference.json` | `plans/sum.json` (SUM amount GROUP BY name après JOIN) |
|---|---|---|---|
| Alice, Charlie, David, Bob | Alice, Charlie | David | Alice 150, Bob 300, Charlie 50 |

`plans/join.json` donne exactement `expected/plan1_expected.csv`.

`plans/erreur_schema.json` (users UNION orders) :
```
IllegalArgumentException: UNION : schémas incompatibles [id, name, age] et [id, user_id, amount]
```

Sortie de `mvn package` :
```
Tests run: 7, Failures: 0, Errors: 0, Skipped: 0 -- in fr.uvsq.OperatorsTest
Tests run: 5, Failures: 0, Errors: 0, Skipped: 0 -- in fr.uvsq.RowTest
Tests run: 7, Failures: 0, Errors: 0, Skipped: 0 -- in fr.uvsq.SetOperatorsTest
Tests run: 5, Failures: 0, Errors: 0, Skipped: 0 -- in fr.uvsq.SumTest
Tests run: 1, Failures: 0, Errors: 0, Skipped: 0 -- in fr.uvsq.TestExecutePlan
Tests run: 25, Failures: 0, Errors: 0, Skipped: 0
BUILD SUCCESS
```

| Fichier de test | Ce qu'il vérifie |
|---|---|
| `RowTest` | égalité de deux lignes, hashCode cohérent, `HashSet` sans doublon |
| `OperatorsTest` | SELECT (nombre / chaîne), PROJECT, JOIN comparé à `expected/plan1_expected.csv`, prédicat mal formé, type inconnu dans le plan |
| `SetOperatorsTest` | UNION / INTERSECTION / DIFFERENCE sur `data/users.csv`, erreur de schéma, plan JSON |
| `SumTest` | somme par groupe, total sans groupe, après jointure, colonne inconnue, plan JSON |

## Limites / suite possible

- `SELECT`, `PROJECT` et `JOIN` (code d'origine) utilisent encore des boucles `for`.
- Checkstyle : il reste seulement les avertissements « une classe par fichier » sur `Operators.java`, j'ai préféré garder tous les opérateurs au même endroit.

## Outillage

JUnit 5.9.1, checkstyle (Google, phase `validate`), JaCoCo (couverture 72 %, rapport dans `target/site/jacoco/index.html`), Maven wrapper (`./mvnw package`).
