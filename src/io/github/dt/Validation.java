package io.github.dt;

import java.util.ArrayList;
import java.util.Objects;
import java.util.function.BiFunction;
import java.util.function.Function;

/// A validation that is either [Success] or [Failure].
///
/// As in the Flix compiler, combining validations accumulates errors in input order.
/// A [Result] stops at the first error.
///
/// @param <T> the type of some successfully computed result.
/// @param <E> the type of errors that are accumulated.
public sealed interface Validation<T, E> {
  record Success<T, E>(T t) implements Validation<T, E> {
    public Success {
      Objects.requireNonNull(t);
    }

    @Override
    public String toString() {
      return "Success(" + t + ")";
    }

    @Override
    public VList<E> errors() {
      return VList.empty();
    }
  }

  record Failure<T, E>(VList<E> errors) implements Validation<T, E> {
    public Failure {
      Objects.requireNonNull(errors);
    }

    @Override
    public String toString() {
      return "Failure(" + errors + ")";
    }
  }

  /// O(1) - converts this validation to a [Result].
  default Result<T, VList<E>> toResult() {
    return switch (this) {
      case Validation.Success(var t) -> Result.ok(t);
      case Validation.Failure(var errors) -> Result.err(errors);
    };
  }

  VList<E> errors();

  // Cache the two parameter-independent empty successes.
  final class Lazy {

    private Lazy() {}

    private static final Validation<?, ?> SuccessNil = new Success<>(VList.of());

    private static final Validation<?, ?> SuccessNone = new Success<>(Maybe.none());
  }

  @SuppressWarnings("unchecked")
  static <T, E> Validation<VList<T>, E> successNil() {
    return (Validation<VList<T>, E>) Lazy.SuccessNil;
  }

  @SuppressWarnings("unchecked")
  static <T, E> Validation<Maybe<T>, E> successNone() {
    return (Validation<Maybe<T>, E>) Lazy.SuccessNone;
  }

  static <T, E> Validation<T, E> success(T value) {
    return new Validation.Success<>(value);
  }

  /// O(1) - creates a [Failure] containing the single given `error`.
  static <T, E> Validation<T, E> fail(E error) {
    return Validation.fail(VList.of(error));
  }

  static <T, E> Validation<T, E> fail(VList<E> errors) {
    return new Validation.Failure<>(errors);
  }

  /// Collects successes or all errors in input order.
  static <T, E> Validation<VList<T>, E> sequence(Iterable<Validation<T, E>> xs) {
    return traverse(xs, Function.identity());
  }

  /// O(n + number of errors) - visits every input once, preserving error order.
  static <T, S, E> Validation<VList<S>, E> traverse(
      Iterable<T> xs, Function<T, Validation<S, E>> f) {
    var values = new ArrayList<S>();
    var errors = new ArrayList<E>();
    // A failure can have an empty error list.
    boolean failed = false;
    for (var x : xs) {
      switch (f.apply(x)) {
        case Success(var value) -> {
          if (!failed) {
            values.add(value);
          }
        }
        case Failure(var es) -> {
          if (!failed) {
            failed = true;
            values.clear();
          }
          es.forEach(errors::add);
        }
      }
    }
    if (failed) {
      return fail(VList.from(errors));
    }
    return success(VList.from(values));
  }

  static <T, S, E> Validation<Maybe<S>, E> traverseOpt(
      Maybe<T> o, Function<T, Validation<S, E>> f) {
    return switch (o) {
      case Maybe.None() -> successNone();
      case Maybe.Some(var x) ->
          switch (f.apply(x)) {
            case Success(var t) -> success(Maybe.of(t));
            case Failure(var errs) -> fail(errs);
          };
    };
  }

  /// O(1) - flattens a nested validation while preserving any accumulated errors.
  private static <U, E> Validation<U, E> flatten(Validation<Validation<U, E>, E> t1) {
    return switch (t1) {
      case Success(var result) -> result;
      case Failure(VList<E> errors) -> Validation.fail(errors);
    };
  }

