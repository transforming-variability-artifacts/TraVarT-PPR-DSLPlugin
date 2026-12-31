# PPR-DSL to UVL

The UVL model has one abstract feature for each of the three parts of a PPR-DSL model, `product`, `resource` and `process`. Every element becomes a feature below one of them, with its unique name (the text after `Product`, `Process` or `Resource`), not with the attribute `name`.

Other information, such as costs and the order of processes, is not part of the UVL model. The PPR-DSL does not say how many instances of a resource are possible, so this is not in the UVL model either.

The root is the name of the file. UVL does not allow dots in names, so `truck.dsl` becomes `truck_dsl`. A UVL file with an element that has a dot in its unique name cannot be read.

Both strategies use the same rules. `ROUNDTRIP` also stores [metadata](#metadata). A PPR-DSL model that comes from UVL is [restored](UVLToPprDsl.md#the-way-back) instead.

## Products

1. **Parts:** Only parts become features. A part has the attribute `partialProduct: "true"`, or another part needs it (`requires`, `children` or `implements`). In the second case, there is a warning.
2. **Complete products:** All other products are the complete products that can be built from the parts. They do not become features, but every one of them is a possible configuration.
3. **Mandatory parts:** If all complete products implement the same abstract product, what it requires is mandatory. For example, `Truck1` to `Truck4` implement `Truck`, and `Truck` requires a `Cabin`.

## All Elements

1. **`isAbstract`:** The feature is abstract. It describes something that cannot be built itself, so it needs at least one of its implementations: the features below it become an or group. If an implementation is not below it (see `implements`), there is a constraint instead, `Gripper => R1 | R2`.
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

Every element keeps its feature. If the constraints of an element contradict each other, it is in the UVL model, but it can never be selected.

Some constraints only repeat what others or the tree say. The transformation does not remove them. If you want a smaller model with the same configurations, use the [optimizer](https://github.com/transforming-variability-artifacts/TraVarT/blob/main/docs/Optimizer.md) of TraVarT afterwards. It also creates alternative groups for elements that exclude each other, and can remove the elements that can never be selected. For example, the case study `truck` has 85 constraints after the transformation, and 9 after the optimizer.

## Metadata

Only with `ROUNDTRIP`. Then the model can be transformed back, and the original comes back completely, also costs, inputs, outputs and complete products.

The attribute `pprDsl` stores what is written in the PPR-DSL:

|At|Content|
|---|-------|
|the feature of an element|the element|
|the root|`true`. The attributes `pprDsl1`, `pprDsl2` and so on store everything that is not a feature: the definitions of the attributes, the complete products and the constraints|

For example:

```
features
    truck_dsl {pprDsl true, pprDsl1 'Product "Truck1": { name: "Truck1", requires: ["Tank"] }', abstract true}
        mandatory
            product {abstract true}
                optional
                    Tank {pprDsl 'Product "Tank": { name: "Tank 1", partialProduct: "true" }'}
```

UVL has no single quotes in texts, so `'` is stored as `&apos;`, and `&` as `&amp;`. An element that is used in the PPR-DSL model, but not defined there, has no properties: `Product "X": {}`.

## The Way Back

`ROUNDTRIP` from UVL to PPR-DSL reads the metadata. **If the UVL model was not changed, the PPR-DSL model is the original one.** Only the order of the elements can be different, and comments are lost.

**If the UVL model was changed, it decides:** the new PPR-DSL model has the same configurations as the changed UVL model. The rest stays as it was.

|Change in the UVL model|PPR-DSL model|
|-----------------------|-------------|
|New feature|a new product, process or resource, like the features above it. A new product is a part|
|Deleted feature|the element and all relations to it are removed, also in the complete products and outputs|
|Renamed feature|the element keeps its properties. The other elements only keep the relations that UVL knows, so not in complete products and outputs|
|Moved feature|it implements the feature above it, and no longer the one before|
|Deleted constraint, `A => B`|`A` no longer requires or implements `B`, or no longer has it as an input or resource|
|New constraint, changed group|like in [UVL to PPR-DSL](UVLToPprDsl.md#constraints). Between a process and a product or a resource, it becomes a `Constraint`, not an input|
|Part that is not mandatory any more|the abstract product of all complete products no longer requires it|
|Attribute, `deltaFile 'x'`|the element gets the new value. To change other properties, change the text in `pprDsl`|

The complete products are not checked. After a change, one of them can be a configuration that is not valid any more. The attribute `visibility` is ignored, because it is created again.

If the metadata cannot be read, the transformation stops with an error. `ONE_WAY` ignores the metadata, and transforms the UVL model like any other.
