# Galactic Factory

A space-themed factory mod for **Minecraft 1.21.1** with **NeoForge 21.1**. Pull stardust from the sky, run animated machines, hold a living star inside a multiblock and keep everything in one storage network that crafts for you.

![Meteor Crushers, Plasma Furnaces and Gravity Presses working on one network](docs/images/factory.jpg)

[Download](https://github.com/Adrianhenrrique/galactic-factory/releases) · [CurseForge](https://www.curseforge.com/minecraft/mc-mods/galactic-factory) · [Changelog](CHANGELOG.md) · [Português](#português)

> **Beta:** back up your world before installing or updating.

## What it adds

- **Production line:** six machines take raw stardust to a Galactic Core. Place them side by side and each one hands its product to the next. Three levels, upgrade cards and sides you set on a 3D preview.
- **Star Chamber:** a 5x5x5 multiblock with a hologram that shows what to build. The star grows from a protostar to a black hole.
- **Storage and autocrafting:** no limit of item types, orders with live progress, stock levels and priorities. The Star Weaver also works with machines from other mods.
- **Storage Link:** chests, barrels, drawers and tanks of any mod join the network without moving a single item.
- **Liquids:** the same network stores, crafts, imports and exports liquids, with tanks from 64 up to a million buckets.
- **Wireless:** antennas join distant networks, even across dimensions. The Star Controller opens your terminal from anywhere, also from a Curios slot.
- **Items with any data:** enchanted, worn, named or full. The terminal groups versions of the same item, and the search finds enchantments and contents.
- **Constellation Armor:** four pieces with 14 stars and 16 modules to choose from: flight, stars that orbit you and shoot, a black hole that sends arrows back, a rewind that undoes your death and more. Certain modules together wake up a constellation, and you pick the colors, the wings and the aura. The full set unlocks a dash of light and a burst of stars.
- **Constellation Pickaxe, Sword and Bow:** tools that take modules like the armor and share its energy. Dig a whole vein at once, throw waves of light, jump behind an enemy or make it rain arrows.
- **Dwarf Star Reactor:** a 15x15x15 multiblock with three rings around a white dwarf. It builds itself from your inventory, makes up to 150,000 FE/t in the safe range, and asks you to balance power and cooling.
- **Abandoned Star Observatory:** a structure in the End, guarded by the Star Guardian.
- **The sky:** meteor showers, star geodes, a telescope with constellations and an elevator to orbit.
- **Galactic Codex:** an illustrated in-game book with 97 quests, drawn as constellations.

| | |
|---|---|
| ![Star Guardian](docs/images/guardian.jpg) | ![Abandoned Star Observatory](docs/images/observatory.jpg) |
| ![Crafting terminal](docs/images/terminal.jpg) | ![Live crafting progress](docs/images/crafting.jpg) |
| ![Drawers and chests from other mods on the network](docs/images/storage-link.jpg) | ![Base in the Nether linked by an antenna](docs/images/nether.jpg) |

## Install

Put the same `.jar` in the `mods` folder of **both the server and every client**. You need NeoForge 21.1 for Minecraft 1.21.1.

**Optional:** JEI, Jade, KubeJS, Curios and Iris shaders. The mod works without them.

## Build

With JDK 21:

```
./gradlew build
```

On Windows, use `gradlew.bat build` or double-click `COMPILAR.bat`, which also downloads Java 21. The jar goes to `build/libs/`.

## For servers and modpacks

You can use it in any modpack. Speed, energy, ores, the boss and wireless are in `config/fabrica_galactica-server.toml`, and quest rewards in `config/fabrica_galactica-quests.json`. Recipes, star fuel, liquids and quests are data files, so datapacks and KubeJS can change them. See [`exemplo-kubejs.js`](exemplo-kubejs.js).

## Bugs and ideas

Open an [issue](https://github.com/Adrianhenrrique/galactic-factory/issues) with the mod version, the NeoForge version, the steps to repeat the problem and the log.

## Português

Mod de fábrica com tema de galáxia para **Minecraft 1.21.1** com **NeoForge 21.1**. Você puxa poeira das estrelas, monta uma linha de máquinas animadas, prende uma estrela viva em um multibloco e guarda tudo em uma rede que fabrica sozinha, inclusive com máquinas, baús e gavetas de outros mods.

- **Instalar:** coloque o mesmo `.jar` na pasta `mods` do servidor e de cada jogador.
- **Guia completo:** [linha de produção, rede, configuração, missões e receitas](docs/GUIA.md).
- **Idioma:** o mod aparece em português quando o jogo está em português. Dá para trocar na engrenagem de qualquer máquina.

## License

[MIT](LICENSE). You can modify it and publish your own version, as long as you keep the notice that credits KING_SLEIDER.
