package io.github.dt;

import static org.junit.jupiter.params.provider.Arguments.arguments;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.BiPredicate;
import java.util.stream.Stream;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;

public final class VHashMapTests {

  /** A key whose hashCode is constant so we can force collisions. */
  record BadHash(String value) {
    @Override
    public int hashCode() {
      return 42;
    }

    @Override
    public String toString() {
      return value;
    }
  }

  // Control the first two levels of the trie independently.
  record Key(int low5, int next5) {
    @Override
    public int hashCode() {
      return (next5 << 5) | low5;
    }

    @Override
    public String toString() {
      return "%d:%d".formatted(low5, next5);
    }
  }

  @Test
  void empty01() {
    var m = VHashMap.<String, Integer>empty();
    Assertions.assertTrue(m.isEmpty());
    Assertions.assertEquals(0, m.size());
  }

  @Test
  void insertLookup01() {
    var m = VHashMap.<String, Integer>empty().insert("x", 10);
    Assertions.assertFalse(m.isEmpty());
    Assertions.assertEquals(1, m.size());
    Assertions.assertEquals(Maybe.of(10), m.lookup("x"));
    Assertions.assertEquals(Maybe.none(), m.lookup("y"));
  }

  @Test
  void insertLookup02() {
    var m1 = VHashMap.<String, Integer>empty().insert("x", 10);
    Assertions.assertEquals(Maybe.of(10), m1.lookup("x"));
    Assertions.assertEquals(1, m1.size());

    var m2 = m1.insert("x", 99);
    Assertions.assertEquals(Maybe.of(99), m2.lookup("x"));
    Assertions.assertEquals(1, m2.size());
  }

  @Test
  void insertLookup03() {
    var m0 = VHashMap.<String, Integer>empty();
    var m1 = m0.insert("a", 1);
    var m2 = m1.insert("b", 2);

    Assertions.assertEquals(Maybe.none(), m0.lookup("a"));
    Assertions.assertEquals(Maybe.of(1), m1.lookup("a"));
    Assertions.assertEquals(Maybe.of(2), m2.lookup("b"));
    Assertions.assertEquals(Maybe.of(1), m2.lookup("a"));

    Assertions.assertEquals(0, m0.size());
    Assertions.assertEquals(1, m1.size());
    Assertions.assertEquals(2, m2.size());
  }

  @Test
  void persistence01() {
    var m0 = VHashMap.<String, Integer>empty();
    var m1 = m0.insert("x", 1);
    var m2 = m1.insert("y", 2);
    var m3 = m2.insert("z", 3);

    Assertions.assertTrue(m0.isEmpty());
    Assertions.assertEquals(Maybe.none(), m0.lookup("x"));
    Assertions.assertEquals(1, m1.size());
    Assertions.assertEquals(Maybe.of(1), m1.lookup("x"));
    Assertions.assertEquals(2, m2.size());
    Assertions.assertEquals(3, m3.size());
  }

  @Test
  void collision01() {
    // equals will fail for k1, k2 but both will have same hash (42)..
    // so we'll have a collision
    var k1 = new BadHash("foo");
    var k2 = new BadHash("bar");

    var m = VHashMap.<BadHash, Integer>empty().insert(k1, 1).insert(k2, 2);

    Assertions.assertEquals(Maybe.of(1), m.lookup(k1));
    Assertions.assertEquals(Maybe.of(2), m.lookup(k2));
    Assertions.assertEquals(2, m.size());
  }

  @Test
  void collision02() {
    var m = VHashMap.<Key, Integer>empty();

    m = m.insert(new Key(7, 0), 1);
    m = m.insert(new Key(7, 0), 1);
    m = m.insert(new Key(7, 0), 2);
    m = m.insert(new Key(7, 1), 3);
    m = m.insert(new Key(7, 2), 4);
    m = m.insert(new Key(7, 3), 5);

    Assertions.assertEquals(Maybe.of(2), m.lookup(new Key(7, 0)));
    Assertions.assertEquals(Maybe.of(3), m.lookup(new Key(7, 1)));
    Assertions.assertEquals(Maybe.of(4), m.lookup(new Key(7, 2)));
    Assertions.assertEquals(Maybe.of(5), m.lookup(new Key(7, 3)));
    Assertions.assertEquals(4, m.size()); // 4 distinct keys
  }

