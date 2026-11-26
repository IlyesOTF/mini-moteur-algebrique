package fr.uvsq;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

// Tests de l'agrégation SUM ... GROUP BY sur data/
class SumTest {

    private Table users;
    private Table orders;

    @BeforeEach
    void chargerDonnees() throws IOException {
        users = CSVUtils.readCSV("data/users.csv");
        orders = CSVUtils.readCSV("data/orders.csv");
    }

    private static Row row(Object... valeurs) {
        return new Row(List.of(valeurs));
    }

    @Test
    void sommeDesMontantsParUtilisateur() {
        Table res = new Sum(new Scan(orders), List.of("user_id"), "amount").execute();
        assertEquals(List.of("user_id", "sum_amount"), res.getColumns());
        assertEquals(List.of(row(2, 300L), row(1, 150L), row(3, 50L)), res.getRows());
    }

    @Test
    void sommeSansGroupeDonneUnTotal() {
        Table res = new Sum(new Scan(orders), List.of(), "amount").execute();
        assertEquals(List.of(row(500L)), res.getRows());
    }

    @Test
    void totalParNomApresJointure() {
        Operator join = new Join(new Scan(users), new Scan(orders), "id", "user_id");
        Table res = new Sum(join, List.of("name"), "amount").execute();
        assertEquals(List.of(row("Alice", 150L), row("Bob", 300L), row("Charlie", 50L)), res.getRows());
    }

    @Test
    void colonneInconnueLeveUneErreur() {
        assertThrows(IllegalArgumentException.class,
                () -> new Sum(new Scan(orders), List.of("user_id"), "prix").execute());
    }

    @Test
    void sumDepuisUnPlanJson() throws IOException {
        String json = """
                {"type": "SUM", "groupBy": ["user_id"], "column": "amount",
                 "input": {"type": "SCAN", "table": "orders"}}
                """;
        JsonObject plan = JsonParser.parseString(json).getAsJsonObject();
        Table res = new PlanBuilder(Map.of("orders", orders)).build(plan).execute();
        assertEquals(3, res.getRows().size());
    }
}
