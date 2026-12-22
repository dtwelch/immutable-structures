package io.github.dt;

import java.util.Arrays;
import java.util.Iterator;
import java.util.Map;
import java.util.NoSuchElementException;
import java.util.Objects;
import java.util.function.BiFunction;
import java.util.function.BiPredicate;
import java.util.function.Function;

/// O(1) expected for lookup, insertion and removal.
///
/// A persistent hash array mapped trie with non-null keys and values.
/// Iteration follows the trie, with no guarantee of insertion or sorted order.
/// Updates copy only the path to the affected key. As with any hash map,
/// keys must have stable equality and hash codes. Keys with identical hashes
/// share a bucket and require a linear scan within that bucket.
///
/// The original implementation was based on Lean 4's persistent hash map.
public final class VHashMap<K, V> implements Iterable<Pair<K, V>> {
  private static final int BITS = 5;
  private static final int WIDTH = 1 << BITS;
  private static final VHashMap<?, ?> Empty = new VHashMap<>(new Branch<>(0, nodes(0), 0));

  private final Branch<K, V> root;

  private VHashMap(Branch<K, V> root) {
    this.root = root;
  }

  private sealed interface Node<K, V> {
    int size();
  }

  private record Entry<K, V>(int hash, K key, V value) implements Node<K, V> {
    @Override
    public int size() {
      return 1;
    }
  }

  // Only keys with the same full 32-bit hash need a linear scan.
  private record Collision<K, V>(Entry<K, V>[] entries) implements Node<K, V> {
    @Override
    public int size() {
      return entries.length;
    }

    int indexOf(Object key) {
      for (int i = 0; i < entries.length; i++) {
        if (key.equals(entries[i].key)) {
          return i;
        }
      }
      return -1;
    }
  }

  // Each level consumes five more hash bits. The bitmap marks occupied slots.
  // Children are packed in slot order, so even a sparse branch is cheap to copy.
  private record Branch<K, V>(int bitmap, Node<K, V>[] children, int size) implements Node<K, V> {
    int index(int bit) {
      return Integer.bitCount(bitmap & (bit - 1));
    }

    Node<K, V> childAt(int bit, int index) {
      if ((bitmap & bit) == 0) {
        return null;
      }
      return children[index];
    }

    // A lone leaf can move up a level. A branch must stay at its own hash offset.
    Node<K, V> compact() {
      if (size == 0) {
        return null;
      }
      if (children.length == 1 && !(children[0] instanceof Branch)) {
        return children[0];
      }
      return this;
    }

    Branch<K, V> replace(int bit, int index, Node<K, V> before, Node<K, V> after) {
      if (before == after) {
        return this;
      }
      if (after == null) {
        return new Branch<>(bitmap ^ bit, without(children, index), size - before.size());
      }
      if (before == null) {
        Node<K, V>[] copy = nodes(children.length + 1);
        System.arraycopy(children, 0, copy, 0, index);
        copy[index] = after;
        System.arraycopy(children, index, copy, index + 1, children.length - index);
        return new Branch<>(bitmap | bit, copy, size + after.size());
      }
      var copy = children.clone();
      copy[index] = after;
      return new Branch<>(bitmap, copy, size - before.size() + after.size());
    }
  }

  @SuppressWarnings("unchecked")
  private static <K, V> Node<K, V>[] nodes(int n) {
    return (Node<K, V>[]) new Node<?, ?>[n];
  }

  private static <T> T[] without(T[] items, int index) {
    var copy = Arrays.copyOf(items, items.length - 1);
    System.arraycopy(items, index + 1, copy, index, copy.length - index);
    return copy;
  }

  private static int slot(int hash, int shift) {
    return (hash >>> shift) & (WIDTH - 1);
  }

  // The hashes differ, so at most seven levels are needed to separate the leaves.
  private static <K, V> Branch<K, V> split(
      int shift, Node<K, V> left, int leftHash, Entry<K, V> right) {
    int a = slot(leftHash, shift);
    int b = slot(right.hash, shift);
    int bitmap = (1 << a) | (1 << b);
    Node<K, V>[] children = nodes(Integer.bitCount(bitmap));
    if (a == b) {
      children[0] = split(shift + BITS, left, leftHash, right);
    } else if (a < b) {
      children[0] = left;
      children[1] = right;
    } else {
      children[0] = right;
      children[1] = left;
    }
    return new Branch<>(bitmap, children, left.size() + 1);
  }

