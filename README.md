# PPR-DSL plugin for TraVarT

This plugin adds the Product-Process-Resource Domain-Specific Language (PPR-DSL) to the TraVarT ecosystem. The PPR-DSL describes the products of a production system, the processes that produce them, and the resources that the processes need.

## State

The plugin is being updated to the current version of [TraVarT](https://github.com/transforming-variability-artifacts/TraVarT):

|Part|State|
|----|-----|
|Reading PPR-DSL files|works, tested with six [case studies](src/test/resources/cpps-var-case-studies)|
|PPR-DSL to UVL|not finished, the result can be wrong or missing|
|UVL to PPR-DSL|not finished, `ONE_WAY` stops with an error|
|Writing PPR-DSL files|not finished, not every written file can be read again|

A product that is only used, but not defined in the file, is added to the model without a message.

## Build

The plugin needs Java 21, Maven, and `travart-core`:

```
git clone https://github.com/transforming-variability-artifacts/TraVarT.git
mvn -f TraVarT/pom.xml install -DskipTests
mvn verify
```

The plugin is then in `target/ppr-dsl-plugin-0.1.0-SNAPSHOT-plugin.jar`.

## PPR-DSL library

The plugin uses the PPR-DSL library of TU Wien (`ppr-dsl` and `ppr-model`, version 1.1.0) to read and write files. It is not on Maven Central, so its files are stored in `lib/`, and `pom.xml` declares this folder as a Maven repository.

**Alternative: the server of TU Wien.** The files in `lib/` are unchanged copies from there. To use the server instead, replace the repository in `pom.xml` with:

```xml
<repository>
	<id>cdl-sqi</id>
	<url>https://cdl-sqi.ifs.tuwien.ac.at/artifactory/libs-release</url>
</repository>
```

The folder `lib/` is then not needed, but the build only works while the server can be reached.

**For an update,** look for a new version [on the server](https://cdl-sqi.ifs.tuwien.ac.at/artifactory/libs-release/at/sqi/ppr/). Version 1.1.0 of 8 February 2023 was the newest one on 30 December 2026. Add the `jar`, the `pom` and their `sha1` files of `ppr-dsl` and `ppr-model`, and the `pom` of `ppr-parent`, to `lib/at/sqi/ppr`, change the version in `pom.xml`, and delete the old folders.

## Licence

The plugin is licensed under the [Mozilla Public License 2.0](LICENSE), like TraVarT. The PPR-DSL library in `lib/` is licensed under the [Apache License 2.0](lib/at/sqi/ppr/LICENSE). Both licences are also in the jar of the plugin.
