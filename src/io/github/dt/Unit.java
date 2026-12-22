package io.github.dt;

/// A singleton value used when only presence matters.
///
/// This is mainly useful as the internal value type for [VHashSet].
public enum Unit {
  Instance;

  @Override
  public String toString() {
    return "()";
  }
}
