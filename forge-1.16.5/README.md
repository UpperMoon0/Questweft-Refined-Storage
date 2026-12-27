# Questweft Refined Storage for Forge 1.16.5

Install the matching Questweft core, its FTB dependencies and refinedstorage 1.9.18. This adapter is experimental. Use a separate test world. Publish the core locally first and run `../gradlew build -PquestweftMaven="file://$HOME/.m2/repository"` from this directory.

The native tasks support team links and the core detection scopes. This target registers the following measurements.

- `questweft_refined_storage:online`
- `questweft_refined_storage:devices`
- `questweft_refined_storage:power`
- `questweft_refined_storage:power_capacity`
- `questweft_refined_storage:demand`
- `questweft_refined_storage:patterns`
- `questweft_refined_storage:jobs`

## Stored resources

Use `item_stock` with `minecraft:iron_ingot` or `fluid_stock` with `minecraft:water`. Both require a filter. Match the default untagged variant, including any accessible external storage. The result measures available stock. Transfers can change this total. For a ten-minute reserve set minimum 10000 and duration 12000. Leave the filter empty on all other network tasks.

Link a running controller or an active node. Demand is the network usage reading in FE per tick.