  @Test
  void collision03() {
    var m = VHashMap.<Key, Integer>empty();

    // Slot 31 sets the sign bit of the bitmap.
    m = m.insert(new Key(31, 0), 100);
    m = m.insert(new Key(31, 1), 101);
    m = m.insert(new Key(31, 2), 102);
    m = m.insert(new Key(31, 3), 103);
    m = m.insert(new Key(31, 17), 200);

    Assertions.assertEquals(Maybe.of(103), m.lookup(new Key(31, 3)));
    Assertions.assertEquals(Maybe.of(200), m.lookup(new Key(31, 17)));
    Assertions.assertEquals(5, m.size());
  }

  @Test
  void collision04() {
    var m =
        VHashMap.<BadHash, Integer>empty().insert(new BadHash("x"), 1).insert(new BadHash("y"), 2);

    var m2 = m.map(i -> i * 10);

    Assertions.assertEquals(Maybe.of(20), m2.lookup(new BadHash("y")));
    Assertions.assertEquals(2, m2.size());
    Assertions.assertEquals(Maybe.of(2), m.lookup(new BadHash("y")));
  }

  @Test
  void contains01() {
    var m = VHashMap.<String, Integer>empty().insert("p", 7);
    Assertions.assertTrue(m.contains("p"));
    Assertions.assertFalse(m.contains("q"));
    Assertions.assertEquals(Maybe.none(), m.lookup("q"));
  }

  @Test
  void lookupUnsafe01() {
    var m = VHashMap.<String, Integer>empty().insert("p", 7);
    Assertions.assertEquals(7, m.lookupUnsafe("p"));
  }

  @Test
  void lookupUnsafe02() {
    var m = VHashMap.<String, Integer>empty();
    Assertions.assertThrows(IllegalArgumentException.class, () -> m.lookupUnsafe("missing"));
  }

  @Test
  void lookupOrElse01() {
    var m = VHashMap.<String, Integer>empty().insert("p", 7);
    Assertions.assertEquals(7, m.lookupOrElse("p", 99));
    Assertions.assertEquals(99, m.lookupOrElse("missing", 99));
  }

  @Test
  void lookupMapEntry01() {
    var m = VHashMap.<String, Integer>empty().insert("p", 7);
    Assertions.assertEquals(Maybe.of(Pair.of("p", 7)), m.lookupMapEntry("p"));
    Assertions.assertEquals(Maybe.none(), m.lookupMapEntry("missing"));
  }

  @Test
  void remove01() {
    var m = VHashMap.<String, Integer>empty().insert("a", 1).insert("b", 2).insert("c", 3);

    var removed = m.remove("b");

    Assertions.assertEquals(Maybe.none(), removed.lookup("b"));
    Assertions.assertEquals(Maybe.of(1), removed.lookup("a"));
    Assertions.assertEquals(Maybe.of(3), removed.lookup("c"));
    Assertions.assertEquals(2, removed.size());
    Assertions.assertEquals(3, m.size());
  }

  @Test
  void remove02() {
    var m = VHashMap.<String, Integer>empty().insert("a", 1);

    Assertions.assertSame(m, m.remove("missing"));
  }

  @Test
  void remove03() {
    var k1 = new BadHash("x");
    var k2 = new BadHash("y");
    var k3 = new BadHash("z");
    var m = VHashMap.<BadHash, Integer>empty().insert(k1, 1).insert(k2, 2).insert(k3, 3);

    var removed = m.remove(k2);

    Assertions.assertEquals(Maybe.of(1), removed.lookup(k1));
    Assertions.assertEquals(Maybe.none(), removed.lookup(k2));
    Assertions.assertEquals(Maybe.of(3), removed.lookup(k3));
    Assertions.assertEquals(2, removed.size());
  }

  @Test
  void foldl01() {
    var m = VHashMap.<String, Integer>empty().insert("a", 1).insert("b", 2).insert("c", 3);

    var folded =
        m.foldLeft(
            (acc, k, _) -> {
              acc.append(k);
              return acc;
            },
            new StringBuilder());

    Assertions.assertEquals(m.toList().map(Pair::first).mkString(""), folded.toString());
    Assertions.assertEquals(3, folded.length());
    Assertions.assertEquals(3, m.size());
  }

  @Test
  void foldl02() {
    final var N = 5_000;
    var m = VHashMap.<Integer, Integer>empty();
    for (int i = 0; i < N; i++) {
      m = m.insert(i, i + 1);
    }

    var sum = m.foldLeft((acc, _, v) -> acc + v, 0L);

    var expectedSum = ((long) (N + 1) * N) / 2;
    Assertions.assertEquals(expectedSum, sum);
    Assertions.assertEquals(N, m.size());
  }

