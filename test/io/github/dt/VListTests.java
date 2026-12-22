package io.github.dt;

import static io.github.dt.VList.of;
import static org.junit.jupiter.params.provider.Arguments.arguments;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedList;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.Random;
import java.util.function.Predicate;
import java.util.stream.Stream;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.RepeatedTest;
import org.junit.jupiter.api.RepetitionInfo;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;

public final class VListTests {

  @Test
  public void emptyAppendEmptyShouldReturnEmpty() {
    var list1 = VList.<Integer>empty();
    var list2 = VList.<Integer>empty();
    var appended = list1.append(list2);
    var expected = VList.<Integer>empty();
    Assertions.assertEquals(expected, appended);
  }

  @Test
  public void headOnEmptyShouldThrow() {
    var empty = VList.empty();
    Assertions.assertThrows(IllegalArgumentException.class, empty::head);
  }

  @Test
  public void tailOnEmptyShouldThrow() {
    var empty = VList.empty();
    Assertions.assertThrows(IllegalArgumentException.class, empty::tail);
  }

  @Test
  public void headMaybeOnEmptyShouldReturnNone() {
    var list = VList.<String>empty();
    Assertions.assertTrue(list.headMaybe().isEmpty());
  }

  @Test
  public void headMaybeOnNonEmptyShouldReturnSome() {
    var list = VList.of("hello", "world");
    Assertions.assertEquals(Maybe.of("hello"), list.headMaybe());
  }

  @Test
  public void emptyAppendNonEmptyShouldReturnNonEmpty() {
    var list1 = VList.<Integer>empty();
    var list2 = VList.of(1, 2, 3);
    var appended = list1.append(list2);
    var expected = VList.of(1, 2, 3);
    Assertions.assertEquals(expected, appended);
  }

  @Test
  public void nonEmptyAppendEmptyShouldReturnNonEmpty() {
    var list1 = VList.of(1, 2, 3);
    var list2 = VList.<Integer>empty();
    var appended = list1.append(list2);
    var expected = VList.of(1, 2, 3);
    Assertions.assertEquals(expected, appended);
  }

  @Test
  public void nonEmptyAppendNonEmptyShouldReturnCombinedList() {
    var list1 = VList.of(1, 2, 3);
    var list2 = VList.of(4, 5, 6);
    var appended = list1.append(list2);
    var expected = VList.of(1, 2, 3, 4, 5, 6);
    Assertions.assertEquals(expected, appended);
  }

  @Test
  public void appendShouldUpdateSize() {
    var list1 = VList.of(1, 2, 3);
    var list2 = VList.of(4, 5);
    var appended = list1.append(list2);
    var expectedSize = 5;
    Assertions.assertEquals(expectedSize, appended.length());
  }

  @Test
  public void appendEmptyToEmptyShouldMaintainSize() {
    var list1 = VList.<Integer>empty();
    var list2 = VList.<Integer>empty();
    var appended = list1.append(list2);
    var expectedSize = 0;
    Assertions.assertEquals(expectedSize, appended.length());
  }

  @Test
  public void appendShouldBeImmutable() {
    var list1 = VList.of(1, 2, 3);
    var list2 = VList.of(4, 5, 6);
    var appended = list1.append(list2);
    var expected1 = VList.of(1, 2, 3);
    var expected2 = VList.of(4, 5, 6);
    Assertions.assertEquals(expected1, list1);
    Assertions.assertEquals(expected2, list2);
    Assertions.assertEquals(VList.of(1, 2, 3, 4, 5, 6), appended);
  }

  @Test
  public void appendDifferentOrderShouldMaintainCombinedOrder() {
    var list1 = VList.of(3, 2, 1);
    var list2 = VList.of(6, 5, 4);
    var appended = list1.append(list2);
    var expected = VList.of(3, 2, 1, 6, 5, 4);
    Assertions.assertEquals(expected, appended);
  }

  @Test
  public void appendLargeListsShouldHaveCorrectSize() {
    var list1 = VList.<Integer>empty();
    for (var i = 0; i < 1000; i++) {
      list1 = list1.append(VList.of(i));
    }
    var list2 = VList.<Integer>empty();
    for (var i = 1000; i < 2000; i++) {
      list2 = list2.append(VList.of(i));
    }
    var appended = list1.append(list2);
    var expectedSize = 2000;
    Assertions.assertEquals(expectedSize, appended.length());
  }

  @Test
  public void takeOnEmptyShouldReturnEmpty() {
    Assertions.assertEquals(VList.empty(), VList.<Integer>empty().take(3));
  }

  @Test
  public void takeNonPositiveShouldReturnEmpty() {
    Assertions.assertEquals(VList.empty(), VList.of(1, 2, 3).take(0));
  }

