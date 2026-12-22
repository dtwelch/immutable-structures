package io.github.dt;

import static io.github.dt.VHashSet.of;
import static org.junit.jupiter.params.provider.Arguments.arguments;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;
import java.util.function.Predicate;
import java.util.stream.Stream;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;

public final class VHashSetTests {

  @Test
  void size01() {
    Assertions.assertEquals(0, VHashSet.<Integer>empty().size());
  }

  @Test
  void insert01() {
    var s = VHashSet.of(42);
    Assertions.assertEquals(1, s.size());
  }

  @Test
  void insert02() {
    var s = VHashSet.<Integer>empty().insert(1).insert(1);
    Assertions.assertEquals(1, s.size());
  }

  @Test
  void remove01() {
    var s = VHashSet.of(1, 2, 3);

    var removed = s.remove(2);

    Assertions.assertFalse(removed.contains(2));
    Assertions.assertTrue(removed.contains(1));
    Assertions.assertTrue(removed.contains(3));
    Assertions.assertEquals(2, removed.size());
    Assertions.assertEquals(3, s.size());
  }

  @Test
  void remove02() {
    var s = VHashSet.of(1, 2, 3);

    Assertions.assertSame(s, s.remove(99));
  }

  @Test
  void immutability01() {
    var a = VHashSet.of(1);
    var b = a.insert(2); // should not mutate a
    Assertions.assertEquals(1, a.size());
    Assertions.assertEquals(2, b.size());
  }

  @Test
  void exists01() {
    var s = VHashSet.of("a", "b", "c");
    Assertions.assertTrue(s.exists("b"::equals));
  }

  @Test
  void exists02() {
    var s = VHashSet.of("a", "b", "c");
    Assertions.assertFalse(s.exists("z"::equals));
  }

  @Test
  void forall01() {
    // vacuously true
    Assertions.assertTrue(VHashSet.<Integer>empty().forall(x -> x > 0));
  }

  @Test
  void forall02() {
    var s = VHashSet.of(2, 4, 6, 8);
    Assertions.assertTrue(s.forall(x -> x % 2 == 0));
  }

  @Test
  void forall03() {
    var s = VHashSet.of(2, 3, 4);
    Assertions.assertFalse(s.forall(x -> x % 2 == 0));
  }

  @Test
  void forallExistsLaw() {
    var s = VHashSet.of(1, 2, 3);
    Predicate<Integer> p = x -> x > 1;
    Assertions.assertEquals(!s.exists(p.negate()), s.forall(p));
  }

  @Test
  void union01() {
    var left = VHashSet.of(1, 2);
    var right = VHashSet.of(2, 3);
    var both = left.union(right);
    Assertions.assertEquals(3, both.size());
  }

  @Test
  void union02() {
    var left = VHashSet.of(1, 2);
    var right = VHashSet.of(3, 4);
    var both = left.union(right);
    Assertions.assertEquals(2, left.size()); // left unchanged
    Assertions.assertEquals(2, right.size()); // right unchanged
    Assertions.assertEquals(4, both.size());
  }

  @Test
  void union03() {
    // commutativity
    var left = VHashSet.of(1, 2, 3);
    var right = VHashSet.of(3, 4, 5);
    Assertions.assertEquals(left.union(right), right.union(left));
  }

  @Test
  void union04() {
    // associtivity
    var a = VHashSet.of(1, 2);
    var b = VHashSet.of(2, 3);
    var c = VHashSet.of(3, 4);
    Assertions.assertEquals(a.union(b).union(c), a.union(b.union(c)));
  }

  @Test
  void union05() {
    // union w/ empty is identity
    var s = VHashSet.of("a", "b");
    Assertions.assertEquals(s, s.union(VHashSet.empty()));
  }

  @Test
  void difference01() {
    var left = VHashSet.of(1, 2, 3);
    var right = VHashSet.of(2);
    var diff = left.difference(right);

    Assertions.assertEquals(3, left.size());
    Assertions.assertEquals(1, right.size());
    Assertions.assertEquals(2, diff.size());
    Assertions.assertEquals(VHashSet.of(1, 3), diff);
  }

