# PPR-DSL to UVL

The UVL model has one abstract feature for each of the three parts of a PPR-DSL model, `product`, `resource` and `process`. Every element becomes a feature below one of them, with its unique name (the text after `Product`, `Process` or `Resource`), not with the attribute `name`.

These are the rules of the strategy `ONE_WAY`. The strategy `ROUNDTRIP` is not finished yet.

## Products

1. **Parts:** Only parts become features. A part has the attribute `partialProduct: "true"`, or another part needs it (`requires`, `children` or `implements`). In the second case, there is a warning.
2. **Complete products:** All other products are the complete products that can be built from the parts. They do not become features, but every one of them is a possible configuration.
3. **Mandatory parts:** If all complete products implement the same abstract product, what it requires is mandatory. For example, `Truck1` to `Truck4` implement `Truck`, and `Truck` requires a `Cabin`.

## All Elements

1. **`isAbstract`:** The feature is abstract.
2. **`implements`:** With one element, the feature is placed below it. With several elements, the feature stays below `product`, `resource` or `process`, and requires all of them.
3. **`children`:** A part that implements nothing and is a child of exactly one other part is placed below it.
4. **`requires`** and **`excludes`** become the constraints `A => B` and `A => !B`.
5. **`resources`** of a process: the process requires them, `InstallTank => Robots`.
6. **`deltaFile`** becomes an attribute if it is not empty.

If a name is used twice, the transformation stops with an error.

## Constraints

1. The definition becomes the same UVL constraint. `not`, `and`, `or`, `implies` and parentheses are supported.
2. A complete product is replaced by the parts that it requires. For example, `Truck1 implies InstallTank` becomes `Tank => InstallTank`.
3. If a definition cannot be read, or uses an unknown element, the transformation stops with an error.

At the end, constraints and features that are not needed are removed, see [Optimizing Models](https://github.com/transforming-variability-artifacts/TraVarT/blob/main/docs/Optimizer.md).