  // All single-key edits take one path. Internally a null missing value means
  // "leave absent", and a null replacement means "remove". Public callbacks
  // must return non-null values.
  private record Edit<K, V>(K key, int hash, V missing, Function<V, V> replace) {
    static <K, V> Edit<K, V> insert(K key, V value) {
      Objects.requireNonNull(value);
      return new Edit<>(key, key.hashCode(), value, _ -> value);
    }

    Branch<K, V> apply(Branch<K, V> branch, int shift) {
      int bit = 1 << slot(hash, shift);
      int i = branch.index(bit);
      var old = branch.childAt(bit, i);
      return branch.replace(bit, i, old, applyToChild(old, shift + BITS));
    }

    Node<K, V> applyToChild(Node<K, V> old, int shift) {
      return switch (old) {
        case null -> {
          if (missing == null) {
            yield null;
          }
          yield new Entry<>(hash, key, missing);
        }
        case Branch<K, V> child -> apply(child, shift).compact();
        case Entry<K, V> e -> {
          if (hash == e.hash && key.equals(e.key)) {
            yield update(e);
          }
          if (missing == null) {
            yield e;
          }
          var added = new Entry<>(hash, key, missing);
          if (hash == e.hash) {
            yield new Collision<>(Utils.arrayOf(e, added));
          }
          yield split(shift, e, e.hash, added);
        }
        case Collision<K, V> c -> updateCollision(c, shift);
      };
    }

    private Entry<K, V> update(Entry<K, V> old) {
      var value = replace.apply(old.value);
      if (value == null) {
        return null;
      }
      if (key == old.key && value == old.value) {
        return old;
      }
      return new Entry<>(hash, key, value);
    }

    private Node<K, V> updateCollision(Collision<K, V> c, int shift) {
      var es = c.entries;
      int oldHash = es[0].hash;
      if (oldHash != hash) {
        if (missing == null) {
          return c;
        }
        return split(shift, c, oldHash, new Entry<>(hash, key, missing));
      }
      int i = c.indexOf(key);
      if (i < 0) {
        if (missing == null) {
          return c;
        }
        var copy = Arrays.copyOf(es, es.length + 1);
        copy[es.length] = new Entry<>(hash, key, missing);
        return new Collision<>(copy);
      }
      var replacement = update(es[i]);
      if (replacement == es[i]) {
        return c;
      }
      if (replacement == null) {
        if (es.length == 2) {
          return es[1 - i];
        }
        return new Collision<>(without(es, i));
      }
      var copy = es.clone();
      copy[i] = replacement;
      return new Collision<>(copy);
    }
  }

  /// O(1) - returns the empty map.
  @SuppressWarnings("unchecked")
  public static <K, V> VHashMap<K, V> empty() {
    return (VHashMap<K, V>) Empty;
  }

  /// O(1) - returns a map with the single binding from `key` to `value`.
  public static <K, V> VHashMap<K, V> singleton(K key, V value) {
    return VHashMap.<K, V>empty().insert(key, value);
  }

  // Bulk construction fills the 32 root slots locally and packs them just once.
  // Only the builder mutates slots. Published roots always have their own array.
  static final class Builder<K, V> {
    private final Node<K, V>[] slots = nodes(WIDTH);
    private int bitmap;

    void put(K key, V value) {
      var edit = Edit.insert(key, value);
      int i = slot(edit.hash, 0);
      slots[i] = edit.applyToChild(slots[i], BITS);
      bitmap |= 1 << i;
    }

    VHashMap<K, V> build() {
      if (bitmap == 0) {
        return empty();
      }
      Node<K, V>[] packed = nodes(Integer.bitCount(bitmap));
      int size = 0;
      int j = 0;
      for (var child : slots) {
        if (child != null) {
          packed[j++] = child;
          size += child.size();
        }
      }
      return new VHashMap<>(new Branch<>(bitmap, packed, size));
    }
  }

  /// O(n) expected - builds a map from pairs. For repeated keys the last value wins.
  @SafeVarargs
  public static <K, V> VHashMap<K, V> of(Pair<K, V>... entries) {
    var result = new Builder<K, V>();
    for (var entry : entries) {
      result.put(entry.first(), entry.second());
    }
    return result.build();
  }

  /// O(n) expected - builds a map from pairs. For repeated keys the last value wins.
  /// Returns a [VHashMap] unchanged in O(1).
  public static <K, V> VHashMap<K, V> from(Iterable<Pair<K, V>> entries) {
    if (entries instanceof VHashMap<K, V> map) {
      return map;
    }
    var result = new Builder<K, V>();
    for (var entry : entries) {
      result.put(entry.first(), entry.second());
    }
    return result.build();
  }

