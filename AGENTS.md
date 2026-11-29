# AGENTS.md

Guidance for AI agents working in the GIANI repository.

**Read `WORKING_AGREEMENT.md` too.** It sets out what Claude may do without
asking, what needs a "yes" first, and what is never allowed; `.claude/settings.json`
enforces the command-level parts of it.

## Git workflow

This repo's `development` branch is shared, so keep local and remote in sync at
both ends of a session. The 2026-10-22 merge conflict happened because work
committed locally was never pushed at the end of the day, while
`origin/development` advanced independently (H2 output-cleanup vs H3
lineage-tracking).

- **Make sure the session's work is pushed by the end of it** — this is the
  primary rule; unpushed commits are what caused the divergence. Commits and
  pushes are Dave's unless he asks Claude to make them (see
  `WORKING_AGREEMENT.md`), so Claude's part is to flag anything uncommitted or
  unpushed before the session ends.
- At the start of a session **and whenever one resumes** (after a break, a date
  change, or work on another machine), Claude runs `git fetch`, `git status -sb`,
  `git log @{u}..` and `git log ..@{u}` *before anything else*, reports the result
  to Dave even when it is clean, and stops to flag it if the branch is ahead,
  behind, diverged or has uncommitted changes (see `WORKING_AGREEMENT.md` §5).
  A `SessionStart` hook in `.claude/settings.json` runs this check automatically
  (fetch, then branch status, uncommitted tracked changes, and unpushed /
  not-yet-pulled commits); if `git fetch` fails it says so, since the remote
  state may then be stale.
  GIANI is worked on from more than one machine; the 2026-11-28 merge conflict
  came from a commit made on one machine but not pushed before the other pushed.
- Push before pulling, or rebase onto the latest `origin/development`
  frequently, so divergences stay small and conflicts are rare.

## Project overview