  @Test
  void difference02() {
    var s = VHashSet.of("a", "b");
    Assertions.assertEquals(s, s.difference(VHashSet.empty()));
  }

  @Test
  void difference03() {
    var left = VHashSet.of(1, 2);
    var right = VHashSet.of(1, 2, 3);
    Assertions.assertEquals(0, left.difference(right).size());
  }

  @Test
  void difference04() {
    var left = VHashSet.of(1, 2);
    var right = VHashSet.of(3, 4);
    Assertions.assertEquals(left, left.difference(right));
  }

  @Test
  void difference05() {
    // s \ s = empty_set
    var s = VHashSet.of(1, 2, 3);
    Assertions.assertEquals(VHashSet.empty(), s.difference(s));
  }

  @Test
  void contains01() {
    Assertions.assertTrue(VHashSet.of("x").contains("x"));
  }

  @Test
  void contains02() {
    Assertions.assertFalse(VHashSet.of("x").contains("y"));
  }

  @Test
  void find01() {
    var s = VHashSet.of(10, 20);
    Assertions.assertEquals(Maybe.of(10), s.find(x -> x == 10));
  }

  @Test
  void find02() {
    Assertions.assertTrue(VHashSet.of(1, 2, 3).find(x -> x > 100).isEmpty());
  }

  @Test
  void subsetOf01() {
    Assertions.assertTrue(VHashSet.<Integer>empty().subsetOf(VHashSet.of(1)));
  }

  @Test
  void subsetOf02() {
    var s = VHashSet.of(1, 2, 3);
    Assertions.assertTrue(s.subsetOf(s));
  }

  @Test
  void subsetOf03() {
    Assertions.assertFalse(VHashSet.of(1, 2, 3).subsetOf(VHashSet.of(1, 2)));
    Assertions.assertTrue(VHashSet.of(1, 2).subsetOf(VHashSet.of(1, 2, 3)));
    Assertions.assertTrue(VHashSet.of(1).subsetOf(VHashSet.of(1)));
  }

  @Test
  void flatMap01() {
    var src = VHashSet.of(1, 2);
    var out = src.flatMap(x -> VHashSet.of(x, x + 10));
    Assertions.assertEquals(VHashSet.of(1, 2, 11, 12), out);
  }

  @Test
  void toList01() { // "round trip" test
    var s = VHashSet.of("a", "b", "c");
    var round = VHashSet.from(s.toList());
    Assertions.assertEquals(s, round);
  }

  @Test
  void iterator01() {
    var s = VHashSet.of("x", "y", "z");
    var seen = new ArrayList<>();
    for (var x : s) {
      seen.add(x);
    }
    Assertions.assertEquals(Set.of("x", "y", "z"), new HashSet<>(seen));
  }

  @Test
  void iterator02() {
    var it = VHashSet.of(1, 2).iterator();
    it.next();
    Assertions.assertThrows(UnsupportedOperationException.class, it::remove);
  }

  @Test
  void iterator03() {
    var it = VHashSet.<Integer>empty().iterator();
    Assertions.assertFalse(it.hasNext());
    Assertions.assertThrows(java.util.NoSuchElementException.class, it::next);
  }

  @Test
  void algebra01() { // (s U t) \ t = s \ t
    var s = VHashSet.of(1, 2);
    var t = VHashSet.of(2, 3);
    Assertions.assertEquals(s.union(t).difference(t), s.difference(t));
  }

  @Test
  void iteratorSnapshotImmutability() {
    var original = VHashSet.of(1, 2, 3);
    var it = original.iterator();
    var mutated = original.insert(4);

    // iterate after seeming mutation
    var seen = new ArrayList<Integer>();
    it.forEachRemaining(seen::add);

    Assertions.assertEquals(List.of(1, 2, 3).size(), seen.size());
    Assertions.assertEquals(4, mutated.size());
  }

  @Test
  void ofVarArgs01() {
    var s = VHashSet.of(1, 2, 3, 4);
    Assertions.assertEquals(4, s.size());
  }

  @Test
  void fromIterable01() {
    var s = VHashSet.from(List.of(1, 2, 3, 3)); // duplicate 3
    Assertions.assertEquals(3, s.size());
  }

