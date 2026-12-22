package io.github.dt;

import static org.junit.jupiter.api.Assertions.*;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/// Order and accumulation cases from Flix 0.80.0 TestValidation.
class ValidationOrderTests {
  private static final Validation<Integer, String> one = Validation.success(1);
  private static final Validation<Integer, String> two = Validation.success(2);
  private static final Validation<Integer, String> three = Validation.success(3);
  private static final Validation<Integer, String> bad = Validation.fail("a");
  private static final Validation<Integer, String> worse = Validation.fail(VList.of("b", "c"));

  @Test
  void sequencePreservesSuccessfulValues() {
    assertEquals(Validation.successNil(), Validation.sequence(List.of()));
    assertEquals(Validation.success(VList.of(1)), Validation.sequence(List.of(one)));
    assertEquals(Validation.success(VList.of(1, 2)), Validation.sequence(List.of(one, two)));
    assertEquals(
        Validation.success(VList.of(1, 2, 3)), Validation.sequence(List.of(one, two, three)));
  }

  @Test
  void sequencePreservesOrderWithinAndBetweenFailures() {
    assertEquals(bad, Validation.sequence(List.of(bad)));
    assertEquals(bad, Validation.sequence(List.of(bad, one)));
    assertEquals(bad, Validation.sequence(List.of(one, bad)));
    assertEquals(
        Validation.fail(VList.of("a", "b", "c")), Validation.sequence(List.of(bad, worse)));
    assertEquals(
        Validation.fail(VList.of("a", "b", "c")),
        Validation.sequence(List.of(bad, two, worse)));
  }

  @Test
  void aFailureWithNoDetailsStillFailsAndAllowsLaterErrors() {
    Validation<Integer, String> noDetails = Validation.fail(VList.empty());
    assertEquals(noDetails, Validation.sequence(List.of(one, noDetails, two)));
    assertEquals(worse, Validation.sequence(List.of(noDetails, one, worse, two)));
  }

  @Test
  void traverseCollectsAllErrorsInOrderAndRequestsOnlyOneIterator() {
    var started = new AtomicBoolean();
    Iterable<Integer> input = () -> {
      assertFalse(started.getAndSet(true));
      return List.of(1, 2, 3).iterator();
    };
    var seen = new ArrayList<Integer>();
    var result = Validation.traverse(input, x -> {
      seen.add(x);
      return Validation.fail(VList.of(x, x));
    });
    assertEquals(List.of(1, 2, 3), seen);
    assertEquals(Validation.fail(VList.of(1, 1, 2, 2, 3, 3)), result);
    var mixed = Validation.traverse(seen, x -> {
      if (x == 2) {
        return Validation.success(x);
      }
      return Validation.fail(x);
    });
    assertEquals(Validation.fail(VList.of(1, 3)), mixed);
    assertEquals(Validation.successNil(), Validation.traverse(List.of(), _ -> fail()));
  }

  @Test
  void traverseAccumulatesALargeBatchOfErrorsInOrder() {
    var input = VList.range(0, 50_000);
    var result = Validation.traverse(input, x -> Validation.fail(x));
    assertEquals(Validation.fail(input), result);
  }

  @Test
  void traverseOptSkipsNoneAndPropagatesEitherOutcome() {
    assertSame(Validation.successNone(), Validation.traverseOpt(Maybe.none(), _ -> fail()));
    assertEquals(Validation.success(Maybe.of(2)), Validation.traverseOpt(Maybe.of(1), _ -> two));
    assertEquals(worse, Validation.traverseOpt(Maybe.of(1), _ -> worse));
    assertEquals(VList.empty(), one.errors());
    assertEquals(VList.of("b", "c"), worse.errors());
  }

  @Test
  void foldStopsAtFirstFailure() {
    var seen = new ArrayList<Integer>();
    var result = Validation.fold(List.of(1, 2, 3), 0, (acc, n) -> {
      seen.add(n);
      if (n == 2) {
        return bad;
      }
      return Validation.success(acc + n);
    });
    assertEquals(bad, result);
    assertEquals(List.of(1, 2), seen);
    assertEquals(Validation.success(123),
        Validation.fold(List.of(1, 2, 3), 0, (acc, n) -> Validation.success(10 * acc + n)));
    assertEquals(Validation.success(0), Validation.fold(List.of(), 0, (_, _) -> fail()));
  }

