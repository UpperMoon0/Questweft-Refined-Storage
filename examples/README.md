# Questweft Refined Storage workshop

Use a disposable world with the [matching dependencies](../README.md). See the [shared chapter imports and native editor captures](https://github.com/UpperMoon0/Questweft/blob/feat/initial-implementation/docs/evidence/pantry/README.md) for the tested builds. The import check covers the task definition and editor display. The loose SNBT files beside this guide are task fragments for manual editing.

For a server-tested chapter, use the [Forge 1.16.5 order trial](../docs/evidence/1.16.5/README.md#install-the-playable-chapter) or the [Forge 1.20.1 foundry](../docs/evidence/1.20.1/README.md#play-the-chapter). These have separate task IDs and dependencies. See the [editor captures and import results](../docs/acceptance.md#editor-and-chapter-evidence).

## Install one chapter

Start once to create the quest book, stop the server and back up the world and configuration. Copy only the entry for your version into the server instance. In single-player use the instance's config folder. Check the existing book for IDs starting with `6150` before copying. Never overwrite quests or reuse IDs already assigned to other tasks.

| Target | Copy | Destination |
|---|---|---|
| Forge 1.12.2 | [Entire 61500000 folder](legacy/61500000) | `config/ftbquests/normal/chapters/` |
| Forge 1.16.5, 1.20.1 and NeoForge 1.21.1 | [6150000000000000.snbt](snbt/6150000000000000.snbt) | `config/ftbquests/quests/chapters/` |
| NeoForge 26.1.2 | [6150000000000000.json5](json5/6150000000000000.json5) | `config/ftbquests/quests/chapters/` |

On Forge 1.12.2 also add `"61500000"` exactly once to the `index` list in `config/ftbquests/normal/chapters/index.snbt`. Preserve the other chapter IDs. If your pack uses another quest mode, replace `normal` with its active folder in both paths. In a fresh instance with no existing chapters, copy the [sample index](legacy/index.snbt) alongside the chapter folder or create it with `{ index: ["61500000"] }`. The chapter folder itself contains `chapter.snbt` and one file per quest. Individual quests need no separate index.

Restart and open the chapter in edit mode. Check the task type `questweft_refined_storage:item_stock`, scope `LINKED`, aggregation `SUM`, minimum 64, duration 100 and zero grace. Give the chapter a display title in the editor if your version uses separate localization. Stop if a task is missing or the server logs a load error. Check dependencies and restore the backup before retrying.

## Play through

Use the Quest Linker on both team placements. Confirm both appear in `/questweft links`. Keep one member online. At 20 TPS, 100 ticks take five seconds.

Link one active disk drive on each of two independent powered networks. Deposit 32 plain iron ingots on each for 100 ticks.

Link two drives on the same network with only 32 iron ingots total. They share one stock reading. To count internal operations, bind the crafter and use internal_craft.

Before completion, unload one linked chunk and check that the timed streak breaks. A rival team without links should get no credit. Repeat with a fresh team after a restart to check that the definitions persisted. Record the build hashes, upstream versions, logs and actual results before adopting the chapter.

## Move between versions

The first task uses legacy `uid` **61500011** and modern `id` **6150000000000011**. Recreate the objective in the destination editor and map references to the saved task IDs. See [fields and migration](https://github.com/UpperMoon0/Questweft/blob/feat/initial-implementation/docs/migration.md) for conversion examples and [ownership](https://github.com/UpperMoon0/Questweft/blob/feat/initial-implementation/docs/scopes.md) for link failures.
