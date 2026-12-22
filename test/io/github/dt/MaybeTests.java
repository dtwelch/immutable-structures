package io.github.dt;

import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.Stream;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

public final class MaybeTests {
  static Stream<Arguments> flatMapExamples() {
    return Stream.of(
        Arguments.of(0, Maybe.of(0)),
        Arguments.of(1, Maybe.none()),
        Arguments.of(2, Maybe.of(4)),
        Arguments.of(22, Maybe.of(44)));
  }

  // Flix TestOption covers each predicate on None, a match and a non-match.
  @ParameterizedTest
  @MethodSource("flatMapExamples")
  void presenceAndPredicates(int i, Maybe<Integer> expected) {
    var some = Maybe.of(i);
    Assertions.assertTrue(some.nonEmpty());
    Assertions.assertTrue(some.isDefined());
    Assertions.assertFalse(some.isEmpty());
    Assertions.assertEquals(i == 2, some.exists(x -> x == 2));
    Assertions.assertEquals(i == 2, some.forall(x -> x == 2));
    Assertions.assertEquals(Maybe.of(2 * i), some.map(x -> 2 * x));
    var result = some.flatMap(x -> {
      if (x == 1) {
        return Maybe.none();
      }
      return Maybe.of(2 * x);
    });
    Assertions.assertEquals(expected, result);
  }

  @Test
  void absenceSkipsCallbacks() {
    var none = Maybe.<Integer>none();
    Assertions.assertFalse(none.nonEmpty());
    Assertions.assertFalse(none.isDefined());
    Assertions.assertTrue(none.isEmpty());
    Assertions.assertFalse(none.exists(_ -> Assertions.fail()));
    Assertions.assertTrue(none.forall(_ -> Assertions.fail()));
    Assertions.assertEquals(none, none.map(_ -> Assertions.fail()));
    Assertions.assertEquals(none, none.flatMap(_ -> Assertions.fail()));
  }

  @Test
  void ifPresentAcceptsAVoidMethod() {
    var value = new AtomicInteger(21);
    Maybe.<Integer>none().ifPresent(value::set);
    Assertions.assertEquals(21, value.get());
    Maybe.of(42).ifPresent(value::set);
    Assertions.assertEquals(42, value.get());
  }

  @Test
  void of01() {
    Assertions.assertEquals(Maybe.of(42), Maybe.of(42));
  }

  @Test
  void of02() {
    Assertions.assertEquals(Maybe.none(), Maybe.of(null));
  }

  @Test
  void get01() {
    Assertions.assertEquals("x", Maybe.of("x").get());
  }

  @Test
  void get02() {
    Assertions.assertThrows(java.util.NoSuchElementException.class, () -> Maybe.none().get());
  }

  @Test
  void getOrElse01() {
    Assertions.assertEquals(42, Maybe.of(42).getOrElse(99));
    Assertions.assertEquals(99, Maybe.<Integer>none().getOrElse(99));
  }

  @Test
  void getOrElse02() {
    var calls = new AtomicInteger(0);

    var some = Maybe.of(42).getOrElse(() -> {
      calls.incrementAndGet();
      return 99;
    });
    var none = Maybe.<Integer>none().getOrElse(() -> {
      calls.incrementAndGet();
      return 99;
    });

    Assertions.assertEquals(42, some);
    Assertions.assertEquals(99, none);
    Assertions.assertEquals(1, calls.get());
  }

  @Test
  void orNull01() {
    Assertions.assertEquals("x", Maybe.of("x").orNull());
    Assertions.assertNull(Maybe.<String>none().orNull());
  }

  @Test
  void contains01() {
    Assertions.assertTrue(Maybe.of("x").contains("x"));
    Assertions.assertFalse(Maybe.of("x").contains("y"));
    Assertions.assertFalse(Maybe.<String>none().contains("x"));
  }

  @Test
  void forallExists01() {
    var some = Maybe.of(4);
    var none = Maybe.<Integer>none();

    Assertions.assertTrue(some.forall(x -> x % 2 == 0));
    Assertions.assertFalse(some.exists(x -> x % 2 == 1));
    Assertions.assertTrue(none.forall(x -> x % 2 == 0));
    Assertions.assertFalse(none.exists(x -> true));
  }

  @Test
  void map01() {
    Assertions.assertEquals(Maybe.of(43), Maybe.of(42).map(x -> x + 1));
    Assertions.assertEquals(Maybe.none(), Maybe.<Integer>none().map(x -> x + 1));
  }

  @Test
  void flatMap01() {
    Assertions.assertEquals(Maybe.of(43), Maybe.of(42).flatMap(x -> Maybe.of(x + 1)));
    Assertions.assertEquals(Maybe.none(), Maybe.of(42).flatMap(_ -> Maybe.none()));
    Assertions.assertEquals(Maybe.none(), Maybe.<Integer>none().flatMap(x -> Maybe.of(x + 1)));
  }

  @Test
  void foreach01() {
    var acc = new AtomicInteger(0);

    Maybe.of(5).foreach(x -> {
      acc.addAndGet(x);
      return null;
    });
    Maybe.<Integer>none().foreach(x -> {
      acc.addAndGet(100);
      return null;
    });
    // i.e.: foreach shouldn't execute on a none (so this doesn't end up being
    // 105 or whatever)
    Assertions.assertEquals(5, acc.get());
  }
}