  @Test
  void map01() {
    var m = VHashMap.<String, Integer>empty().insert("a", 1).insert("b", 2).insert("c", 3);

    var mapped = m.map(v -> "v" + v);
    Assertions.assertEquals(Maybe.of("v2"), mapped.lookup("b"));
    Assertions.assertEquals(Maybe.none(), mapped.lookup("d"));
    Assertions.assertEquals(3, mapped.size());

    // check original map not mutated
    Assertions.assertEquals(Maybe.of(2), m.lookup("b"));
  }

  @Test
  public void filter01() {
    var m = VHashMap.empty();
    var res = m.filterFor((_, _) -> true);

    Assertions.assertEquals(0, res.size());
  }

  @Test
  public void filter02() {
    var m =
        VHashMap.<Integer, Integer>empty() //
            .insert(1, 10)
            .insert(2, 20);

    var res = m.filterFor((_, v) -> v < 0);

    Assertions.assertEquals(0, res.size());
    Assertions.assertNotSame(m, res);
  }

  @Test
  public void filter03() {
    var m =
        VHashMap.empty() //
            .insert("a", "x")
            .insert("b", "y");

    var res = m.filterFor((_, _) -> true);
    Assertions.assertEquals(m, res);
  }

  @Test
  public void filter04() {
    var m =
        VHashMap.<String, Integer>empty().insert("odd1", 1).insert("even2", 2).insert("odd3", 3);

    BiPredicate<String, Integer> isOdd = (_, v) -> v % 2 == 1;

    var res = m.filterFor(isOdd);
    var expected =
        VHashMap.empty() //
            .insert("odd1", 1)
            .insert("odd3", 3);

    Assertions.assertEquals(expected, res);
    Assertions.assertEquals(2, res.size());
  }

  @Test
  public void filter05() {
    var original = VHashMap.<Integer, String>empty().insert(1, "one").insert(2, "two");

    var filtered = original.filterFor((k, _) -> k == 2);

    Assertions.assertEquals(2, original.size());
    Assertions.assertEquals(1, filtered.size());
  }

  @Test
  public void nullValuesCannotMakeContainsDisagreeWithLookup() {
    var m = VHashMap.singleton("key", "value");
    Assertions.assertThrows(NullPointerException.class, () -> m.insert("missing", null));
    Assertions.assertThrows(NullPointerException.class, () -> m.insert("key", null));
    Assertions.assertThrows(NullPointerException.class, () -> m.map(_ -> null));
    Assertions.assertEquals(Maybe.of("value"), m.lookup("key"));
    Assertions.assertFalse(m.contains("missing"));
  }

  @Test
  void keySet01() {
    var m = VHashMap.<String, Integer>empty().insert("a", 1).insert("b", 2).insert("c", 3);

    var keys = m.keySet();

    Assertions.assertEquals(3, keys.size());
    Assertions.assertTrue(keys.contains("a"));
    Assertions.assertTrue(keys.contains("b"));
    Assertions.assertTrue(keys.contains("c"));
  }

  @Test
  public void toList01() {
    var m = VHashMap.<String, Integer>empty().insert("x", 10).insert("y", 20).insert("z", 30);
    var sorted = m.toList().sortBy(Comparator.comparing(Pair::first));

    Assertions.assertEquals(VList.of(Pair.of("x", 10), Pair.of("y", 20), Pair.of("z", 30)), sorted);
  }

  @Test
  void toListCollision01() {
    // tolist with some collisions first
    var m =
        VHashMap.<BadHash, Integer>empty()
            .insert(new BadHash("alpha"), 11)
            .insert(new BadHash("beta"), 22)
            .insert(new BadHash("gamma"), 33);

    var asList =
        m.toList().map(Pair::first).map(BadHash::toString).sortBy(Comparator.naturalOrder());

    // deterministic multiset comparison
    // (so if several keys share the same bucket,
    // toList() still contains every key exactly once.)
    Assertions.assertEquals(VList.of("alpha", "beta", "gamma"), asList);
  }

  @Test
  public void iteratorEmpty01() {
    var m = VHashMap.<String, Integer>empty();
    Assertions.assertFalse(m.iterator().hasNext());
  }