  @Test
  public void takeShouldReturnPrefix() {
    Assertions.assertEquals(VList.of(1, 2), VList.of(1, 2, 3, 4).take(2));
  }

  @Test
  public void takePastLengthShouldReturnWholeList() {
    Assertions.assertEquals(VList.of(1, 2, 3), VList.of(1, 2, 3).take(10));
  }

  @Test
  public void prependAll_withEmptyPrefix_returnsOriginalList() {
    var xs = VList.of(1, 2, 3);
    var prefix = VList.<Integer>empty();

    var result = xs.prependAll(prefix);

    Assertions.assertEquals(
        xs, result, "Prepending an empty prefix should return the original list");
  }

  @Test
  public void prependAll_onEmptyList_returnsPrefix() {
    var xs = VList.<Integer>empty();
    var prefix = VList.of(1, 2, 3);

    var result = xs.prependAll(prefix);

    Assertions.assertEquals(
        prefix, result, "Prepending onto an empty list should yield the prefix");
  }

  @Test
  public void prependAll_preservesOrderOfBothLists() {
    var prefix = VList.of(1, 2);
    var xs = VList.of(3, 4);

    var result = xs.prependAll(prefix);

    var expected = VList.of(1, 2, 3, 4);
    Assertions.assertEquals(expected, result, "Elements should appear as prefix ++ xs");
  }

  @Test
  public void prependAll_doesNotMutateOperands() {
    var prefix = VList.of(1, 2);
    var xs = VList.of(3, 4);

    var result = xs.prependAll(prefix);

    Assertions.assertEquals(VList.of(1, 2), prefix, "prefix should remain unchanged");
    Assertions.assertEquals(VList.of(3, 4), xs, "xs should remain unchanged");

    Assertions.assertEquals(VList.of(1, 2, 3, 4), result, "Result should be prefix ++ xs");
  }

  @Test
  public void reverseEmptyShouldReturnEmpty() {
    var empty = VList.<Integer>empty();
    Assertions.assertEquals(empty, empty.reverse());
  }

  @Test
  public void reverseSingleElementShouldBeItself() {
    var list = VList.of(42);
    Assertions.assertEquals(list, list.reverse());
  }

  @Test
  public void reverseShouldInvertOrder() {
    var list = VList.of(1, 2, 3);
    var expected = VList.of(3, 2, 1);
    Assertions.assertEquals(expected, list.reverse());
  }

  @Test
  public void filterEmptyShouldReturnEmpty() {
    var list = VList.<Integer>empty();
    Assertions.assertEquals(list, list.filter(x -> x % 2 == 0));
  }

  @Test
  public void filterNoneShouldReturnEmpty() {
    var list = VList.of(1, 3, 5);
    var result = list.filter(x -> x % 2 == 0);
    Assertions.assertTrue(result.isEmpty());
  }

  @Test
  public void filterSomeShouldReturnMatchingOnly() {
    var list = VList.of(1, 2, 3, 4);
    var expected = VList.of(2, 4);
    Assertions.assertEquals(expected, list.filter(x -> x % 2 == 0));
  }

  @Test
  public void foldLeftShouldAccumulateCorrectly() {
    var list = VList.of(1, 2, 3, 4);
    int sum = list.foldLeft(0, Integer::sum);
    Assertions.assertEquals(10, sum);
  }

  @Test
  public void foldRightShouldAccumulateCorrectly() {
    var list = VList.of(1, 2, 3, 4);
    int sum = list.foldRight(0, Integer::sum);
    Assertions.assertEquals(10, sum);
  }

  @Test
  public void foldLeftShouldPreserveOrder() {
    var list = VList.of("a", "b", "c");
    String concat = list.foldLeft("", (acc, x) -> acc + x);
    Assertions.assertEquals("abc", concat);
  }

  @Test
  public void foldRightShouldPreserveOrder() {
    var list = VList.of("a", "b", "c");
    String concat = list.foldRight("", (x, acc) -> x + acc);
    Assertions.assertEquals("abc", concat);
  }

  @Test
  public void mapShouldApplyFunctionCorrectly() {
    var list = VList.of(1, 2, 3);
    var doubled = list.map(x -> x * 2);
    var expected = VList.of(2, 4, 6);
    Assertions.assertEquals(expected, doubled);
  }

  @Test
  public void existsShouldFindMatchingElement() {
    var list = VList.of(1, 2, 3);
    Assertions.assertTrue(list.exists(x -> x == 2));
  }

  @Test
  public void existsShouldReturnFalseIfNotFound() {
    var list = VList.of(1, 2, 3);
    Assertions.assertFalse(list.exists(x -> x == 5));
  }

  @Test
  public void anyMatchShouldReturnTrueIfMatchExists() {
    var list = VList.of("a", "b", "c");
    Assertions.assertTrue(list.exists(s -> s.equals("b")));
  }

