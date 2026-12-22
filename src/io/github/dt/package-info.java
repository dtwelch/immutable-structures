/// Persistent lists, hash maps and hash sets for Java 25+.
///
/// - [VList] keeps elements in order, including duplicates.
/// - [VHashMap] associates each key with a value.
/// - [VHashSet] keeps one copy of each distinct element.
///
/// Updates leave the original collection unchanged. Stored keys and values are non-null.
///
/// In the running times, `n` and `m` are collection sizes and `k` is the number of
/// elements visited. Costs assume constant-time callbacks. Expected costs assume
/// well-distributed hashes.
package io.github.dt;