  @Test
  public void iterator01() {
    var m = VHashMap.<String, Integer>empty().insert("a", 1).insert("b", 2);

    var iter = m.iterator();
    var collected = new ArrayList<String>();
    while (iter.hasNext()) {
      collected.add(iter.next().first());
    }
    Collections.sort(collected);
    Assertions.assertEquals(List.of("a", "b"), collected);
  }

  @Test
  void iterator02() {
    var m = VHashMap.<BadHash, Integer>empty();
    // force some collisions
    for (int i = 0; i < 10; i++) {
      m = m.insert(new BadHash("k" + i), i);
    }

    List<String> got = new ArrayList<>();
    m.iterator().forEachRemaining(p -> got.add(p.first().toString()));

    // order not guaranteed – compare as sets
    Assertions.assertEquals(10, got.size(), "iterator must yield the correct cardinality");
    Assertions.assertEquals(
        Set.of("k0", "k1", "k2", "k3", "k4", "k5", "k6", "k7", "k8", "k9"), new HashSet<>(got));
  }

  @Test
  void roundTripRandom01() {
    var rnd = new java.util.Random(0);
    var javaMap = new java.util.HashMap<Integer, Integer>();
    var v = VHashMap.<Integer, Integer>empty();

    for (int i = 0; i < 10_000; i++) {
      int k = rnd.nextInt(3_000);
      int v0 = rnd.nextInt();
      javaMap.put(k, v0);
      v = v.insert(k, v0);
    }
    // size and equality against a std HashMap
    Assertions.assertEquals(javaMap.size(), v.size());
    for (var e : javaMap.entrySet()) {
      Assertions.assertEquals(Maybe.of(e.getValue()), v.lookup(e.getKey()));
    }
  }

  @Test
  void stats01() {
    var a = new BadHash("a");
    var b = new BadHash("b");
    var c = new BadHash("c");

    var m =
        VHashMap.<BadHash, Integer>empty()
            .insert(a, 1)
            .insert(b, 2)
            .insert(c, 3);

    var st = m.stats();

    Assertions.assertEquals(3, m.size());
    Assertions.assertEquals(2, st.numCollisions());
    Assertions.assertTrue(st.maxDepth() >= 1);
  }

  @Test
  void equals01() {
    var a = VHashMap.of(Pair.of("x", 1), Pair.of("y", 2));
    var b = VHashMap.of(Pair.of("y", 2), Pair.of("x", 1));
    Assertions.assertEquals(a, b);
  }

  @Test
  void equals02() {
    var a = VHashMap.singleton("x", 1);
    var b = VHashMap.empty();
    Assertions.assertNotEquals(a, b);
  }

  @Test
  void equals03() {
    var a = VHashMap.singleton("k", 1);
    var b = VHashMap.singleton("k", 2);
    Assertions.assertNotEquals(a, b);
    Assertions.assertNotEquals(a, VHashMap.singleton("another", 1));
  }

  @Test
  void equals04() {
    var a = VHashMap.singleton(1, "one");
    var b = VHashMap.singleton(1, "one");
    Assertions.assertEquals(a, b);
    Assertions.assertEquals(b, a);
  }

  @Test
  void equals05() {
    var a = VHashMap.singleton(1, "one");
    var b = VHashMap.singleton(1, "one");
    var c = VHashMap.singleton(1, "one");
    Assertions.assertEquals(a, b);
    Assertions.assertEquals(b, c);
    Assertions.assertEquals(a, c);
  }

  @Test
  void equals06() {
    var m1 = VHashMap.<Number, String>empty().insert(1, "one");
    var m2 = VHashMap.<Object, String>empty().insert(1, "one");
    Assertions.assertEquals(m1, m2);
  }

  @Test
  void hashCode01() {
    var a = VHashMap.singleton(Pair.of("p", 5), Pair.of("q", 6));
    var b = VHashMap.singleton(Pair.of("q", 6), Pair.of("p", 5));
    Assertions.assertEquals(a.hashCode(), b.hashCode());
  }

  @Test
  void hashCode02() {
    var a = VHashMap.singleton("p", 5);
    var b = VHashMap.singleton("p", 6);
    Assertions.assertNotEquals(a.hashCode(), b.hashCode());
  }

