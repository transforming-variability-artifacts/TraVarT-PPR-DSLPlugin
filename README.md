# PPR-DSL plugin for TraVarT

This plugin adds the Product-Process-Resource Domain-Specific Language (PPR-DSL) to the TraVarT ecosystem. The PPR-DSL describes the products of a production system, the processes that produce them, and the resources that the processes need.

## State

The plugin works with the current version of [TraVarT](https://github.com/transforming-variability-artifacts/TraVarT):

|Part|State|
|----|-----|
|Reading PPR-DSL files|works, tested with six [case studies](src/test/resources/cpps-var-case-studies)|
|PPR-DSL to UVL|works, see [the rules](docs/PprDslToUVL.md)|
|UVL to PPR-DSL|works, see [the rules](docs/UVLToPprDsl.md)|
|Round trip|works in both directions. With the strategy `ROUNDTRIP`, the result contains metadata ([in UVL](docs/PprDslToUVL.md#metadata), [in the PPR-DSL](docs/UVLToPprDsl.md#metadata)), so that the original can be restored. `ONE_WAY` writes no metadata|
|Writing PPR-DSL files|works, tested with the same files: after writing and reading, they are the same|

A product that is only used, but not defined in the file, is added to the model by the PPR-DSL library.

## Differences to the Papers

The rules are based on the [papers](#publications), but differ in these points:

|Point|Papers|This plugin|
|-----|------|-----------|
|Result|separate models for products, processes and resources: feature models, or a decision model for the processes, and constraints between them|one UVL model with all three|
|Products and processes|the constraints between the models can also link a product to its process, `Pipe2 => InsertPipe2`|only a process requires its input products, `InsertPipe2 => Pipe2`, because this is what `inputs` in the PPR-DSL says. So a product can be selected without its processes. The other direction would force all processes of a product, even if one is enough|
|Visibility of a process|hides the process in the configurator until its products and processes are selected|an attribute, and constraints with the same meaning|
|UVL to PPR-DSL|valid configurations are searched, and each one is written as a complete product|one abstract complete product with everything that is always needed. The parts and constraints describe the configurations, see [the reasons](docs/UVLToPprDsl.md#the-complete-product)|
|Abstract elements|not always with an implementation|always with at least one implementation, see [the comparison](docs/PprDslToUVL.md#compared-to-the-published-models)|

## Build

The plugin needs Java 21, Maven, and `travart-core`:

```
git clone https://github.com/transforming-variability-artifacts/TraVarT.git
mvn -f TraVarT/pom.xml install -DskipTests
mvn verify
```

The plugin is then in `target/ppr-dsl-plugin-0.1.0-SNAPSHOT-plugin.jar`.

## PPR-DSL library

The plugin uses the PPR-DSL library of TU Wien (`ppr-dsl` and `ppr-model`) to read and write files. It is not on Maven Central, so its files are stored in `lib/`, and `pom.xml` declares this folder as a Maven repository.

**Our version:** `1.1.0-travart1` is not an official version. It is version 1.1.0 of TU Wien with [our fixes](lib/at/sqi/ppr/changes/ppr-dsl-fixes.md), because files that were written with version 1.1.0 cannot be read again. The [patch](lib/at/sqi/ppr/changes/ppr-dsl-fixes.patch) contains all changes. The jars are the published ones, only the changed classes were compiled again. As soon as TU Wien publishes a version with the fixes, the plugin will use it.

**Alternative: the server of TU Wien.** It has the official versions. Version 1.1.0 of 8 February 2023 was the newest one [there](https://cdl-sqi.ifs.tuwien.ac.at/artifactory/libs-release/at/sqi/ppr/) on 30 December 2026. With it, reading works, but writing does not. To use the server, replace the repository in `pom.xml` with the following one, and change the version of `ppr-dsl` and `ppr-model`:

```xml
<repository>
	<id>cdl-sqi</id>
	<url>https://cdl-sqi.ifs.tuwien.ac.at/artifactory/libs-release</url>
</repository>
```

The folder `lib/` is then not needed, but the build only works while the server can be reached.

**For an update,** add the `jar`, the `pom` and their `sha1` files of `ppr-dsl` and `ppr-model`, and the `pom` of `ppr-parent`, to `lib/at/sqi/ppr`, change the version in `pom.xml`, and delete the old folders.

## Contributors

Information about the contributors can be found [here](CONTRIBUTORS.md).

## Licence

The plugin is licensed under the [Mozilla Public License 2.0](LICENSE), like TraVarT. The PPR-DSL library in `lib/` is licensed under the [Apache License 2.0](lib/at/sqi/ppr/LICENSE). Both licences are also in the jar of the plugin.

## Publications

1. **The first transformation of the PPR-DSL:** K. Feichtinger, K. Meixner, R. Rabiser, S. Biffl: [Variability Transformation from Industrial Engineering Artifacts: An Example in the Cyber-Physical Production Systems Domain](https://doi.org/10.1145/3382026.3425770), SPLC 2020
2. **Products, processes and resources together:** K. Meixner, K. Feichtinger, H. S. Fadhlillah, S. Greiner, H. Marcher, R. Rabiser, S. Biffl: [Variability Modeling of Products, Processes, and Resources in Cyber-Physical Production Systems Engineering](https://doi.org/10.1016/j.jss.2024.112007), Journal of Systems and Software, 2024
3. **The case studies of the tests:** K. Meixner, K. Feichtinger, R. Rabiser, S. Biffl: [A Reusable Set of Real-World Product Line Case Studies for Comparing Variability Models in Research and Practice](https://doi.org/10.1145/3461002.3473946), SPLC 2021
