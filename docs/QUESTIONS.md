# Questions de conception

Réponses aux questions posées dans le cadre du projet.

## Quelles classes existantes avez-vous modifiées et pourquoi ?

- `Row` : ajout de `equals` et `hashCode` basés sur les valeurs. Sans ça deux lignes identiques étaient vues comme différentes, impossible d'enlever les doublons.
- `Operators.java` : ajout des nouveaux opérateurs (les anciens n'ont pas changé).
- `PlanBuilder` : le `switch` est remplacé par un registre (`Map<String, Function<JsonObject, Operator>>`) qui associe chaque type JSON à une lambda ; les nouveaux opérateurs y sont ajoutés avec une ligne `registre.put(...)`.
- `pom.xml` : JUnit 5.9.1, checkstyle, JaCoCo.

## Quelles nouvelles classes avez-vous ajoutées et quel est leur rôle ?

- `SetOperator` (abstraite) : partie commune des opérateurs ensemblistes (exécution des 2 entrées, vérification du schéma, suppression des doublons).
- `Union`, `Intersection`, `Difference` : héritent de `SetOperator` et donnent seulement le calcul (`combine`).
- `Sum` : agrégation SUM avec GROUP BY.
- Tests : `RowTest`, `OperatorsTest`, `SetOperatorsTest`, `SumTest`.

## Comment avez-vous intégré les nouveaux opérateurs (UNION, INTERSECTION, DIFFERENCE et l’agrégation) au mécanisme d’évaluation existant ?

Ils implémentent l'interface `Operator` comme `Select`, `Project` et `Join` : une méthode `Table execute()`. On peut donc les emboîter avec les autres dans l'arbre du plan. Chacun a une entrée dans le registre de `PlanBuilder`, qui les construit à partir des champs `left`/`right` (ensemblistes) ou `input`/`groupBy`/`column` (`SUM`). Exemples dans `plans/`.

## Comment déterminez-vous que deux lignes sont identiques pour les opérateurs ensemblistes ?

Avec `Row.equals` : deux lignes sont égales si leurs listes de valeurs sont égales (mêmes valeurs, même ordre). `hashCode` est calculé sur les mêmes valeurs, ce qui permet d'utiliser `distinct()` et des `Set<Row>`. Avant le calcul, on vérifie aussi que les deux tables ont les mêmes colonnes, sinon `IllegalArgumentException`.

## Quels tests avez-vous ajoutés pour vérifier les nouveaux opérateurs et que vérifient-ils ?

25 tests JUnit 5 (voir `RENDU.md`) :
- `RowTest` : égalité des lignes, hashCode, `HashSet` sans doublon.
- `OperatorsTest` : SELECT, PROJECT, JOIN (comparé à `expected/plan1_expected.csv`), PredicateParser.
- `SetOperatorsTest` : UNION / INTERSECTION / DIFFERENCE sur `data/users.csv`, absence de doublons, erreur de schéma, plan JSON.
- `SumTest` : somme par groupe, total, après jointure, colonne inconnue, plan JSON.

## Quelles bibliothèques ont été utilisées et pourquoi ?

- Gson : lire le plan JSON.
- JUnit 5 : tests unitaires.
- Plugins Maven : assembly (jar avec dépendances), surefire (tests), checkstyle (style Google), JaCoCo (couverture).

## Décrire les relations d'héritage ou autres entre vos classes

- `Scan`, `Select`, `Project`, `Join`, `Sum` implémentent l'interface `Operator`.
- `SetOperator` (abstraite) implémente `Operator` ; `Union`, `Intersection`, `Difference` en héritent.
- Les opérateurs contiennent leurs entrées (composition) : un plan est un arbre d'`Operator`.
- Une `Table` contient une liste de `Row`.

## Quel est le rôle des différentes classes ?

- `ExecutePlan` : point d'entrée (lit le JSON, charge les CSV, exécute, écrit `results/output.csv`).
- `CsvUtils` : lecture / écriture des CSV.
- `Table`, `Row` : les données.
- `PlanBuilder` : transforme le JSON en arbre d'opérateurs.
- `PredicateParser` : transforme `"age < 25"` en condition testable.
- Classes de `Operators.java` : les opérateurs.

## Pourquoi Json est bien/pas bien adapté pour l'interprétation un plan d'execution ?

Bien : un plan est un arbre et JSON représente naturellement des objets imbriqués ; il existe des bibliothèques pour le lire (Gson). Moins bien : c'est verbeux à écrire à la main et il n'y a pas de vérification de structure (un champ oublié ne se voit qu'à l'exécution).

## Quelles classes avez vous utilisées pour la lecture d'un Json ?

`JsonParser` (pour parser le texte) puis `JsonObject`, `JsonArray` et `JsonElement` de Gson pour parcourir le plan.

## Comment consulter le rapport de couverture de code par les tests ?

Lancer `./mvnw package` (ou `mvn package`), puis ouvrir `target/site/jacoco/index.html` dans un navigateur. Couverture actuelle : 72 % des instructions.

## Quels avantages apporte une approche de programmation non impérative, mais fonctionnelle, pour l'évaluation des requêtes dans votre projet ?

Le code dit *ce qu'on veut* et pas *comment boucler* : `filter` = sélection, `distinct` = sans doublons, `groupingBy` = GROUP BY. C'est plus court, proche de l'algèbre relationnelle, sans variable modifiée à la main donc moins d'erreurs, et facile à combiner.

## Y a-t-il des bibliothèques Java qui permettraient de lire un fichier CSV et de l'instancier comme une collection ?

Oui : Apache Commons CSV, OpenCSV, Jackson (module CSV). Ici la lecture est faite à la main dans `CsvUtils` car les fichiers sont simples.

## Comment avez-vous géré la variabilité du nombre de colonnes dans une table représentée dans une collection ?

Une `Table` garde la liste des noms de colonnes (`List<String>`) et chaque `Row` une `List<Object>` de même taille. On retrouve une colonne par son indice avec `getColumnIndex`. Aucune classe n'est liée à un nombre de colonnes fixe.

## Quelles évolutions peut-on envisager ?

- Passer `Select`, `Project` et `Join` en streams.
- Autres agrégations (COUNT, AVG, MIN, MAX), prédicats avec AND / OR.
- Traduction des fichiers `.alg` en JSON.