  // Flix 0.80.0 TestMap cases adapted to hash order and right-biased union.
  @ParameterizedTest
  @ValueSource(ints = {0, 1, 2, 3, 4, 5})
  void sizeMembershipAndProjections(int n) {
    var keys = VList.range(1, n + 1);
    var values = keys.map(x -> 2 * x);
    var m = VHashMap.from(keys.zip(values));
    Assertions.assertEquals(n, m.size());
    Assertions.assertEquals(n == 0, m.isEmpty());
    Assertions.assertEquals(VHashSet.from(keys), m.keySet());
    Assertions.assertEquals(values, VList.sort(m.values()));
    Assertions.assertEquals(m.toList().map(Pair::second), m.values());
    Assertions.assertEquals(VList.from(m.iterator()), m.toList());
    for (int i = 1; i <= n; i++) {
      Assertions.assertTrue(m.contains(i));
      Assertions.assertEquals(Maybe.of(2 * i), m.lookup(i));
      Assertions.assertEquals(2 * i, m.lookupOrElse(i, -1));
      Assertions.assertEquals(Maybe.of(Pair.of(i, 2 * i)), m.lookupMapEntry(i));
    }
    for (var missing : List.of(0, n + 1)) {
      Assertions.assertFalse(m.contains(missing));
      Assertions.assertEquals(Maybe.none(), m.lookup(missing));
      Assertions.assertEquals(-1, m.lookupOrElse(missing, -1));
      Assertions.assertEquals(Maybe.none(), m.lookupMapEntry(missing));
    }
  }

  @Test
  void valuesIncludeDuplicatesAndTheMapIsASnapshot() {
    var source = new HashMap<>(Map.of(1, -11, 2, 4, 3, -5, 4, 7, 5, -5));
    var m = VHashMap.from(source);
    source.clear();
    Assertions.assertEquals(VList.of(-11, -5, -5, 4, 7), VList.sort(m.values()));
    Assertions.assertEquals(5, m.keySet().size());
  }

  static Stream<Arguments> insertions() {
    return Stream.of(
        arguments(Map.of(), 1, 3, Map.of(1, 3)),
        arguments(Map.of(1, 4), 1, 3, Map.of(1, 7)),
        arguments(Map.of(1, 4), 2, 3, Map.of(1, 4, 2, 3)),
        arguments(Map.of(1, 4, 5, -2), 1, 1, Map.of(1, 5, 5, -2)),
        arguments(Map.of(1, 4, 5, -2), 5, 1, Map.of(1, 4, 5, -1)),
        arguments(Map.of(1, 4, 5, -2), 4, -2, Map.of(1, 4, 5, -2, 4, -2)));
  }

  @ParameterizedTest
  @MethodSource("insertions")
  void insertWithAddition(
      Map<Integer, Integer> before, int key, int value, Map<Integer, Integer> after) {
    var m = VHashMap.from(before);
    Assertions.assertEquals(VHashMap.from(after), m.merge(key, value, Integer::sum));
    var replaced = new HashMap<>(before);
    replaced.put(key, value);
    Assertions.assertEquals(VHashMap.from(replaced), m.insert(key, value));
    Assertions.assertEquals(VHashMap.from(before), m);
  }

  @Test
  void mergeInsertsMissingKeysAndCombinesOldBeforeNew() {
    var first = VHashMap.<String, String>empty().merge("x", "old", (_, _) -> Assertions.fail());
    var second = first.merge("x", "new", String::concat);
    Assertions.assertEquals("oldnew", second.lookupUnsafe("x"));
    Assertions.assertEquals("old", first.lookupUnsafe("x"));
    Assertions.assertThrows(NullPointerException.class, () -> first.merge("x", null, String::concat));
    Assertions.assertThrows(NullPointerException.class, () -> first.merge("x", "v", (_, _) -> null));
    Assertions.assertThrows(NullPointerException.class, () -> first.update("x", _ -> null));
  }

  @Test
  void countFrequencies() {
    var counts = VList.of("a", "b", "a", "c", "a", "b")
        .foldLeft(VHashMap.<String, Integer>empty(), (m, x) -> m.merge(x, 1, Integer::sum));
    Assertions.assertEquals(VHashMap.from(Map.of("a", 3, "b", 2, "c", 1)), counts);
  }

