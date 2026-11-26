package fr.uvsq;

import com.google.gson.JsonObject;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

/** Construit l'arbre d'opérateurs à partir du plan JSON. */
public class PlanBuilder {

  private final Map<String, Table> tables; // tables déjà chargées

  // registre : type JSON -> fonction qui construit l'opérateur
  private final Map<String, Function<JsonObject, Operator>> registre = new HashMap<>();

  /** Prépare le registre des opérateurs connus. */
  public PlanBuilder(Map<String, Table> tables) {
    this.tables = tables;

    registre.put("SCAN", node -> new Scan(table(node)));
    registre.put(
        "SELECT", node -> new Select(input(node), PredicateParser.parse(text(node, "predicate"))));
    registre.put("PROJECT", node -> new Project(input(node), texts(node, "columns")));
    registre.put(
        "JOIN",
        node -> new Join(left(node), right(node), text(node, "onLeft"), text(node, "onRight")));
    registre.put("UNION", node -> new Union(left(node), right(node)));
    registre.put("INTERSECTION", node -> new Intersection(left(node), right(node)));
    registre.put("DIFFERENCE", node -> new Difference(left(node), right(node)));
    registre.put("SUM", node -> new Sum(input(node), texts(node, "groupBy"), text(node, "column")));
  }

  /** Construit l'opérateur correspondant au nœud JSON (récursif). */
  public Operator build(JsonObject node) {
    String type = text(node, "type");
    Function<JsonObject, Operator> fabrique = registre.get(type);
    if (fabrique == null) {
      throw new IllegalArgumentException("Type inconnu : " + type);
    }
    return fabrique.apply(node);
  }

  // ----- petites fonctions pour lire le JSON -----

  private Table table(JsonObject node) {
    String nom = text(node, "table");
    Table table = tables.get(nom);
    if (table == null) {
      throw new IllegalArgumentException("Table inconnue : " + nom);
    }
    return table;
  }

  private Operator input(JsonObject node) {
    return build(node.getAsJsonObject("input"));
  }

  private Operator left(JsonObject node) {
    return build(node.getAsJsonObject("left"));
  }

  private Operator right(JsonObject node) {
    return build(node.getAsJsonObject("right"));
  }

  private static String text(JsonObject node, String champ) {
    return node.get(champ).getAsString();
  }

  private static List<String> texts(JsonObject node, String champ) {
    List<String> liste = new ArrayList<>();
    node.getAsJsonArray(champ).forEach(e -> liste.add(e.getAsString()));
    return liste;
  }
}