  @Test
  public void anyMatchShouldReturnFalseIfNoMatch() {
    var list = VList.of("a", "b", "c");
    Assertions.assertFalse(list.exists(s -> s.equals("z")));
  }

  @Test
  public void mkStringSingleElement() {
    var list = VList.of(1);
    var result = list.mkString("[", ", ", "]");
    Assertions.assertEquals("[1]", result);
  }

  @Test
  public void mkStringTwoElements() {
    var list = VList.of(1, 2);
    var result = list.mkString("[", ", ", "]");
    Assertions.assertEquals("[1, 2]", result);
  }

  @Test
  public void mkStringThreeElements() {
    var list = VList.of(1, 2, 3);
    var result = list.mkString("[", ", ", "]");
    Assertions.assertEquals("[1, 2, 3]", result);
  }

  @Test
  public void mkStringEmptyList() {
    var list = VList.empty();
    var result = list.mkString("[", ", ", "]");
    Assertions.assertEquals("[]", result);
  }

  @Test
  public void emptyListToStringShouldIncludeBrackets() {
    Assertions.assertEquals("[]", VList.empty().toString());
  }

  @Test
  public void mkStringCustomDelimiters() {
    var list = VList.of("a", "b", "c");
    var result = list.mkString("<", "|", ">");
    Assertions.assertEquals("<a|b|c>", result);
  }

  @Test
  public void mkStringOneElementCustom() {
    var list = VList.of(42);
    var result = list.mkString("{", " - ", "}");
    Assertions.assertEquals("{42}", result);
  }

  @Test
  public void splitHalf01() {
    var xs = VList.<Integer>empty();
    var halves = VList.splitHalf(xs);

    Assertions.assertEquals(xs, halves.first());
    Assertions.assertTrue(halves.second().isEmpty());
  }

  @Test
  public void splitHalf02() {
    var xs = VList.of(99);
    var halves = VList.splitHalf(xs);

    Assertions.assertEquals(xs, halves.first());
    Assertions.assertTrue(halves.second().isEmpty());
  }

  @Test
  public void splitHalf03() {
    var xs = VList.of(1, 2, 3, 4);
    var halves = VList.splitHalf(xs);

    Assertions.assertEquals(xs, halves.first().append(halves.second()));
  }

  @Test
  public void splitHalf04() {
    var xs = VList.of(1, 2, 3, 4, 5);
    var halves = VList.splitHalf(xs);

    Assertions.assertEquals(VList.of(1, 2), halves.first());
    Assertions.assertEquals(VList.of(3, 4, 5), halves.second());
    Assertions.assertEquals(xs, halves.first().append(halves.second()));
  }

  @Test
  public void splitHalf05() {
    var xs = VList.of(5, 4);
    var halves = VList.splitHalf(xs);

    Assertions.assertEquals(VList.of(5), halves.first());
    Assertions.assertEquals(VList.of(4), halves.second());
  }

  @Test
  public void sort01() {
    var xs = VList.<Integer>empty();
    Assertions.assertEquals(xs, VList.sort(xs));
  }

  @Test
  public void sort02() {
    var xs = VList.of(42);
    var sorted = VList.sort(xs);
    Assertions.assertSame(xs, sorted);
  }

  @Test
  public void sort03() {
    var xs = VList.of(1, 2, 3, 4, 5);
    Assertions.assertEquals(xs, VList.sort(xs));
  }

  @Test
  public void sort04() {
    var xs = VList.of(5, 4, 3, 2, 1);
    var expected = VList.of(1, 2, 3, 4, 5);
    Assertions.assertEquals(expected, VList.sort(xs));
  }

  @Test
  public void sort05() {
    var xs = VList.of(3, 1, 2, 3, 1, 2);
    var expected = VList.of(1, 1, 2, 2, 3, 3);
    Assertions.assertEquals(expected, VList.sort(xs));
  }

  @Test
  public void sort06() {
    var xs = VList.of(1, 2, 3, 4);
    var descendingOrd = Comparator.<Integer>reverseOrder();

    var viaStatic = VList.sort(xs, descendingOrd);
    var viaInstance = xs.sortBy(descendingOrd);
    var expected = VList.of(4, 3, 2, 1);

    Assertions.assertEquals(expected, viaStatic);
    Assertions.assertEquals(expected, viaInstance);
  }

  @Test
  public void sort07() {
    var xs = VList.of(4, 3, 2, 1);
    var _ = xs.sortBy(Comparator.naturalOrder()); // ignored
    Assertions.assertEquals(VList.of(4, 3, 2, 1), xs);
  }

