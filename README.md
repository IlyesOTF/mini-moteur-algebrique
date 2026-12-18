# Mini moteur algébrique en Java

**Projet final du cours de Complément de programmation, M1 IRS (Informatique, Réseaux et Systèmes), Université Paris-Saclay.**

Moteur d'exécution de requêtes d'algèbre relationnelle, en ligne de commande. Il lit des tables CSV et un plan d'exécution JSON, évalue l'arbre d'opérateurs et écrit le résultat dans un fichier CSV.

Projet d'extension d'un code existant : le point de départ est le projet d'un étudiant de l'année précédente (opérateurs `SCAN`, `SELECT`, `PROJECT`, `JOIN`), fourni par l'enseignant. Les deux premiers commits de l'historique correspondent à ce code d'origine ; tout ce qui suit est mon travail.

## Ma contribution

- **Opérateurs ensemblistes** `UNION`, `INTERSECTION`, `DIFFERENCE` : schéma identique obligatoire (sinon erreur explicite), résultat sans doublons.
- **Agrégation** `SUM` avec `GROUP BY` (par exemple, total des commandes par client après une jointure).
- **Refonte architecturale** :
  - `Row` : `equals` / `hashCode` basés sur les valeurs, indispensables pour dédoublonner (`distinct()`, `Set<Row>`).
  - Classe abstraite `SetOperator` (patron **Template Method**) : exécution des deux entrées, vérification du schéma et dédoublonnage en commun ; chaque sous-classe ne fournit que sa méthode `combine()`.
  - `PlanBuilder` : le `switch` sur le type d'opérateur est remplacé par un **registre** `Map<String, Function<JsonObject, Operator>>`. Ajouter un opérateur = une ligne, sans modifier `build()` (principe ouvert/fermé).
- **Tests** : 25 tests JUnit 5 (au départ, un seul `assertTrue(true)`).
- **Qualité** : passage au style Google (Checkstyle à la phase `validate`), couverture de code avec JaCoCo (72 % des instructions).
- **Git** : développement sur une branche `feature/mma-etendu`, un commit par étape, puis merge dans `master`.

Le détail des choix et des difficultés rencontrées est dans [RENDU.md](RENDU.md), les réponses aux questions de conception dans [docs/QUESTIONS.md](docs/QUESTIONS.md).

## Exemple

Données (`data/`) :

```text
users.csv          orders.csv
id,name,age        id,user_id,amount
1,Alice,22         10,2,100
2,Bob,30           11,1,150
3,Charlie,27       12,2,200
4,David,19         13,3,50
```

Plan `plans/sum.json` : total des commandes par client.

```json
{
  "tables": {"users": "data/users.csv", "orders": "data/orders.csv"},
  "output": "results/sum.csv",
  "plan": {
    "type": "SUM", "groupBy": ["name"], "column": "amount",
    "input": {
      "type": "JOIN", "onLeft": "id", "onRight": "user_id",
      "left": {"type": "SCAN", "table": "users"},
      "right": {"type": "SCAN", "table": "orders"}
    }
  }
}
```

Résultat (`results/sum.csv`) :

```text
name,sum_amount
Alice,150
Bob,300
Charlie,50
```

D'autres plans sont dans [`plans/`](plans) (union, intersection, différence, jointure, erreur de schéma), avec leurs résultats dans [`results/`](results).

## Opérateurs disponibles

| Type | Paramètres | Effet |
|---|---|---|
| `SCAN` | `table` | Lit une table |
| `SELECT` | `input`, `predicate` (`age < 25`, `name = 'Bob'`) | Sélection |
| `PROJECT` | `input`, `columns` | Projection |
| `JOIN` | `left`, `right`, `onLeft`, `onRight` | Équi-jointure |
| `UNION` / `INTERSECTION` / `DIFFERENCE` | `left`, `right` | Opérations ensemblistes sans doublons |
| `SUM` | `input`, `column`, `groupBy` (optionnel) | Somme, éventuellement par groupe |

## Stack

- Java 17, Maven (Maven Wrapper inclus)
- Gson pour la lecture des plans JSON
- JUnit 5, JaCoCo, Checkstyle (règles Google)
- Évaluation fonctionnelle avec les streams (`filter`, `distinct`, `Collectors.groupingBy`)

## Compiler, tester, lancer

```bash
# Compiler, vérifier le style, lancer les tests et construire le jar
./mvnw verify

# Exécuter un plan (depuis la racine du projet)
java -jar target/td4_alg-1.0-SNAPSHOT-jar-with-dependencies.jar plans/union.json
```

Sous Windows, remplacer `./mvnw` par `mvnw.cmd`. Le rapport de couverture est généré dans `target/site/jacoco/index.html`.
