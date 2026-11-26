package fr.uvsq;

import java.util.List;

/** Une ligne de table : liste de valeurs immuable. */
public class Row {
  private final List<Object> values;

  public Row(List<Object> values) {
    this.values = List.copyOf(values); // immuable, ordre conservé
  }

  public Object get(int index) {
    return values.get(index);
  }

  public int getInt(int index) {
    return (int) values.get(index);
  }

  /** Renvoie la valeur à l'indice donné convertie en float. */
  public float getFloat(int index) {
    Object v = values.get(index);
    if (v instanceof Float) {
      return (float) v;
    }
    if (v instanceof Double) {
      return ((Double) v).floatValue();
    }
    throw new ClassCastException("Valeur non convertible en float: " + v);
  }

  public String getString(int index) {
    return (String) values.get(index);
  }

  public List<Object> getValues() {
    return values;
  }

  /**
   * Deux lignes sont égales si elles contiennent les mêmes valeurs dans le même ordre.
   * Indispensable pour dédoublonner (UNION) et tester l'appartenance (INTERSECTION, DIFFERENCE).
   */
  @Override
  public boolean equals(Object o) {
    if (this == o) {
      return true;
    }
    if (!(o instanceof Row other)) {
      return false;
    }
    return values.equals(other.values);
  }

  /** Cohérent avec equals : deux lignes égales ont le même hashCode (contrat de HashSet). */
  @Override
  public int hashCode() {
    return values.hashCode();
  }

  @Override
  public String toString() {
    return values.toString();
  }
}