  @RepeatedTest(5)
  public void sortRandomIntegersShouldMatchArraysSort(RepetitionInfo repetition) {
    var rnd = new Random(repetition.getCurrentRepetition());
    var n = 1_000;

    var raw = rnd.ints(n, -10_000, 10_000).boxed().toArray(Integer[]::new);

    var xs = VList.from(Arrays.asList(raw));
    var sorted = VList.sort(xs);

    Arrays.sort(raw);
    var expected = VList.from(Arrays.asList(raw));

    Assertions.assertEquals(expected, sorted);
    Assertions.assertEquals(n, sorted.length());
  }

  @Test
  public void eqHash01() {
    var a = VList.of("x", "y", "z");
    var b = VList.of("x", "y", "z");
    var c = VList.of("z", "y", "x");

    Assertions.assertEquals(a, b);
    Assertions.assertEquals(a.hashCode(), b.hashCode());

    Assertions.assertNotEquals(a, c);
  }

  @Test
  public void findOnEmptyShouldReturnNone() {
    var list = VList.<Integer>empty();
    var result = list.find(x -> x == 1);
    Assertions.assertTrue(result.isEmpty());
  }

  @Test
  public void findShouldReturnFirstMatchingElement() {
    var list = VList.of(1, 2, 3, 2);
    var result = list.find(x -> x == 2);
    Assertions.assertEquals(Maybe.of(2), result);
  }

  @Test
  public void findShouldReturnNoneWhenNoMatch() {
    var list = VList.of(1, 2, 3);
    var result = list.find(x -> x == 42);
    Assertions.assertTrue(result.isEmpty());
  }

  @Test
  public void findMapShouldReturnFirstSome() {
    var list = VList.of("nope", "123", "456");

    var result =
        list.findMap(
            s -> {
              try {
                return Maybe.of(Integer.parseInt(s));
              } catch (NumberFormatException e) {
                return Maybe.none();
              }
            });

    Assertions.assertEquals(Maybe.of(123), result);
  }

  @Test
  public void findMapShouldReturnNoneWhenMapperAlwaysNone() {
    var list = VList.of("a", "b", "c");

    var result = list.findMap(s -> Maybe.<Integer>none());

    Assertions.assertTrue(result.isEmpty());
  }

  @Test
  public void findMapShouldPreferEarlierMatches() {
    var list = VList.of("first", "second", "third");

    var result =
        list.findMap(
            s ->
                switch (s) {
                  case "second" -> Maybe.of("HIT-SECOND");
                  case "third" -> Maybe.of("HIT-THIRD");
                  default -> Maybe.none();
                });

    Assertions.assertEquals(Maybe.of("HIT-SECOND"), result);
  }

  @Test
  void sharingAndRecordEquality() {
    var xs = VList.of(2, 3);
    var ys = xs.prepend(1);
    Assertions.assertSame(xs, ys.tail());
    Assertions.assertSame(xs, ys.drop(1));
    Assertions.assertSame(xs, ys.dropWhile(x -> x == 1));
    Assertions.assertSame(xs, VList.of(-1, 0, 1).append(xs).drop(3));
    Assertions.assertSame(ys, ys.take(3));
    Assertions.assertSame(ys, ys.takeWhile(_ -> true));
    Assertions.assertSame(ys, ys.drop(0));
    Assertions.assertEquals(ys, xs.prepend(1));
    var freshEnd = VList.cons(3, new VList.Empty<>()).prepend(2);
    Assertions.assertEquals(xs, freshEnd);
    Assertions.assertEquals(xs.hashCode(), freshEnd.hashCode());
    Assertions.assertNotEquals(ys, VList.of(1, 2));
    Assertions.assertNotEquals(VList.of(1, 2), ys);
    Assertions.assertNotEquals(ys, VList.empty());
  }

  @Test
  void filterSharesTheSuffixAfterTheLastRejection() {
    var tail = VList.of(2, 3, 4);
    var xs = tail.prepend(-1).prepend(1);
    Assertions.assertSame(xs, xs.filter(_ -> true));
    Assertions.assertSame(tail, tail.prepend(-1).filter(n -> n > 0));
    var matches = xs.filter(n -> n > 0);
    Assertions.assertEquals(VList.of(1, 2, 3, 4), matches);
    Assertions.assertSame(tail, matches.tail());
  }

  @Test
  void filtersAndPrefixesAgreeWithJavaStreams() {
    var random = new Random(42);
    for (int n = 0; n < 100; n++) {
      var input = random.ints(n, -8, 9).boxed().toList();
      var xs = VList.from(input);
      int threshold = random.nextInt(-8, 10);
      Predicate<Integer> keep = x -> x >= threshold;
      var seen = new ArrayList<Integer>();
      var filtered = xs.filter(x -> {
        seen.add(x);
        return keep.test(x);
      });
      Assertions.assertEquals(input, seen);
      Assertions.assertEquals(input.stream().filter(keep).toList(), filtered.asMutableList());
      Assertions.assertEquals(
          input.stream().takeWhile(keep).toList(), xs.takeWhile(keep).asMutableList());
      Assertions.assertEquals(
          input.stream().dropWhile(keep).toList(), xs.dropWhile(keep).asMutableList());
    }
  }

