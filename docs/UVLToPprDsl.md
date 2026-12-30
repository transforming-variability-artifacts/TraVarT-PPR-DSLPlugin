# UVL to PPR-DSL

Every feature of the UVL model becomes a product of the PPR-DSL model that is a part (`partialProduct: "true"`). Both strategies use the same rules. `ROUNDTRIP` also stores [metadata](#metadata), so that the UVL model can be restored. A UVL model that comes from the PPR-DSL is [restored](PprDslToUVL.md#the-way-back) instead.

The PPR-DSL model has the same configurations as the UVL model, except for the points in [Not Working](#not-working).

## Example

```
features
    Car
        mandatory
            Body
        alternative
            Petrol
            Electric
        optional
            Radio
constraints
    Radio => Electric
```

becomes (without the lines `name`, `isAbstract` and `partialProduct`):

```
Product "Car": { requires: ["Body"] }
Product "Body": { implements: ["Car"] }
Product "Petrol": { implements: ["Car"], excludes: ["Electric"] }
Product "Electric": { implements: ["Car"], excludes: ["Petrol"] }
Product "Radio": { implements: ["Car"], requires: ["Electric"] }
Product "Car_product": { requires: ["Car", "Body"] }
Constraint "C1": { definition: "Car, Petrol, Electric -> Car implies Petrol or Electric" }
```

## The Complete Product

A PPR-DSL model describes parts and the complete products that are built from them. A UVL model has no complete products, only rules for valid configurations. So the transformation adds **one abstract complete product**, `<root>_product`. It requires the root and all features that are mandatory below it, so everything that is in every configuration.

**Why no list of all complete products?** The older version of this plugin searched for valid configurations and wrote each one as a complete product.

||One abstract product (this version)|List of complete products (older version)|
|-|-----|-----|
|Large models|one product more than features|the number of configurations can double with each optional feature, so only a sample is possible|
|Meaning|the parts and constraints describe all configurations|a sample looks like the complete list, but is not|
|Result|always the same|depends on the sample|

**What this means for the use of the file:** A tool that needs concrete complete products, for example to plan their production, does not find any. They must be added by hand, as products with `partialProduct: "false"` that implement `<root>_product` and require their parts.

There are also no processes and resources. The names of the features do not say what they are, so features of a process or a resource also become products.

## Features and Groups

|UVL|PPR-DSL|
|---|-------|
|Feature|`Product`, a part. The name of the feature is the unique name and the attribute `name`|
|Feature below another feature|`implements: ["Parent"]`|
|`mandatory`|the parent requires the feature|
|`optional`|nothing more|
|`or`|a constraint, `Parent implies A or B`|
|`alternative`|like `or`, and the features exclude each other|
|`[l..u]`|constraints for the minimum and the maximum. For `[2..3]` of the features A, B, C and D: `Parent implies A or B or C` for each three of them, and `not (A and B and C and D)`|
|`abstract`|`isAbstract: true`, if the feature has no features below it, or always needs one of them|

An abstract product of the PPR-DSL always needs an implementation. If an abstract feature has only one `or` or `alternative` group, the constraint of the group is therefore not needed. If an abstract feature can be selected without a feature below it, `isAbstract: true` would remove valid configurations. Then the product is not abstract, and there is a warning.

## Constraints

|UVL|PPR-DSL|
|---|-------|
|`A => B`|`requires` of the product A|
|`A => !B`|`excludes` of the product A|
|all others|a `Constraint` with `not`, `and`, `or`, `implies` and parentheses. The names that are used are in front of the arrow, `A, B, C -> A and B implies C`|
|`A <=> B`|`(A implies B) and (B implies A)`|

## Attributes

An attribute of a feature becomes an attribute of the product. The PPR-DSL defines each attribute once, with one type (`String`, `Number` or `Boolean`). A feature without the attribute has no value for it. Numbers are written with a decimal point, `3` becomes `3.0`.

## Not Working

For each of these points there is a warning. With `ROUNDTRIP`, the way back restores all of them, but the PPR-DSL does not check the constraints.

|UVL|Result|
|---|------|
|Constraints with numbers, texts or attributes, `A.cost > 5`|left out, so some wrong configurations are possible|
|Constraints with a feature that is called `and`, `or`, `not` or `implies`, or has `->` in its name|left out as well. `requires` and `excludes` work|
|A large group with a cardinality that needs more than 4,000 constraints|the minimum or the maximum is left out, so some wrong configurations are possible|
|Abstract features that can be selected alone|the products are not abstract|
|Feature types, `Integer Speed`|lost, the product can only be used or not|
|Feature cardinalities, `Wheel cardinality [1..4]`|lost, the product exists once|
|Attributes with a list or other attributes as value, or with quotation marks or line breaks|lost|
|Attributes with a name that the PPR-DSL uses, such as `name` or `requires`|lost|
|An attribute with different types, for example a number in one feature and a text in another|only the values with the type of the first feature are kept|

## Metadata

Only with `ROUNDTRIP`. Three attributes of the products store what the PPR-DSL does not have:

|Attribute|At|Content|
|---------|---|-------|
|`uvlFeature`|every part|the feature as it is written in UVL, without the features below it|
|`uvlGroup`|every part, except for the root|the group. `2.1 or Car` is the first feature of the second group below `Car`, which is an `or` group|
|`uvlConstraints`|the root|all constraints, also the ones that the PPR-DSL cannot express|

For example:

```
Product "Car": { ..., uvlConstraints: "Radio => Speed > 100", uvlFeature: "Car {cost 2}" }
Product "Radio": { ..., implements: ["Car"], uvlFeature: "Radio", uvlGroup: "1.1 optional Car" }
```

The PPR-DSL has no double quotes and no line breaks in texts, so they are stored as `&quot;` and `&#10;`, and `&` as `&amp;`.

## The Way Back

`ROUNDTRIP` from PPR-DSL to UVL reads the metadata. **If the PPR-DSL model was not changed, the UVL model is the original one.** Only these points are different: the `namespace` and comments are lost, a constraint that occurs twice is written once, and a constraint that was an attribute of a feature is below `constraints`.

**If the PPR-DSL model was changed, it decides:** the new UVL model has the same configurations as the changed PPR-DSL model. The rest stays as it was.

|Change in the PPR-DSL model|UVL model|
|---------------------------|---------|
|New part|a new optional feature below the part that it implements, or below the root|
|Deleted part|the feature and its constraints are removed. The features below it must implement something else, otherwise they are below the root|
|Renamed part|the feature keeps its place and its properties. Its constraints are created from the PPR-DSL. Constraints that the PPR-DSL cannot express are lost, with a warning|
|`implements` another part|the feature is moved, and it is optional there|
|Deleted `requires`, `excludes` or `Constraint`|the constraint is removed. If it belongs to a group, the features become optional, or the group becomes an `or` group|
|New `requires`, `excludes` or `Constraint`|a new constraint, see [PPR-DSL to UVL](PprDslToUVL.md)|
|Attributes and `isAbstract`|the feature gets the new value|

**A UVL model has no processes, resources and concrete complete products.** If the PPR-DSL model has new ones, or if `<root>_product` no longer requires the root, it is not a UVL model any more. Then there is a warning, and it is transformed like every other [PPR-DSL model](PprDslToUVL.md), with metadata for the way back. Nothing is lost, but the original groups are only in the metadata.