  /// O(1 + combined-error-size) - applies a validated function to a validated value.
  private static <T1, U, E> Validation<U, E> ap(
      Validation<Function<T1, U>, E> f, Validation<T1, E> t1) {
    return switch (f) {
      case Success(var g) -> mapN(t1, g);
      case Failure(var errors) -> fail(errors.append(t1.errors()));
    };
  }

  /// O(1) - curries `f`.
  static <T1, T2, T3> Function<T1, Function<T2, T3>> curry(BiFunction<T1, T2, T3> f) {
    return (T1 t1) -> (T2 t2) -> f.apply(t1, t2);
  }

  /// O(1) - curries `f`.
  static <T1, T2, T3, T4> BiFunction<T1, T2, Function<T3, T4>> curry(Function3<T1, T2, T3, T4> f) {
    return (T1 t1, T2 t2) -> (T3 t3) -> f.apply(t1, t2, t3);
  }

  /// O(1) - curries `f`.
  static <T1, T2, T3, T4, T5> Function3<T1, T2, T3, Function<T4, T5>> curry(
      Function4<T1, T2, T3, T4, T5> f) {
    return (T1 t1, T2 t2, T3 t3) -> (T4 t4) -> f.apply(t1, t2, t3, t4);
  }

  /// O(1) - curries `f`.
  static <T1, T2, T3, T4, T5, T6> Function4<T1, T2, T3, T4, Function<T5, T6>> curry(
      Function5<T1, T2, T3, T4, T5, T6> f) {
    return (T1 t1, T2 t2, T3 t3, T4 t4) -> (T5 t5) -> f.apply(t1, t2, t3, t4, t5);
  }

  /// O(1) - curries `f`.
  static <T1, T2, T3, T4, T5, T6, T7> Function5<T1, T2, T3, T4, T5, Function<T6, T7>> curry(
      Function6<T1, T2, T3, T4, T5, T6, T7> f) {
    return (T1 t1, T2 t2, T3 t3, T4 t4, T5 t5) -> (T6 t6) -> f.apply(t1, t2, t3, t4, t5, t6);
  }

  /// O(1 + cost(f)) - maps `f` over `t1`.
  static <T1, U, E> Validation<U, E> mapN(Validation<T1, E> t1, Function<T1, U> f) {
    return switch (t1) {
      case Success(var v1) -> success(f.apply(v1));
      case Failure(var errors) -> fail(errors);
    };
  }

  /// O(1 + combined-error-size + cost(f)) - maps `f` over `t1` and `t2`.
  static <T1, T2, U, E> Validation<U, E> mapN(
      Validation<T1, E> t1, Validation<T2, E> t2, BiFunction<T1, T2, U> f) {
    return ap(mapN(t1, curry(f)), t2);
  }

  /// O(1 + combined-error-size + cost(f)) - maps `f` over `t1`, `t2`, and `t3`.
  static <T1, T2, T3, U, E> Validation<U, E> mapN(
      Validation<T1, E> t1,
      Validation<T2, E> t2,
      Validation<T3, E> t3,
      Function3<T1, T2, T3, U> f) {
    return ap(mapN(t1, t2, curry(f)), t3);
  }

  /// O(1 + combined-error-size + cost(f)) - maps `f` over `t1`, `t2`, `t3`, and `t4`.
  static <T1, T2, T3, T4, U, E> Validation<U, E> mapN(
      Validation<T1, E> t1,
      Validation<T2, E> t2,
      Validation<T3, E> t3,
      Validation<T4, E> t4,
      Function4<T1, T2, T3, T4, U> f) {
    return ap(mapN(t1, t2, t3, curry(f)), t4);
  }

  /// O(1 + combined-error-size + cost(f)) - maps `f` over `t1`, `t2`, `t3`, `t4`, and `t5`.
  static <T1, T2, T3, T4, T5, U, E> Validation<U, E> mapN(
      Validation<T1, E> t1,
      Validation<T2, E> t2,
      Validation<T3, E> t3,
      Validation<T4, E> t4,
      Validation<T5, E> t5,
      Function5<T1, T2, T3, T4, T5, U> f) {
    return ap(mapN(t1, t2, t3, t4, curry(f)), t5);
  }