  @Test
  void prefixPredicatesAndSearchStopAtTheFirstAnswer() {
    var xs = VList.of(4, 5, 1, 6);
    var seen = new ArrayList<Integer>();
    Predicate<Integer> positivePrefix = x -> {
      seen.add(x);
      return x > 3;
    };
    Assertions.assertEquals(VList.of(4, 5), xs.takeWhile(positivePrefix));
    Assertions.assertEquals(List.of(4, 5, 1), seen);
    seen.clear();
    Assertions.assertEquals(VList.of(1, 6), xs.dropWhile(positivePrefix));
    Assertions.assertEquals(List.of(4, 5, 1), seen);
    seen.clear();
    Assertions.assertFalse(xs.forall(positivePrefix));
    Assertions.assertEquals(List.of(4, 5, 1), seen);
    seen.clear();
    Assertions.assertTrue(xs.exists(positivePrefix));
    Assertions.assertEquals(List.of(4), seen);
    seen.clear();
    Assertions.assertEquals(Maybe.of(4), xs.find(positivePrefix));
    Assertions.assertEquals(List.of(4), seen);
  }

  @Test
  void containsAndFindFirstIndex() {
    var xs = VList.of(1, 2, 2);
    Assertions.assertTrue(xs.contains(1));
    Assertions.assertTrue(xs.contains(2));
    Assertions.assertFalse(xs.contains(0));
    Assertions.assertFalse(VList.empty().contains(1));
    Assertions.assertEquals(Maybe.of(0), xs.findFirstIndex(x -> x == 1));
    Assertions.assertEquals(Maybe.of(1), xs.findFirstIndex(x -> x == 2));
    Assertions.assertEquals(Maybe.none(), xs.findFirstIndex(x -> x == 0));
    Assertions.assertEquals(Maybe.none(), VList.empty().findFirstIndex(_ -> true));
  }

  @Test
  void conversionsAndIteratorsDoNotExposeMutableState() {
    var source = new LinkedList<>(List.of(1, 2, 3));
    var xs = VList.from(source);
    source.clear();
    xs.asMutableList().clear();
    Assertions.assertEquals(VList.of(1, 2, 3), xs);
    Assertions.assertEquals(xs, VList.from(xs.iterator()));
    Assertions.assertEquals(xs, VList.from((Iterable<Integer>) xs::iterator));
    var it = xs.iterator();
    Assertions.assertEquals(1, it.next());
    Assertions.assertThrows(UnsupportedOperationException.class, it::remove);
    Assertions.assertEquals(VList.of(2, 3), VList.from(it));
    Assertions.assertThrows(NoSuchElementException.class, it::next);
  }

  @Test
  void largeListsAreStackSafe() {
    int n = 100_000;
    var xs = VList.range(0, n);
    Assertions.assertEquals(0, xs.head());
    Assertions.assertEquals(n - 1, xs.last());
    Assertions.assertEquals(Maybe.of(n - 1), xs.getMaybe(n - 1));
    Assertions.assertEquals(xs, xs.reverse().reverse());
    Assertions.assertEquals(xs, xs.map(x -> x));
    Assertions.assertEquals(xs, xs.flatMap(x -> VList.of(x)));
    Assertions.assertEquals(n / 2, xs.filter(x -> x % 2 == 1).size());
    Assertions.assertEquals(n, xs.zipWith(xs, Integer::sum).size());
    Assertions.assertEquals(n, xs.foldRight(0, (_, acc) -> acc + 1));
    Assertions.assertEquals(xs, xs.take(n / 2).append(xs.drop(n / 2)));
  }

  @Test
  void sumEvenSquares() {
    var squares = VList.range(1, 11).map(x -> x * x);
    Assertions.assertEquals(220, squares.filter(x -> x % 2 == 0).foldLeft(0, Integer::sum));
  }

  @Test
  void transformationsVisitEachElementOnceFromTheLeft() {
    var xs = VList.of(3, 1, 2);
    var seen = new ArrayList<Integer>();
    Assertions.assertEquals(VList.of(true, true, true), xs.map(seen::add));
    Assertions.assertEquals(List.of(3, 1, 2), seen);
    seen.clear();
    Assertions.assertEquals(xs, xs.filter(seen::add));
    Assertions.assertEquals(List.of(3, 1, 2), seen);
    seen.clear();
    var result = xs.flatMap(x -> {
      seen.add(x);
      return VList.of(x, -x);
    });
    Assertions.assertEquals(List.of(3, 1, 2), seen);
    Assertions.assertEquals(VList.of(3, -3, 1, -1, 2, -2), result);
  }