GIANI (General Image Analysis of Nuclei-containing Images) is a [FIJI/ImageJ](https://imagej.net/software/fiji/) plugin for batch analysis of 3D (and 4D) microscopy images: it reads proprietary image formats, segments nuclei and cells, measures morphology/fluorescence intensity, and optionally tracks lineages across time.

- **Language/toolchain:** Java 21, Maven, Swing (hand-maintained; originally NetBeans-designed), built as an ImageJ/Fiji plugin.
- **Group/artifact:** `net.calm:giani`, version `3.19.2`.
- **Parent POM:** `org.scijava:pom-scijava:45.1.0` (SciJava build conventions).
- **Core library dependency:** `com.github.djpbarry:IAClassLibrary:v2.5.0` (JitPack) provides the actual image-processing primitives (`MultiThreaded*` process classes, `BioFormatsImg`, `ProcessPipeline`, `PropertyWriter`, etc.). GIANI is mostly glue that wires these primitives into a pipeline and exposes UI/CLI/macro entry points.
- **Transitive dependency:** `mcib3d-core` (via `IAClassLibrary`) provides `mcib3d.geom.Objects3DPopulation`/`Object3D`, the segmentation-result container threaded through the pipeline.
- **Tracking dependency:** `sc.fiji:TrackMate` (declared directly; version managed by `pom-scijava` at 8.0.0) is used only for lineage tracking (`CellLineageTracker`).

## Build / run commands

Tests live under `src/test/java` (JUnit 5, managed by `pom-scijava`). Run them with:

```bash
./mvnw clean test                                      # always `clean` before a full run (see gotcha below)
./mvnw test -Dtest=PipelineExecutorTest                 # single test class
./mvnw test -Dtest=PipelineExecutorTest#methodName      # single test method
./mvnw -Pintegration test                               # include the @Tag("integration") tests
```

CI (`.github/workflows/maven.yml`, JDK 21) runs two jobs on every push, and can
also be triggered manually via **workflow_dispatch**:

```bash
# job `build` — fast feedback, unit tests only
./mvnw --batch-mode --update-snapshots verify

# job `integration` — needs: build; the end-to-end pipeline run (~2 min on CI, ~5 min locally)
./mvnw --batch-mode -Pintegration -Dgiani.requireFixtures=true verify
```

The `integration` job then asserts that the two integration tests actually
produced surefire reports with `Skipped: 0`, because a green Maven run alone
does not prove the `integration` profile selected them. It uploads
`target/surefire-reports/` as an artifact (`if: always()`) so a failure can be
diagnosed without re-running it.

Measured on a GitHub-hosted runner (3.13.11, run 42213967190): `build` 1m 43s,
`integration` 1m 59s. The runner is roughly 4–6× **faster**
than a typical local Windows checkout on the segmentation-heavy tests
(`PipelineExecutorIntegrationTest` 59.5 s on CI vs 229–389 s locally), so the
per-test `@Timeout`s (15 and 25 min) have ample headroom — do not "fix" them
based on local timings alone.

- The **Maven wrapper** (`./mvnw`, pinned to Maven 3.9.16) is used — no system `mvn` required.
- On Windows, `JAVA_HOME` must point to a **JDK 21** (the project targets Java 21 and `IAClassLibrary` is Java 21 bytecode). Check the machine's existing value before overriding it — it may already be correct, but it is not on every machine (on one of Dave's machines the system default is a JDK 11, and Maven's enforcer then fails with "Detected JDK version 11 … is not in the allowed range [21,)"), and a stale hard-coded path from an earlier JDK build fails with "The JAVA_HOME environment variable is not defined correctly". **For Claude Code sessions, set it once per machine in the gitignored `.claude/settings.local.json`**: `{ "env": { "JAVA_HOME": "C:\\path\\to\\jdk-21" } }` (use the same path as `JAVA_HOME` in `bin\local-env.cmd`). Claude Code passes it to every shell it starts, so the plain `.\mvnw.cmd clean test` / `.\mvnw.cmd test -Dtest=…` work and match the allow rules in `.claude/settings.json`; prefixing each command with an assignment makes it a compound command that no longer matches, so every run prompts for permission. Keep shell commands at the repo root too (no `cd`): a `cd` moves the session's working directory and the relative `Edit(...)` allow rules then stop matching. If you set it by hand instead, use PowerShell (`$env:JAVA_HOME = "..."; .\mvnw.cmd test`): an inline `JAVA_HOME="C:\..." ./mvnw` in Git Bash mangles the Windows path. Also in PowerShell, quote any `-D` property containing a dot (`'-Dgiani.requireFixtures=true'`): unquoted, PowerShell splits it at the dot and Maven fails with "Unknown lifecycle phase".
- The POM declares Maven repos `central` (explicit, because `pom-scijava` ≥ 45 drops the implicit Maven Central), `scijava.public`, and `jitpack.io` for its dependencies. It targets **Java 21** via `scijava.jvm.version=21` (required to consume `IAClassLibrary` ≥ 2.0.x, which is compiled at Java 21).
- `mvn_settings.xml` (GitHub Packages) is retained but **not used by CI**: no `pom.xml` dependency resolves from `maven.pkg.github.com`, so it is vestigial for building.
- The `maven-dependency-plugin` is bound to the `package` phase to copy all runtime dependencies into `${project.build.directory}` (so the resulting JAR is runnable alongside its dependencies in a Fiji `plugins/` folder).
- **Always `clean` before a full `test` run.** Surefire executes whatever `.class` files sit in `target/test-classes`, so a test deleted from `src/test/java` keeps running until you clean (a `-Dtest=` filter also sidesteps it).
- **Integration tests skip locally when a fixture is missing.** `pom.xml` excludes the `integration` group by default; the `integration` profile clears it. The fixture-backed tests resolve their image via `net.calm.giani.TestFixtures.require(...)`, which *skips* when the file is absent so the suite still runs without the (33 MB) images — so always check the skip count, not just the pass count. Passing `-Dgiani.requireFixtures=true` turns a missing fixture into a failure instead; the integration CI job sets it, because the fixtures are tracked in git and must be there. A full `-Pintegration` run should report **zero skips**, so any skip is a regression. (The test count grows with each release, so it is deliberately not pinned here — compare against the latest `REVISION_LOG.md` entry instead.)

Entry point (configured via `<main-class>` in the POM):

```text
net.calm.giani.exec.GIANI
```

- **No arguments** → launches the Swing GUI (`GIANIUI`).
- **With arguments** → headless batch mode. Flags: `-f <input file>`, `-o <output dir>`, `-l <job list file>`, `-p <properties file>`, `-n <job number>`, `-s <series>`. A `-p` (properties) and either `-f` or `-l` are required. **Exit code: `0` on success, `1` on any failure** (bad arguments, unreadable properties or job-list file, a pipeline that did not complete, spot localisation switched on with the simple detector and a radius of 0 or less (since 3.14.13; see the spot-detection gotcha below), or — since 3.14.11 — a results CSV or tracks CSV that could not be saved, and since 3.18.1 the spots CSV likewise when there were spot rows; other outputs failing is log-only, see `PipelineExecutor.csvOutputsSaved()`) — before 3.13.14 every path exited `0`, so HPC schedulers saw failed jobs as successful. A per-file error inside a directory batch is still logged-and-skipped by design and does not on its own fail the run. `GIANI.runHeadless(String[])` returns the status without exiting, which is how it is tested. Full usage is documented in `docs/cluster/index.rst` (published at `giani-docs.readthedocs.io`); the old GitHub wiki is retired. `-h`/`--help` anywhere in the arguments prints `GIANI.USAGE` and exits `0` without running anything (since 3.14.8); keep `USAGE` and the docs' parameter list in step when adding a flag.
### Local Fiji install (GUI testing)

The target Fiji is a portable, no-bundled-Java build (launchers `fiji.bat` / `fiji-windows-x64.exe`,
which find Java 21 via `JAVA_HOME`). **Its location is machine-specific — never hard-code it here.**
Each machine sets `FIJI_DIR` (and `JAVA_HOME`) in `bin/local-env.cmd`, which is gitignored; copy
`bin/local-env.cmd.example` to create it. The `bin/` scripts all read it, and all accept a Fiji path as
an overriding first argument:

```cmd
bin\install-to-fiji.cmd      rem build (-DskipTests clean package) and install into FIJI_DIR
bin\run-fiji.cmd             rem launch Fiji for interactive testing
bin\smoke-test-fiji.cmd      rem headless check that the GIANI classes load on Fiji's classpath
```

`install-to-fiji.cmd` first deletes every `giani-*.jar`, `calm-*.jar` and `iaclasslibrary-*.jar`
(any case) from **both** `plugins/` and `jars/`, reporting each one, then puts `giani-<version>.jar`
into `plugins/` and `IAClassLibrary-v<version>.jar` into `jars/`. (Before 3.15.1 it only cleared
`giani-*` from `plugins/` and `IAClassLibrary-*` from `jars/`, so a hand-installed library in
`plugins/` or a CALM-era jar survived alongside the new one.) Other runtime dependencies (TrackMate,
mcib3d, ImageJ, commons-*) come from Fiji's own `jars/`/`plugins/`, not from `target/`.

**Fiji's updater can put a stale CALM-era library back.** On 2026-11-28 `plugins/iaclasslibrary-1.0.37.jar`
(dated 2026-11-18) was found in this machine's Fiji, though it had been removed on 2026-11-03; the
likely source is the CALM update site, which still ships it. Re-running `install-to-fiji.cmd` removes
it, but check `plugins/` and `jars/` before a live test if Fiji has been updated since the last install.

When running the `bin\` scripts from a tool shell, note that some set
`NoDefaultCurrentDirectoryInExePath=1`, which stops `cmd` finding programs in the current directory;
the scripts therefore call the wrapper by full path (`"%CD%\mvnw.cmd"`).

If installing by hand instead, remove any previous `giani-*.jar`, `calm-*.jar` and
`iaclasslibrary-*.jar` / `IAClassLibrary-*.jar` from **both** `plugins/` and `jars/` first — stale
CALM-era jars cause `net.calm.iaclasslibrary` classpath clashes. Note that manual installs have placed
both jars in `plugins/` and worked; the scripts use the `plugins/` + `jars/` split above. Either is
functional, but prefer the script so the layout stays consistent.

## Versioning

The repo follows the sibling-repo convention (IAClassLibrary / ADAPT):

- `pom.xml` `<version>` is a plain `X.Y.Z` with **no `-SNAPSHOT`** suffix.
- Bump `<version>` on **every** code change: `fix`/`refactor`/`chore`/`docs`/`test` → patch, `feat` → minor, breaking change → major. The assistant does this automatically in the same pass (no confirmation needed; agreed in `WORKING_AGREEMENT.md` §5), keeping `pom.xml`, `CITATION.cff`, `docs/conf.py`, and `AGENTS.md` in sync.
- Commit messages use [Conventional Commits](https://www.conventionalcommits.org/) (`fix:`, `feat:`, `chore:`, `refactor:`, `docs:`, `test:`; `BREAKING CHANGE:`/`!` for breaking changes).
- Releases are tagged `vX.Y.Z` (e.g. `v3.4.10`).

## Architecture and data flow

The whole analysis is a dataflow pipeline assembled from IAClassLibrary `MultiThreadedProcess` objects.

```
GIANI (CLI) / GIANIUI (Swing wizard) / GIANIMacroExecutor (ImageJ macro)
        |
        v
PipelineBuilder.buildFullPipeline(props, cells)  ->  ProcessPipeline
        |
        v
PipelineExecutor (extends Thread)  ->  iterates files/series, runs each process
```

### Pipeline stages

`PipelineBuilder.buildFullPipeline` (in `src/main/java/net/calm/giani/exec/PipelineBuilder.java`) assembles stages in a **fixed, hard-coded order**, named by the `STAGE_*` constants:

| Index | Constant | Process |
|---|---|---|
| 0 | `STAGE_NUC_MAXIMA` | nuclear centroid/blob detection |
| 1 | `STAGE_NUC_FILTER` | Gaussian filter, nuclear channel |
| 2 | `STAGE_NUC_TOP_HAT` | top-hat background subtraction |
| 3 | `STAGE_NUC_SEGMENT` | watershed, `MultiThreadedWatershed.NUCLEI` |
| 4 | `STAGE_CELL_FILTER` | Gaussian filter, cell channel |
| 5 | `STAGE_CELL_SEGMENT` | watershed, `MultiThreadedWatershed.CELLS` |
| 6 | `STAGE_MEASURE` | `MultiThreadedROIConstructor`, extracts measurements |
| 7+ | — | optional per-channel foci maxima finders, then colocalisation (last stage) |

Each stage's inputs are referenced by **integer index** (`pipeline.getProcess(0)`, `(1)`, `(2)` …). Reordering a stage silently breaks the hard-coded input indices *and* `PipelineBuilderTest`, which pins the order. Change `buildFullPipeline`, the `STAGE_*` constants and the test together.

The cell watershed is built with `remap=true`, so IAClassLibrary remaps cell labels onto the nuclear label space — nucleus, cell and cytoplasm rows therefore share a `Cell_Index` in the results table.

### Execution flow

- `PipelineExecutor.run()` lists input files (via `BioFormatsFileLister`), opens each with `BioFormatsImg` (Bio-Formats), then loops **file → series → timepoint → process**. Each process is submitted to a single-thread executor and joined; parallelism happens *inside* each `MultiThreadedProcess`, not across files or stages. Every process is re-`setup()` per timepoint with `process.setTime(t)`.
- Timepoint range comes from `PipelineExecutor.timeRange(nTime, timeSelect, processAllTimepoints)`: a valid `TIME_SELECT` wins; else `PROCESS_ALL_TIMEPOINTS` spans all frames; else just `t = 0`.
- Results are written to `<output-dir>/<TITLE>_Output.csv` (`DataWriter.saveResultsTable`) and parameters to `<output-dir>/properties.xml` (`PropertyWriter.saveProperties`). Since 3.18.1, spot rows (which IAClassLibrary adds to the same `ResultsTable`) are split out by `PipelineExecutor.splitSpotRows` into `<output-dir>/<TITLE>_Spots.csv`, recognised by the `-S<n>_Spot_` segment of their `Label` (`SPOT_LABEL`); the main CSV then also drops the spot-only `Nuclear`/`Channel` columns (`SPOT_ONLY_COLUMNS`). Revisit both constants if the IAClassLibrary pin changes the label format or column names. `<TITLE>` is manifest-derived, so a Fiji run writes `GIANI-<version>_Output.csv` while a test or IDE run (no manifest) writes `GIANI_Output.csv` — see the `TITLE` gotcha below.

## Code organization

```
src/main/java/net/calm/giani/
  exec/            CLI entry (GIANI), pipeline assembly (PipelineBuilder), runner (PipelineExecutor)
  ui/              Swing wizard panels (one per pipeline stage), extends LayerPanel
  gianiparams/     parameter definitions, tooltips, deprecated-name migration
  macro/           ImageJ Macro Language extension (MacroExtension)
src/main/resources/icon/icon.png      app icon
src/main/resources/plugins.config     Fiji plugin config (registers the GUI + macro extension)
```

### Plugin discovery in Fiji

- `src/main/resources/plugins.config` registers two commands in a `Plugins > GIANI`
  submenu (3.19.0): **GIANI** (`exec.GIANI`, the wizard) and **GIANI Macro Extensions**
  (`macro.GIANIMacroExtensions`). Every class named in `plugins.config` must implement
  `ij.plugin.PlugIn`, because Fiji instantiates it to run the command;
  `PluginsConfigTest` checks this, and that the two labels stay as they are, since
  macros use them in `run("…")`.
- **Macro extension.** An ImageJ macro extension must be registered from inside the
  running macro by a `PlugIn` that calls `Functions.registerExtensions(...)`, and the
  registration lasts only for that macro. So *every* macro starts with
  `run("GIANI Macro Extensions");`, which makes
  `GIANIMacroExtensions` register a `GIANIMacroExecutor`; the macro can then call
  `Ext.loadPropertiesFile(path)`, `Ext.setProperty(name, value)`,
  `Ext.getPropertyList()` and `Ext.run()` (ImageJ extension functions are `Ext.<name>`;
  there is no `Ext.GIANI.` prefix). Run from the menu, the command writes these
  instructions and every parameter name to the Log. Before 3.19.0 `plugins.config`
  pointed straight at `GIANIMacroExecutor`, which is not a `PlugIn`, so the extension
  could never be registered and the docs gave the wrong `Ext.GIANI.<function>`
  names; the registering class was CALM's `GIANI_Macro_Extensions`, lost when CALM
  was retired.
- **Output folder on the macro path.** The wizard and the command line choose and
  create their output folder with `GianiDefaultParams.setOutputDirectory`; `Ext.run()`
  calls `GIANI.run(props)` directly, so `GIANIMacroExecutor.prepareOutputDirectory`
  does the equivalent first (3.19.1): it creates a missing "Output Directory"
  (with parents), uses the wizard's default folder beside the input when it is
  blank, and refuses to run (logged) if neither works. Before that, a missing folder
  made every output fail to save at the very end of the run. Any new entry point
  that calls `GIANI.run` directly needs the same.
- The Swing GUI (`GIANIUI`) is launched from `GIANI.main()` (run the JAR with no
  arguments).

## Conventions and patterns

### Parameters are `Properties` keyed by human-readable strings

There is no typed config object. All parameters live in a `java.util.Properties` instance. The keys are user-facing English strings defined as `public static final String` constants in `GianiDefaultParams` (which extends `Properties`). Examples:

- `GianiDefaultParams.INPUT_DIR_LABEL` → `"Input Directory"`
- `GianiDefaultParams.BLOB_NUC_CHAN_SELECT_LABEL` → `"Channel for Finding Nuclei"` (was `"Nuclear Channel"` until 3.18.0)
- `GianiDefaultParams.CHAN_FOR_MEASURE` → `"Channels to Measure"` (was `"Select Channels to Measure"` until 3.18.0)

Values are always strings (`"true"`, `"0.0"`, `"0"`, etc.), parsed on use via `Integer.parseInt` / `Boolean.parseBoolean` / `Double.parseDouble`.

### Mapping parameters to process classes via `propLabels`

Each `MultiThreadedProcess` subclass defines integer constants (e.g. `MultiThreadedMaximaFinder.CHANNEL_SELECT`, `.BLOB_DETECT`, `.SERIES_SELECT`) and a length `N_PROP_LABELS`. Pipeline factory methods build a `String[] propLabels` of that length, mapping each process index to a `GianiDefaultParams` constant, then call `process.setup(new BioFormatsImg(), props, propLabels)`. This array is also returned by `process.getPropLabels()` and used by the UI panels to bind fields. When adding a new parameter, update `GianiDefaultParams`, the corresponding `propLabels` mapping in `PipelineBuilder`, and the matching UI panel.

### Per-channel parameters use `%s%d` suffixes

Spot/foci parameters are per-channel: the label constant ends in `"Channel "` and a numeric suffix is appended at runtime, e.g. `String.format("%s%d", GianiDefaultParams.BLOB_CHAN_RAD_LABEL, i)`. Channel selection is stored as an integer bitmask string in `CHAN_FOR_MEASURE`; `buildFullPipeline` iterates bits `0..MAX_CHANNELS-1` (max 10 channels). Keep `MAX_CHANNELS` in sync with `GIANIParamInfos.MAX_CHAN`. Never store a bare prefix as a key: per-channel defaults belong in `PipelineBuilder.setDefaultFociParams`, and since 3.14.9 `loadProperties` drops any key ending in `"Channel "` (`GianiDefaultParams.isBarePerChannelKey`), so a new non-per-channel key must not end that way.

### Swing UI: plain hand-maintained Swing

The UI panels are ordinary Swing classes; edit the `.java` directly. They were
originally built with the NetBeans GUI designer, which is why each has an
`initComponents()` method and verbose `java.awt.GridBagConstraints` layout code,
but the paired NetBeans `.form` files and `//GEN-*` markers were removed in
3.13.10: the forms had drifted from the code (e.g. `GIANIUI.form` still held the
eager-preview code behind the 2026-11-01 startup crash, and lacked the Advanced
Options button), so regenerating from them would have silently reintroduced
fixed bugs. Do not reintroduce `.form` files or open these classes in a GUI
designer that rewrites `initComponents()`.

Remember that on-screen label text doubles as the `properties.xml` key (see
"Parameters are `Properties` keyed by human-readable strings" and
`DeprecatedProps`), so changing a label's text is a parameter rename. The corollary: a `JLabel` that `setLabelFor`s a field must carry the key the field is **initialised from**, otherwise the first collect of panel state silently stores each value under the wrong key (the StarDist probability/overlap labels were crossed this way until 3.14.4). `MaximaFinderPanelStarDistTest` round-trips every text-field parameter of `MaximaFinderPanel` to guard it; a new panel with several label/field pairs deserves the same test. Likewise a text field must be given its initial value from `props` when the panel is built: `PropertyExtractor` only *reads* it after a load, so a field never set writes `""` on the first collect of a fresh session (`TrackingPanel`'s max-missing field did until 3.14.16; `TrackingPanelStateTest` builds the panel and checks what a collect writes). `TrackingPanel` also collects its own state when it goes from visible to hidden (`setVisible(false)`): wizard navigation calls `update()` on the panel it shows, and `update()` re-reads `props`, so without that Next then Previous discarded uncollected edits (fixed 3.14.17; `TrackingPanelNavigationTest`). Only the visible-to-hidden transition collects, because `updateLayer` hides every panel on every navigation. The stored `Track Lineage` is the *effective* value (written `false` whenever the mode cannot track), so the panel keeps the user's wish in a separate field, `lineageWanted`, and shows the toggle ticked only when tracking is both possible and wanted; a stored `false` counts as a decision only in "All timepoints" mode (`TrackingPanel.lineageWantedFor`). Before 3.16.5 the toggle was simply forced off, so choosing "All timepoints" left it unticked and the linking controls greyed (`TrackingPanelLineagePreferenceTest`).

