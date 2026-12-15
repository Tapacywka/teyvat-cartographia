<p align="center">
  <img src="https://raw.githubusercontent.com/Tapacywka/teyvat-cartographia/main/.github/images/banner.png" alt="Teyvat Cartographia" width="100%">
</p>

<p align="center">
  <a href="https://modrinth.com/mod/teyvat-cartographia"><img src="https://img.shields.io/modrinth/dt/teyvat-cartographia?style=flat&logo=modrinth&label=modrinth&color=00AF5C" alt="Modrinth downloads"></a>
  <a href="https://www.curseforge.com/minecraft/mc-mods/teyvat-cartographia"><img src="https://img.shields.io/curseforge/dt/1764160?style=flat&logo=curseforge&label=curseforge&color=F16436" alt="CurseForge downloads"></a>
  <a href="https://github.com/Tapacywka/teyvat-cartographia/releases"><img src="https://img.shields.io/github/downloads/Tapacywka/teyvat-cartographia/total?style=flat&logo=github&label=downloads&color=4C9F70" alt="GitHub downloads"></a>
  <img src="https://img.shields.io/badge/side-client-5B8DEF?style=flat" alt="Client side">
  <a href="https://github.com/Tapacywka/teyvat-cartographia/blob/main/LICENSE"><img src="https://img.shields.io/badge/license-MIT-8A8F98?style=flat" alt="MIT license"></a>
</p>

<p align="center">
  <b>A world map and minimap in the spirit of Genshin Impact.</b><br>
  Explore, and the land you see is painted onto the map. Everything else stays under the Fog of War.
</p>

<p align="center">
  <a href="https://modrinth.com/mod/teyvat-cartographia"><img src="https://raw.githubusercontent.com/intergrav/devins-badges/v3/assets/cozy/available/modrinth_vector.svg" alt="Available on Modrinth" height="48"></a>
  <a href="https://www.curseforge.com/minecraft/mc-mods/teyvat-cartographia"><img src="https://raw.githubusercontent.com/intergrav/devins-badges/v3/assets/cozy/available/curseforge_vector.svg" alt="Available on CurseForge" height="48"></a>
  <a href="https://github.com/Tapacywka/teyvat-cartographia/releases"><img src="https://raw.githubusercontent.com/intergrav/devins-badges/v3/assets/cozy/available/github_vector.svg" alt="Available on GitHub" height="48"></a>
</p>

<h2 id="features">✨ Features</h2>

