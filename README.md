# immutable-structures

Persistent lists, hash maps and hash sets for Java 25+.

```xml
<dependency>
    <groupId>io.github.dtwelch</groupId>
    <artifactId>immutable-structures</artifactId>
    <version>0.1.2</version>
</dependency>
```

```java
import io.github.dt.*;

var squares = VList.range(1, 11).map(x -> x * x);
var sum = squares.filter(x -> x % 2 == 0).foldLeft(0, Integer::sum); // 220
```

`VList` is singly linked. Prepending and taking the tail cost O(1).
Both `length()` and `size()` cost O(n). `VHashMap` and `VHashSet` use a
hash array mapped trie with expected O(1) lookup, insertion and removal.

Stored values are non-null. `Maybe.of(null)` and a null result from `Maybe.map` give `None`.

[Collection reference (two-page PDF)](docs/collections.pdf) ·
[Releasing](docs/releasing.md) · [BSD 3-Clause](LICENSE)
