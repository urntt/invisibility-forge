# Changelog

All notable changes to this project are documented in this file.

The format is based on [Keep a Changelog](https://keepachangelog.com/en/1.1.0/), and this project adheres to [Semantic Versioning](https://semver.org/spec/v2.0.0.html). Each version carries the targeted Minecraft version as build metadata, for example `1.0.0+1.8.9`.

## [Unreleased]

## [1.0.0+1.8.9] - 2026-12-21

### Added

- Show invisible entities on Minecraft 1.8.9 with Forge: drawn translucent, the way vanilla shows invisible teammates, or drawn normally, as if they were not invisible, including their shadows, capes, and other parts. Name tags of invisible entities follow the rules for visible entities. The features match [invisibility](https://github.com/urntt/invisibility) `1.0.0+26.4.1` for Fabric.
- Add an entity filter: a blacklist (the default, empty) or a whitelist of entity types by their 1.8.9 names (for example `ArmorStand`, and `Player` for players), edited on its own screen, which marks unknown entity types in red.
- Players in spectator mode, entities the server does not send, and entities hidden in other ways stay hidden.
- Add a key binding, unbound by default, that toggles the feature and shows the new state on the action bar, and a second one, also unbound, that opens the configuration screen.
- Add a configuration screen built from vanilla widgets, which also opens from the Config button in Forge's mod list, with configuration modes (**Disabled**, **Custom**, and **OneConfig**), the display style and entity filter, separate defaults for singleplayer worlds and allowed servers, reset on world exit or game exit, and multiplayer modes (disabled, whitelist, blacklist) with a server list.
- The feature is off by default and disabled on multiplayer servers until the multiplayer mode allows them.
- Add optional [OneConfig](https://modrinth.com/mod/oneconfig) support for OneConfig 0.2.2, the version for Forge 1.8.9. OneConfig manages the toggle on the mod's card, which is off by default, and the display style and entity filter on the mod's page. It has no defaults, reset rules, or multiplayer settings: once the mod is turned on there, it applies in singleplayer and on every server, and OneConfig profiles take the place of server lists.
- Add English and Simplified Chinese translations.
- Add a mod icon, the same as invisibility's: a figure whose left half is solid and right half faint.
