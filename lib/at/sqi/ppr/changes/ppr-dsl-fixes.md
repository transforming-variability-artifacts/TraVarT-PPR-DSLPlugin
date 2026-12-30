# Fixes for the PPR-DSL library 1.1.0

A model that is written with `AssemblySequenceDslSerializer` cannot be read again with `DslReader`. We tested this with the six models of [cpps-var-case-studies](https://github.com/tuw-qse/cpps-var-case-studies): one cannot be written, and the other five cannot be read again.

The patch `ppr-dsl-fixes.patch` fixes this. With it, all six models are the same after writing and reading, including costs, outputs, attributes and constraints.

## Writing

| Nr | Problem | Fix |
|---|---|---|
| 1 | The elements are written in the random order of a `HashMap`. The reader needs an element before the ones that implement it | Implemented elements first, otherwise the order of the file |
| 2 | `excludes` of a process is written as `requires` | Written as `excludes` |
| 3 | Attributes with another type than `String` or `Number` stop with an error, e.g., `Double` in `chesspiece.dsl` | The value decides how it is written |
| 4 | Empty lists are written as `[]`, which the reader does not accept | Empty lists are left out, and the reader accepts them |
| 5 | Lost without a message: `entityType` of an attribute, `message` of a constraint, `constraints` of an element, `children` of a process | Written |
| 6 | An attribute without a unit gets the unit `"null"` | Left out |
| 7 | Large and small numbers are written like `1.0E10`, which the reader does not accept | Written without exponent |
| 8 | Texts with quotes or line breaks give a file that cannot be read | Stops with a `DslSerializerException` |

## Reading

| Nr | Problem | Fix |
|---|---|---|
| 9 | A process that is required or excluded before its definition becomes a second, empty object, because the wrong one is stored (`ProcessParser`) | Both use the same object |
| 10 | `implements` with an unknown process adds `null` | Error, as for products |
| 11 | `children` of a process is ignored | Read, as for products and resources |
| 12 | Negative numbers are not accepted | Accepted |
| 13 | The order of the elements and attributes in the file is lost | Kept (`LinkedHashMap`) |

## Effects on Programs that Use the Library

- `ConstraintDslSerializer.serializeConstraint` now throws `DslSerializerException`, like the other serializers.
- Every element is written on several lines, as processes were before.
- A process that is only used, but not defined, is now in `getProcesses()`, without a name. For products and resources, this was already the case.

## Apply the Patch

The patch was made with the published sources of version 1.1.0, in the layout of the Maven modules:

```
git checkout v1.1.0
git apply ppr-dsl-fixes.patch
mvn verify
```

It contains the test `AssemblySequenceDslSerializerTest` with 3 tests. The changed classes and these tests were compiled and run against the published jar. The complete Maven build of the library was not possible, because we do not have the repository.

Not changed: a file that ends in the middle of an element is still read without an error, and this element is missing.