Panels extend `net.calm.iaclasslibrary.UIClasses.LayerPanel` and implement `Updateable` where they need to refresh on wizard navigation. `GIANIUI` is a `LinkedList<LayerPanel>` wizard; `nextButton`/`previousButton` advance/retreat `layerIndex` and toggle panel visibility (there is no incremental `addProcess()`/`removeProcess()` — the pipeline is assembled once from config). Each panel holds a `Supplier<MultiThreadedProcess>` factory that calls `GIANIUI.buildPreviewProcess(stage)` → `collectPanelState()` + `PipelineBuilder.buildPreviewProcess(...)`, so previews build a fresh pipeline per stage rather than reusing a long-lived process. `TrackingPanel` is inserted at index 1 after `initComponents()`. (It was the one panel never built with the designer, but since 3.13.10 removed the `.form` files that is no longer a distinction — all nine UI classes are hand-maintained and all define an `initComponents()`.)

### Deprecated parameter migration

`GianiDefaultParams.updateDeprecatedProps` rewrites old parameter names to current ones using `DeprecatedProps.getDepMap()`, matched by `String.startsWith` (so per-channel suffixed names still match). All three loading paths (GUI `GIANIUI.loadParameters`, headless `GIANI.init`, macro `GIANIMacroExecutor.loadPropertiesFile`) load via `GianiDefaultParams.loadProperties(props, title, file)` — never call `PropertyWriter.loadProperties` directly, or that path will silently skip migration. Single parameters set by name go through the same rule: the macro function `Ext.setProperty` (`GIANIMacroExecutor.setProperty`) translates the name with `GianiDefaultParams.currentName(name)` and logs a deprecation notice (since 3.17.3; before that a macro using a renamed key silently set an unused one). Any new path that sets a parameter by a caller-supplied name should do the same. When renaming a parameter, add the old→new mapping here rather than silently breaking old saved property files.