  @ParameterizedTest
  @CsvSource({"3, 6", "4, 4", "-14, -14", "-13, -26", "-2, -2", "-1, -2"})
  void updateOnlyOddValues(int value, int expected) {
    var m = VHashMap.of(Pair.of(1, value), Pair.of(5, 99));
    var updated = m.update(1, x -> {
      if (x % 2 != 0) {
        return 2 * x;
      }
      return x;
    });
    Assertions.assertEquals(VHashMap.from(Map.of(1, expected, 5, 99)), updated);
    Assertions.assertSame(m, m.update(4, _ -> Assertions.fail()));
    Assertions.assertEquals(value, m.lookupUnsafe(1));
    Assertions.assertSame(VHashMap.empty(), VHashMap.empty().update(1, _ -> Assertions.fail()));
  }

  @ParameterizedTest
  @ValueSource(ints = {1, 2, 6, 8})
  void removeFromEachPrefix(int key) {
    var entries = VList.of(Pair.of(2, 4), Pair.of(6, 1), Pair.of(8, 89));
    for (int n = 0; n <= 3; n++) {
      var prefix = entries.take(n);
      var m = VHashMap.from(prefix);
      var expected = VHashMap.from(prefix.filter(p -> p.first() != key));
      Assertions.assertEquals(expected, m.remove(key));
      Assertions.assertEquals(n, m.size());
    }
  }

  static Stream<Arguments> filters() {
    return Stream.of(
        arguments(Map.of(), Map.of()),
        arguments(Map.of(1, 1), Map.of(1, 1)),
        arguments(Map.of(1, 3), Map.of()),
        arguments(Map.of(1, 1, 2, 2), Map.of(1, 1, 2, 2)),
        arguments(Map.of(1, 7, 2, 2), Map.of(2, 2)),
        arguments(Map.of(1, 1, 2, 3), Map.of(1, 1)),
        arguments(Map.of(1, -1, 2, -3), Map.of()));
  }

  @ParameterizedTest
  @MethodSource("filters")
  void filterWithKey(Map<Integer, Integer> input, Map<Integer, Integer> expected) {
    var m = VHashMap.from(input);
    Assertions.assertEquals(VHashMap.from(expected), m.filter(Integer::equals));
    Assertions.assertEquals(m.filterFor(Integer::equals), m.filter(Integer::equals));
  }

  @ParameterizedTest
  @CsvSource({"0, 0, 0", "1, 2, 3", "2, 6, 10", "3, 12, 21"})
  void foldsWithAndWithoutKeys(int n, int sum, int total) {
    var m = VHashMap.from(VList.of(Pair.of(1, 2), Pair.of(3, 4), Pair.of(5, 6)).take(n));
    Assertions.assertEquals(sum, m.foldLeft(0, (acc, _, v) -> acc + v));
    Assertions.assertEquals(total, m.foldLeft(0, (acc, k, v) -> acc + k + v));
    Assertions.assertEquals(total, m.foldLeft((acc, k, v) -> acc + k + v, 0));
    Assertions.assertEquals(m.toList(), m.foldLeft(VList.<Pair<Integer, Integer>>empty(),
        (acc, k, v) -> acc.prepend(Pair.of(k, v))).reverse());
  }

  @Test
  void mapValuesKeepsKeysAndCanChangeTheValueType() {
    var m = VHashMap.from(Map.of(2, -1, 5, 15, 11, -9, 8, 8));
    Assertions.assertEquals(VHashMap.from(Map.of(2, -3, 5, 45, 11, -27, 8, 24)), m.mapValues(x -> 3 * x));
    Assertions.assertEquals(m.map(Object::toString), m.mapValues(Object::toString));
    Assertions.assertEquals(m.keySet(), m.mapValues(_ -> 0).keySet());
    Assertions.assertTrue(VHashMap.empty().mapValues(_ -> Assertions.fail()).isEmpty());
  }

  @Test
  void unionPrefersTheRightValueOnOverlap() {
    var a = VHashMap.from(Map.of(2, 7, 11, 14, 9, 8, 15, 22));
    var b = VHashMap.from(Map.of(15, 21, 1, 2, 2, 8, 44, 33));
    Assertions.assertEquals(a, a.union(VHashMap.empty()));
    Assertions.assertEquals(a, VHashMap.<Integer, Integer>empty().union(a));
    Assertions.assertEquals(a, a.union(a));
    Assertions.assertEquals(VHashMap.from(Map.of(2, 8, 11, 14, 9, 8, 15, 21, 1, 2, 44, 33)), a.union(b));
    Assertions.assertEquals(VHashMap.from(Map.of(2, 7, 11, 14, 9, 8, 15, 22, 1, 2, 44, 33)), b.union(a));
  }
}
