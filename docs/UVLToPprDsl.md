# UVL to PPR-DSL

Every feature of the UVL model becomes a product of the PPR-DSL model that is a part (`partialProduct: "true"`). These are the rules of the strategy `ONE_WAY`. For a model that was written in UVL, `ROUNDTRIP` uses the same rules, but its metadata is not finished yet. A model that was written in the PPR-DSL is [restored](PprDslToUVL.md#the-way-back).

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

For each of these points there is a warning.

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