Migration semantics (since 3.14.3): `loadProperties` loads the file into an **empty** `Properties`, migrates that, and only then merges it over `props`. This ordering matters because `props` is normally pre-populated with defaults, so migrating after the merge cannot tell a user's explicit current-name value from a default. Within the file, a deprecated-only key moves to its current name; if the file holds **both**, the current name wins; and the deprecated key is **always removed**, so it is never saved back. Because migration deletes every key starting with a deprecated name, no current key may start with one — `GianiDefaultParamsTest.noCurrentKeyStartsWithADeprecatedName` enforces this, so pick a new name that is not an extension of an old one. Where several deprecated names are prefixes of one another (a name and its older `(µm)` form), migration takes the **longest** match (3.16.0). Loading also ignores a blank `Max Missing Timepoints` (`removeBlankMaxMissing`, 3.16.5), which 3.14.0-3.14.15 wrote into every saved file; no other key is second-guessed.

## Gotchas and non-obvious details

- **License:** GPL-3.0-or-later — `LICENSE`, all source headers, and `pom.xml` (`license.licenseName = gpl_v3`) now agree.
- **Default paths:** `GianiDefaultParams.initialise()` uses `System.getProperty("user.home")` for the input dir (no more hard-coded Dropbox/ilastik paths); expect to override via a properties file for real runs.
- **`GianiDefaultParams.TITLE` comes from the JAR manifest.** `getTitleWithVersion()` reads `Implementation-Version` (written by the `pom-scijava` jar config) and returns `GIANI-<version>`; with no manifest (tests, IDE, `target/classes`) it falls back to `"GIANI"`. Output directory and CSV naming use this title (`<parent>/<TITLE>_<label>`, `<TITLE>_Output.csv`).
- **Headless mode sets `java.awt.headless=true`** and logs via `ij.IJ.log` (not stdout). `GIANI.main()` has a single `System.exit(runHeadless(args))`, so it exits `0` on success and `1` on any failure (see the entry-point notes above); `runHeadless` itself never exits, so new early-exit paths should `return EXIT_FAILURE`, not call `System.exit`.
- **`DebugTools.setRootLevel("WARN")`** is called in `GIANI.run()`, `PipelineExecutor.run()` and the `GIANIUI` constructor to quiet Bio-Formats/loci logging. Keep this when adding new entry paths, or console output becomes extremely noisy.
- **Series with fewer than 2 Z-slices are skipped** (`img.getSizeZ(s) < 2`) — 2D images are silently ignored.
- **`.gitattributes` marks `*.zip` as Git LFS.** `assets/Test_Data.zip` is a ~335 MB LFS file; do not treat it as a normal tracked blob.
- **`PROCESS_ALL_TIMEPOINTS` ("Process All Timepoints", formerly `TRACK_TIMELAPSE`) does not track anything** — it only widens the time loop so every timepoint is analysed. `TRACK_LINEAGE` ("Track Lineage") is what runs TrackMate and produces the `Track ID` column, `GIANI_tracks.csv` and the `*_track_masks/` folders (Nucleus, Cell and Cytoplasm only — spot masks are labelled by spot index, so `TrackMaskWriter` skips them). The two flags are independent; at defaults (`TRACK_LINEAGE=true`, `PROCESS_ALL_TIMEPOINTS=false`) only `t=0` runs, so no tracking output is produced.
- **Spot detection needs a positive radius (since 3.14.13).** TrackMate's LoG detector treats a radius of 0 as "every voxel is a spot", whatever the threshold. The library runs that detector only when none of the threshold / Hessian / StarDist / ilastik flags is set (`MultiThreadedMaximaFinder.run`); the `METHOD` string and the `BLOB_DETECT` flag play no part in that choice. `PipelineBuilder.usesSimpleSpotDetector` mirrors that rule and `PipelineBuilder.spotRadiusProblems` refuses such runs: the wizard shows a dialog from `validateInput()`, and `GIANI.run` logs `ERROR:` and returns false (exit `1` headless). Other detection methods are never blocked by their unused blob radius. The default radius is `PipelineBuilder.DEFAULT_SPOT_RADIUS` (0.5 µm), applied with `putIfAbsent` so a saved file keeps its own value. The per-channel spot panels are now shown on the default path as well as under Advanced Options (`GIANIUI.insertAfter` slots them after the measurement panel; the colocalisation panel stays advanced-only). Revisit `usesSimpleSpotDetector` whenever the IAClassLibrary pin changes.
- **`update()` runs on every wizard re-entry and re-reads `props` into some controls** (`GIANIUI.updateLayer`), so navigation has to collect the panel being left first. It does: the sequence is the static `GIANIUI.navigate`, which calls `panel.setProperties(props, panel)` on every *visible, `Updateable`* panel before hiding anything and updating the panel shown (3.14.19; found by an audit on 2026-11-27, where the channel combos on `FilteringPanel` and the nuclear `MaximaFinderPanel` and `MeasurementPanel`'s list lost an uncollected edit on Next-then-Previous). `TrackingPanel` also collects its own unbound state on hide (3.14.17). Do not use `setVariables()` to collect these panels: it also runs `setupProcess()`, which builds a preview pipeline. A new `Updateable` panel whose `update()` re-reads `props` is covered automatically, but add it to `GIANIUINavigationTest`.
- **Panel titles are display text, never keys.** A heading is a plain `JLabel` that must not `setLabelFor` a control, or `PropertyExtractor` writes its text into `properties.xml` as a key. The titles live in the `*_TITLE` constants in `GianiDefaultParams`; the pipeline-step panels lay theirs out themselves, and the other four (`SelectInputPanel`, `TrackingPanel`, `MeasurementPanel`, `LocalisationPanel`, 3.17.0) call `PanelTitle.addTo(this, …)` as the last step of `initComponents()`, which adds a centred `TITLE_FONT` label as row 0 and moves every existing row down one (so those panels must use explicit `gridy` values). `PanelTitlesTest` checks each panel's heading, that it is alone in the top row, and that no title is collected as a parameter. The `FOCI_CENTROID_LOCALISATION_TITLE` text happens to equal the real key `Detect Spots in Channel N` (`BLOB_CHAN_SELECT_LABEL`); that is harmless because the title label labels nothing, but the title must never gain a `setLabelFor`.
- **No logging framework:** errors go through `GenUtils.logError(Exception, String)` (IAClassLibrary utility), which typically routes to ImageJ's log. Note it takes an `Exception`, not a `Throwable`, so an `Error` (e.g. `OutOfMemoryError`, realistic for 3D segmentation) must be wrapped before logging.
- **Text files are UTF-8 without a byte-order mark — never re-save one in another encoding.** In the 2026-11-28 merge, 344 lines of `REVISION_LOG.md` were turned into mojibake (an em dash became three accented characters, an arrow likewise) and went unnoticed until a later review. Mojibake is UTF-8 that has been read in a single-byte encoding and saved again as UTF-8. **That incident was caused by Claude running `perl -0pi -e '…'` with a non-ASCII character (`→`) in the replacement** (identified 2026-11-29 from the bytes: every em dash had the Latin-1 form `C3 A2 C2 80 C2 94`, none the Windows-1252 form): Perl read the file as raw bytes, and adding one wide character upgraded the whole string, reinterpreting every existing byte as Latin-1, then wrote it out as UTF-8. Perl prints `Wide character in print` when this happens. Windows PowerShell 5.1 does the same damage by another route (Windows-1252 rather than Latin-1): `Get-Content` without `-Encoding UTF8` misreads the file, and `Set-Content`, `Out-File`, `>` and `>>` write ANSI or UTF-16 (or UTF-8 *with* a BOM, which is also rejected).
  - Write repo files with the Edit and Write tools. If a script must do it, use Python with `open(path, encoding="utf-8", newline="")`, not PowerShell 5.1.
  - **Never run `perl -pi` / `-0pi` on a file that contains (or whose replacement contains) non-ASCII text** unless Perl is told the encoding (`perl -CSD -Mutf8 -0pi -e '…'`). ASCII-only substitutions on ASCII-only lines, such as the version bumps, are safe either way. Treat a `Wide character in print` warning as proof the file has just been re-encoded: restore it from git before doing anything else.
  - Reading a file through a PowerShell 5.1 pipeline and writing it back is the pattern to avoid, even for a one-character change.
  - After resolving a merge conflict in a text file, run `./mvnw clean test -Dtest=RepositoryEncodingTest` before committing. That test scans every tracked text file (`.md`, `.rst`, `.java`, `.xml`, `.cff`, `.yml`, `.cmd`, `.py`, `.json`, `.txt`, `.config`, `.properties`; not `target/`, `test_data/` or `assets/`) for a BOM, invalid UTF-8 and mojibake, and names the file and line. It also runs in CI, so a bad merge turns the build red.
  - To repair damage, convert only the affected lines back (decode as UTF-8, encode in the single-byte encoding that caused it, decode as UTF-8 again) and check that every line which was good before the damage is still present. Use Latin-1 when the garbled text contains C1 control characters (U+0080–U+009F, the Perl case) and Windows-1252 when it contains `€`, `”`, `™` and the like (the PowerShell case).

## Documentation conventions

- **Keep `DEVELOPMENT_PLAN.md` and `REVISION_LOG.md` in sync with every repo change, in the same pass.** `REVISION_LOG.md` is the source of truth for what was actually done (dated entries); `DEVELOPMENT_PLAN.md` holds the phase plan. In practice both drift — **treat plan/log status markers as unverified and check against source** before acting on them.
- **Bump `<version>` on every code change** in the **four** files that must stay in sync: `pom.xml`, `docs/conf.py`, `CITATION.cff`, and this file's "Group/artifact" line (`fix`/`refactor`/`chore`/`docs`/`test` → patch, `feat` → minor, breaking → major).

## What to verify after changes

- If you edited any text file by a route other than the Edit/Write tools, or resolved a merge conflict, the encoding check inside `./mvnw clean test` (`RepositoryEncodingTest`) must pass.
- `./mvnw clean test` succeeds; if you touched the integration path, run `./mvnw -Pintegration test` and check the skip count.
- If a parameter label changed, grep for its constant usage across `PipelineBuilder`, `GIANIUI`, and the relevant panel, and consider adding a `DeprecatedProps` entry.
- If a pipeline stage was added/reordered/removed, update the `STAGE_*` constants, `PipelineBuilder.buildFullPipeline`, `GIANIUI.initComponents`, and `PipelineBuilderTest` together.
- Bump the version in all four of `pom.xml`, `docs/conf.py`, `CITATION.cff`, and `AGENTS.md` (see Versioning).