<table>
<tr>
<td width="55%"><img src="https://raw.githubusercontent.com/Tapacywka/teyvat-cartographia/main/.github/images/world-map.jpg" alt="The world map: forested islands and bays you explored, the Fog of War around them"></td>
<td><h3>🗺️ World map</h3>Press <b>M</b> for the land you explored, in the colours of its blocks, with shading and water depth. Pan, zoom from 1/32 to 32, search pins and biomes with <b>Ctrl+F</b>.</td>
</tr>
<tr>
<td width="55%"><img src="https://raw.githubusercontent.com/Tapacywka/teyvat-cartographia/main/.github/images/minimap.jpg" alt="The minimap in the corner over a jungle, with coordinates, biome and the time under it"></td>
<td><h3>🧭 Minimap</h3>Square or round, north up or turning with you, with coordinates, biome and a clock.</td>
</tr>
<tr>
<td width="55%"><img src="https://raw.githubusercontent.com/Tapacywka/teyvat-cartographia/main/.github/images/pin-search.jpg" alt="Searching pins and biomes by name in the pin list"></td>
<td><h3>📍 Pins</h3>Seven types, up to 300 per world. Right-click the map to place one, or press <b>B</b> where you stand. Find any of them by name in the pin list.</td>
</tr>
<tr>
<td width="55%"><img src="https://raw.githubusercontent.com/Tapacywka/teyvat-cartographia/main/.github/images/beam-sparkles.jpg" alt="The beam of light over a tracked pin and the path sparkles"></td>
<td><h3>✨ Tracking</h3>A golden beam of light over the pin, sparkles on the ground and a line on both maps that walks you there, around water and mountains. Or by boat, or straight through the air for elytra.</td>
</tr>
<tr>
<td width="55%"><img src="https://raw.githubusercontent.com/Tapacywka/teyvat-cartographia/main/.github/images/caves.jpg" alt="The world map on a cave layer: the cave around the player, the rest under the Fog of War"></td>
<td><h3>⛏️ Caves</h3>Underground, the map switches to the layer you are in and maps the cave around you. Pins on other layers stay, fainter, with an arrow up or down.</td>
</tr>
<tr>
<td width="55%"><img src="https://raw.githubusercontent.com/Tapacywka/teyvat-cartographia/main/.github/images/radar.jpg" alt="Mobs around the player on the world map as their faces"></td>
<td><h3>📡 Radar</h3>Other players as arrows or their skins' heads, mobs as dots or their faces, on the minimap and the world map, by the cave layer you look at. On servers only players, unless you allow mobs.</td>
</tr>
<tr>
<td width="55%"><img src="https://raw.githubusercontent.com/Tapacywka/teyvat-cartographia/main/.github/images/nether.jpg" alt="The map of The Nether: crimson forest, lava lakes and basalt under its own fog"></td>
<td><h3>🌋 Every dimension</h3>Each dimension gets its own map, The Nether and The End their own Fog of War.</td>
</tr>
<tr>
<td width="55%"><img src="https://raw.githubusercontent.com/Tapacywka/teyvat-cartographia/main/.github/images/settings-checkboxes.jpg" alt="Settings: a box for each place a kind of pin or path shows, with a live preview"></td>
<td><h3>⚙️ Settings</h3>A live preview of whatever you point at; pick where each kind of pin and path shows, box by box. English and Russian.</td>
</tr>
<tr>
<td width="55%"><img src="https://raw.githubusercontent.com/Tapacywka/teyvat-cartographia/main/.github/images/hero-world-map.jpg" alt="The world map with map edges and the world border, far land under the Fog of War"></td>
<td><h3>🧪 Experimental</h3>Off by default: Far land (the outline of unexplored land from the world's generator), soft animated map edges, the world border on the map.</td>
</tr>
</table>

The mod costs at most a few percent of your frame rate: the minimap is redrawn only when it changes, and the map is made on background threads.

<h2 id="installation">📥 Installation</h2>

| Minecraft | Loader | You also need |
|---|---|---|
| 1.21.1, 26.1.2, 26.2, 26.3, 26.4 | [Fabric](https://github.com/FabricMC/fabric-loader) | [Fabric API](https://github.com/FabricMC/fabric-api) and [Actually Amazing Config Screen](https://github.com/Tapacywka/actually-amazing-config-screen) |
| 1.21.1, 26.1.2, 26.2, 26.3, 26.4 | [NeoForge](https://github.com/neoforged/NeoForge) | [Actually Amazing Config Screen](https://github.com/Tapacywka/actually-amazing-config-screen) |

Download the file for your game and loader (`+mc1.21.1-fabric`, `+mc26.4-neoforge` and so on) and Actually Amazing Config Screen for the same game and loader (its settings screen; Prism Launcher, the Modrinth App and the CurseForge App offer it by themselves), put both into `mods/` and press **M** in a world. The mod is client-side only: it works on any server, vanilla or modded, and the server does not need it.

<h2 id="connector">🔌 Sinytra Connector</h2>

On NeoForge, take the NeoForge file. The Fabric file runs there too, through [Sinytra Connector](https://github.com/Sinytra/Connector) with [Forgified Fabric API](https://github.com/Sinytra/ForgifiedFabricAPI) and the Fabric file of Actually Amazing Config Screen (checked on 1.21.1, 26.1.2 and 26.2); [Connector Extras](https://github.com/Sinytra/ConnectorExtras) adds its settings button to NeoForge's mod list.

<h2 id="controls">🎮 Controls</h2>

| Key | What it does |
|---|---|
| **M** | World map (**Esc** or **M** closes it) |
| **N** / **=** / **-** | Minimap on or off, zoom in, zoom out |
| **B** | New pin where you stand |
| **V** | Show the tracked pin and its path again |
| **Z** | Stop tracking |
| On the map | Drag to pan, wheel to zoom, right-click for a new pin, **Ctrl+F** to search, **Space** to come back to you |

Every key can be changed in the game's controls.

<h2 id="compatibility">🧩 Works with</h2>

The map uses colours from block textures, including those from other mods.

**Minecraft 26.4** runs on Fabric and NeoForge with Actually Amazing Config Screen 2.0.0. The minimap, world map and settings passed in-game checks on both loaders. The optional integrations below are still untested on 26.4.

| Mod | What you get | 1.21.1 | 26.1.2 | 26.2 | 26.3 |
|---|---|:-:|:-:|:-:|:-:|
| [Waystones](https://github.com/TwelveIterations/Waystones) | Track stones and reveal regions by activating them | ✅ | ✅ | ✅ | ✅ |
| [Xaero's Minimap](https://modrinth.com/mod/xaeros-minimap) | Import of its waypoints | ✅ | ✅ | ✅ | ✅ |
| [Xaero's World Map](https://modrinth.com/mod/xaeros-world-map) | Import of the explored map | ✅ | ✅ | ✅ | ✅ |
| [Create](https://github.com/Creators-of-Create/Create) | Its railways, stations and trains on the maps | ✅ | ➖ | ➖ | ➖ |
| [Sable](https://github.com/ryanhcode/sable) | Its ships on the radar | ✅ | ➖ | ➖ | ➖ |
| [Vanilla Backport](https://github.com/ItsBlackGear/VanillaBackport) | Its mobs' faces on the radar | ✅ | ➖ | ➖ | ➖ |
| [Tiny Takeover Backport](https://github.com/evanbones/Tiny-Takeover-Backport) | Its mobs' faces on the radar | ✅ | ➖ | ➖ | ➖ |
| [The Aether](https://github.com/The-Aether-Team/The-Aether) | Its own Fog of War over a sea of clouds | ✅ | ➖ | ➖ | ➖ |
| [Mielon's The Sift](https://modrinth.com/mod/mielons-the-sift) | Its own Fog of War, the shimmer of ichor | ✅ | ➖ | ➖ | ➖ |
| [VulkanMod](https://github.com/xCollateral/VulkanMod) (Fabric) | Maps and markers drawn right under Vulkan | ✅ | ✅ | ✅ | ➖ |
| [VulkanMod-Reforged](https://github.com/TrulyRin/VulkanMod-Reforged) (NeoForge) | Maps and markers drawn right under Vulkan | ✅ | ➖ | ➖ | ➖ |
| [Sodium](https://github.com/CaffeineMC/sodium), [Iris](https://github.com/IrisShaders/Iris), [Sodium Extra](https://github.com/FlashyReese/sodium-extra-fabric) | Work together, shaders included | ✅ | ✅ | ✅ | ✅ |
| [Mod Menu](https://github.com/TerraformersMC/ModMenu) | The settings button in its list | ✅ | ✅ | ✅ | ✅ |
| [Sinytra Connector](https://github.com/Sinytra/Connector) | The Fabric file on NeoForge | ✅ | ✅ | ✅ | ➖ |

<h2 id="faq">❓ Questions</h2>

<details>
<summary><b>Does it show the land I have not visited?</b></summary>

By default, the map fills in as you explore. In single player, **Far land** under **Settings > Experimental** can show the outline of unexplored terrain.
</details>

<details>
<summary><b>How do I reveal a region by activating a Waystone?</b></summary>

With Waystones installed, open **Settings > Compatibility > Waystones**. Choose **Natural regions** to reveal small islands together and divide continents into smaller areas. You can also choose **Island** or **Circle**.

- Enable **Map only around stones** to hide explored terrain on the Overworld map and minimap until you activate a stone in that region. Turn it off to see your full explored map again.
- Enable **Land around stones** for a grey preview of the terrain around known stones. **Biome colours** adds colour after activation. Previews require a supported single-player Overworld generator. On servers, activating a stone reveals terrain your client has already seen.
</details>

<details>
<summary><b>Why is my single-player map blank after updating to 2.1.0?</b></summary>

Each save now has a unique ID so a new world cannot inherit the map and pins of a deleted world with the same name. Older maps and pins remain in the `sp_` folders under `teyvatcartographia/` in your game directory. The mod cannot reliably match them to saves, so it leaves them in place. Back up these folders before updating. Keep `teyvatcartographia.uuid` with your world when copying or restoring a save.
</details>

<details>
<summary><b>Where is my map saved?</b></summary>

In `teyvatcartographia/` of your game folder, one map per world or server and per dimension. Pins are in `markers.json` there. They can also be exported to a file from the pin list.
</details>

<details>
<summary><b>Can I make my own theme?</b></summary>

Yes, as a resource pack: colours, icons and the fog live in `assets/teyvatcartographia/themes/<id>/`. Copy the built-in `default` theme from the mod's file and change what you like.
</details>

<h2 id="links">🔗 Links</h2>

- [Report a bug or suggest an idea](https://github.com/Tapacywka/teyvat-cartographia/issues/new/choose) (please attach `logs/latest.log`)
- [Changelog](https://github.com/Tapacywka/teyvat-cartographia/blob/main/CHANGELOG.md)
- [Source code](https://github.com/Tapacywka/teyvat-cartographia): `./gradlew build` (branch `main` for 1.21.1, `mc26` for 26.x)

<sub>MIT License. Icons from Game Icon Pack by Nieobie (CC0). The settings screen is made with [Actually Amazing Config Screen](https://github.com/Tapacywka/actually-amazing-config-screen). A fan-made mod, not affiliated with HoYoverse; no Genshin Impact assets.</sub>