  // Cases shared with Flix 0.80.0 TestList. Related operations use the same example tables.
  private static final VList<Integer> nil = VList.empty();
  private static final Predicate<Integer> aboveThree = x -> x > 3;

  @ParameterizedTest
  @ValueSource(ints = {0, 1, 2, 3, 4})
  void rangeExcludesTheUpperBound(int end) {
    Assertions.assertEquals(of(1, 2, 3).take(end - 1), VList.range(1, end));
  }

  @Test
  void rangeHandlesNegativeNumbersAndIntegerLimits() {
    Assertions.assertEquals(of(-2, -1, 0, 1), VList.range(-2, 2));
    Assertions.assertEquals(nil, VList.range(Integer.MAX_VALUE, Integer.MIN_VALUE));
    Assertions.assertEquals(of(Integer.MIN_VALUE), VList.range(Integer.MIN_VALUE, Integer.MIN_VALUE + 1));
    Assertions.assertEquals(of(Integer.MAX_VALUE - 1), VList.range(Integer.MAX_VALUE - 1, Integer.MAX_VALUE));
  }

  @ParameterizedTest
  @ValueSource(ints = {0, 1, 2, 3})
  void endsAndLength(int n) {
    var xs = of(1, 2, 3).take(n);
    Assertions.assertEquals(n, xs.length());
    Assertions.assertEquals(n, xs.size());
    Assertions.assertEquals(n == 0, xs.isEmpty());
    if (n == 0) {
      Assertions.assertEquals(Maybe.none(), xs.headMaybe());
      Assertions.assertEquals(Maybe.none(), xs.lastMaybe());
      Assertions.assertThrows(IllegalArgumentException.class, xs::last);
    } else {
      Assertions.assertEquals(Maybe.of(1), xs.headMaybe());
      Assertions.assertEquals(Maybe.of(n), xs.lastMaybe());
      Assertions.assertEquals(n, xs.last());
    }
  }

  @Test
  void safeIndexing() {
    var xs = of(1, 2, 3);
    Assertions.assertEquals(Maybe.none(), nil.getMaybe(0));
    Assertions.assertEquals(Maybe.none(), xs.getMaybe(-1));
    Assertions.assertEquals(Maybe.of(1), xs.getMaybe(0));
    Assertions.assertEquals(Maybe.of(3), xs.getMaybe(2));
    Assertions.assertEquals(Maybe.none(), xs.getMaybe(3));
    Assertions.assertEquals(Maybe.none(), xs.getMaybe(5));
    Assertions.assertEquals(Maybe.none(), xs.getMaybe(Integer.MAX_VALUE));
  }

  static Stream<Arguments> splits() {
    var xs = of(1, 2, 3, 4, 5, 6);
    return Stream.of(
        arguments(nil, -1, nil, nil),
        arguments(nil, 0, nil, nil),
        arguments(nil, 1, nil, nil),
        arguments(of(1), -1, nil, of(1)),
        arguments(of(1), 0, nil, of(1)),
        arguments(of(1), 1, of(1), nil),
        arguments(of(1), 2, of(1), nil),
        arguments(of(1, 2), 0, nil, of(1, 2)),
        arguments(of(1, 2), 1, of(1), of(2)),
        arguments(of(1, 2), 2, of(1, 2), nil),
        arguments(xs, 2, of(1, 2), of(3, 4, 5, 6)),
        arguments(xs, 4, of(1, 2, 3, 4), of(5, 6)),
        arguments(xs, Integer.MIN_VALUE, nil, xs),
        arguments(xs, Integer.MAX_VALUE, xs, nil));
  }

  @ParameterizedTest
  @MethodSource("splits")
  void takeAndDrop(VList<Integer> xs, int n, VList<Integer> prefix, VList<Integer> suffix) {
    Assertions.assertEquals(prefix, xs.take(n));
    Assertions.assertEquals(suffix, xs.drop(n));
    Assertions.assertEquals(xs, xs.take(n).append(xs.drop(n)));
    Assertions.assertEquals(xs.reverse().drop(n).reverse(), xs.dropRight(n));
  }

  static Stream<Arguments> prefixes() {
    return Stream.of(
        arguments(nil, nil, nil),
        arguments(of(1), nil, of(1)),
        arguments(of(4), of(4), nil),
        arguments(of(1, 2), nil, of(1, 2)),
        arguments(of(1, 5), nil, of(1, 5)),
        arguments(of(5, 1), of(5), of(1)),
        arguments(of(5, 8), of(5, 8), nil),
        arguments(of(4, 6, -3, 11, -5, 1, 2, 16, 7, 1, 7),
            of(4, 6), of(-3, 11, -5, 1, 2, 16, 7, 1, 7)));
  }

