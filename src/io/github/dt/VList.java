package io.github.dt;

import java.util.*;
import java.util.function.BiFunction;
import java.util.function.Function;
import java.util.function.Predicate;

/// O(1) to prepend or take the tail and O(n) to count the nodes.
///
/// A persistent singly linked list of non-null elements. Use [#of(Object...)]
/// for a literal, [#empty()] for an empty list, and [#range(int, int)] for integers.
public sealed interface VList<A> extends Iterable<A> {
  /// The empty list.
  record Empty<A>() implements VList<A> {
    private static final VList<?> Instance = new Empty<>();

    /// O(1) - returns `[]`.
    @Override
    public String toString() {
      return "[]";
    }
  }

  /// A nonempty list with first element `head` and tail `rest`.
  record Cons<A>(A head, VList<A> rest) implements VList<A> {
    public Cons {
      Objects.requireNonNull(head);
      Objects.requireNonNull(rest);
    }

    /// O(n + output size) - lists the elements in square brackets.
    @Override
    public String toString() {
      return mkString("[", ", ", "]");
    }

    /// O(min(n, m)) - checks that both lists have the same elements in the same order.
    @Override
    public boolean equals(Object o) {
      if (!(o instanceof VList<?> right)) {
        return false;
      }
      VList<?> left = this;
      // Equal lists often share an entire tail. Stop when we reach it.
      while (left != right) {
        if (!(left instanceof Cons(var x, var xs) && right instanceof Cons(var y, var ys))) {
          return left.isEmpty() && right.isEmpty();
        }
        if (!x.equals(y)) {
          return false;
        }
        left = xs;
        right = ys;
      }
      return true;
    }

    /// O(n) - combines the hash codes of the elements in order.
    @Override
    public int hashCode() {
      var h = 1;
      for (var e : this) {
        h = 31 * h + e.hashCode();
      }
      return h;
    }
  }

  /// O(1) - returns the empty list.
  @SuppressWarnings("unchecked")
  static <T> VList<T> empty() {
    return (VList<T>) Empty.Instance;
  }

  /// O(1) - prepends `item` to `rest`.
  static <T> VList<T> cons(T item, VList<T> rest) {
    return new Cons<>(item, rest);
  }

  /// O(1) - returns a list with `item` followed by this list.
  default VList<A> prepend(A item) {
    return cons(item, this);
  }

  /// O(n) - returns the integers from `start` (inclusive) to `end` (exclusive).
  /// The list is empty when `start >= end`.
  static VList<Integer> range(int start, int end) {
    var result = VList.<Integer>empty();
    for (int i = end; i > start; i--) {
      result = result.prepend(i - 1);
    }
    return result;
  }

  /// O(1) - returns true if this list is empty, false otherwise.
  default boolean isEmpty() {
    return this instanceof Empty<A>;
  }

  /// O(1) - returns the head of this list.
  ///
  /// @throws IllegalArgumentException if called on an empty list.
  default A head() {
    // Cons supplies its own head() record accessor.
    throw new IllegalArgumentException("called head on empty list");
  }

  /// O(n) - returns the last element in this list.
  ///
  /// @throws IllegalArgumentException if called on an empty list.
  default A last() {
    if (isEmpty()) {
      throw new IllegalArgumentException("called last on empty list");
    }
    var last = head();
    var rest = tail();
    while (rest instanceof Cons<A> node) {
      last = node.head();
      rest = node.rest();
    }
    return last;
  }

  /// O(n) - returns the last element, or None on an empty list.
  default Maybe<A> lastMaybe() {
    return switch (this) {
      case Empty() -> Maybe.none();
      case Cons(_, _) -> Maybe.of(last());
    };
  }

  /// O(min(index + 1, length)) - returns None for a negative or out-of-bounds index.
  /// The first element is at index zero.
  default Maybe<A> getMaybe(int index) {
    if (index < 0) {
      return Maybe.none();
    }
    return drop(index).headMaybe();
  }

  /// O(list length) - drops the last `n` elements. Nonpositive counts leave the list unchanged.
  default VList<A> dropRight(int n) {
    if (n <= 0) {
      return this;
    }
    return take(length() - n);
  }

  /// O(min(n, length)) - drops up to `n` elements and shares the remaining suffix.
  default VList<A> drop(int n) {
    var xs = this;
    while (n > 0 && xs instanceof Cons<A> node) {
      xs = node.rest();
      n--;
    }
    return xs;
  }

  /// O(min(n, length)) - returns up to the first `n` elements.
  default VList<A> take(int n) {
    if (n <= 0) {
      return empty();
    }
    return prefixBefore(drop(n));
  }

  /// O(k) - skips the longest matching prefix, stopping at the first non-match.
  default VList<A> dropWhile(Predicate<? super A> p) {
    var xs = this;
    while (xs instanceof Cons<A> node && p.test(node.head())) {
      xs = node.rest();
    }
    return xs;
  }