  @Test
  void bulkInsert01() {
    var s = VHashSet.<Integer>empty();
    for (int i = 0; i < 1_000; i++) {
      s = s.insert(i);
    }
    Assertions.assertEquals(1_000, s.size());
  }

  @Test
  void equals01() {
    var a = VHashSet.of(1, 2, 3);
    var b = VHashSet.from(List.of(3, 2, 1));
    Assertions.assertEquals(a, b);
  }

  @Test
  void equals02() {
    var a = VHashSet.of(1, 2);
    var b = VHashSet.of(1, 2, 3);
    Assertions.assertNotEquals(a, b);
  }

  @Test
  void hashCode01() {
    var a = VHashSet.of(1, 2, 3);
    var b = VHashSet.of(3, 1, 2);
    Assertions.assertEquals(a.hashCode(), b.hashCode());
  }

  @Test
  void hashCode02() {
    var a = VHashSet.of("x", "y");
    var b = VHashSet.of("y", "x");
    Assertions.assertEquals(a.hashCode(), b.hashCode());
  }

  // Cases shared with Flix 0.80.0 TestSet. Hash traversal need not be sorted.
  private static final VHashSet<Integer> empty = VHashSet.empty();

  static Stream<Arguments> parityExamples() {
    return Stream.of(
        arguments(empty, empty, of()),
        arguments(of(1), empty, of(false)),
        arguments(of(2), of(2), of(true)),
        arguments(of(1, -1), empty, of(false)),
        arguments(of(1, -12), of(-12), of(true, false)),
        arguments(of(16, -1), of(16), of(true, false)),
        arguments(of(12, -12), of(12, -12), of(true)),
        arguments(of(12, -12, 1, 14), of(12, -12, 14), of(true, false)),
        arguments(of(12, -12, 1, 14, 7, 88, -91), of(12, -12, 14, 88), of(true, false)),
        arguments(of(12, -12, 122, 14), of(12, -12, 122, 14), of(true)),
        arguments(of(123, -123, 1223, 141), empty, of(false)),
        arguments(of(-33, -1, 12, 1, 34, 88, 7, 77, 31, 7, -92, 841),
            of(12, 34, 88, -92), of(true, false)));
  }

  @ParameterizedTest
  @MethodSource("parityExamples")
  void mapAndFilter(VHashSet<Integer> xs, VHashSet<Integer> evens, VHashSet<Boolean> parities) {
    Assertions.assertEquals(parities, xs.map(x -> x % 2 == 0));
    Assertions.assertEquals(evens, xs.filter(x -> x % 2 == 0));
    var flatMapped = xs.flatMap(x -> {
      if (x % 2 == 0) {
        return of(x);
      }
      return empty;
    });
    Assertions.assertEquals(evens, flatMapped);
    Assertions.assertEquals(xs.toList().find(x -> x % 2 == 0), xs.find(x -> x % 2 == 0));
    Assertions.assertEquals(!evens.isEmpty(), xs.exists(x -> x % 2 == 0));
    Assertions.assertEquals(xs.equals(evens), xs.forall(x -> x % 2 == 0));
    Assertions.assertEquals(xs, evens.union(xs.difference(evens)));
    Assertions.assertTrue(evens.subsetOf(xs));
    Assertions.assertEquals(xs.isEmpty(), xs.size() == 0);
  }

  @Test
  void mapCollapsesEqualResults() {
    Assertions.assertEquals(of(2, 5, 7, 4), of(11, 5, 16, 4).map(x -> x % 9));
    Assertions.assertEquals(of(5, 1, 0, -8), of(0, 5, 1, -9, -8).map(x -> x % 9));
    Assertions.assertEquals(of(0, 5, 7, 1, 2), of(0, 5, 1, 10, 7, 19, 28, 2).map(x -> x % 9));
    Assertions.assertThrows(NullPointerException.class, () -> of(1).map(_ -> null));
  }

  @Test
  void flatMapUnionsAllResults() {
    Assertions.assertEquals(of(1, 8, 16, 2, 4), of(1, 4, 8, 2).flatMap(x -> of(x, 2 * x)));
    Assertions.assertEquals(of(1, 8, 24, 3, 2, 6, 9, 27, -5, -15, -1, -3),
        of(1, 8, 3, 2, 9, -5, -1).flatMap(x -> of(x, 3 * x)));
    Assertions.assertEquals(of(1, 8, 12, 3, 9, 2, 4, 6), of(1, 4, 3, 2).flatMap(x -> of(x, 2 * x, 3 * x)));
  }