  @ParameterizedTest
  @MethodSource("prefixes")
  void takeAndDropWhile(VList<Integer> xs, VList<Integer> prefix, VList<Integer> suffix) {
    Assertions.assertEquals(prefix, xs.takeWhile(aboveThree));
    Assertions.assertEquals(suffix, xs.dropWhile(aboveThree));
    Assertions.assertSame(xs.drop(prefix.size()), xs.dropWhile(aboveThree));
  }

  static Stream<Arguments> partitions() {
    return Stream.of(
        arguments(nil, nil, nil),
        arguments(of(1), nil, of(1)),
        arguments(of(4), of(4), nil),
        arguments(of(1, 2), nil, of(1, 2)),
        arguments(of(1, 5), of(5), of(1)),
        arguments(of(5, 1), of(5), of(1)),
        arguments(of(5, 8), of(5, 8), nil),
        arguments(of(4, -3, -5, 1, 2, 16, 7, 1, 7), of(4, 16, 7, 7), of(-3, -5, 1, 2, 1)),
        arguments(of(1, 4, 11, 2, -22, 17), of(4, 11, 17), of(1, 2, -22)),
        arguments(of(1, -9, 3), nil, of(1, -9, 3)),
        arguments(of(1, 9, 3), of(9), of(1, 3)),
        arguments(of(11, 9, 31), of(11, 9, 31), nil));
  }

  @ParameterizedTest
  @MethodSource("partitions")
  void predicates(VList<Integer> xs, VList<Integer> yes, VList<Integer> no) {
    var seen = new ArrayList<Integer>();
    Assertions.assertEquals(Pair.of(yes, no), xs.partition(x -> {
      seen.add(x);
      return aboveThree.test(x);
    }));
    Assertions.assertEquals(xs.asMutableList(), seen);
    Assertions.assertEquals(yes, xs.filter(aboveThree));
    Assertions.assertEquals(yes.size(), xs.count(aboveThree));
    Assertions.assertEquals(!yes.isEmpty(), xs.exists(aboveThree));
    Assertions.assertEquals(no.isEmpty(), xs.forall(aboveThree));
    Assertions.assertEquals(yes.headMaybe(), xs.find(aboveThree));
  }

  static Stream<Arguments> comparisons() {
    return Stream.of(
        arguments(nil, of(), Maybe.none()),
        arguments(of(1), of(false), Maybe.none()),
        arguments(of(3), of(true), Maybe.of(3)),
        arguments(of(1, 2), of(false, false), Maybe.none()),
        arguments(of(1, 8), of(false, true), Maybe.of(8)),
        arguments(of(8, 1), of(true, false), Maybe.of(8)),
        arguments(of(7, 8), of(true, true), Maybe.of(7)));
  }

  @ParameterizedTest
  @MethodSource("comparisons")
  void mapAndFind(VList<Integer> xs, VList<Boolean> flags, Maybe<Integer> first) {
    Assertions.assertEquals(flags, xs.map(x -> x > 2));
    Assertions.assertEquals(first, xs.find(x -> x > 2));
  }

  static Stream<Arguments> firstEven() {
    return Stream.of(
        arguments(nil, Maybe.none()),
        arguments(of(1), Maybe.none()),
        arguments(of(2), Maybe.of(1)),
        arguments(of(1, 3), Maybe.none()),
        arguments(of(1, 4), Maybe.of(2)),
        arguments(of(6, -1), Maybe.of(3)),
        arguments(of(8, 6), Maybe.of(4)),
        arguments(of(0, 1, 2, 3, 4, 5, 10), Maybe.of(0)));
  }

  @ParameterizedTest
  @MethodSource("firstEven")
  void findMapReturnsHalfOfTheFirstEvenNumber(VList<Integer> xs, Maybe<Integer> half) {
    var result = xs.findMap(x -> {
      if (x % 2 == 0) {
        return Maybe.of(x / 2);
      }
      return Maybe.none();
    });
    Assertions.assertEquals(half, result);
  }

  @ParameterizedTest
  @CsvSource({"0, 100, 100", "1, 198, 198", "2, 196, 194", "3, 386, 382"})
  void leftAndRightFoldsDiffer(int length, int left, int right) {
    var xs = of(1, 2, 3).take(length);
    Assertions.assertEquals(left, xs.fold(100, (acc, x) -> (acc - x) * (x % 2 + 1)));
    Assertions.assertEquals(left, xs.foldLeft(100, (acc, x) -> (acc - x) * (x % 2 + 1)));
    Assertions.assertEquals(right, xs.foldRight(100, (x, acc) -> (acc - x) * (x % 2 + 1)));
  }

  static Stream<Arguments> repeated() {
    return Stream.of(
        arguments(nil, nil),
        arguments(of(0), nil),
        arguments(of(1), of(1)),
        arguments(of(2), of(2, 2)),
        arguments(of(1, 2), of(1, 2, 2)),
        arguments(of(2, 3), of(2, 2, 3, 3, 3)));
  }

