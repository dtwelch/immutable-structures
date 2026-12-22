package io.github.dt;

import java.util.Iterator;
import java.util.Objects;
import java.util.function.BiFunction;
import java.util.function.Function;
import java.util.function.Predicate;

/// O(1) expected for membership, insertion and removal.
///
/// A persistent set of non-null elements. Iteration follows the underlying
/// [VHashMap], with no guarantee of insertion or sorted order.
public final class VHashSet<T> implements Iterable<T> {

  private static final VHashSet<?> Empty = new VHashSet<>(VHashMap.empty());

  private final VHashMap<T, Unit> hashMap;

  VHashSet(VHashMap<T, Unit> m) {
    this.hashMap = m;
  }

  /// O(1) - returns the empty set.
  @SuppressWarnings("unchecked")
  public static <A> VHashSet<A> empty() {
    return (VHashSet<A>) Empty;
  }

  /// O(1) - returns a set containing only `x`.
  public static <A> VHashSet<A> of(A x) {
    return VHashSet.<A>empty().insert(x);
  }

  /// O(1) - returns a set of the given elements, ignoring duplicates.
  public static <A> VHashSet<A> of(A e1, A e2) {
    return VHashSet.<A>empty().insert(e1).insert(e2);
  }

  /// O(1) - returns a set of the given elements, ignoring duplicates.
  public static <A> VHashSet<A> of(A e1, A e2, A e3) {
    return VHashSet.<A>empty().insert(e1).insert(e2).insert(e3);
  }

  /// O(1) - returns a set of the given elements, ignoring duplicates.
  public static <A> VHashSet<A> of(A e1, A e2, A e3, A e4) {
    return VHashSet.<A>empty().insert(e1).insert(e2).insert(e3).insert(e4);
  }

  /// O(1) - returns a set of the given elements, ignoring duplicates.
  public static <A> VHashSet<A> of(A e1, A e2, A e3, A e4, A e5) {
    return VHashSet.<A>empty().insert(e1).insert(e2).insert(e3).insert(e4).insert(e5);
  }

  /// O(n) expected - returns the set of distinct elements in `es`.
  @SafeVarargs
  public static <A> VHashSet<A> of(A... es) {
    var result = new VHashMap.Builder<A, Unit>();
    for (var e : es) {
      result.put(e, Unit.Instance);
    }
    return fromMap(result.build());
  }

  /// O(n) expected - collects the distinct elements of `xs`.
  /// Returns a [VHashSet] unchanged in O(1).
  public static <A> VHashSet<A> from(Iterable<A> xs) {
    if (xs instanceof VHashSet<A> set) {
      return set;
    }
    var result = new VHashMap.Builder<A, Unit>();
    for (var e : xs) {
      result.put(e, Unit.Instance);
    }
    return fromMap(result.build());
  }

  static <A> VHashSet<A> fromMap(VHashMap<A, Unit> map) {
    if (map.isEmpty()) {
      return empty();
    }
    return new VHashSet<>(map);
  }

  private VHashSet<T> withMap(VHashMap<T, Unit> updated) {
    if (updated == hashMap) {
      return this;
    }
    return fromMap(updated);
  }

  /// O(1) expected - adds an element.
  public VHashSet<T> insert(T item) {
    return withMap(hashMap.insert(item, Unit.Instance));
  }

  /// O(1) expected - removes an element, sharing unchanged branches.
  public VHashSet<T> remove(T item) {
    return withMap(hashMap.remove(item));
  }

  /// O(1) - returns true if this set is empty.
  public boolean isEmpty() {
    return hashMap.isEmpty();
  }

  /// O(n) - stops at the first match.
  public boolean exists(Predicate<T> p) {
    for (var item : this) {
      if (p.test(item)) {
        return true;
      }
    }
    return false;
  }

  /// O(n) - stops at the first counterexample. True for the empty set.
  public boolean forall(Predicate<T> p) {
    return !exists(p.negate());
  }

  /// O(other.size()) expected - combines the elements of both sets.
  public VHashSet<T> union(VHashSet<T> other) {
    if (isEmpty()) {
      return Objects.requireNonNull(other);
    }
    return withMap(hashMap.union(other.hashMap));
  }

  /// O(min(n, m)) expected - excludes all elements of `other`.
  /// A small exclusion set only touches the affected paths.
  public VHashSet<T> difference(VHashSet<T> other) {
    if (this == other) {
      return empty();
    }
    if (other.size() <= size() / 2) {
      return other.foldLeft(this, VHashSet::remove);
    }
    return filter(x -> !other.contains(x));
  }

  /// O(1) expected - tests membership.
  public boolean contains(T item) {
    return hashMap.contains(item);
  }

  /// O(n) - returns the first match in iteration order, or None.
  public Maybe<T> find(Predicate<T> p) {
    for (var x : this) {
      if (p.test(x)) {
        return Maybe.of(x);
      }
    }
    return Maybe.none();
  }

  /// O(n) expected - transforms each element once. Equal results occur only once.
  public <R> VHashSet<R> map(Function<? super T, ? extends R> f) {
    var result = new VHashMap.Builder<R, Unit>();
    for (var item : this) {
      result.put(f.apply(item), Unit.Instance);
    }
    return fromMap(result.build());
  }

  /// O(n) - returns the elements satisfying `p`.
  public VHashSet<T> filter(Predicate<? super T> p) {
    return withMap(hashMap.filter((x, _) -> p.test(x)));
  }

  /// O(n) - visits each element once, in iteration order.
  public <B> B foldLeft(B initial, BiFunction<B, T, B> f) {
    return hashMap.foldLeft(initial, (acc, x, _) -> f.apply(acc, x));
  }

  /// O(n + r) expected - applies `f` to each element and unions the resulting sets.
  /// Here `r` is the sum of their sizes before taking the union.
  public <R> VHashSet<R> flatMap(Function<T, VHashSet<R>> f) {
    return foldLeft(VHashSet.<R>empty(), (acc, x) -> acc.union(f.apply(x)));
  }

  /// O(n) expected - checks whether every element also belongs to `other`.
  public boolean subsetOf(VHashSet<T> other) {
    return this == other || (size() <= other.size() && forall(other::contains));
  }

  /// O(n) - returns the elements in iteration order.
  public VList<T> toList() {
    return hashMap.keyList();
  }

  /// O(1) - returns the number of elements in this set.
  public int size() {
    return hashMap.size();
  }

  /// O(1) - returns an iterator over the elements in trie order.
  @Override
  public Iterator<T> iterator() {
    return hashMap.keyIterator();
  }

  /// O(n) expected - checks that both sets have the same elements.
  @Override
  public boolean equals(Object o) {
    return o instanceof VHashSet<?> other && hashMap.equals(other.hashMap);
  }

  /// O(n) - sums the hash codes of the elements.
  @Override
  public int hashCode() {
    var h = 0;
    for (var e : this) {
      h += e.hashCode();
    }
    return h;
  }

  /// O(n + output size) - joins the elements with `delimiter`.
  public String mkString(String delimiter) {
    return Utils.mkString(this, "", delimiter, "");
  }

  /// O(n + output size) - joins the elements with `delimiter` between `left` and `right`.
  public String mkString(String left, String delimiter, String right) {
    return Utils.mkString(this, left, delimiter, right);
  }

  /// O(n + output size) - lists the elements in iteration order.
  @Override
  public String toString() {
    return mkString("Set(", ", ", ")");
  }
}
