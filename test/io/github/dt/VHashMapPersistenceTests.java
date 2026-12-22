package io.github.dt;

import static org.junit.jupiter.api.Assertions.*;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.NoSuchElementException;
import java.util.Random;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class VHashMapPersistenceTests {
  private record Key(int id, int hash) {
    @Override
    public int hashCode() {
      return hash;
    }
  }

  @Test
  void bulkConstructionPublishesIndependentSnapshots() {
    var builder = new VHashMap.Builder<Integer, String>();
    assertSame(VHashMap.empty(), builder.build());
    for (int i = 0; i < 32; i++) {
      builder.put(i, "original");
    }
    var full = builder.build();
    builder.put(31, "changed");
    builder.put(63, "new");
    var changed = builder.build();
    assertEquals(32, full.size());
    assertEquals("original", full.lookupUnsafe(31));
    assertFalse(full.contains(63));
    assertEquals(full.insert(31, "changed").insert(63, "new"), changed);
    assertSame(full, VHashMap.from(full));
    var keys = full.keySet();
    assertSame(keys, VHashSet.from(keys));
    assertEquals(keys, VHashSet.from(VList.range(0, 32)));
  }

  @Test
  void bulkConstructionOverwritesDuplicatesInACollisionBucket() {
    var a = new Key(1, -1);
    var b = new Key(2, -1);
    var c = new Key(3, 31);
    var entries = VList.of(Pair.of(a, 0), Pair.of(b, 2), Pair.of(c, 3), Pair.of(a, 1));
    var expected = Map.of(a, 1, b, 2, c, 3);
    assertEquals(expected, asMap(VHashMap.from(entries)));
    assertEquals(expected, asMap(VHashMap.from(expected)));
    assertEquals(VHashSet.of(a, b, c), VHashSet.from(entries.map(Pair::first)));
    var withNull = new HashMap<>(expected);
    withNull.put(a, null);
    assertThrows(NullPointerException.class, () -> VHashMap.from(withNull));
    withNull.clear();
    withNull.put(null, 1);
    assertThrows(NullPointerException.class, () -> VHashMap.from(withNull));
  }

  @Test
  void separateTheLastTwoHashBitsThenCollapseThePath() {
    var a = new Key(1, 31);
    var b = new Key(2, 31);
    var c = new Key(3, 31 | (1 << 30));
    var d = new Key(4, 31 | Integer.MIN_VALUE);
    var e = new Key(5, 31 | (3 << 30));
    var pair = VHashMap.singleton(a, 1).insert(b, 2);
    var full = pair.insert(c, 3).insert(d, 4).insert(e, 5);
    assertEquals(5, full.size());
    assertEquals(1, full.stats().numCollisions());
    assertEquals(8, full.stats().maxDepth());
    assertEquals(VList.of(1, 2, 3, 4, 5), VList.sort(full.values()));
    assertEquals(VHashSet.of(a, b, c, d, e), full.keySet());
    assertEquals(full, VHashMap.from(full.toList()));
    var reversed = VHashMap.singleton(e, 5).insert(d, 4).insert(c, 3).insert(b, 2).insert(a, 1);
    assertEquals(full, reversed);
    assertEquals(full.hashCode(), reversed.hashCode());

    var reduced = full.remove(d).remove(c).remove(e);
    assertEquals(pair, reduced);
    assertEquals(pair.stats(), reduced.stats());
    assertEquals(full, reduced.insert(e, 5).insert(d, 4).insert(c, 3));
    assertEquals(VHashMap.singleton(a, 1).stats(), reduced.remove(b).stats());
    assertSame(VHashMap.empty(), reduced.remove(a).remove(b));
    assertEquals(4, full.lookupUnsafe(d));
    assertSame(full, full.remove(new Key(6, 31)));
    assertSame(full, full.update(new Key(7, 31), _ -> fail()));
  }

  @Test
  void collisionEditsPreserveStoredKeysAndOldViews() {
    var a = new Key(1, -1);
    var b = new Key(2, -1);
    var c = new Key(3, -1);
    var d = new Key(4, -1);
    var original = VHashMap.singleton(a, 1).insert(b, 2).insert(c, 3);
    var iterator = original.iterator();
    var changed = original.merge(b, 10, Integer::sum).update(c, x -> x * 3).remove(a).insert(d, 4);
    assertEquals(Map.of(b, 12, c, 9, d, 4), asMap(changed));
    assertSame(b, original.lookupMapEntry(new Key(2, -1)).get().first());
    assertSame(original, original.insert(b, 2));
    assertSame(original, original.update(b, x -> x));
    assertEquals(Maybe.none(), original.lookupMapEntry(d));
    assertEquals(Maybe.none(), original.lookup(new Key(4, 31)));
    assertSame(original, original.remove(new Key(4, 31)));
    assertSame(original, original.update(new Key(4, 31), _ -> fail()));
    assertEquals(original.toList(), VList.from(iterator));
    assertFalse(iterator.hasNext());
    assertThrows(NoSuchElementException.class, iterator::next);
    assertThrows(UnsupportedOperationException.class, iterator::remove);
    assertEquals(Map.of(a, 1, b, 2, c, 3), asMap(original));
  }

  @Test
  void filterAndMapOverCollisionBuckets() {
    var a = new Key(1, 0);
    var b = new Key(2, 0);
    var c = new Key(3, 0);
    var d = new Key(4, 32);
    var m = VHashMap.singleton(a, 1).insert(b, 2).insert(c, 3).insert(d, 4);
    assertSame(m, m.filter((_, _) -> true));
    assertSame(VHashMap.empty(), m.filter((_, _) -> false));
    assertEquals(Map.of(d, 4), asMap(m.filter((_, v) -> v > 3)));
    assertEquals(Map.of(b, 2, d, 4), asMap(m.filter((_, v) -> v % 2 == 0)));
    assertEquals(Map.of(a, 1, c, 3), asMap(m.filter((_, v) -> v % 2 != 0)));
    assertEquals(Map.of(a, "1", b, "2", c, "3", d, "4"), asMap(m.mapValues(Object::toString)));
    assertEquals(10, m.foldLeft(0, (sum, _, v) -> sum + v));
    assertEquals(4, m.size());
    assertThrows(NullPointerException.class, () -> m.mapValues(x -> {
      if (x == 2) {
        return null;
      }
      return x;
    }));
    assertThrows(NullPointerException.class, () -> m.merge(b, 2, (_, _) -> null));
    assertThrows(NullPointerException.class, () -> m.update(a, _ -> null));
    assertThrows(NullPointerException.class, () -> m.insert(c, null));
    assertEquals(2, m.lookupUnsafe(b));
  }

  @Test
  void largeCollisionBucketUsesBoundedStack() {
    int n = 5_000;
    var m = VHashMap.<Key, Integer>empty();
    for (int i = 0; i < n; i++) {
      m = m.insert(new Key(i, 42), i);
    }
    var last = new Key(n - 1, 42);
    assertEquals(n, m.size());
    assertTrue(m.contains(last));
    assertEquals(n - 1, m.lookupUnsafe(last));
    assertEquals(n - 1, m.lookupMapEntry(last).get().second());
    assertFalse(m.contains(new Key(n, 42)));
    assertEquals(n, m.merge(last, 1, Integer::sum).lookupUnsafe(last));
    assertEquals(n - 1, m.remove(last).size());
    assertEquals(n, m.toList().size());
  }

  @Test
  void removingOneKeyDoesNotHashOtherKeys() {
    class CountedKey {
      int calls;

      @Override
      public int hashCode() {
        calls++;
        return 7;
      }
    }
    var a = new CountedKey();
    var b = new CountedKey();
    var c = new CountedKey();
    var m = VHashMap.singleton(a, 1).insert(b, 2).insert(c, 3);
    int before = a.calls + b.calls + c.calls;
    assertEquals(2, m.remove(b).size());
    assertEquals(before + 1, a.calls + b.calls + c.calls);
  }

  private static <K, V> Map<K, V> asMap(VHashMap<K, V> xs) {
    var copy = new HashMap<K, V>();
    for (var pair : xs) {
      assertNull(copy.put(pair.first(), pair.second()), "duplicate key in iterator");
    }
    assertEquals(xs.size(), copy.size());
    return copy;
  }

  @ParameterizedTest
  @ValueSource(ints = {0, 1, 7, 31})
  void randomEditsMatchJavaCollectionsAndPreserveSnapshots(int seed) {
    var random = new Random(seed);
    var keys = new ArrayList<Key>();
    for (int i = 0; i < 256; i++) {
      int hash = switch (i % 4) {
        case 0 -> -1;
        case 1 -> (i << 24) | 31;
        case 2 -> i << 5;
        default -> random.nextInt();
      };
      keys.add(new Key(i, hash));
    }
    var expected = new HashMap<Key, Integer>();
    var actual = VHashMap.<Key, Integer>empty();
    var snapshots = new ArrayList<Pair<VHashMap<Key, Integer>, Map<Key, Integer>>>();
    for (int i = 0; i < 5_000; i++) {
      var key = keys.get(random.nextInt(keys.size()));
      int v = random.nextInt();
      switch (random.nextInt(5)) {
        case 0 -> {
          expected.remove(key);
          actual = actual.remove(key);
        }
        case 1 -> {
          expected.merge(key, v, Integer::sum);
          actual = actual.merge(key, v, Integer::sum);
        }
        case 2 -> {
          expected.computeIfPresent(key, (_, x) -> x - v);
          actual = actual.update(key, x -> x - v);
        }
        default -> {
          expected.put(key, v);
          actual = actual.insert(key, v);
        }
      }
      assertEquals(expected.size(), actual.size());
      assertEquals(Maybe.of(expected.get(key)), actual.lookup(key));
      if (i % 250 == 0) {
        assertEquals(expected, asMap(actual));
        assertEquals(expected, asMap(VHashMap.from(expected)));
        assertEquals(actual.toList(), VList.from(actual.iterator()));
        assertEquals(actual.toList().map(Pair::second), actual.values());
        assertEquals(expected.keySet(), new HashSet<>(actual.keySet().toList().asMutableList()));
        assertEquals(expected.hashCode(), actual.hashCode());
        var odds = new HashMap<>(expected);
        odds.values().removeIf(x -> x % 2 == 0);
        assertEquals(odds, asMap(actual.filter((_, x) -> x % 2 != 0)));
        snapshots.add(Pair.of(actual, Map.copyOf(expected)));
      }
    }
    assertEquals(expected, asMap(actual));
    for (var snapshot : snapshots) {
      assertEquals(snapshot.second(), asMap(snapshot.first()));
    }
  }
}