  @Test
  void iterationAndCallbacksVisitEachKeyOnce() {
    var xs = VHashSet.from(VList.range(0, 2_000));
    var seen = new ArrayList<Integer>();
    Assertions.assertEquals(xs, xs.map(x -> {
      seen.add(x);
      return x;
    }));
    Assertions.assertEquals(VList.from(xs.iterator()), VList.from(seen));
    Assertions.assertEquals(xs.toList(), VList.from(seen));
    Assertions.assertEquals(xs.toList().foldLeft(100, (acc, x) -> (acc - x) * (x % 2 + 1)),
        xs.foldLeft(100, (acc, x) -> (acc - x) * (x % 2 + 1)));
    Assertions.assertEquals(100, empty.foldLeft(100, (_, _) -> Assertions.fail()));
  }

  @Test
  void setOfRecordsSupportsRotation() {
    record Cell(int x, int y) {}
    var marks = of(new Cell(1, 2), new Cell(7, 0));
    Assertions.assertEquals(of(new Cell(5, 1), new Cell(7, 7)), marks.map(c -> new Cell(7 - c.y(), c.x())));
    Assertions.assertEquals(of(new Cell(1, 2), new Cell(7, 0)), marks);
  }

  @ParameterizedTest
  @ValueSource(ints = {0, 1, 2, 3, 4, 5, 6, 16, 200})
  void membershipAndRemoval(int n) {
    var xs = VHashSet.from(VList.range(0, n));
    Assertions.assertEquals(n == 0, xs.isEmpty());
    Assertions.assertEquals(n, xs.size());
    Assertions.assertSame(xs, xs.remove(-1));
    Assertions.assertSame(xs, xs.filter(_ -> true));
    Assertions.assertTrue(xs.filter(_ -> false).isEmpty());
    Assertions.assertTrue(xs.difference(xs).isEmpty());
    Assertions.assertEquals(xs, xs.union(empty));
    Assertions.assertEquals(xs, empty.union(xs));
    Assertions.assertEquals(xs.remove(1), xs.difference(of(1)));
    Assertions.assertEquals(n > 1, xs.contains(1));
    Assertions.assertEquals(n > 1, of(0, 1).subsetOf(xs));
    Assertions.assertFalse(of(n).subsetOf(xs));
    Assertions.assertEquals(xs, VHashSet.from(xs.toList()));
  }

  @Test
  void subsetRequiresEveryMemberRegardlessOfInsertionOrder() {
    Assertions.assertTrue(of(2, 1).subsetOf(of(1, 2)));
    Assertions.assertFalse(of(3, 1).subsetOf(of(1, 2)));
    var ten = VHashSet.from(VList.range(1, 11));
    Assertions.assertTrue(of(10).subsetOf(ten));
    Assertions.assertTrue(of(9, 1).subsetOf(ten));
    Assertions.assertTrue(of(6, 5, 8).subsetOf(ten));
    Assertions.assertFalse(of(10, 2, 3, 6, -1, 4).subsetOf(ten));
  }

  @Test
  void randomUnionsAndDifferencesAgreeWithHashSet() {
    var random = new Random(42);
    for (int i = 0; i < 100; i++) {
      var left = new HashSet<>(random.ints(200, -300, 300).boxed().toList());
      var right = new HashSet<>(random.ints(i, -300, 300).boxed().toList());
      var a = VHashSet.from(left);
      var b = VHashSet.from(right);
      var union = new HashSet<>(left);
      union.addAll(right);
      var difference = new HashSet<>(left);
      difference.removeAll(right);
      Assertions.assertEquals(VHashSet.from(union), a.union(b));
      Assertions.assertEquals(VHashSet.from(difference), a.difference(b));
      Assertions.assertEquals(left.containsAll(right), b.subsetOf(a));
      Assertions.assertEquals(left, new HashSet<>(a.toList().asMutableList()));
    }
  }
}