  /// O(k) - keeps the longest matching prefix, stopping at the first non-match.
  default VList<A> takeWhile(Predicate<? super A> p) {
    return prefixBefore(dropWhile(p));
  }

  // The suffix is a node of this list, so identity marks the split point.
  private VList<A> prefixBefore(VList<A> suffix) {
    if (suffix.isEmpty()) {
      return this;
    }
    var prefix = new ArrayList<A>();
    for (var xs = this; xs != suffix; xs = xs.tail()) {
      prefix.add(xs.head());
    }
    return from(prefix);
  }

  /// O(1) - returns this list without the head item.
  ///
  /// @throws IllegalArgumentException if called on an empty list.
  default VList<A> tail() {
    return switch (this) {
      case Cons(_, var xs) -> xs;
      case Empty() -> throw new IllegalArgumentException("called tail on empty list");
    };
  }

  /// O(n) - counts the nodes in this list.
  default int length() {
    var size = 0;
    var xs = this;
    while (xs instanceof Cons<A> node) {
      size++;
      xs = node.rest();
    }
    return size;
  }

  /// O(n) - same as [#length()].
  default int size() {
    return length();
  }

  /// O(1) - returns a list containing only `x1`.
  static <T> VList<T> of(T x1) {
    return VList.cons(x1, VList.empty());
  }

  /// O(1) - returns a list of the given elements in order.
  static <T> VList<T> of(T x1, T x2) {
    return VList.cons(x1, VList.cons(x2, VList.empty()));
  }

  /// O(1) - returns a list of the given elements in order.
  static <T> VList<T> of(T x1, T x2, T x3) {
    return VList.cons(x1, VList.cons(x2, VList.cons(x3, VList.empty())));
  }

  /// O(1) - returns a list of the given elements in order.
  static <T> VList<T> of(T x1, T x2, T x3, T x4) {
    return VList.cons(x1, VList.cons(x2, VList.cons(x3, VList.cons(x4, VList.empty()))));
  }

  /// O(1) - returns a list of the given elements in order.
  static <T> VList<T> of(T x1, T x2, T x3, T x4, T x5) {
    return VList.cons(
        x1, VList.cons(x2, VList.cons(x3, VList.cons(x4, VList.cons(x5, VList.empty())))));
  }

  /// O(1) - returns a list of the given elements in order.
  static <T> VList<T> of(T x1, T x2, T x3, T x4, T x5, T x6) {
    return VList.cons(
        x1,
        VList.cons(
            x2, VList.cons(x3, VList.cons(x4, VList.cons(x5, VList.cons(x6, VList.empty()))))));
  }

  /// O(n) - returns a list of the given elements in order.
  @SafeVarargs
  @SuppressWarnings("varargs") // from reads the array without retaining it
  static <T> VList<T> of(T... ts) {
    return from(ts);
  }

  /// O(n) - collects the remaining elements of `items` in order.
  static <T> VList<T> from(Iterator<T> items) {
    var buffer = new ArrayList<T>();
    items.forEachRemaining(buffer::add);
    return fromBuffer(buffer, empty());
  }

  /// O(n) - copies the elements of `items` in order.
  @SafeVarargs
  static <T> VList<T> from(T... items) {
    var result = VList.<T>empty();
    for (int i = items.length - 1; i >= 0; i--) {
      result = result.prepend(items[i]);
    }
    return result;
  }

  /// O(n) - collects the elements in iteration order.
  /// Returns a [VList] unchanged in O(1).
  static <T> VList<T> from(Iterable<T> items) {
    if (items instanceof VList<T> xs) {
      return xs;
    }
    if (items instanceof List<T> list && list instanceof RandomAccess) {
      return fromBuffer(list, empty());
    }
    return from(items.iterator());
  }

  // Only used with random-access lists. Build each node once, from back to front.
  private static <T> VList<T> fromBuffer(List<T> buffer, VList<T> suffix) {
    for (int i = buffer.size() - 1; i >= 0; i--) {
      suffix = suffix.prepend(buffer.get(i));
    }
    return suffix;
  }

  /// O(length of prefix) - prepends all of `prefix` in order.
  default VList<A> prependAll(VList<A> prefix) {
    return prefix.append(this);
  }

  /// O(n) - copies this list's nodes and shares `ys`.
  default VList<A> append(VList<A> ys) {
    if (ys.isEmpty()) {
      return this;
    }
    if (isEmpty()) {
      return ys;
    }
    return fromBuffer(asMutableList(), ys);
  }

