package fr.uvsq;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

/** Tests de l'égalité des lignes (base des opérateurs ensemblistes). */
class RowTest {

  @Test
  void deuxLignesAvecLesMemesValeursSontEgales() {
    Row a = new Row(List.of(1, "Alice", 22));
    Row b = new Row(List.of(1, "Alice", 22));
    assertEquals(a, b);
    assertEquals(a.hashCode(), b.hashCode());
  }

  @Test
  void deuxLignesDifferentesNeSontPasEgales() {
    Row a = new Row(List.of(1, "Alice", 22));
    Row b = new Row(List.of(2, "Bob", 30));
    assertNotEquals(a, b);
  }

  @Test
  void lOrdreDesValeursCompte() {
    assertNotEquals(new Row(List.of(1, 2)), new Row(List.of(2, 1)));
  }

  @Test
  void uneLigneNestPasEgaleANullNiAUnAutreType() {
    Row a = new Row(List.of(1));
    assertNotEquals(null, a);
    assertNotEquals("1", a);
  }

  @Test
  void unHashSetSupprimeLesDoublons() {
    Set<Row> set = new HashSet<>();
    set.add(new Row(List.of(1, "Alice", 22)));
    set.add(new Row(List.of(1, "Alice", 22)));
    set.add(new Row(List.of(2, "Bob", 30)));
    assertEquals(2, set.size());
  }
}
