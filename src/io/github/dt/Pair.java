package io.github.dt;

import java.util.Objects;
import java.util.function.Function;

/// An immutable pair of non-null values.
public record Pair<T, U>(T first, U second) {
  public Pair {
    Objects.requireNonNull(first);
    Objects.requireNonNull(second);
  }

  public static <A, B> Pair<A, B> of(A a, B b) {
    return new Pair<>(a, b);
  }

  /// O(1) - maps the first component of this pair via `f`.
  public <R> Pair<R, U> mapFirst(Function<T, R> f) {
    return new Pair<>(f.apply(first), second);
  }

  /// O(1) - maps the second component of this pair via `g`.
  public <R> Pair<T, R> mapSecond(Function<U, R> g) {
    return new Pair<>(first, g.apply(second));
  }

  @Override
  public String toString() {
    return "(" + first + ", " + second + ")";
  }
}
