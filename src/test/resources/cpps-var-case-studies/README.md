# Case Studies

The files are unchanged copies from [cpps-var-case-studies](https://github.com/tuw-qse/cpps-var-case-studies): six PPR-DSL models, and the published feature models of the products (`product_*.uvl`), which are the reference for the tests. There is none for `waterfilter`.

In the two models of the water filter, some processes can never be used, because their products contradict each other. In `waterfilter_without_components`, `AssembleCompleteTank_3` uses `CBFilterTankSModule`, but requires `AssembleMountedCAFilterTankSModuleRack1`, which uses `CAFilterTankSModule`. For `AssembleCompleteTank_4` it is the other way round. In `waterfilter`, this affects 13 processes, e.g., `AssembleMountedTank2` uses `Rack1` together with `CompletedFreshwaterTankXL`, which is only possible with `Rack2`. The files are not changed. In the UVL model, these processes are features that can never be selected.

They are described in: K. Meixner, K. Feichtinger, R. Rabiser, S. Biffl: *A Reusable Set of Real-World Product Line Case Studies for Comparing Variability Models in Research and Practice*. SPLC 2021, Volume B, pp. 105-112. https://doi.org/10.1145/3461002.3473946
