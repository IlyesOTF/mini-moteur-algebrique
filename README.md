# Mini moteur algébrique en Java

Projet final du cours de Complément de programmation, M1 IRS (Informatique, Réseaux et Systèmes) à l'Université Paris-Saclay.

Le programme exécute des requêtes d'algèbre relationnelle : il lit des tables en CSV et un plan d'exécution en JSON, évalue l'arbre d'opérateurs et écrit le résultat dans un CSV.

Je ne suis pas parti de zéro : le sujet consistait à reprendre le projet d'un étudiant de l'année précédente, fourni par l'enseignant, et à l'étendre, comme on le ferait en entreprise sur du code existant. Ce code d'origine savait faire `SCAN`, `SELECT`, `PROJECT` et `JOIN`. Il correspond aux deux premiers commits de l'historique, et tout ce qui vient après est mon travail.

## Ce que j'ai ajouté

Les opérateurs `UNION`, `INTERSECTION` et `DIFFERENCE`, qui exigent que les deux tables aient les mêmes colonnes (sinon, erreur explicite) et ne renvoient pas de doublons. J'ai aussi ajouté une agrégation `SUM` avec `GROUP BY`, qui permet par exemple de calculer le total des commandes par client après une jointure.

Le premier problème est venu de `Row`, qui n'avait ni `equals` ni `hashCode` : deux lignes identiques étaient considérées comme différentes, donc impossible d'enlever les doublons. Je les ai ajoutés, en comparant les valeurs des lignes.

En écrivant les trois opérateurs ensemblistes, je me suis rendu compte qu'ils faisaient tous la même chose, sauf le calcul final : exécuter les deux entrées, vérifier les colonnes, dédoublonner. J'ai donc mis cette partie commune dans une classe abstraite `SetOperator` (patron Template Method), et chaque opérateur ne fournit que sa méthode `combine()`.

`PlanBuilder` choisissait l'opérateur avec un gros `switch`, qu'il fallait modifier à chaque nouvel opérateur. Je l'ai remplacé par un registre, une `Map` qui associe chaque type JSON à une lambda qui construit l'opérateur. Ajouter un opérateur se fait maintenant en une ligne.

À côté de ça :

- 25 tests JUnit 5 (au départ, il n'y avait qu'un `assertTrue(true)`) ;
- Checkstyle avec les règles Google : il y avait 557 avertissements à l'activation, surtout à cause de l'indentation du code d'origine ;
- JaCoCo pour la couverture, qui est à 72 % ;
- le travail fait sur une branche `feature/mma-etendu`, puis mergé dans `master`.

Le compte rendu complet, avec les difficultés rencontrées, est dans [RENDU.md](RENDU.md), et les réponses aux questions de conception sont dans [docs/QUESTIONS.md](docs/QUESTIONS.md).

## Un exemple

Avec ces deux tables (`data/`) :

```text
users.csv          orders.csv
id,name,age        id,user_id,amount
1,Alice,22         10,2,100
2,Bob,30           11,1,150
3,Charlie,27       12,2,200
4,David,19         13,3,50
```

ce plan (`plans/sum.json`) fait la jointure entre clients et commandes, puis additionne les montants par client :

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

et donne :

```text
name,sum_amount
Alice,150
Bob,300
Charlie,50
```

Il y a d'autres plans dans [`plans/`](plans) (union, intersection, différence, jointure, et un cas d'erreur de schéma), avec leurs résultats dans [`results/`](results).

Côté plan JSON, chaque nœud a un `type` : `SCAN` (avec `table`), `SELECT` (`input`, `predicate` comme `age < 25` ou `name = 'Bob'`), `PROJECT` (`input`, `columns`), `JOIN` (`left`, `right`, `onLeft`, `onRight`), `UNION` / `INTERSECTION` / `DIFFERENCE` (`left`, `right`) et `SUM` (`input`, `column`, et `groupBy` si on veut grouper).

## Lancer le projet

Java 17, Maven (wrapper inclus) et Gson pour lire le JSON.

```bash
./mvnw verify
java -jar target/td4_alg-1.0-SNAPSHOT-jar-with-dependencies.jar plans/union.json
```

`./mvnw verify` compile, vérifie le style, lance les tests et construit le jar. Le rapport de couverture se trouve ensuite dans `target/site/jacoco/index.html`. Sous Windows, c'est `mvnw.cmd` au lieu de `./mvnw`.