  @Test
  void mapAndFlatMapPassArgumentsInOrder() {
    var a = Validation.<String, String>success("a");
    var b = Validation.<String, String>success("b");
    var c = Validation.<String, String>success("c");
    var d = Validation.<String, String>success("d");
    var e = Validation.<String, String>success("e");
    var f = Validation.<String, String>success("f");
    assertEquals(Validation.success("ab"), Validation.mapN(a, b, String::concat));
    assertEquals(Validation.success("abc"), Validation.mapN(a, b, c, (x, y, z) -> x + y + z));
    assertEquals(
        Validation.success("abcd"), Validation.mapN(a, b, c, d, (w, x, y, z) -> w + x + y + z));
    assertEquals(Validation.success("abcde"),
        Validation.mapN(a, b, c, d, e, (v, w, x, y, z) -> v + w + x + y + z));
    assertEquals(Validation.success("abcdef"),
        Validation.mapN(a, b, c, d, e, f, (u, v, w, x, y, z) -> u + v + w + x + y + z));
    assertEquals(
        Validation.success("ab"), Validation.flatMapN(a, b, (x, y) -> Validation.success(x + y)));
    assertEquals(bad, Validation.flatMapN(a, b, c, (_, _, _) -> bad));
    assertEquals(bad, Validation.flatMapN(a, b, c, d, (_, _, _, _) -> bad));
    assertEquals(bad, Validation.flatMapN(a, b, c, d, e, (_, _, _, _, _) -> bad));
    assertEquals(Validation.success("abcdef"), Validation.flatMapN(a, b, c, d, e, f,
        (u, v, w, x, y, z) -> Validation.success(u + v + w + x + y + z)));
  }

  @Test
  void mapAndFlatMapAccumulateFailuresWithoutCallingTheFunction() {
    var both = Validation.fail(VList.of("a", "b", "c"));
    assertEquals(both, Validation.mapN(bad, worse, (_, _) -> fail()));
    assertEquals(both, Validation.mapN(one, bad, worse, (_, _, _) -> fail()));
    assertEquals(both, Validation.mapN(bad, two, worse, one, (_, _, _, _) -> fail()));
    assertEquals(both, Validation.mapN(one, bad, two, worse, three, (_, _, _, _, _) -> fail()));
    assertEquals(both, Validation.flatMapN(bad, worse, (_, _) -> fail()));
    assertEquals(both, Validation.flatMapN(one, bad, worse, (_, _, _) -> fail()));
    assertEquals(both, Validation.flatMapN(bad, two, worse, one, (_, _, _, _) -> fail()));
    assertEquals(both, Validation.flatMapN(one, bad, two, worse, three, (_, _, _, _, _) -> fail()));
  }

  @Test
  void allSixFailuresStayInArgumentOrder() {
    var a = Validation.fail("e1");
    var b = Validation.fail("e2");
    var c = Validation.fail("e3");
    var d = Validation.fail("e4");
    var e = Validation.fail("e5");
    var f = Validation.fail("e6");
    var expected = Validation.fail(VList.of("e1", "e2", "e3", "e4", "e5", "e6"));
    assertEquals(expected, Validation.mapN(a, b, c, d, e, f, (_, _, _, _, _, _) -> fail()));
    assertEquals(expected, Validation.flatMapN(a, b, c, d, e, f, (_, _, _, _, _, _) -> fail()));
  }

  @ParameterizedTest
  @ValueSource(ints = {0, 1, 2, 3, 4, 5})
  void anyOfSixInputsCanFail(int index) {
    var xs = new ArrayList<>(List.of(one, two, three, one, two, three));
    xs.set(index, worse);
    assertEquals(worse, Validation.mapN(xs.get(0), xs.get(1), xs.get(2), xs.get(3), xs.get(4),
        xs.get(5), (_, _, _, _, _, _) -> fail()));
    assertEquals(worse, Validation.flatMapN(xs.get(0), xs.get(1), xs.get(2), xs.get(3), xs.get(4),
        xs.get(5), (_, _, _, _, _, _) -> fail()));
  }
}
