package fr.uvsq;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

// Tests de UNION, INTERSECTION, DIFFERENCE sur data/users.csv
class SetOperatorsTest {

    private Table users;
    private Table orders;
    private Operator moinsDe28;  // Alice, Charlie, David
    private Operator plusDe20;   // Alice, Bob, Charlie

    @BeforeEach
    void chargerDonnees() throws IOException {
        users = CSVUtils.readCSV("data/users.csv");
        orders = CSVUtils.readCSV("data/orders.csv");
        moinsDe28 = new Select(new Scan(users), PredicateParser.parse("age < 28"));
        plusDe20 = new Select(new Scan(users), PredicateParser.parse("age > 20"));
    }

    private static Row row(Object... valeurs) {
        return new Row(List.of(valeurs));
    }

    @Test
    void unionSansDoublons() {
        Table res = new Union(moinsDe28, plusDe20).execute();
        assertEquals(List.of(row(1, "Alice", 22), row(3, "Charlie", 27), row(4, "David", 19),
                row(2, "Bob", 30)), res.getRows());
    }

    @Test
    void unionDUneTableAvecElleMemeNeDoublePas() {
        Table res = new Union(new Scan(users), new Scan(users)).execute();
        assertEquals(users.getRows(), res.getRows());
    }

    @Test
    void intersection() {
        Table res = new Intersection(moinsDe28, plusDe20).execute();
        assertEquals(List.of(row(1, "Alice", 22), row(3, "Charlie", 27)), res.getRows());
    }

    @Test
    void difference() {
        Table res = new Difference(moinsDe28, plusDe20).execute();
        assertEquals(List.of(row(4, "David", 19)), res.getRows());
    }

    @Test
    void differenceDUneTableAvecElleMemeEstVide() {
        Table res = new Difference(new Scan(users), new Scan(users)).execute();
        assertTrue(res.getRows().isEmpty());
        assertEquals(users.getColumns(), res.getColumns());
    }

    @Test
    void schemasIncompatiblesLevenUneErreur() {
        IllegalArgumentException e = assertThrows(IllegalArgumentException.class,
                () -> new Union(new Scan(users), new Scan(orders)).execute());
        assertTrue(e.getMessage().contains("schémas incompatibles"));
        assertThrows(IllegalArgumentException.class,
                () -> new Intersection(new Scan(users), new Scan(orders)).execute());
        assertThrows(IllegalArgumentException.class,
                () -> new Difference(new Scan(users), new Scan(orders)).execute());
    }

    @Test
    void unionDepuisUnPlanJson() throws IOException {
        String json = """
                {"type": "UNION",
                 "left":  {"type": "SELECT", "predicate": "age < 28", "input": {"type": "SCAN", "table": "users"}},
                 "right": {"type": "SELECT", "predicate": "age > 20", "input": {"type": "SCAN", "table": "users"}}}
                """;
        JsonObject plan = JsonParser.parseString(json).getAsJsonObject();
        Table res = new PlanBuilder(Map.of("users", users)).build(plan).execute();
        assertEquals(4, res.getRows().size());
    }
}
