package fr.uvsq;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;

// Interface générale

interface Operator {
    Table execute(); 
    // List<String> getColumns();  // nouvelle méthode
}

// ---------------- Scan ----------------
class Scan implements Operator {
    private final Table table;

    public Scan(Table table) { this.table = table; }

    @Override
    public Table execute() {
        return table;   // retourne la table complète
    }
}

// ---------------- Select ----------------


class Select implements Operator {
    private final Operator input;
    private final PredicateParser.RowPredicate predicate;

    public Select(Operator input, PredicateParser.RowPredicate predicate) {
        this.input = input;
        this.predicate = predicate;
    }

    @Override
    public Table execute() {
        Table inputTable = input.execute();
        Table result = new Table(inputTable.getColumns());

        for (Row row : inputTable.getRows()) {
            if (predicate.test(row, inputTable)) {
                result.addRow(row);
            }
        }
        return result;
    }
}



class Project implements Operator {
    private final Operator input;
    private final List<String> columns;

    public Project(Operator input, List<String> columns) {
        this.input = input;
        this.columns = columns;
    }

    @Override
    public Table execute() {
        Table inTable = input.execute();
        Table outTable = new Table(columns);

        List<String> inCols = inTable.getColumns();
        for (Row row : inTable.getRows()) {
            List<Object> vals = new ArrayList<>();
            for (String c : columns) {
                int idx = inCols.indexOf(c);
                vals.add(row.get(idx));
            }
            // outTable.addRow(vals);
            outTable.addRow(new Row(vals));  
        }

        return outTable;
    }
}

class Join implements Operator {
    private final Operator left;
    private final Operator right;
    private final String leftCol;
    private final String rightCol;

    public Join(Operator left, Operator right, String leftCol, String rightCol) {
        this.left = left;
        this.right = right;
        this.leftCol = leftCol;
        this.rightCol = rightCol;
    }

    @Override
    public Table execute() {
        Table leftTable = left.execute();
        Table rightTable = right.execute();

        // colonnes fusionnées
        List<String> mergedCols = new ArrayList<>(leftTable.getColumns());
        for (String c : rightTable.getColumns()) {
            if (!mergedCols.contains(c)) mergedCols.add(c);
        }

        Table outTable = new Table(mergedCols);

        int leftIdx = leftTable.getColumns().indexOf(leftCol);
        int rightIdx = rightTable.getColumns().indexOf(rightCol);

        for (Row lRow : leftTable.getRows()) {
            for (Row rRow : rightTable.getRows()) {
                if (Objects.equals(lRow.get(leftIdx), rRow.get(rightIdx))) {
                    List<Object> mergedVals = new ArrayList<>(lRow.getValues());
                    for (int i = 0; i < rightTable.getColumns().size(); i++) {
                        String c = rightTable.getColumns().get(i);
                        if (!leftTable.getColumns().contains(c)) {
                            mergedVals.add(rRow.get(i));
                        }
                    }
                    outTable.addRow(new Row(mergedVals)); 
                    
                    
                }
            }
        }

        return outTable;
    }
}



// ---------------- Opérateurs ensemblistes ----------------

/**
 * Base commune de UNION, INTERSECTION et DIFFERENCE.
 * Elle exécute les 2 entrées, vérifie si les schémas sont identiques et délègue le calcul à la sous-classe (méthode combine)
 */

abstract class SetOperator implements Operator {
    private final Operator left;
    private final Operator right;

    protected SetOperator(Operator left, Operator right) {
        this.left = left;
        this.right = right;
    }

    /** Nom de l'opérateur, utilisé dans le message d'erreur. */
    protected abstract String name();

    /** Calcule les lignes du résultat (avec d'éventuels doublons, retirés ensuite). */
    protected abstract Stream<Row> combine(Table l, Table r);

    @Override
    public Table execute() {
        Table l = left.execute();
        Table r = right.execute();
        if (!l.getColumns().equals(r.getColumns())) {
            throw new IllegalArgumentException(name() + " : schémas incompatibles "
                    + l.getColumns() + " et " + r.getColumns());
        }
        Table result = new Table(l.getColumns());
        combine(l, r).distinct().forEach(result::addRow);
        return result;
    }

    /** Lignes de la table rangées dans un Set (recherche rapide grâce à hashCode/equals). */
    protected static Set<Row> rowSet(Table t) {
        return t.getRows().stream().collect(Collectors.toSet());
    }
}

/** UNION : lignes présentes dans l'une OU l'autre table. */
class Union extends SetOperator {
    Union(Operator left, Operator right) { super(left, right); }

    @Override
    protected String name() { return "UNION"; }

    @Override
    protected Stream<Row> combine(Table l, Table r) {
        return Stream.concat(l.getRows().stream(), r.getRows().stream());
    }
}

/** INTERSECTION : lignes présentes dans les deux tables. */
class Intersection extends SetOperator {
    Intersection(Operator left, Operator right) { super(left, right); }

    @Override
    protected String name() { return "INTERSECTION"; }

    @Override
    protected Stream<Row> combine(Table l, Table r) {
        Set<Row> droite = rowSet(r);
        return l.getRows().stream().filter(droite::contains);
    }
}

// DIFFERENCE : lignes de gauche absentes de droite
class Difference extends SetOperator {
    Difference(Operator left, Operator right) { super(left, right); }

    @Override
    protected String name() { return "DIFFERENCE"; }

    @Override
    protected Stream<Row> combine(Table l, Table r) {
        Set<Row> droite = rowSet(r);
        return l.getRows().stream().filter(row -> !droite.contains(row));
    }
}

// ---------------- Agrégation ----------------

// SUM avec GROUP BY : une ligne par groupe, avec la somme de la colonne
class Sum implements Operator {
    private final Operator input;
    private final List<String> groupBy;
    private final String column;

    Sum(Operator input, List<String> groupBy, String column) {
        this.input = input;
        this.groupBy = List.copyOf(groupBy);
        this.column = column;
    }

    @Override
    public Table execute() {
        Table in = input.execute();
        List<Integer> keyIdx = groupBy.stream().map(in::getColumnIndex).toList();
        int sumIdx = in.getColumnIndex(column);

        // clé du groupe -> somme (LinkedHashMap garde l'ordre d'apparition)
        Map<List<Object>, Double> sommes = in.getRows().stream()
                .collect(Collectors.groupingBy(
                        row -> keyIdx.stream().map(row::get).toList(),
                        LinkedHashMap::new,
                        Collectors.summingDouble(row -> ((Number) row.get(sumIdx)).doubleValue())));

        List<String> cols = new ArrayList<>(groupBy);
        cols.add("sum_" + column);
        Table result = new Table(cols);
        sommes.forEach((cle, total) -> {
            List<Object> vals = new ArrayList<>(cle);
            vals.add(total == Math.rint(total) ? (Object) total.longValue() : total);
            result.addRow(new Row(vals));
        });
        return result;
    }
}