  @ParameterizedTest
  @MethodSource("repeated")
  void flatMapAndFlatten(VList<Integer> xs, VList<Integer> expected) {
    Assertions.assertEquals(expected, xs.flatMap(x -> VList.from(Collections.nCopies(x, x))));
    Assertions.assertEquals(expected, VList.flatten(xs.map(x -> VList.from(Collections.nCopies(x, x)))));
  }

  @Test
  void flattenSkipsEmptyLists() {
    Assertions.assertEquals(nil, VList.flatten(of(nil, nil)));
    Assertions.assertEquals(of(1, 2, 3, 4), VList.flatten(of(nil, of(1), of(2, 3), nil, of(4), nil)));
  }

  @ParameterizedTest
  @ValueSource(ints = {0, 1, 2, 3, 4})
  void zipAndUnzip(int n) {
    var xs = of(1, 3, 5, 7).take(n);
    var ys = of(2, 4, 6, 8).take(n);
    var pairs = of(Pair.of(1, 2), Pair.of(3, 4), Pair.of(5, 6), Pair.of(7, 8)).take(n);
    Assertions.assertEquals(pairs, xs.zip(ys));
    Assertions.assertEquals(Pair.of(xs, ys), pairs.unzip(x -> x));
    Assertions.assertEquals(of(3, 7, 11, 15).take(n), xs.zipWith(ys, Integer::sum));
  }

  @Test
  void zipStopsAtShorterInput() {
    Assertions.assertEquals(nil, nil.zip(of(2)));
    Assertions.assertEquals(nil, of(1).zip(nil));
    Assertions.assertEquals(nil, nil.zipWith(of(2), (_, _) -> Assertions.fail()));
    Assertions.assertEquals(nil, of(1).zipWith(nil, (_, _) -> Assertions.fail()));
    Assertions.assertEquals(of(Pair.of("a", 1)), of("a", "b").zip(of(1)));
    Assertions.assertEquals(of(Pair.of("a", 1)), of("a").zip(of(1, 2)));
    var flags = of(false, true, true, false, false, true, true, true);
    var seen = new ArrayList<Integer>();
    var actual = VList.range(1, 12).zipWith(flags, (n, inc) -> {
      seen.add(n);
      if (inc) {
        return n + 1;
      }
      return n;
    });
    Assertions.assertEquals(of(1, 3, 4, 4, 5, 7, 8, 9), actual);
    Assertions.assertEquals(List.of(1, 2, 3, 4, 5, 6, 7, 8), seen);
  }

  @Test
  void toMapKeepsLastValueForRepeatedKey() {
    Assertions.assertTrue(VList.toMap(VList.empty()).isEmpty());
    var pairs = of(Pair.of(1, true), Pair.of(2, false), Pair.of(1, false));
    Assertions.assertEquals(VHashMap.of(Pair.of(1, false), Pair.of(2, false)), VList.toMap(pairs));
  }

  static Stream<VList<Integer>> sortInputs() {
    return Stream.of(
        nil, of(0), of(0, 1), of(1, 0), of(1, 1),
        of(0, 1, 2, 3, 4, 5), of(5, 4, 3, 2, 1, 0),
        of(5, 3, 0, 4, 1, 2), of(2, 3, 0, 4, 1, 2));
  }

  @ParameterizedTest
  @MethodSource("sortInputs")
  void sortingByIncreasingAndDecreasingKeys(VList<Integer> xs) {
    var sorted = VList.sort(xs);
    Assertions.assertEquals(sorted, xs.sortBy(x -> x, Comparator.naturalOrder()));
    Assertions.assertEquals(sorted, xs.sortBy(x -> 4 * x + 7, Comparator.naturalOrder()));
    Assertions.assertEquals(sorted.reverse(), xs.sortBy(Comparator.reverseOrder()));
    Assertions.assertEquals(sorted.reverse(), xs.sortBy(x -> -x, Comparator.naturalOrder()));
  }

  @Test
  void groupingAndSortingAreStableWithinAKey() {
    var xs = of("ab", "b", "ca", "ab", "d");
    var grouped = xs.groupBy(String::length);
    Assertions.assertEquals(of("b", "d"), grouped.lookupUnsafe(1));
    Assertions.assertEquals(of("ab", "ca", "ab"), grouped.lookupUnsafe(2));
    Assertions.assertEquals(VHashMap.empty(), nil.groupBy(_ -> Assertions.fail()));
    Assertions.assertEquals(
        of("b", "d", "ab", "ca", "ab"), xs.sortBy(String::length, Comparator.naturalOrder()));
    Assertions.assertEquals(of("ab", "b", "ca", "ab", "d"), xs);
  }
}
