# AGENTS.md

Instructions for AI coding agents working in this repository. `CLAUDE.md` imports this file, so keep all agent guidance here.

## Project

`invisibility` is a client-side [Forge](https://files.minecraftforge.net/) mod for Minecraft: Java Edition 1.8.9 that lets the player see invisible entities: drawn translucent, the way vanilla shows invisible teammates, or drawn normally, as if they were not invisible.

It is the 1.8.9 Forge counterpart of [urntt/invisibility](https://github.com/urntt/invisibility), the Fabric mod for current Minecraft versions, and its first version ports the behavior of invisibility `1.0.0+26.4.1`. The build, layout, configuration screen, OneConfig integration, tests, and CI follow [urntt/nojumpdelay-forge](https://github.com/urntt/nojumpdelay-forge), the 1.8.9 Forge counterpart of urntt/nojumpdelay. Consult those repositories for the intended behavior and keep the mods consistent where they overlap; their code targets a different loader or mod, so port the logic rather than copying files.

## Project decisions

These decisions are settled. Do not deviate from them without the user's explicit approval.

### Minecraft and toolchain

- The only target is Minecraft 1.8.9 with Forge 11.15.1.2318, the final Forge build for 1.8.9. This repository is never ported to other Minecraft versions; newer versions are covered by urntt/invisibility.
- `gradle.properties` is the single source of truth for the mod, Minecraft, Forge, MCP mappings, Gradle plugin, Mixin, OneConfig, JUnit, and Java versions. `settings.gradle.kts`, `build.gradle.kts`, `mcmod.info`, `version.properties` (where Forge reads the mod version), the mixin configs, and the CI workflows read them from there; do not restate them elsewhere. The one exception is `@Mod(acceptedMinecraftVersions = "[1.8.9]")`, which must be a compile-time constant and repeats the fixed target.
- Java: the mod is compiled for and runs on Java 8 (`java_version`), which Gradle provisions as a toolchain. Gradle itself runs on a newer JDK (`gradle_jdk_version`), because Loom requires it.
- Build setup: Essential's fork of Architectury Loom (the `gg.essential.loom` plugin) with MCP `stable_22` mappings and the Gradle Kotlin DSL, as in urntt/nojumpdelay-forge, plus the Gradle Shadow plugin (`com.gradleup.shadow`), which bundles Mixin into the jar before Loom remaps it.
- Pin every plugin version to a release; do not use dynamic versions such as `0.10.0.+`.

### Identity

| Item | Value |
| --- | --- |
| Mod ID | `invisibility` |
| Display name | `invisibility` |
| Maven group | `com.urntt` |
| Base package | `com.urntt.invisibility` |
| Version format | `<SemVer>+1.8.9`, for example `1.0.0+1.8.9` |
| License | MIT |

The mod version itself follows [Semantic Versioning](https://semver.org/); the `+1.8.9` suffix is build metadata naming the Minecraft version. Version numbers start at `1.0.0`, independent of urntt/invisibility's releases.

### Distribution

- Releases are published only as GitHub Releases. Do not publish to Modrinth, CurseForge, or any other mod platform, and do not add publishing tooling for them.
- `README.md` must clearly warn that showing invisible entities gives an advantage that many servers forbid: using the mod on some multiplayer servers can get the player kicked or banned. It must also state that the mod does not try to bypass any anti-cheat, that it does not try to reveal entities hidden in other ways, and that it is disabled in multiplayer until the player enables it: in custom mode through the multiplayer mode on the configuration screen, and in OneConfig mode, where the feature is off until the player turns it on and then applies on every server.

### Scope and behavior

- Client-only: `@Mod(clientSideOnly = true, acceptableRemoteVersions = "*")`. There is no server-side component and no networking, and joining a server never depends on whether it has this mod.
- The mod only changes how the client draws entities that the server sent with the invisibility flag (`Entity.isInvisible()`: the invisibility effect, the `Invisible` tag of armor stands). It does not try to reveal entities hidden in other ways: entities the server never sends (vanish plugins, anti-ESP), players in spectator mode, entities hidden by resource packs or other mods. The first-person hand stays vanilla.
- The main toggle turns the feature on or off. Off means vanilla invisibility. On, invisible entities that the entity filter includes are drawn in the display style:
  - Translucent (the default): living entities are drawn the way vanilla draws invisible teammates of a team that sees friendly invisibles (a translucent body; armor, held items, and other layers as vanilla draws them for such a teammate). Other entities have no translucent look and are drawn normally; vanilla 1.8.9 has no way to make them invisible, but a server can still mark them so.
  - Visible: the entity is drawn as if it were not invisible, including its layers (a sheep's wool, a wolf's collar, ...), cape, and shadow.
  - In both styles, the entity counts as visible to the player for its name tag, so name tags follow vanilla's rules for visible entities, including the team's name tag visibility. In 1.8.9, a mob's custom name only shows while the player looks at the mob.
- The entity filter is a blacklist (the default) or a whitelist of entity types. Minecraft 1.8.9 has no namespaced entity IDs, so entries are the names `/summon` and the `type` selector argument use (`EntityList`, for example `ArmorStand`, `PigZombie`, or `modid.Name` for a Forge mod's entity), and `Player` for players, as in 1.8.9's selectors. Names match regardless of case. The list editor only accepts entity types the game knows and saves the game's spelling; unknown names already in the configuration file are kept and ignored. The default is an empty blacklist, which includes every entity type.
- `InvisibilityController` is the single owner of whether the feature is active (the main toggle is on and the current scene is allowed) and of how an entity is drawn (`appearance(Entity)`). The rendering hooks only ask it.
- Configuration mode, shown as the first button of the configuration screen, as in nojumpdelay-forge and invisibility:
  - Disabled: the feature is never active, and the toggle key changes nothing and only reports that the mod is disabled in its settings.
  - Custom: the mod's own settings apply: the main toggle, the display style, the entity filter, and the scene rules (the scene defaults, the reset rules, the multiplayer mode, and the server list).
  - OneConfig: the settings registered with OneConfig apply. The main toggle is the toggle on the mod's card in OneConfig's mod list, off by default. The mod's own OneConfig page holds the display style, the filter mode, and the entity list. There are no scene rules: once the toggle is on, the feature applies in singleplayer and on every server, and OneConfig's profiles take the place of server lists. The mod's own screen shows OneConfig's values greyed out, without the defaults, reset, and multiplayer sections, next to an "Open in OneConfig" button that opens the mod's page in OneConfig, and the mode button's tooltip repeats the multiplayer warning. This mode is only offered when OneConfig is installed.
  - The mode is stored only once the player picks one with the mode button. Until then, OneConfig mode applies while OneConfig is installed and Custom mode otherwise. If the configuration file selects OneConfig mode but OneConfig is missing, the mod behaves as in Custom mode and keeps the saved mode until the player changes it.
- The scene comes from Forge's `FMLNetworkEvent.ClientConnectedToServerEvent` (`isLocal` means a world hosted by this client) and the connected `ServerData` address. These events arrive on network threads; `ClientEventHandler` hands them to the client thread through a lock-free queue drained at the start of each client tick. Do not use `Minecraft.addScheduledTask` from network threads, because it can block on the task queue's lock.
- The main toggle is off by default. A configurable key binding toggles it. It is unbound by default. Each toggle changes the settings of the configuration mode (the mod's own in custom mode, OneConfig's in OneConfig mode), shows the new state on the action bar (`GuiIngame.setRecordPlaying`, which vanilla 1.8.9 uses for action bar messages), and saves it; in disabled mode it changes nothing.
- The scene rules exist only in custom mode. Defaults depend on the scene: a singleplayer default (worlds hosted by this client, including ones opened to LAN) and a server default (servers the multiplayer mode allows). Both are off by default. Reset rules restore the scene's default when the player joins an allowed scene: "reset on world exit" for every world, and "reset on game exit" for the first allowed world after the game starts. Both are off by default.
- The multiplayer mode is a hard limit: `DISABLED` (the default) rules out every server, `WHITELIST` allows only servers in the server list, and `BLACKLIST` allows every server except those in it. On a ruled-out server the feature stays off and the toggle key only reports that it is disabled there. Joining another player's LAN world or a Realm counts as multiplayer. Server list entries match by host (case-insensitive, after IDN conversion, and required to be a valid domain name or IP address) and by port only when the entry specifies one.
- The configuration screen is built from vanilla widgets and opens through the "Config" button in Forge's mod list (`InvisibilityGuiFactory`) or a second key binding, "open settings", which is also unbound by default. Settings are laid out under section headers, two per row where a section has two. OneConfig 0.2.2 has no link back to a mod's own screen. Keep the binding names `key.invisibility.toggle` and `key.invisibility.open_settings` stable.

### Localization

- All user-facing text, including key binding names, the key binding category, action bar messages, and the configuration screens, uses translation keys. `SettingKeys` holds the settings' keys. Never hard-code display strings. On/off labels reuse vanilla's `options.on` and `options.off`.
- The keys and their English and Simplified Chinese texts follow invisibility's `en_us.json` and `zh_cn.json`, minus the keys this port does not use (Mod Menu's description, the list editors' narration, and the texts that only OneConfig's page shows), and with the wording adapted to 1.8.9's entity names and the lack of invisible item frames.
- Provide translations in `assets/invisibility/lang/en_US.lang` and `zh_CN.lang` (the 1.8.9 `.lang` format), and keep both complete whenever a translation key is added or changed. A unit test checks that both hold exactly the keys the code uses.
- The one exception is the mod's page in OneConfig: OneConfig 0.2.2 shows the names and descriptions in its option annotations as they are, so they are English constants in `compat.oneconfig.OneConfigLabels`. Where a label repeats a text of the configuration screen, `OneConfigLabels.TRANSLATED` names its translation key, and a unit test checks that it equals the English translation.
- The description in `mcmod.info` is English only, because Forge does not translate mod metadata.

### Dependencies

- Required: Minecraft Forge only.
- Bundled: [Mixin](https://github.com/SpongePowered/Mixin) `0.7.11-SNAPSHOT`, approved by the user, the version Forge 1.8.9 mods bundle. Forge 1.8.9 does not ship Mixin, so the jar contains its runtime classes (without its annotation processor), and its manifest names Mixin's tweaker (`TweakClass`) and the mod's mixin config (`MixinConfigs`), with `FMLCorePluginContainsFMLMod` and `ForceLoadAsMod` so Forge still loads the jar as a mod. Mixin's own license travels with it as `META-INF/LICENSE_mixin.txt`. The refmap is written at build time by the annotation processor of the Mixin `0.8.5` release (`mixin_processor_version`, its `processor` jar), with Loom's legacy mixin annotation processor integration.
- Optional: [OneConfig](https://modrinth.com/mod/oneconfig), in its legacy 0.2.2 line, the only one released for Forge 1.8.9 (players install Polyfrost's OneConfig bootstrap jar, which downloads OneConfig when the game starts, or a mod that ships it). The build only compiles against its API jar from Polyfrost's Maven repository (`modCompileOnly`, without its dependencies); it is never bundled. OneConfig classes may only be referenced from the `com.urntt.invisibility.compat.oneconfig` package, which the mod enters only when `Loader.isModLoaded("oneconfig")`, so the mod loads and works normally without it. The rest of the mod reaches it only through `compat.OneConfigBridge`.
- Test-only: Polyfrost's launch wrapper (`oneconfig_wrapper_version`), loaded into the development client together with its `--tweakClass` only with `-PoneConfigRuntime=true`. It downloads OneConfig from Polyfrost when the game starts.
- Configuration is hand-written without a config library: a JSON file in Forge's config directory, serialized with the Gson bundled with Minecraft. Any configuration screen uses vanilla widgets. Do not use Forge's `Configuration` or `GuiConfig`.
- Code must work with the libraries bundled with Minecraft 1.8.9 (for example Guava 17 and Gson 2.2.4) and with the Java 8 language level.
- Do not add other dependencies without the user's explicit approval.

### Implementation

- Language: Java only.
- Source sets: `src/main` holds the mod, `src/test` the JUnit tests, and `src/gametest` a development-only test mod with its own mixin that only the `runClientGameTest` task loads. Forge finds a development mod's assets next to its classes, so the build puts resources into the classes directory. The game test's `ConfigScreenAccess` lives in the `config` package to reach the screens' package-private accessors.
- Rendering: 1.8.9 has no render state; its renderers ask the entity directly, through `Entity.isInvisible()` (the body in `RendererLivingEntity.renderModel`, the layers such as `LayerCape`, `LayerSheepWool`, `LayerWolfCollar`, `LayerSnowmanHead`, `LayerMooshroomMushroom`, `LayerSlimeGel`, `LayerCreeperCharge`, `LayerSpiderEyes`, `LayerEndermanEyes`, `LayerWitherAura`, `LayerDeadmau5Head`, the shadow in `Render.doRenderShadowAndFire`, and the debug hitbox) and through `isInvisibleToPlayer(EntityPlayer)` (the translucent body in `renderModel` and the name tag in `RendererLivingEntity.canRenderName`). So the mod does not patch those call sites. `RenderManagerMixin` puts each entity into `render.RenderScope` for the duration of `RenderManager.doRenderEntity`, which draws its body, layers, name tag, shadow, and fire, with the appearance the controller decided. While an entity is in scope, `EntityMixin` answers its `isInvisible()` with `false` if it is drawn opaque, and its `isInvisibleToPlayer` with `false` if it is drawn translucent or opaque; `EntityPlayerMixin` does the same for players, whose `isInvisibleToPlayer` override (the team rules) does not call the entity's. Outside the scope, including the first-person hand in `ItemRenderer`, both methods stay vanilla, and the entity's own state is never changed.
- Mixins: Mixin 0.7 has no MixinExtras, so use `@Inject`; avoid `@Redirect` and `@Overwrite`, which clash with other mods' mixins. Name handler methods `invisibility$<what>`.
- The icon is the same as invisibility's: the hair clip shared with the user's other mods, with a figure standing upright and facing the viewer, its left half solid and its right half faint. Its source is `art/icon.svg`. `src/main/resources/assets/invisibility/icon.png` is rendered from it at 512 x 512 pixels with a transparent background; render it again whenever the SVG changes, and keep both identical to invisibility's.
- `StringListScreen` is the one list editor, used for both the server list and the entity list; each caller passes what it edits and how entries are validated.
- OneConfig 0.2.2 reads its settings from the config's fields and has no list option: the display style and filter mode are `int` fields behind `@Dropdown`, holding an index into `DisplayStyle.VALUES` and `EntityFilterMode.VALUES` (the dropdown options list the same values in the same order), and the entity list is one `String` field behind `@Text`, its entries separated by commas. The toggle on the mod's card is OneConfig's own `enabled` field. The OneConfig config calls `save()` after each change, as every setter of the mod's own configuration saves. OneConfig stores its file in each of its profiles (`OneConfig/profiles/<profile>/invisibility-oneconfig.json` in the game directory), apart from the mod's own `config/invisibility.json`.

### Testing

- The JUnit tests in `src/test` cover the address matching, the configuration file (defaults, display rules, modes, partial and unreadable files), the entity filter on plain names, the configuration modes with a stand-in for OneConfig, the translations, and the controller's rules, including every multiplayer mode, both reset rules, disabled mode, settings without scene rules, and the appearance of entities by style, filter, spectator mode, and whether they are alive. They do not touch the game's registries. `./gradlew build` runs them.
- The client game test in `src/gametest` starts Minecraft and, before joining a world, checks the defaults without a chosen mode, clicks through the configuration modes on the settings screen, checking which settings it shows and lets the player change and that every tooltip fits into the smallest window (854 x 480 at the automatic GUI scale, even where Forge wraps the tooltip again beside the cursor), and checks the entity list editor; it takes screenshots in English and Simplified Chinese. In superflat worlds it then checks how an invisible pig and an invisible armor stand are drawn in each state and with each filter, the local player with the invisibility effect and in spectator mode, the toggle key in each configuration mode, the saved configuration, the settings key, and the reset on world exit. There is no dedicated-server test; the multiplayer rules are covered by the unit tests.
- The world checks read how the renderer drew each entity from a test-only mixin (`src/gametest/.../mixin/RendererLivingEntityMixin`, in `mixins.invisibility-gametest.json`), which records what `renderModel` decides for the body and what the renderer's `canRenderName` decides for the name tag while the entity is in the mod's render scope. The test also compares screenshots of a still scene (no clouds, weather, time, or mobs that move; it first waits until two screenshots match) without the entities, with them hidden, translucent, and visible. The thresholds are in units of the noise allowed between two screenshots of the unchanged scene. The local player is observed in the third-person view, which exercises `EntityPlayerMixin`.
- Run the client game test with `./gradlew runClientGameTest`, which starts from a fresh run directory and fails if the game exits with a non-zero code. Run it twice: without extra mods, and with `-PoneConfigRuntime=true`, which also checks OneConfig mode, OneConfig's file right after a key toggle and a display rules change (before anything opens OneConfig's screen, whose closing would save), and the "Open in OneConfig" button; CI does both.
- Keep both test suites passing and extend them when behavior changes. A successful build does not prove that the mixins have the intended effect; only the client game test does.
- `README.md` describes how to run the tests, including on a headless machine.

### CI, releases, and changelog

- GitHub Actions (`.github/workflows/build.yml`) builds the project, runs the unit tests and the client game test without extra mods and with OneConfig on every push and pull request, and uploads the jar and both sets of screenshots.
- Both workflows cache Gradle's dependencies through `actions/setup-java` and share that cache. The cache key covers the Gradle files and `gradle.properties` without `mod_version`, so a release build restores what the CI build of the same commit downloaded, and a release commit reuses the cache of the commit before it.
- Maintain `CHANGELOG.md` following [Keep a Changelog](https://keepachangelog.com/). Record every user-visible change under `Unreleased` in the same change that introduces it.
- `.github/workflows/release.yml` builds the mod and publishes a GitHub Release for the project version, with the jar attached and the matching `CHANGELOG.md` section as release notes. It runs when a tag `v<version>` (for example `v1.0.0+1.8.9`) is pushed, or when started manually on a branch, in which case it creates that tag on the branch's latest commit. It fails if a pushed tag does not match the project version, if the changelog has no section for the version, or if the release already exists.
- Release only when the user asks. To release, set `mod_version` in `gradle.properties`, rename `Unreleased` in `CHANGELOG.md` to `[<version>] - <YYYY-MM-DD>` above a new empty `Unreleased` section, commit, and push. Then start the release workflow on `main`. Claude Code cloud sessions cannot push tags, so start the workflow through the GitHub Actions API instead.

## Engineering principles

- Fix root causes, not symptoms. Diagnose the underlying cause before implementing a permanent fix. If an immediate mitigation is necessary, treat it as temporary and follow through with a root-cause fix.
- Prefer configuration-driven design for values that are expected to vary by environment, deployment, or product requirements. Avoid unexplained or duplicated magic values, but do not introduce configuration where a well-named constant is the clearer source of truth.
- Preserve a single source of truth and clear ownership for data, state, configuration, business logic, and authoritative documentation. Avoid duplicating canonical information across multiple locations.
- Do not maintain parallel legacy and replacement implementations without an explicit migration and removal plan.

## Documentation

- Keep documentation aligned with the code. When a code change affects documented behavior, APIs, architecture, configuration, workflows, or usage, update the relevant documentation in the same change.
- Keep each document's responsibility clear. For example, use `README.md` for project overview and usage, and `VISION.md` for product direction, architectural principles, or long-term decisions.
- Always specify a language identifier for fenced code blocks in Markdown.

## Language

- Communicate with the user in Chinese, including explanations, progress updates, and user-facing planning.
- Use English for development artifacts, including source code, comments, docstrings, documentation, READMEs, Git branch names, commit messages, and other deliverables intended to live in the repository.
- As an exception, `README.md` may include a Simplified Chinese translation alongside the English text.

## Git

- Do not change or override the Git author or committer identity. When an identity must be configured for commits created during the task, use:
  - Name: `urntt`
  - Email: `urntts@gmail.com`
- Do all actions on the user's behalf. Do not rewrite existing commit authorship unless explicitly requested. Do not add `Co-Authored-By` trailers or session links to commit messages or pull request descriptions.
- Develop on `main` and push directly to it. Branches and pull requests are not required.
- Because changes land on `main` without review, make sure `./gradlew build` and the client game test pass locally before pushing.
- If a branch is used, give it a category-based prefix that reflects the purpose of the change, such as `feat/`, `fix/`, `refactor/`, `docs/`, `test/`, or `chore/`.
- Follow the [Conventional Commits](https://www.conventionalcommits.org/) specification for commit messages.