  /// O(n) expected - copies the bindings of `map`.
  public static <K, V> VHashMap<K, V> from(Map<K, V> map) {
    var result = new Builder<K, V>();
    for (var entry : map.entrySet()) {
      result.put(entry.getKey(), entry.getValue());
    }
    return result.build();
  }

  /// O(1) - returns the number of bindings.
  public int size() {
    return root.size;
  }

  /// O(1) - returns true if this map has no bindings.
  public boolean isEmpty() {
    return size() == 0;
  }

  private VHashMap<K, V> withRoot(Branch<K, V> updated) {
    if (updated == root) {
      return this;
    }
    if (updated.size == 0) {
      return empty();
    }
    return new VHashMap<>(updated);
  }

  private VHashMap<K, V> edit(K key, V missing, Function<V, V> replace) {
    return withRoot(new Edit<>(key, key.hashCode(), missing, replace).apply(root, 0));
  }

  /// O(1) expected - inserts a binding or replaces the value for an existing key.
  public VHashMap<K, V> insert(K key, V value) {
    return withRoot(Edit.insert(key, value).apply(root, 0));
  }

  /// O(1) expected - inserts the supplied value if absent. Otherwise combines
  /// the old and supplied values, in that order, e.g. `counts.merge(x, 1, Integer::sum)`.
  public VHashMap<K, V> merge(K key, V value, BiFunction<? super V, ? super V, ? extends V> f) {
    Objects.requireNonNull(value);
    Objects.requireNonNull(f);
    return edit(key, value, old -> Objects.requireNonNull(f.apply(old, value)));
  }

  /// O(1) expected - replaces an existing value with `f(value)`. Skips absent keys.
  public VHashMap<K, V> update(K key, Function<? super V, ? extends V> f) {
    Objects.requireNonNull(f);
    return edit(key, null, old -> Objects.requireNonNull(f.apply(old)));
  }

  /// O(1) expected - removes a key, returning this map if the key is absent.
  public VHashMap<K, V> remove(K key) {
    return edit(key, null, _ -> null);
  }

  /// O(other.size()) expected - adds the bindings in `other`.
  /// For duplicate keys the value in `other` wins.
  public VHashMap<K, V> union(VHashMap<K, V> other) {
    Objects.requireNonNull(other);
    if (isEmpty() || other == this) {
      return other;
    }
    return other.foldLeft(this, VHashMap::insert);
  }

  private Entry<K, V> findEntry(Object key) {
    int hash = key.hashCode();
    var branch = root;
    for (int shift = 0; ; shift += BITS) {
      int index = slot(hash, shift);
      // A full branch already has a child at every slot.
      if (branch.bitmap != -1) {
        int bit = 1 << index;
        if ((branch.bitmap & bit) == 0) {
          return null;
        }
        index = branch.index(bit);
      }
      switch (branch.children[index]) {
        case Branch<K, V> child -> branch = child;
        case Entry<K, V> e -> {
          if (hash == e.hash && key.equals(e.key)) {
            return e;
          }
          return null;
        }
        case Collision<K, V> c -> {
          if (hash != c.entries[0].hash) {
            return null;
          }
          int i = c.indexOf(key);
          if (i < 0) {
            return null;
          }
          return c.entries[i];
        }
      }
    }
  }

  /// O(1) expected - returns the stored value or None.
  public Maybe<V> lookup(K key) {
    var e = findEntry(key);
    if (e == null) {
      return Maybe.none();
    }
    return Maybe.of(e.value);
  }

  /// O(1) expected - returns the stored value.
  ///
  /// @throws IllegalArgumentException if the key is absent.
  public V lookupUnsafe(K key) {
    var e = findEntry(key);
    if (e == null) {
      throw new IllegalArgumentException("key not found");
    }
    return e.value;
  }

  /// O(1) expected - returns the stored value, or `defaultVal` if the key is absent.
  public V lookupOrElse(K key, V defaultVal) {
    var e = findEntry(key);
    if (e == null) {
      return defaultVal;
    }
    return e.value;
  }

  /// O(1) expected - returns the stored key and value for an equal key, or None.
  public Maybe<Pair<K, V>> lookupMapEntry(K key) {
    var e = findEntry(key);
    if (e == null) {
      return Maybe.none();
    }
    return Maybe.of(Pair.of(e.key, e.value));
  }

  /// O(1) expected - returns true if this map contains a binding for `key`.
  public boolean contains(K key) {
    return findEntry(key) != null;
  }

  /// O(n) - calls `f(accumulator, key, value)` in iteration order.
  public <U> U foldLeft(U initial, Function3<U, K, V, U> f) {
    return fold(root, initial, f);
  }

