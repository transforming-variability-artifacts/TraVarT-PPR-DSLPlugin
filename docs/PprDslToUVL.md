# PPR-DSL to UVL

The UVL model has one abstract feature for each of the three parts of a PPR-DSL model, `product`, `resource` and `process`. Every element becomes a feature below one of them, with its unique name (the text after `Product`, `Process` or `Resource`), not with the attribute `name`.

Other information, such as costs and the order of processes, is not part of the UVL model. The PPR-DSL does not say how many instances of a resource are possible, so this is not in the UVL model either.

These are the rules of the strategy `ONE_WAY`. The strategy `ROUNDTRIP` is not finished yet.

## Products

1. **Parts:** Only parts become features. A part has the attribute `partialProduct: "true"`, or another part needs it (`requires`, `children` or `implements`). In the second case, there is a warning.
2. **Complete products:** All other products are the complete products that can be built from the parts. They do not become features, but every one of them is a possible configuration.
3. **Mandatory parts:** If all complete products implement the same abstract product, what it requires is mandatory. For example, `Truck1` to `Truck4` implement `Truck`, and `Truck` requires a `Cabin`.

## All Elements

1. **`isAbstract`:** The feature is abstract. It describes something that cannot be built itself, so it needs at least one of its implementations: the features below it become an or group, or an alternative group if they exclude each other. If an implementation is not below it (see `implements`), there is a constraint instead, `Gripper => R1 | R2`.
2. **`implements`:** With one element, the feature is placed below it. With several elements, the feature stays below `product`, `resource` or `process`, and requires all of them.
3. **`children`:** A part that implements nothing and is a child of exactly one other part is placed below it.
4. **`requires`** and **`excludes`** become the constraints `A => B` and `A => !B`.
5. **`inputs`** of a process: the process requires these products, `InsertDumper => Dumper`.
6. **`resources`** of a process: the process requires them, `InstallTank => Robots`.
7. **`deltaFile`** becomes an attribute if it is not empty.
8. **Visibility:** Every process has the attribute `visibility`. It contains the input products and the required processes, `'isSelected(Dumper) && isSelected(InsertChassis)'`. For an abstract process, it is `false`. UVL does not evaluate it, the constraints of rules 4 and 5 say the same.

If a name is used twice, the transformation stops with an error.

## Compared to the Published Models

The tests compare the products with the published models of the [case studies](../src/test/resources/cpps-var-case-studies). For `chesspiece`, `shiftfork`, `truck` and `waterfilter_without_components`, both have the same configurations. For `rockerswitch`, the published model has 22,272 configurations, and ours has 21,504. The others have an abstract part without an implementation, e.g., a switch with the part `Off1_3`, which requires a rocker, but without any rocker.

## Constraints

1. The definition becomes the same UVL constraint. `not`, `and`, `or`, `implies` and parentheses are supported.
2. A complete product is replaced by the parts that it requires. For example, `Truck1 implies InstallTank` becomes `Tank => InstallTank`.
3. If a definition cannot be read, or uses an unknown element, the transformation stops with an error.

At the end, constraints and features that are not needed are removed. If the constraints of an element contradict each other, it can never be used. Then it is not in the UVL model, and there is a warning, see [Optimizing Models](https://github.com/transforming-variability-artifacts/TraVarT/blob/main/docs/Optimizer.md).