  /// O(n) - keeps matching elements, testing each once from left to right.
  default VList<A> filter(Predicate<? super A> pred) {
    var prefix = new ArrayList<A>();
    var xs = this;
    while (true) {
      // Copy a run of matches only if something after it needs removing.
      // The last run can be shared with the input, even when it is the whole list.
      var rejected = xs.dropWhile(pred);
      if (rejected.isEmpty()) {
        return fromBuffer(prefix, xs);
      }
      while (xs != rejected) {
        prefix.add(xs.head());
        xs = xs.tail();
      }
      xs = rejected.tail();
    }
  }

  /// O(n) - splits this list into matches and non-matches, preserving order in both.
  default Pair<VList<A>, VList<A>> partition(Predicate<? super A> p) {
    var matches = new ArrayList<A>();
    var others = new ArrayList<A>();
    for (var item : this) {
      if (p.test(item)) {
        matches.add(item);
      } else {
        others.add(item);
      }
    }
    return Pair.of(from(matches), from(others));
  }

  /// O(n) - counts elements satisfying `p`.
  default int count(Predicate<? super A> p) {
    int count = 0;
    for (var item : this) {
      if (p.test(item)) {
        count++;
      }
    }
    return count;
  }

  /// O(n) - returns true only if this list contains `item`.
  default boolean contains(A item) {
    for (var x : this) {
      if (Objects.equals(x, item)) {
        return true;
      }
    }
    return false;
  }

  /// O(1) - returns the head wrapped in a [Maybe.Some], or [Maybe.None] on an empty list.
  default Maybe<A> headMaybe() {
    return switch (this) {
      case Cons(var x, _) -> Maybe.of(x);
      case Empty() -> Maybe.none();
    };
  }

  /// O(n) - returns a new VList with elements from {@code this} list in
  /// reverse order.
  default VList<A> reverse() {
    if (isEmpty() || tail().isEmpty()) {
      return this;
    }
    var reversed = VList.<A>empty();
    for (var x : this) {
      reversed = reversed.prepend(x);
    }
    return reversed;
  }

  /// O(n) - folds the list from left to right into a single value of type `B`.
  /// The fold is stack safe.
  default <B> B fold(B initial, BiFunction<B, A, B> f) {
    return foldLeft(initial, f);
  }

  /// O(n) - applies `f(accumulator, element)` from left to right.
  default <B> B foldLeft(B initial, BiFunction<B, A, B> f) {
    B acc = initial;
    for (var x : this) {
      acc = f.apply(acc, x);
    }
    return acc;
  }

  /// O(n) - returns true only if there exists some item in this list
  /// that satisfies the provided predicate {@code p}.
  default boolean exists(Predicate<A> p) {
    for (A element : this) {
      if (p.test(element)) {
        return true;
      }
    }
    return false;
  }

  /// O(n) - returns true on an empty list. Stops at the first counterexample.
  default boolean forall(Predicate<? super A> p) {
    for (var item : this) {
      if (!p.test(item)) {
        return false;
      }
    }
    return true;
  }

  /// O(n) - returns the first item in this list that satisfies `p`, if any.
  default Maybe<A> find(Predicate<A> p) {
    for (var item : this) {
      if (p.test(item)) {
        return Maybe.of(item);
      }
    }
    return Maybe.none();
  }

  /// O(n) - returns the index of the first entry that satisfies `p`.
  default Maybe<Integer> findFirstIndex(Predicate<A> p) {
    var i = 0;
    for (var item : this) {
      if (p.test(item)) {
        return Maybe.of(i);
      }
      i++;
    }
    return Maybe.none();
  }

  /// O(n) - applies `f` from left to right and returns the first nonempty result, if any.
  default <U> Maybe<U> findMap(Function<A, Maybe<U>> f) {
    for (var x : this) {
      var r = f.apply(x);
      if (r.nonEmpty()) {
        return r;
      }
    }
    return Maybe.none();
  }

  /// O(n) - applies `f(element, accumulator)` from right to left without recursion.
  default <B> B foldRight(B initial, BiFunction<A, B, B> f) {
    var stack = new ArrayDeque<A>();
    for (var x : this) {
      stack.push(x);
    }
    B acc = initial;
    while (!stack.isEmpty()) {
      acc = f.apply(stack.pop(), acc);
    }
    return acc;
  }

  /// O(n) - returns a mutable copy of this list.
  default List<A> asMutableList() {
    var result = new ArrayList<A>();
    for (var x : this) {
      result.add(x);
    }
    return result;
  }

  /// O(n) - applies `f` once per element, from left to right.
  default <B> VList<B> map(Function<A, B> f) {
    var buffer = new ArrayList<B>();
    for (var x : this) {
      buffer.add(Objects.requireNonNull(f.apply(x)));
    }
    return from(buffer);
  }

  /// O(n + output size) - applies `f` from left to right and concatenates the results.
  default <B> VList<B> flatMap(Function<A, VList<B>> f) {
    var buffer = new ArrayList<B>();
    for (var x : this) {
      for (var y : f.apply(x)) {
        buffer.add(y);
      }
    }
    return from(buffer);
  }

