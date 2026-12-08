# Selector chains

When a chain of selections (`a.b(x).c.d`) breaks, one selection per line.

A chain always breaks when it does not fit, or when the author broke it before a dot.
A chain always breaks when it does not fit. It also stays broken where the author broke it before a dot, except where a
`never-break` setting joins it while it fits: by default in the enumerators of a `for`
([`selector-chain.in-for`](#selector-chain-in-for)) and in the arguments of a call
([`selector-chain.in-call`](#selector-chain-in-call)), and for the field paths with
[`selector-chain.field-paths = never-break`](#selector-chain-field-paths).
A broken chain has its receiver on the first line and each selection below it, one level in.

Which setting decides whether a chain that fits breaks depends on where the chain is, the first row that matches:

| Where the chain is                                                                                                                    | What decides                                                                                                                                      |
| ------------------------------------------------------------------------------------------------------------------------------------- | ------------------------------------------------------------------------------------------------------------------------------------------------- |
| An argument of a call or a constructor, a tuple element                                                                               | `selector-chain.in-call`                                                                                                                          |
| An enumerator of a `for` (a generator, a guard, a `y = ...`)                                                                          | `selector-chain.in-for`                                                                                                                           |
| A field path (`config.server.port`)                                                                                                   | `selector-chain.field-paths`                                                                                                                      |
| The body after the `=` of a definition or an assignment, or after the `=>` of a lambda, written or put below it                       | `selector-chain.break-at-count`                                                                                                                   |
| Any other body (on the line of its `=` or `=>`, after `then`, `else`, `do`, `yield` or the `=>` of a case), or a statement of a block | `selector-chain.inline-chains`: with `break-at-count` it breaks from `selector-chain.break-at-count` selections, with `keep` it stays on one line |
| Anywhere else: an operand, a condition, a qualifier                                                                                   | Nothing: it breaks only when it does not fit or the author broke it                                                                               |

Wherever it is, a chain of two or more selections breaks when it does not fit, and a chain the author broke before a dot stays broken, unless `selector-chain.in-call`, `selector-chain.in-for` or `selector-chain.field-paths` is `never-break` there and joins it while it fits.
Wherever it is, a chain of two or more selections breaks when it does not fit, and a chain the author broke before a dot
stays broken, unless `selector-chain.in-call`, `selector-chain.in-for` or `selector-chain.field-paths` is `never-break`
there and joins it while it fits.
The receiver decides where the first break goes, and which selections count towards `selector-chain.break-at-count`:

- `selector-chain.package-prefix` and `selector-chain.known-packages`: a package prefix (`java.nio.file.Files`) stays together as the receiver, and its selections do not count.
- `selector-chain.package-prefix` and `selector-chain.known-packages`: a package prefix (`java.nio.file.Files`) stays
  together as the receiver, and its selections do not count.
- `selector-chain.capitalised-receiver`: the first member of a capitalised name, the root of the chain or the end of its
  package prefix (`IO.pure(x)`, `Files.exists(p)`), stays with the receiver, and does not count.
- `selector-chain.receiver-min-length`: the first selection of a root name shorter than it (`v.trim`) stays with the
  receiver, and counts.
## `selector-chain.inline-chains`

**Default:** `keep`.

Whether a chain on the line of its `=` or `=>` breaks at `selector-chain.break-at-count` selections too.

Before:

```scala
val y = xs.map(_ + 1).filter(_ > 0).sum
val averageDiscountedPriceOfInStockItems = inventory.filter(_.inStock).map(_.discountedPrice).sum
```

### `selector-chain.inline-chains = break-at-count`

It breaks like a chain written below the `=`, and goes below it:

```scala
val y =
  xs
    .map(_ + 1)
    .filter(_ > 0)
    .sum
val averageDiscountedPriceOfInStockItems =
  inventory
    .filter(_.inStock)
    .map(_.discountedPrice)
    .sum

// With settings:
//   max-column = 80
//   selector-chain.inline-chains = break-at-count
```

### `selector-chain.inline-chains = keep`

It stays on one line while it fits:

```scala
val y = xs.map(_ + 1).filter(_ > 0).sum
val averageDiscountedPriceOfInStockItems =
  inventory
    .filter(_.inStock)
    .map(_.discountedPrice)
    .sum

// With settings:
//   max-column = 80
//   selector-chain.inline-chains = keep
```

## `selector-chain.break-at-count`

**Default:** `3`.

How many selections make a chain that is a whole body break, even when it fits. The receiver does not count, and the value is at least 2.
How many selections make a chain that is a whole body break, even when it fits. The receiver does not count, and the
value is at least 2.
Before:

```scala
def total =
  xs.filter(_.paid).map(_.amount).sum
```

### `selector-chain.break-at-count = 3`

Three selections break the chain:

```scala
def total =
  xs
    .filter(_.paid)
    .map(_.amount)
    .sum

// With settings:
//   max-column = 80
//   selector-chain.break-at-count = 3
```

### `selector-chain.break-at-count = 4`

Three selections stay on one line, and only four break it:

```scala
def total =
  xs.filter(_.paid).map(_.amount).sum

// With settings:
//   max-column = 80
//   selector-chain.break-at-count = 4
```

A chain inside an operation, an argument or a condition breaks only when it does not fit, or when the author broke it. A chain on the line of its `=` follows `selector-chain.inline-chains`.
A chain inside an operation, an argument or a condition breaks only when it does not fit, or when the author broke it. A
chain on the line of its `=` follows `selector-chain.inline-chains`.
## `selector-chain.in-for`

**Default:** `never-break`.

How a chain breaks in the enumerators of a `for`: the generators (`x <- xs`), the guards (`if ...`) and the value definitions (`y = ...`), and everything they hold. The expression after `yield` and the body after `do` are not enumerators.
How a chain breaks in the enumerators of a `for`: the generators (`x <- xs`), the guards (`if ...`) and the value
definitions (`y = ...`), and everything they hold. The expression after `yield` and the body after `do` are not
enumerators.
A chain there never breaks at `selector-chain.break-at-count` selections, and it always breaks when it does not fit.

Before:

```scala
def names =
  for
    user <- users
      .filter(_.active)
  yield user.name
```

### `selector-chain.in-for = never-break`

A chain the author broke is joined while it fits:

```scala
def names =
  for
    user <- users.filter(_.active)
  yield user.name

// With settings:
//   max-column = 80
//   selector-chain.in-for = never-break
```

### `selector-chain.in-for = keep`

A chain stays broken where the author broke it:

```scala
def names =
  for
    user <- users
              .filter(_.active)
  yield user.name

// With settings:
//   max-column = 80
//   selector-chain.in-for = keep
```

## `selector-chain.in-call`

**Default:** `never-break`.

How a chain breaks in the arguments of a call: the arguments of a call or of a constructor, positional or named, the elements of a tuple, the arguments of an infix application with several of them (`x shouldBe (a, b)`), and everything they hold. The bodies of the lambdas and of the blocks given as arguments are not arguments: a chain there breaks like in any other body.
How a chain breaks in the arguments of a call: the arguments of a call or of a constructor, positional or named, the
elements of a tuple, the arguments of an infix application with several of them (`x shouldBe (a, b)`), and everything
they hold. The bodies of the lambdas and of the blocks given as arguments are not arguments: a chain there breaks like
in any other body.
A chain in an argument never breaks at `selector-chain.break-at-count` selections, and it always breaks when it does not fit.
A chain in an argument never breaks at `selector-chain.break-at-count` selections, and it always breaks when it does not
fit.
Before:

```scala
val s = SignatureParts(
  nameEnd = d
    .name
    .pos
    .end,
)
```

### `selector-chain.in-call = never-break`

A chain the author broke is joined while it fits:

```scala
val s =
  SignatureParts(
    nameEnd = d.name.pos.end,
  )

// With settings:
//   max-column = 80
//   selector-chain.in-call = never-break
```

### `selector-chain.in-call = keep`

A chain stays broken where the author broke it:

```scala
val s =
  SignatureParts(
    nameEnd = d
      .name
      .pos
      .end,
  )

// With settings:
//   max-column = 80
//   selector-chain.in-call = keep
```

## `selector-chain.field-paths`

**Default:** `keep`.

How a chain of field selections only breaks. A field path selects names one after the other on a name, `this` or a placeholder (`config.server.http.port`, `_.server.port`), with no call anywhere: a single argument clause, type argument, operator or lambda (`config.server.http.url()`) makes it a chain like any other.
How a chain of field selections only breaks. A field path selects names one after the other on a name, `this` or a
placeholder (`config.server.http.port`, `_.server.port`), with no call anywhere: a single argument clause, type
argument, operator or lambda (`config.server.http.url()`) makes it a chain like any other.
In the enumerators of a `for` and in the arguments of a call, `selector-chain.in-for` and `selector-chain.in-call` decide instead. A field path always breaks when it does not fit.
In the enumerators of a `for` and in the arguments of a call, `selector-chain.in-for` and `selector-chain.in-call`
decide instead. A field path always breaks when it does not fit.
Before:

```scala
val port =
  config.server.http.port
val host = config
  .server
  .http
  .host
val url =
  config.server.http.url()
```

### `selector-chain.field-paths = never-break`

On one line while it fits, even when the author broke it:

```scala
val port =
  config.server.http.port
val host = config.server.http.host
val url =
  config
    .server
    .http
    .url()

// With settings:
//   max-column = 80
//   selector-chain.field-paths = never-break
```

### `selector-chain.field-paths = keep`

It never breaks at `selector-chain.break-at-count` selections, and stays broken where the author broke it:

```scala
val port =
  config.server.http.port
val host =
  config
    .server
    .http
    .host
val url =
  config
    .server
    .http
    .url()

// With settings:
//   max-column = 80
//   selector-chain.field-paths = keep
```

### `selector-chain.field-paths = break-at-count`

It breaks at `selector-chain.break-at-count` selections like any other chain:

```scala
val port =
  config
    .server
    .http
    .port
val host =
  config
    .server
    .http
    .host
val url =
  config
    .server
    .http
    .url()

// With settings:
//   max-column = 80
//   selector-chain.field-paths = break-at-count
```

## `selector-chain.package-prefix`

**Default:** `keep`.

Whether a package prefix at the start of a chain stays together as its receiver. A package prefix is the run of lowercase names up to the first capitalised one (`java.nio.file.Files`), or the leading names that `selector-chain.known-packages` matches.
Whether a package prefix at the start of a chain stays together as its receiver. A package prefix is the run of
lowercase names up to the first capitalised one (`java.nio.file.Files`), or the leading names that
`selector-chain.known-packages` matches.
Before:

```scala
val a = java.nio.file.Files
  .exists(path)
  .toString

val b = java.nio
  .file.Files
  .exists(path)
  .toString
```

### `selector-chain.package-prefix = always-join`

Always, even when the author broke the line inside the prefix:

```scala
val a =
  java.nio.file.Files
    .exists(path)
    .toString

val b =
  java.nio.file.Files
    .exists(path)
    .toString

// With settings:
//   max-column = 80
//   selector-chain.package-prefix = always-join
//   selector-chain.capitalised-receiver = always-break
```

### `selector-chain.package-prefix = keep`

As `always-join`, unless the author broke the line inside the prefix. The first chain joins its prefix, and the second, broken inside the prefix, breaks like any other selection:
As `always-join`, unless the author broke the line inside the prefix. The first chain joins its prefix, and the second,
broken inside the prefix, breaks like any other selection:
```scala
val a =
  java.nio.file.Files
    .exists(path)
    .toString

val b =
  java
    .nio
    .file
    .Files
    .exists(path)
    .toString

// With settings:
//   max-column = 80
//   selector-chain.package-prefix = keep
//   selector-chain.capitalised-receiver = always-break
```

### `selector-chain.package-prefix = always-break`

The prefix breaks like any other selection:

```scala
val a =
  java
    .nio
    .file
    .Files
    .exists(path)
    .toString

val b =
  java
    .nio
    .file
    .Files
    .exists(path)
    .toString

// With settings:
//   max-column = 80
//   selector-chain.package-prefix = always-break
//   selector-chain.capitalised-receiver = always-break
```

## `selector-chain.known-packages`

**Default:** `[]`.

The packages that start a chain as its package prefix.

The package prefix of a chain is a guess: the run of lowercase names up to the first capitalised one (`java.nio.file.Files`).
The package prefix of a chain is a guess: the run of lowercase names up to the first capitalised one
(`java.nio.file.Files`).
A package listed here replaces the guess for the chains whose leading names it matches, whatever the case of those names.
A package listed here replaces the guess for the chains whose leading names it matches, whatever the case of those
names.
Each entry is a package of dotted segments: a segment matches itself, `*` matches one name and `**` any number of them.

A chain that matches no package keeps the guess.

Before:

```scala
def f =
  com.colofabrix.scala.Files.exists(path).toString

def g =
  com.colofabrix.model.Types.read(x).toList
```

### `selector-chain.known-packages = [com.colofabrix]`

The matched names stay together as the receiver, the selections after them break:

```scala
def f =
  com.colofabrix
    .scala
    .Files
    .exists(path)
    .toString

def g =
  com.colofabrix
    .model
    .Types
    .read(x)
    .toList

// With settings:
//   max-column = 80
//   selector-chain.known-packages = [com.colofabrix]
```

### `selector-chain.known-packages = [com.colofabrix.*]`

One name follows the package, and the selections after it break:

```scala
def f =
  com.colofabrix.scala
    .Files
    .exists(path)
    .toString

def g =
  com.colofabrix.model
    .Types
    .read(x)
    .toList

// With settings:
//   max-column = 80
//   selector-chain.known-packages = [com.colofabrix.*]
```

### `selector-chain.known-packages = [com.**.scala]`

Any number of names follow the package, and a chain whose leading names do not reach a `scala` segment keeps the guess:

```scala
def f =
  com.colofabrix.scala
    .Files
    .exists(path)
    .toString

def g =
  com.colofabrix.model.Types.read(x).toList

// With settings:
//   max-column = 80
//   selector-chain.known-packages = [com.**.scala]
```

## `selector-chain.capitalised-receiver`

**Default:** `always-join`.

Whether the first member selected on a capitalised name stays with it as the receiver.

Before:

```scala
val a = IO.pure(x)
  .map(f)
  .flatMap(g)

val b = IO
  .pure(x)
  .map(f)
```

### `selector-chain.capitalised-receiver = always-join`

Always, even when the author broke the line before its dot:

```scala
val a =
  IO.pure(x)
    .map(f)
    .flatMap(g)

val b =
  IO.pure(x)
    .map(f)

// With settings:
//   max-column = 80
//   selector-chain.capitalised-receiver = always-join
```

### `selector-chain.capitalised-receiver = keep`

As `always-join`, unless the author broke the line before its dot. The first chain joins its member, and the second, broken before it, breaks like any other selection:
As `always-join`, unless the author broke the line before its dot. The first chain joins its member, and the second,
broken before it, breaks like any other selection:
```scala
val a =
  IO.pure(x)
    .map(f)
    .flatMap(g)

val b =
  IO
    .pure(x)
    .map(f)

// With settings:
//   max-column = 80
//   selector-chain.capitalised-receiver = keep
```

### `selector-chain.capitalised-receiver = always-break`

The member breaks like any other selection:

```scala
val a =
  IO
    .pure(x)
    .map(f)
    .flatMap(g)

val b =
  IO
    .pure(x)
    .map(f)

// With settings:
//   max-column = 80
//   selector-chain.capitalised-receiver = always-break
```

## `selector-chain.receiver-min-length`

**Default:** `1`.

The shortest receiver name a chain breaks after. The value is at least 1. A shorter receiver keeps its first selection on its line, and that selection still counts towards `selector-chain.break-at-count`.
The shortest receiver name a chain breaks after. The value is at least 1. A shorter receiver keeps its first selection
on its line, and that selection still counts towards `selector-chain.break-at-count`.
Before:

```scala
val a =
  v.trim.split(",").nonEmpty
val b =
  values.map(_.trim).filter(_.nonEmpty).size
```

### `selector-chain.receiver-min-length = 1`

Every receiver breaks after its name:

```scala
val a =
  v
    .trim
    .split(",")
    .nonEmpty
val b =
  values
    .map(_.trim)
    .filter(_.nonEmpty)
    .size

// With settings:
//   max-column = 80
//   selector-chain.receiver-min-length = 1
```

### `selector-chain.receiver-min-length = 3`

`v` keeps its first selection on its line, and `values` breaks:

```scala
val a =
  v.trim
    .split(",")
    .nonEmpty
val b =
  values
    .map(_.trim)
    .filter(_.nonEmpty)
    .size

// With settings:
//   max-column = 80
//   selector-chain.receiver-min-length = 3
```