  /// O(n) - folds in iteration order, with the function first.
  public <U> U foldLeft(Function3<U, K, V, U> f, U initial) {
    return foldLeft(initial, f);
  }

  private static <K, V, U> U fold(Node<K, V> node, U acc, Function3<U, K, V, U> f) {
    switch (node) {
      case Entry<K, V> e -> acc = f.apply(acc, e.key, e.value);
      case Branch<K, V> branch -> {
        for (var child : branch.children) {
          acc = fold(child, acc, f);
        }
      }
      case Collision<K, V> c -> {
        for (var e : c.entries) {
          acc = f.apply(acc, e.key, e.value);
        }
      }
    }
    return acc;
  }

  /// O(n) - transforms each value without rehashing the keys.
  public <U> VHashMap<K, U> mapValues(Function<? super V, ? extends U> f) {
    if (isEmpty()) {
      return empty();
    }
    return new VHashMap<>(mapBranch(root, f));
  }

  /// O(n) - same as [#mapValues(Function)].
  public <U> VHashMap<K, U> map(Function<V, U> f) {
    return mapValues(f);
  }

  private static <K, V, U> Branch<K, U> mapBranch(
      Branch<K, V> branch, Function<? super V, ? extends U> f) {
    Node<K, U>[] mapped = nodes(branch.children.length);
    for (int i = 0; i < mapped.length; i++) {
      mapped[i] = switch (branch.children[i]) {
        case Entry<K, V> e -> new Entry<>(e.hash, e.key, Objects.requireNonNull(f.apply(e.value)));
        case Branch<K, V> child -> mapBranch(child, f);
        case Collision<K, V> c -> {
          Entry<K, U>[] entries = Utils.newArrayLike(c.entries, c.size());
          for (int j = 0; j < entries.length; j++) {
            var e = c.entries[j];
            entries[j] = new Entry<>(e.hash, e.key, Objects.requireNonNull(f.apply(e.value)));
          }
          yield new Collision<>(entries);
        }
      };
    }
    return new Branch<>(branch.bitmap, mapped, branch.size);
  }

  /// O(n) - keeps matching bindings and shares unchanged branches.
  public VHashMap<K, V> filter(BiPredicate<? super K, ? super V> p) {
    return withRoot(filterBranch(root, p));
  }

  /// O(n) - same as [#filter(BiPredicate)].
  public VHashMap<K, V> filterFor(BiPredicate<K, V> p) {
    return filter(p);
  }

  private static <K, V> Branch<K, V> filterBranch(
      Branch<K, V> branch, BiPredicate<? super K, ? super V> p) {
    var children = branch.children;
    int bitmap = branch.bitmap;
    int remaining = bitmap;
    int count = 0;
    int size = 0;
    for (var child : branch.children) {
      int bit = Integer.lowestOneBit(remaining);
      remaining ^= bit;
      var kept = switch (child) {
        case Entry<K, V> e when p.test(e.key, e.value) -> e;
        case Entry<K, V> _ -> null;
        case Branch<K, V> b -> filterBranch(b, p).compact();
        case Collision<K, V> c -> filterCollision(c, p);
      };
      if (kept != child && children == branch.children) {
        children = children.clone();
      }
      if (kept == null) {
        bitmap ^= bit;
      } else {
        if (children != branch.children) {
          children[count] = kept;
        }
        count++;
        size += kept.size();
      }
    }
    if (children == branch.children) {
      return branch;
    }
    if (count != children.length) {
      children = Arrays.copyOf(children, count);
    }
    return new Branch<>(bitmap, children, size);
  }

  private static <K, V> Node<K, V> filterCollision(
      Collision<K, V> c, BiPredicate<? super K, ? super V> p) {
    var kept = c.entries.clone();
    int count = 0;
    for (var e : c.entries) {
      if (p.test(e.key, e.value)) {
        kept[count++] = e;
      }
    }
    if (count == c.size()) {
      return c;
    }
    return switch (count) {
      case 0 -> null;
      case 1 -> kept[0];
      default -> new Collision<>(Arrays.copyOf(kept, count));
    };
  }

  /// O(n) - returns the keys as an immutable set.
  public VHashSet<K> keySet() {
    return VHashSet.fromMap(mapValues(_ -> Unit.Instance));
  }

  /// O(n) - returns values in iteration order, including duplicates.
  public VList<V> values() {
    return collect(root.children, VList.empty(), (_, v) -> v);
  }

  /// O(n) - returns bindings in iteration order.
  public VList<Pair<K, V>> toList() {
    return collect(root.children, VList.empty(), Pair::of);
  }