  /// O(n + output size) - concatenates the inner lists in order.
  static <A> VList<A> flatten(VList<VList<A>> as) {
    return as.flatMap(Function.identity());
  }

  /// O(n) expected - builds a map from pairs. For repeated keys the last value wins.
  static <K, V> VHashMap<K, V> toMap(VList<Pair<K, V>> pairs) {
    return VHashMap.from(pairs);
  }

  /// O(min(n, m)) - pairs corresponding elements up to the end of the shorter list.
  default <B> VList<Pair<A, B>> zip(VList<B> ys) {
    return zipWith(ys, Pair::of);
  }

  /// O(min(n, m)) - combines corresponding elements from left to right.
  default <B, C> VList<C> zipWith(
      VList<B> ys, BiFunction<? super A, ? super B, ? extends C> f) {
    var buffer = new ArrayList<C>();
    var xs = this;
    while (xs instanceof Cons<A> left && ys instanceof Cons<B> right) {
      buffer.add(Objects.requireNonNull(f.apply(left.head(), right.head())));
      xs = left.rest();
      ys = right.rest();
    }
    return from(buffer);
  }

  /// O(n) - maps to pairs and collects each side in input order.
  default <L, R> Pair<VList<L>, VList<R>> unzip(Function<A, Pair<L, R>> f) {
    var left = new ArrayList<L>();
    var right = new ArrayList<R>();
    for (var x : this) {
      var pair = f.apply(x);
      left.add(pair.first());
      right.add(pair.second());
    }
    return Pair.of(from(left), from(right));
  }

  /// O(n) - splits `xs` in half, sharing the right half.
  /// A single element goes on the left. For longer odd lists the right half gets one more.
  static <A> Pair<VList<A>, VList<A>> splitHalf(VList<A> xs) {
    if (xs.isEmpty() || xs.tail().isEmpty()) {
      return Pair.of(xs, empty());
    }
    var right = xs.drop(xs.length() / 2);
    return Pair.of(xs.prefixBefore(right), right);
  }

  /// O(n log n) - returns this list sorted via the passed {@code order}
  /// comparator.
  default VList<A> sortBy(Comparator<? super A> order) {
    return sort(this, order);
  }

  /// O(n log n) - sorts by the extracted keys, preserving order for ties.
  default <B> VList<A> sortBy(
      Function<? super A, ? extends B> key, Comparator<? super B> keyOrder) {
    return VList.sort(this, Comparator.comparing(key, keyOrder));
  }

  /// O(n log n) - sorts the provided list {@code xs} of orderable items
  /// {@code T}.
  static <T extends Comparable<? super T>> VList<T> sort(VList<T> xs) {
    return sort(xs, T::compareTo);
  }

  /// O(n log n) - uses the stable sort on a private copy. The input remains unchanged.
  static <T> VList<T> sort(VList<T> xs, Comparator<? super T> order) {
    if (xs.isEmpty() || xs.tail().isEmpty()) {
      return xs;
    }
    var buffer = xs.asMutableList();
    buffer.sort(order);
    return from(buffer);
  }

  /// O(n) expected - groups by key, preserving input order within each group.
  default <K> VHashMap<K, VList<A>> groupBy(Function<A, K> f) {
    var groups = new HashMap<K, VList<A>>();
    for (var x : this) {
      var key = Objects.requireNonNull(f.apply(x));
      groups.put(key, groups.getOrDefault(key, VList.empty()).prepend(x));
    }
    var result = new VHashMap.Builder<K, VList<A>>();
    for (var group : groups.entrySet()) {
      result.put(group.getKey(), group.getValue().reverse());
    }
    return result.build();
  }

  /// O(1) - returns an iterator starting at the head of this list.
  @Override
  default Iterator<A> iterator() {
    return new VListIter<>(this);
  }

  /// An iterator over the elements of a [VList] from left to right.
  class VListIter<A> implements Iterator<A> {

    private VList<A> cur;

    /// O(1) - starts at the head of `start`.
    public VListIter(VList<A> start) {
      this.cur = start;
    }

    /// O(1) - returns true if another element remains.
    @Override
    public boolean hasNext() {
      return !cur.isEmpty();
    }

    /// O(1) - returns the next element and advances the iterator.
    @Override
    public A next() {
      if (cur instanceof Cons<A> node) {
        cur = node.rest();
        return node.head();
      }
      throw new NoSuchElementException();
    }
  }

  /// O(n + output size) - joins the elements with `sep`.
  default String mkString(String sep) {
    return Utils.mkString(this, sep);
  }

  /// O(n + output size) - joins the elements with `delimiter` between `left` and `right`.
  default String mkString(String left, String delimiter, String right) {
    return Utils.mkString(this, left, delimiter, right);
  }
}
