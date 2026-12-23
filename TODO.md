# TODO

[<PRIORITY>][<TYPE>] <description>

## Next

* [HIGH][TASK] Compat213 can avoid enforcing braces for single-expression bodies (but keep
  consistency of branches)
* [HIGH][FEAT] Support special comments tags (NOTE/FIXME/TODO) and align text in them
* [MED][FEAT] Add option to align end-of-line comments
* [MED][FEAT] Add an option to align while ignoring max line width
* [MED][FEAT] Add option to align inside a call site ()

* [HIGH][BUG] Dixtra seems to not touch `inline` code. `inline match` should be formatted like `match`
  and so on with all other constructs:
```
final inline def derived[A](using inline m: Mirror.Of[A]): UrlParamsEncoder[A] =
  inline m match
    case s: Mirror.SumOf[A] => deriveSumType(using s)
    case p: Mirror.ProductOf[A] => deriveProductType(using p)
```
