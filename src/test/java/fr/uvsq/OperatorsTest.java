package fr.uvsq;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonParser;
import java.io.IOException;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

// Tests des opérateurs déjà présents : SELECT, PROJECT, JOIN + PredicateParser
class OperatorsTest {

  private Table users;
  private Table orders;

  @BeforeEach
  void chargerDonnees() throws IOException {
    users = CsvUtils.readCsv("data/users.csv");
    orders = CsvUtils.readCsv("data/orders.csv");
  }

  private static Row row(Object... valeurs) {
    return new Row(List.of(valeurs));
  }

  @Test
  void selectAvecComparaisonNumerique() {
    Table res = new Select(new Scan(users), PredicateParser.parse("age < 25")).execute();
    assertEquals(List.of(row(1, "Alice", 22), row(4, "David", 19)), res.getRows());
    assertEquals(users.getColumns(), res.getColumns());
  }

  @Test
  void selectAvecChaine() {
    Table res = new Select(new Scan(users), PredicateParser.parse("name = 'Bob'")).execute();
    assertEquals(List.of(row(2, "Bob", 30)), res.getRows());
  }

  @Test
  void projectGardeSeulementLesColonnesDemandees() {
    Table res = new Project(new Scan(users), List.of("name")).execute();
    assertEquals(List.of("name"), res.getColumns());
    assertEquals(List.of(row("Alice"), row("Bob"), row("Charlie"), row("David")), res.getRows());
  }

  @Test
  void joinPuisProjectDonneLeResultatAttendu() throws IOException {
    Operator plan =
        new Project(
            new Join(new Scan(users), new Scan(orders), "id", "user_id"),
            List.of("amount", "name"));
    Table attendu = CsvUtils.readCsv("expected/plan1_expected.csv");

    Table res = plan.execute();
    assertEquals(attendu.getColumns(), res.getColumns());
    assertEquals(attendu.getRows(), res.getRows());
  }

  @Test
  void predicatNumeriqueEtChaine() {
    Table t = new Table(List.of("name", "age"));
    Row alice = row("Alice", 22);
    assertTrue(PredicateParser.parse("age > 20").test(alice, t));
    assertFalse(PredicateParser.parse("age = 30").test(alice, t));
    assertTrue(PredicateParser.parse("name = 'Alice'").test(alice, t));
  }

  @Test
  void predicatMalFormeLeveUneErreur() {
    assertThrows(IllegalArgumentException.class, () -> PredicateParser.parse("age<25"));
  }

  @Test
  void typeInconnuDansLePlanLeveUneErreur() {
    PlanBuilder builder = new PlanBuilder(Map.of("users", users));
    assertThrows(
        IllegalArgumentException.class,
        () -> builder.build(JsonParser.parseString("{\"type\": \"MAX\"}").getAsJsonObject()));
  }
}
