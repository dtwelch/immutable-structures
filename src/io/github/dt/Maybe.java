package io.github.dt;

import java.util.NoSuchElementException;
import java.util.Objects;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.function.Supplier;

/// An optional value that is either [Some] or [None]. Use [#of(Object)] to convert
/// a nullable reference. A [Some] always holds a non-null value.
public sealed interface Maybe<A> {
  static <T> Maybe<T> of(T value) {
    if (value == null) {
      return none();
    }
    return new Some<>(value);
  }

  @SuppressWarnings("unchecked")
  static <T> Maybe<T> none() {
    return (None<T>) None.Instance;
  }

  /// O(1) - returns the wrapped value if present; otherwise returns `other`.
  default A getOrElse(A other) {
    return switch (this) {
      case Some(var value) -> value;
      case None() -> other;
    };
  }

  /// O(1) - returns the wrapped value if present; otherwise evaluates `supplier`.
  default A getOrElse(Supplier<A> supplier) {
    return switch (this) {
      case Some(var value) -> value;
      case None() -> supplier.get();
    };
  }

  /// O(1) - returns the wrapped value if present; otherwise returns `null`.
  default A orNull() {
    return switch (this) {
      case Some(var value) -> value;
      case None() -> null;
    };
  }

  /// O(1) - returns the wrapped value.
  ///
  /// @throws NoSuchElementException if this is [None].
  A get();

  default boolean isEmpty() {
    return this instanceof Maybe.None<A>;
  }

  default boolean nonEmpty() {
    return this instanceof Maybe.Some<A>;
  }

  default boolean isDefined() {
    return nonEmpty();
  }

  /// O(1) - returns true only if this maybe wraps a value equal to `item`.
  default boolean contains(A item) {
    return switch (this) {
      case Some(var x) -> x.equals(item);
      case None() -> false;
    };
  }

  /// O(1) - returns true if this maybe is empty or if the wrapped value satisfies `p`.
  default boolean forall(Predicate<A> p) {
    return isEmpty() || p.test(this.get());
  }

  /// O(1) - maps `f` over the wrapped value if present. A null result becomes [None].
  default <B> Maybe<B> map(Function<A, B> f) {
    return switch (this) {
      case None() -> none();
      case Some(var x) -> of(f.apply(x));
    };
  }

  /// O(1) - flatmaps `f` over the wrapped value if present.
  default <B> Maybe<B> flatMap(Function<A, Maybe<B>> f) {
    return switch (this) {
      case None() -> none();
      case Some(var x) -> Objects.requireNonNull(f.apply(x));
    };
  }

  /// O(1) - returns true only if this maybe is nonempty and the wrapped value satisfies `p`.
  default boolean exists(Predicate<A> p) {
    return switch (this) {
      case Some(var x) -> p.test(x);
      case None() -> false;
    };
  }

  /// O(1) - applies `f` to the wrapped value if present.
  default void ifPresent(Consumer<? super A> f) {
    if (this instanceof Some(var value)) {
      f.accept(value);
    }
  }

  /// Like [#ifPresent(Consumer)], ignoring the function's return value.
  default <U> void foreach(Function<A, U> f) {
    ifPresent(value -> f.apply(value));
  }

  record None<A>() implements Maybe<A> {
    public static final None<?> Instance = new None<>();

    @Override
    public A get() {
      throw new NoSuchElementException("option is empty");
    }

    @Override
    public String toString() {
      return "None";
    }

    @Override
    public int hashCode() {
      return 1;
    }
  }

  record Some<A>(A value) implements Maybe<A> {
    public Some {
      Objects.requireNonNull(value);
    }

    @Override
    public A get() {
      return value;
    }

    @Override
    public String toString() {
      return "Some(" + value + ")";
    }
  }
}
