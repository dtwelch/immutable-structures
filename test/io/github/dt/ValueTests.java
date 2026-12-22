package io.github.dt;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class ValueTests {
  private static int sum(VList<Integer> xs) {
    return switch (xs) {
      case VList.Empty() -> 0;
      case VList.Cons(var x, var rest) -> x + sum(rest);
    };
  }

  private static int unwrap(Maybe<Integer> value) {
    return switch (value) {
      case Maybe.None() -> 0;
      case Maybe.Some(var n) -> n;
    };
  }

  @Test
  void emptyRecordPatternsWorkWithFactoriesAndDirectConstructors() {
    assertSame(VList.empty(), VList.empty());
    assertSame(Maybe.none(), Maybe.none());
    assertEquals(VList.empty(), new VList.Empty<>());
    assertEquals(Maybe.none(), new Maybe.None<>());
    assertEquals(Maybe.none().hashCode(), new Maybe.None<>().hashCode());
    assertEquals(0, sum(VList.empty()));
    assertEquals(6, sum(VList.of(1, 2, 3)));
    assertEquals(1, sum(new VList.Cons<>(1, new VList.Empty<>())));
    assertEquals(0, unwrap(new Maybe.None<>()));
    assertEquals(42, unwrap(Maybe.of(42)));
  }

  @Test
  void nestedValuesPrintAsTheyDoInJShell() {
    var xs = VList.of(Maybe.of(1), Maybe.none(), Maybe.of(3));
    assertEquals("[Some(1), None, Some(3)]", xs.toString());
    assertEquals("(Ok(42), Err(oops))", Pair.of(Result.ok(42), Result.err("oops")).toString());
    assertEquals("Success([])", Validation.successNil().toString());
    assertEquals("Failure([a, b])", Validation.fail(VList.of("a", "b")).toString());
    assertEquals("()", Unit.Instance.toString());
    assertEquals("[]", new VList.Empty<>().toString());
    assertEquals("[[], [1]]", VList.of(VList.empty(), VList.of(1)).toString());
  }

  @Test
  void hashCollectionFormatting() {
    var m = VHashMap.singleton("key", Maybe.of(1));
    assertEquals("VHashMap()", VHashMap.empty().toString());
    assertEquals("VHashMap((key, Some(1)))", m.toString());
    assertEquals("(key, Some(1))", m.mkString(", "));
    assertEquals("{(key, Some(1))}", m.mkString("{", ", ", "}"));
    assertEquals("Set()", VHashSet.empty().toString());
    assertEquals("Set(key)", m.keySet().toString());
    assertEquals("key", m.keySet().mkString(", "));
    assertEquals("1, 2", VList.of(1, 2).mkString(", "));
  }

  @Test
  void equalsHandlesNullAndUnrelatedTypes() {
    Object[] values = {
      VList.empty(), VList.of(1), VHashSet.empty(), VHashSet.of(1), VHashMap.singleton(1, 2),
      Maybe.none(), Maybe.of(1), Result.ok(1), Result.err(1), Validation.success(1),
      Validation.fail(1), Pair.of(1, 2)
    };
    for (var value : values) {
      assertFalse(value.equals(null), value::toString);
      assertFalse(value.equals("unrelated"), value::toString);
      assertEquals(value, value);
    }
  }

  @Test
  void onlyMaybeConvertsNullToAbsence() {
    assertEquals(Maybe.none(), Maybe.of(null));
    assertEquals(Maybe.none(), Maybe.of(1).map(_ -> null));
    assertThrows(NullPointerException.class, () -> Maybe.of(1).flatMap(_ -> null));
    assertThrows(NullPointerException.class, () -> new Maybe.Some<>(null));
    assertThrows(NullPointerException.class, () -> new VList.Cons<>(null, VList.empty()));
    assertThrows(NullPointerException.class, () -> new VList.Cons<>(1, null));
    assertThrows(NullPointerException.class, () -> VList.of(1, null, 2));
    assertThrows(NullPointerException.class, () -> VList.of(1).map(_ -> null));
    assertThrows(NullPointerException.class, () -> VList.of(1).flatMap(_ -> null));
    assertThrows(
        NullPointerException.class, () -> VList.of(1).zipWith(VList.of(2), (_, _) -> null));
    assertThrows(NullPointerException.class, () -> VList.of(1).groupBy(_ -> null));
    assertThrows(NullPointerException.class, () -> VHashSet.of(1, null));
    assertThrows(NullPointerException.class, () -> VHashMap.singleton(null, 1));
    assertThrows(NullPointerException.class, () -> Pair.of(1, null));
    assertThrows(NullPointerException.class, () -> Pair.of(null, 1));
    assertThrows(NullPointerException.class, () -> Result.ok(null));
    assertThrows(NullPointerException.class, () -> Result.err(null));
    assertThrows(NullPointerException.class, () -> Result.ok(1).flatMap(_ -> null));
    assertThrows(NullPointerException.class, () -> Validation.success(null));
    assertThrows(NullPointerException.class, () -> new Validation.Failure<>(null));
    assertThrows(
        NullPointerException.class, () -> Validation.flatMapN(Validation.success(1), _ -> null));
  }
}