  VList<K> keyList() {
    return collect(root.children, VList.empty(), (k, _) -> k);
  }

  // Prepend in reverse trie order so we need only the final list nodes.
  private static <K, V, T> VList<T> collect(
      Node<K, V>[] nodes, VList<T> result, BiFunction<K, V, T> project) {
    for (int i = nodes.length - 1; i >= 0; i--) {
      result = switch (nodes[i]) {
        case Entry<K, V> e -> result.prepend(project.apply(e.key, e.value));
        case Branch<K, V> b -> collect(b.children, result, project);
        case Collision<K, V> c -> collect(c.entries, result, project);
      };
    }
    return result;
  }

  /// O(1) - returns an iterator over the bindings in trie order.
  @Override
  public Iterator<Pair<K, V>> iterator() {
    return new TrieIterator<>(Pair::of);
  }

  Iterator<K> keyIterator() {
    return new TrieIterator<>((k, _) -> k);
  }

  // One array and cursor for each level, plus one for a full hash collision.
  // Project directly to keys for set iteration to avoid allocating temporary pairs.
  private final class TrieIterator<T> implements Iterator<T> {
    private static final int LEVELS = (Integer.SIZE + BITS - 1) / BITS + 1;
    @SuppressWarnings("unchecked")
    private final Node<K, V>[][] path = (Node<K, V>[][]) new Node<?, ?>[LEVELS][];
    private final int[] positions = new int[LEVELS];
    private final BiFunction<K, V, T> project;
    private int depth;
    private Entry<K, V> next;

    TrieIterator(BiFunction<K, V, T> project) {
      this.project = project;
      path[0] = root.children;
      advance();
    }

    private void advance() {
      while (depth >= 0) {
        if (positions[depth] == path[depth].length) {
          depth--;
          continue;
        }
        switch (path[depth][positions[depth]++]) {
          case Entry<K, V> e -> {
            next = e;
            return;
          }
          case Branch<K, V> b -> path[++depth] = b.children;
          case Collision<K, V> c -> path[++depth] = c.entries;
        }
        positions[depth] = 0;
      }
      next = null;
    }

    @Override
    public boolean hasNext() {
      return next != null;
    }

    @Override
    public T next() {
      if (next == null) {
        throw new NoSuchElementException();
      }
      var item = project.apply(next.key, next.value);
      advance();
      return item;
    }
  }

  /// Branches and collision buckets, unused slots, extra colliding keys and maximum depth.
  public record Stats(int numNodes, int numNull, int numCollisions, int maxDepth) {}

  /// O(n) - counts branches, unused slots and collisions and finds the maximum depth.
  public Stats stats() {
    class Counter {
      int nodes, unused, collisions, maxDepth;

      void visit(Branch<K, V> branch, int depth) {
        nodes++;
        unused += WIDTH - branch.children.length;
        maxDepth = Math.max(maxDepth, depth);
        for (var child : branch.children) {
          if (child instanceof Branch<K, V> b) {
            visit(b, depth + 1);
          } else if (child instanceof Collision<K, V> c) {
            nodes++;
            collisions += c.size() - 1;
            maxDepth = Math.max(maxDepth, depth + 1);
          }
        }
      }
    }
    var counter = new Counter();
    counter.visit(root, 1);
    return new Stats(counter.nodes, counter.unused, counter.collisions, counter.maxDepth);
  }

  /// O(n + output size) - joins the bindings with `delimiter`.
  public String mkString(String delimiter) {
    return Utils.mkString(this, delimiter);
  }

  /// O(n + output size) - joins the bindings with `delimiter` between `left` and `right`.
  public String mkString(String left, String delimiter, String right) {
    return Utils.mkString(this, left, delimiter, right);
  }

  /// O(n + output size) - lists the bindings in iteration order.
  @Override
  public String toString() {
    return mkString("VHashMap(", ", ", ")");
  }

  /// O(n) expected - checks that both maps have the same bindings.
  @Override
  public boolean equals(Object o) {
    if (this == o) {
      return true;
    }
    if (!(o instanceof VHashMap<?, ?> other) || size() != other.size()) {
      return false;
    }
    for (var pair : this) {
      var found = other.findEntry(pair.first());
      if (found == null || !pair.second().equals(found.value)) {
        return false;
      }
    }
    return true;
  }

  /// O(n) - sums the hash codes of the bindings.
  @Override
  public int hashCode() {
    int h = 0;
    for (var e : this) {
      h += e.first().hashCode() ^ e.second().hashCode();
    }
    return h;
  }
}