  /// O(1 + combined-error-size + cost(f)) - maps `f` over `t1`, `t2`, `t3`, `t4`, `t5`, and `t6`.
  static <T1, T2, T3, T4, T5, T6, U, E> Validation<U, E> mapN(
      Validation<T1, E> t1,
      Validation<T2, E> t2,
      Validation<T3, E> t3,
      Validation<T4, E> t4,
      Validation<T5, E> t5,
      Validation<T6, E> t6,
      Function6<T1, T2, T3, T4, T5, T6, U> f) {
    return ap(mapN(t1, t2, t3, t4, t5, curry(f)), t6);
  }

  /// O(1 + cost(f)) - flatmaps `f` over `t1`.
  static <T1, U, E> Validation<U, E> flatMapN(
      Validation<T1, E> t1, Function<T1, Validation<U, E>> f) {
    return switch (t1) {
      case Success(var v1) -> Objects.requireNonNull(f.apply(v1));
      case Failure(var errors) -> fail(errors);
    };
  }

  /// O(1 + combined-error-size + cost(f)) - flatmaps `f` over `t1` and `t2`.
  static <T1, T2, U, E> Validation<U, E> flatMapN(
      Validation<T1, E> t1, Validation<T2, E> t2, BiFunction<T1, T2, Validation<U, E>> f) {
    return flatten(ap(mapN(t1, curry(f)), t2));
  }

  /// O(1 + combined-error-size + cost(f)) - flatmaps `f` over `t1`, `t2`, and `t3`.
  static <T1, T2, T3, U, E> Validation<U, E> flatMapN(
      Validation<T1, E> t1,
      Validation<T2, E> t2,
      Validation<T3, E> t3,
      Function3<T1, T2, T3, Validation<U, E>> f) {
    return flatten(ap(mapN(t1, t2, curry(f)), t3));
  }

  /// O(1 + combined-error-size + cost(f)) - flatmaps `f` over `t1`, `t2`, `t3`, and `t4`.
  static <T1, T2, T3, T4, U, E> Validation<U, E> flatMapN(
      Validation<T1, E> t1,
      Validation<T2, E> t2,
      Validation<T3, E> t3,
      Validation<T4, E> t4,
      Function4<T1, T2, T3, T4, Validation<U, E>> f) {
    return flatten(ap(mapN(t1, t2, t3, curry(f)), t4));
  }

  /// O(1 + combined-error-size + cost(f)) - flatmaps `f` over `t1`, `t2`, `t3`, `t4`, and `t5`.
  static <T1, T2, T3, T4, T5, U, E> Validation<U, E> flatMapN(
      Validation<T1, E> t1,
      Validation<T2, E> t2,
      Validation<T3, E> t3,
      Validation<T4, E> t4,
      Validation<T5, E> t5,
      Function5<T1, T2, T3, T4, T5, Validation<U, E>> f) {
    return flatten(ap(mapN(t1, t2, t3, t4, curry(f)), t5));
  }

  /// O(1 + combined-error-size + cost(f)) - flatmaps `f` over `t1`, `t2`, `t3`, `t4`, `t5`, and `t6`.
  static <T1, T2, T3, T4, T5, T6, U, E> Validation<U, E> flatMapN(
      Validation<T1, E> t1,
      Validation<T2, E> t2,
      Validation<T3, E> t3,
      Validation<T4, E> t4,
      Validation<T5, E> t5,
      Validation<T6, E> t6,
      Function6<T1, T2, T3, T4, T5, T6, Validation<U, E>> f) {
    return flatten(ap(mapN(t1, t2, t3, t4, t5, curry(f)), t6));
  }

  /// Folds from left to right, stopping at the first failure.
  static <In, Out, E> Validation<Out, E> fold(
      Iterable<In> xs, Out zero, BiFunction<Out, In, Validation<Out, E>> f) {
    var acc = Objects.requireNonNull(zero);
    for (var x : xs) {
      var next = f.apply(acc, x);
      switch (next) {
        case Success(var value) -> acc = value;
        case Failure(_) -> {
          return next;
        }
      }
    }
    return success(acc);
  }
}
