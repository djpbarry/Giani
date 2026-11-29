# GIANI Development Plan

> **Keep this plan and `REVISION_LOG.md` in sync:** after any repo change, review
> and update both in the same pass — mark phases/milestones as done or deviated,
> and add a dated narrative entry to the revision log. `REVISION_LOG.md` is the
> single source of truth for what has actually been done; it must not drift stale
> behind the code. (This convention mirrors the sibling repos `IAClassLibrary`
> and `ADAPT`, which maintain the same plan/log pairing on their `development`
> branches.)

This plan outlines a multi-phase effort to modernise GIANI, mirroring the work
already carried out on its upstream dependency `IAClassLibrary` and on the
sibling plugin `ADAPT`. It is grounded in a full review of this repository as of
the plan's writing.

## Overarching aim

**Modernise a ~7-year-old Fiji/ImageJ plugin whose heavy lifting lives in the
upstream `IAClassLibrary`.** GIANI originally pinned that library at an untagged
commit (`fe92f24c6e`) predating its modernisation; it is now pinned to the tagged
release `v2.5.0` (Java 21, GPL-3.0-or-later, parent `pom-scijava:45.1.0`). The
library kept its `net.calm.iaclasslibrary` package (no rename), so aligning with
it is **not** a package-breaking change; the remaining work (tests, hygiene, CI,
docs) makes that pin safe and the plugin maintainable.

- Modernisation takes precedence over backward compatibility of the current
  internals. Where a choice is between a cleaner design and preserving a legacy
  pattern, prefer the cleaner design.
- Deprecate legacy parameter names (the `DeprecatedProps` mechanism already
  exists) rather than breaking old saved property files.
- Prefer deletion of dead/experimental code over keeping it "just in case"
  (recoverable from git).
- Record every decision, mistake, and lesson in `REVISION_LOG.md`.

## Scope & positioning (decided 2026-10-10)

GIANI was originally built as an alternative to **Imaris' cell detection and
tracking** (Imaris for Cell Biologists), whose 3D detection/tracking is widely
regarded as weak. Its niche is the user who *just wants to detect cells*: a
guided wizard, sensible defaults, and one CSV out.

- **MIA (`mianalysis/mia`)** is the stronger tool *overall* — a general-purpose
  Fiji/ImageJ modular workflow framework (200+ modules, native 5D, built-in
  tracking + TrackMate integration, GPL-3, actively maintained). Where MIA
  overlaps GIANI, MIA wins on generality and capability.
- **Decision: finish this plan, then treat GIANI as feature-complete.** No
  significant new feature development beyond the phases below (i.e. Phase H
  lands, then development stops).
- **Where GIANI stays preferable:** the simple cell-detection use case, where a
  guided, opinionated wizard with baked-in hierarchical objects (cell → nucleus
  → punctae) beats assembling a generic modular workflow.
- **Therefore the priority is the *interface*, not features:** make the wizard
  friendlier and the defaults sensible enough that a non-expert can go from a
  folder of images to measurements with minimal configuration. This is the main
  thing that justifies GIANI's continued existence next to MIA.
- **Point users at MIA** for anything beyond that scope (custom pipelines,
  broader 5D workflows, extensive tracking). See Proposed decision 9.
- **Retire the CALM suite.** GIANI historically shipped as the
  `net.calm.calm.GIANI_` package inside the CALM plugin (`calm-3.0.6.jar`),
  which also bundled BALM, FRAP, particle-analysis, and tracking tools. Most of
  that suite is now redundant (covered by GIANI itself, MIA, or other modern
  Fiji plugins), so CALM is retired entirely and GIANI ships as a standalone
  plugin under `net.calm.giani`. (Decided 2026-10-20.)

## Initial state (2026-10-10, context for the plan)

- GIANI (`net.calm.giani`) is a **Fiji/ImageJ plugin** (Swing GUI + headless CLI
  + ImageJ macro extension) for batch segmentation/measurement of 3D cell-biology
  images.
- **Build:** Maven, parent `org.scijava:pom-scijava:45.1.0`, version `3.4.10` (Java 21 via `scijava.jvm.version=21`),
  declared license **Simplified BSD** (`license.licenseName=bsd_2`). The actual
  `LICENSE` file and all source headers are **GPL-3.0** — same BSD/GPL
  contradiction the sibling repos resolved (see Phase B).
- **CI:** `.github/workflows/maven.yml` runs a single
  `mvn --batch-mode --update-snapshots -Dinternal.repo.password="$PAT" --settings mvn_settings.xml verify`
  on **JDK 21**. No Maven wrapper, no dependency caching.
- **Tests:** none — `src/test` does not exist. No lint/format tooling.
- **Dependencies:**
  - `com.github.djpbarry:IAClassLibrary:v2.0.23` (JitPack, tagged)
  - `com.github.mcib3d:mcib3d-plugins:3.96.3` (tagged; `imageware` and
    `mcib3d-core` excluded)
- **Plugin packaging:** `pom.xml` sets `main-class=net.calm.giani.exec.GIANI`,
  and the `maven-dependency-plugin` copies runtime deps into `target/` for a
  runnable jar. There is **no `plugins.config`** in the repo — how GIANI is
  discovered in the Fiji `Plugins>` menu, and how its `MacroExtension` is
  registered, is unclear and must be established before distribution work.
- **Structure:** 17 Java files (plus 11 NetBeans `.form` files) under
  `src/main/java/net/calm/giani/{exec,ui,gianiparams,ResultsBrowser,macro}`
  (the `ResultsBrowser` package was retired in F3 — see below).

### Key architectural facts

- GIANI is mostly **glue**: the actual image-processing primitives
  (`MultiThreadedMaximaFinder`, `MultiThreadedGaussianFilter`,
  `MultiThreadedTopHatFilter`, `MultiThreadedWatershed`,
  `MultiThreadedROIConstructor`, `MultiThreadedColocalise`, `ProcessPipeline`,
  `BioFormatsImg`, `PropertyWriter`) all come from `IAClassLibrary`. The one
  mcib3d type GIANI uses directly is `mcib3d.geom.Objects3DPopulation` (the
  segmentation-result container threaded through the pipeline).
- **Three entry points** share one pipeline builder:
  `exec.GIANI` (CLI + headless), `ui.GIANIUI` (Swing wizard), and
  `macro.GIANIMacroExecutor` (ImageJ `MacroExtension`).
- **The pipeline is a fixed, index-coupled dataflow** (see
  `PipelineBuilder.buildFullPipeline`): maxima-finder → nuclear Gaussian filter
  → nuclear top-hat filter → nuclear watershed → cell Gaussian filter → cell
  watershed → measurement, then optional per-channel foci maxima-finders +
  colocalisation. Stage inputs are referenced by **integer index**
  (`pipeline.getProcess(0)…(5)`), which is duplicated across
  `PipelineBuilder` and `GIANIUI.initComponents`.
- **All parameters are strings in a `Properties` object**, keyed by
  human-readable English labels (constants in `GianiDefaultParams`). Each
  `MultiThreadedProcess` subclass exposes integer label indices (e.g.
  `MultiThreadedMaximaFinder.CHANNEL_SELECT`) that are mapped to
  `GianiDefaultParams` constants via a `String[] propLabels` array, built in
  `PipelineBuilder` and consumed by both the process and the matching UI panel.
- **Per-channel parameters** use `%s%d`-suffixed labels (e.g.
  `"Detect Spots in Channel 3"`), and channel selection is an integer bitmask
  string in `CHAN_FOR_MEASURE`, iterated over bits `0..MAX_CHANNELS-1` (max 10).

### Verified gotchas (from the code review)

- **License mismatch (resolved):** `pom.xml` now declares GPL-3.0-or-later
  (`license.licenseName=gpl_v3`) with copyright owner **Francis Crick Institute**,
  matching `LICENSE` and the source headers (Phase B1).
- **Upstream pin (resolved):** `IAClassLibrary` was pinned at commit `fe92f24c6e`;
  it is now pinned to tagged release `v2.5.0` (`com.github.djpbarry:IAClassLibrary:v2.5.0`
  via JitPack). The library modernised to Java 21 and GPL-3.0-or-later but kept
  its `net.calm.iaclasslibrary` package (its own pom declares
  `net.calm:iaclasslibrary:2.5.0`), so re-pinning was **not** package-breaking.
  See Phase F.
- **Hard-coded developer-specific paths:**
  - `GianiDefaultParams.initialise()` sets `INPUT_DIR_LABEL` to
    `E:\Dropbox (The Francis Crick)\Debugging\Giani\images\subset`
    (`GianiDefaultParams.java:146`) and hard-codes ilastik project/install paths
    (`:193`, `:195`).
  - `SegmentationPanel.previewButtonActionPerformed` falls back to
    `C:\Users\barryd\Fiji.app\luts\glasbey_on_dark.lut` when running headless
    (`SegmentationPanel.java:223`).
- **Mutable static state:** `GIANIUI.props` is a `static Properties` with a
  static initialiser (`GIANIUI.java:42,51-55`); `SelectInputPanel.inputDirectory`
  is `static` (`SelectInputPanel.java:46`). These are shared across instances.
- **`GianiDefaultParams.TITLE` is derived from the JAR filename**
  (`getTitleWithVersion`, `GianiDefaultParams.java:237-248`) and requires the
  filename to start with `GIANI`; otherwise it silently falls back to `"GIANI"`.
  This also determines the output-directory name.
- **Duplicated per-channel wiring:** the foci maxima-finder `propLabels` are set
  up twice — in `PipelineBuilder.getDefaultFociMaximaFinder`
  (`PipelineBuilder.java:260-290`) and again in
  `GIANIUI.addAdditionalBlobDetectionPanels` (`GIANIUI.java:555-605`) — with
  **divergent defaults** (e.g. `STARDIST_PROB` is `"0.0"` in the UI wiring vs the
  `"0.75"` default in `GianiDefaultParams`). This is a drift/bug source.
- **Hard-coded pipeline indices** in `buildFullPipeline` (`PipelineBuilder.java:218-255`)
  are coupled to the same indices in `GIANIUI.initComponents`; reordering a stage
  breaks the other silently.
- **Series with fewer than 2 Z-slices are skipped** (`PipelineExecutor.java:120-123`);
  2D images are silently ignored.
- **Headless mode** sets `java.awt.headless=true`, logs via `ij.IJ.log`, prints
  CLI errors via `System.out.println`, and calls `System.exit(0)` on completion
  and several early-exit paths (`GIANI.java`).
- **`DebugTools.setRootLevel("WARN")`** is duplicated in `GIANI.run()` and
  `PipelineExecutor.run()`; omit it in a new entry path and console output is
  extremely noisy.
- **NetBeans generated-code stubs:** every UI `.java` has an `initComponents()`
  (and `//GEN-*`-delimited fields) that is regenerated by the Form Editor and
  must not be hand-edited. `SelectInputPanel.java:315` still contains a raw
  NetBeans `// TODO add your handling code here:` stub. **Resolved
  2026-11-05 (3.13.10):** the `.form` files had drifted from the code, so they
  and the `//GEN-*` markers were removed; the panels are now plain
  hand-maintained Swing.
- **Raw generic types** are widespread (`new ArrayList()` in
  `PipelineExecutor.java:90`, `new LinkedList()` in `GIANIUI.java:43`, etc.).
- **Commented-out dead code** persists: `GIANIUI`'s commented `main()` and
  `buildPipeline()` (`GIANIUI.java:485-515, 661-671`), the commented-out
  `buildnumber-maven-plugin` block in `pom.xml`, and many commented-out parameter
  constants in `GianiDefaultParams`/`DeprecatedProps`.
- **No `plugins.config`** — plugin/macro discovery in Fiji is unverified; likely
  GIANI is launched by dropping the jar + deps into `Fiji.app/plugins/` and
  invoking the main class, but the macro extension needs explicit registration.
- **Large LFS asset:** `assets/Test_Data.zip` is a ~335 MB Git LFS blob
  (`.gitattributes` marks `*.zip`); treat it as LFS, not a normal blob.
- **`.idea/` is untracked but not gitignored** (`.gitignore` only excludes
  `/build/`, `/dist/`, `/target/`).
- **`mvn_settings.xml` is likely vestigial for building** — it adds a
  GitHub Packages repo/credential, but no `pom.xml` dependency resolves from
  `maven.pkg.github.com` (deps are JitPack + SciJava). Note however that
  `distributionManagement` *publishes* to GitHub Packages, so the settings are
  release-relevant, not build-relevant.

---

## Phase A — Build & CI modernisation

### A1. Add a Maven wrapper

✔ Done (2026-10-10). Added `mvnw`/`mvnw.cmd` + `.mvn/wrapper/maven-wrapper.properties`
(script-only type, pinned to Maven 3.9.16), copied from the sibling `ADAPT`
`development` branch so the wrapper matches the shared setup exactly.

Pin a reproducible toolchain by committing `mvnw`/`mvnw.cmd` + `.mvn/wrapper/`
(mirrors the siblings' A1) so builds don't depend on an unknown system Maven.

### A2. Harden CI

✔ Done (2026-10-10), items 1–3. CI now uses `./mvnw` (the wrapper), caches
Maven deps via `setup-java`'s built-in `cache: 'maven'`, and pins JDK 21 with
`distribution: 'temurin'` on `actions/checkout@v5` + `actions/setup-java@v5`
(matching the `ADAPT` workflow).

✔ **Item 4 done (2026-11-06, 3.13.11)** — deferred since 2026-10-10 "until Phase
C lands", which it did on 2026-10-17; the deferral then expired unnoticed for
seven weeks, so the `integration`-tagged tests (the only end-to-end coverage)
ran nowhere automated. `maven.yml` now has a second `integration` job
(`needs: build`, `timeout-minutes: 45`) running
`./mvnw --batch-mode -Pintegration -Dgiani.requireFixtures=true verify`, plus a
`workflow_dispatch` trigger and a surefire-report artifact upload. The new
`-Dgiani.requireFixtures=true` flag (see `net.calm.giani.TestFixtures`) makes a
missing fixture **fail** instead of skip, closing the hole that let the
2026-11-01 fixture relocation break both integration tests silently.

**Verified on a real runner (2026-11-06, run 42213967190, 3.13.11):** 36 tests,
0 skipped, both jobs green; `build` 1m 43s, `integration` 1m 59s. The runner is
4–6× faster than a local Windows checkout on the segmentation-heavy tests, so
the per-test `@Timeout`s have ample headroom and the per-push cost is ~2 min.

**Hardened (3.13.12):** `requireFixtures` guards a missing *fixture*, but not
the tests failing to be *selected* — if `-Pintegration` ever stopped activating,
the tagged tests would simply be excluded and the job would still go green. The
job now asserts both integration surefire reports exist with `Skipped: 0`, so it
evidences its own work rather than relying on the exit code. Also bumped
`actions/upload-artifact` v4 → v5 (v4 targets the deprecated Node 20).

`.github/workflows/maven.yml` currently runs a single `mvn verify` on JDK 11 with
`--settings mvn_settings.xml` and a `PAT` secret.

1. Use the wrapper (`./mvnw verify`) instead of a system `mvn`.
2. Cache Maven dependencies (`actions/cache` on `~/.m2/repository`).
3. Move to JDK 21 (see Phase F / proposed Decision 3) and `pom-scijava:45.1.0`.
4. Split future `build` and `test` jobs once Phase C lands.

### A3. Expand `.gitignore`

Add `.idea/`, `*.iml`, and OS files. (`.idea/` is currently an untracked
directory in the working tree.)

### A4. Remove/confirm the `mvn_settings.xml` GitHub Packages profile

✔ Done (2026-10-10), CI wiring removed. The `./mvnw` build no longer passes
`--settings mvn_settings.xml` / `-Dinternal.repo.password` and no longer sets the
`PAT` secret. `mvn_settings.xml` is retained (unreferenced) and can be deleted
once a clean CI run confirms the build — no `pom.xml` dependency resolves from
`maven.pkg.github.com` (deps are JitPack + SciJava). The `distributionManagement`
section in `pom.xml` is kept for any future GitHub Packages publishing.

Mirror ADAPT's finding: no `pom.xml` dependency resolves from
`maven.pkg.github.com`, so the `--settings mvn_settings.xml` + `PAT` wiring is
likely removable from CI. Verify with one clean CI run before deleting; keep the
`distributionManagement` section for any future GitHub Packages publishing.

---

## Phase B — License & metadata (blocks a clean tag/release)

### B1. Resolve the license (proposed Decision 1)

✔ Done (2026-10-10). Confirmed **GPL-3.0-or-later** with the maintainer;
`license.copyrightOwners` stays **"Francis Crick Institute"** (the maintainer was
there when development started, overriding the ADAPT precedent of "David Barry").
`pom.xml` corrected (`<licenses>` → GPL-3.0-or-later + URL, `license.licenseName`
→ `gpl_v3`). Also fixed the three NetBeans "change this header" stubs
(`FilteringPanel`, `TopHatFilterPanel`, `SegmentationPanel`) and added the
missing GPL header to `GIANIUI`, `GIANIParamInfos`, and `GIANIMacroExecutor`.

`LICENSE` and all source headers are GPL-3.0, but `pom.xml` declares Simplified
BSD. Confirm with the maintainer that **GPL-3.0** is intended (consistent with
the headers, the `LICENSE` file, and the sibling repos' resolution), then:

1. Correct `pom.xml` `<licenses>`, `license.licenseName` (→ `gpl_v3`), and
   `license.copyrightOwners` (confirm **David Barry** vs "Francis Crick
   Institute").
2. Source headers are already GPL-3.0; verify there are no NetBeans "change this
   header" stubs left to clean.

### B2. Tag the repo

The repo has no tags beyond implicit history. Once the license and the Phase F
re-pin are done, cut a fresh semver tag (`vX.Y.Z`) so downstream consumers (and
JitPack) can resolve a tagged release rather than a commit hash.

### B3. Add a `CITATION.cff` (citation metadata)

Community-standard Citation File Format file so GitHub's "Cite this repository"
widget and reference managers pick up the correct citation.

- **Added** `CITATION.cff` (CFF 1.2.0): author **David J Barry**
  (ORCID `0000-0003-2763-5244`, The Francis Crick Institute), GPL-3.0-or-later
  (per B1), `repository-code` = the GitHub repo, and a `preferred-citation` to
  the J Cell Sci 2022 paper (doi `10.1242/jcs.259511`).
- **Follow-ups:** (i) version/`date-released` must be kept in step with
  `pom.xml` at each `vX.Y.Z` tag (`date-released` is a placeholder until the
  first real tagged release); (ii) confirm the authors of
  `preferred-citation` against the journal's author list.

---

## Phase C — Introduce tests (the biggest maintainability win)

**Status (2026-10-17): items 1–3 done.** JUnit 5 wired (`junit-jupiter-api` +
`-engine`, parent-managed); `GianiDefaultParamsTest`, `DeprecatedPropsTest`, and
`PipelineBuilderTest` added (10 tests green). Item 3 is done as
`PipelineExecutorIntegrationTest` (tagged `integration`, gated behind
`-Pintegration`).

No tests exist. GIANI is a GUI/CLI plugin whose logic is entangled with ImageJ
and `IAClassLibrary`, so start with the pure-logic, ImageJ-free classes and the
pipeline-wiring invariants that are cheap to assert.

1. **`gianiparams` pure logic** (no ImageJ runtime needed beyond `IJ.micronSymbol`,
   which is a static string): ✔ Done.
   - `GianiDefaultParams` — defaults are all present and correctly typed.
   - `DeprecatedProps.getDepMap()` — old→new name migration covers the known
     renames, and `mapControlChanges()` sets `NUC_CENTROID_LOCALISATION_METHOD`
     consistently with the blob/Hessian booleans.
2. **Pipeline-wiring golden tests** (the highest-value, lowest-cost target):
   assert `PipelineBuilder.buildFullPipeline` produces the expected stage
   sequence and that the `propLabels` mappings reference real
   `GianiDefaultParams` constants. This pins the index-coupled ordering that is
   currently only implicit and duplicated across two files.
3. **Executor-output integration test** ✔ Done (2026-10-17): runs the full
   pipeline headless over `test_data/18.06.10_Experiment.lif_7.ome.tiff` and
   asserts the `*_Output.csv` + `properties.xml` are produced with data. Tagged
   `integration` (excluded from default `mvn test`; run via `-Pintegration`).

---

## Phase D — Code hygiene & refactoring

### D1. Remove hard-coded paths and dead code (do first)

✔ Done (2026-10-10). Replaced the Dropbox/ilastik defaults in
`GianiDefaultParams.initialise()` with `System.getProperty("user.home")`; removed
the machine-specific LUT fallback in `SegmentationPanel` (now guards on a null
`IJ.getDirectory("luts")`); stripped the commented-out `main()`/`buildPipeline()`
blocks in `GIANIUI`, the commented `buildnumber-maven-plugin` in `pom.xml`, the
commented-out parameter constants/setProperty lines in `GianiDefaultParams`, the
commented-out `map.put` lines in `DeprecatedProps`, and the NetBeans `// TODO`
stub in `SelectInputPanel`.

- Replace the `GianiDefaultParams` Dropbox/ilastik defaults
  (`GianiDefaultParams.java:146,193,195`) with neutral defaults (empty or
  `user.home`), matching the pattern the sibling repos adopted.
- Fix `SegmentationPanel.java:223` — the hard-coded `C:\Users\barryd\...` LUT
  fallback should not contain a machine-specific username; resolve the LUT via
  `IJ.getDirectory("luts")` or bundle the LUT as a resource.
- Strip the commented-out `main()` / `buildPipeline()` blocks in `GIANIUI`, the
  commented `buildnumber-maven-plugin` in `pom.xml`, and the commented-out
  parameter constants in `GianiDefaultParams`/`DeprecatedProps`.
- Remove the raw NetBeans `// TODO` stub in `SelectInputPanel.java:315`.

### D2. De-duplicate the per-channel `propLabels` wiring

✔ Done (2026-10-16). Extracted `PipelineBuilder.getFociPropLabels(int)` (builds
the per-channel label array) and `PipelineBuilder.setDefaultFociParams(Properties,
int)` (sets the per-channel defaults). `getDefaultFociMaximaFinder` and
`GIANIUI.addAdditionalBlobDetectionPanels` now both call these, so the label
indices and defaults can no longer drift between the two copies.

`PipelineBuilder.getDefaultFociMaximaFinder` and
`GIANIUI.addAdditionalBlobDetectionPanels` both build the same per-channel
`propLabels` array, with divergent default values. Extract a single
authoritative method (in `PipelineBuilder`) that both the pipeline assembly and
the wizard call, so defaults and label indices cannot drift.

### D3. Eliminate mutable static state

✔ Done (2026-10-16), first two items. `GIANIUI.props` is now a `final` instance
field (initialised inline, static initialiser and dead `getProps()` removed);
`SelectInputPanel.inputDirectory` is now an instance field. `GianiDefaultParams.TITLE`
is left as-is (Decision 7 is a separate, later item). Note: `GianiResultsBrowser`
had the same `static File inputDirectory` pattern, but it was retired in F3.

- `GIANIUI.props` (`static Properties`) → per-instance field passed down to
  panels (the panels already receive `props` in their constructors).
- `SelectInputPanel.inputDirectory` (`static File`) → instance field.
- `GianiDefaultParams.TITLE` is `static final` and fine, but its dependence on the
  JAR filename is surprising; consider an explicit version source (see Decision 7,
  done 2026-11-02: now read from the manifest).

### D4. Normalise error handling & logging

✔ Done (2026-10-16). Replaced the four `System.out.println` calls in
`GIANI.main` (the `-h` help text and the three validation/exit messages) with
`IJ.log`, so all GIANI output now goes through the codebase's single logging
path. The existing `GenUtils.logError` catch blocks in `main` were already
actionable and were left as-is.

Replace `System.out.println` in `GIANI.java` (CLI argument/validation messages)
with `IJ.log` for consistency with the rest of the codebase (or keep stdout but
make it deliberate — GIANI is also a CLI, so decide and document). Add actionable
messages to broad/empty `catch` blocks (e.g. `GIANI.main`'s `NumberFormatException`
/`NullPointerException` handlers already log via `GenUtils.logError`, which is good).

### D5. Resolve the plugin-discovery question (no `plugins.config`)

✔ Done (2026-10-16), determination + minimal fix. Added
`src/main/resources/plugins.config` registering the macro extension
(`Extensions, "GIANI", net.calm.giani.macro.GIANIMacroExecutor`). Determined and
documented (in `AGENTS.md`): the Swing GUI is launched via `GIANI.main()` (not a
`PlugIn`, so no menu entry); the macro extension is now registered; and
`GianiResultsBrowser` was **orphaned** (no `PlugIn`/`main`, never instantiated);
it was later retired in F3 rather than wired to a Fiji menu entry.

Determine and document how GIANI is discovered in Fiji:
- Is it installed by dropping the jar into `Fiji.app/plugins/` and run via the
  main class, or via the macro extension?
- The `GIANIMacroExecutor` (`MacroExtension`) requires registration (typically a
  `plugins.config` `Macros`/`Extensions` line, or a `_`-prefixed jar).
- If a `plugins.config` is the intended mechanism, add it (registering the macro
  extension); otherwise document the current install procedure in
  `README.md`/`AGENTS.md`.

---

## Phase E — Documentation

- **`README.md`** already has a solid overview and link to ReadTheDocs
  (`https://giani-docs.readthedocs.io/`). Add: build instructions (`./mvnw verify`),
  the headless CLI usage (the `-f/-l/-p/-n/-s/-o` flags), and the Fiji install
  procedure (once D5 resolves it).
- **`AGENTS.md`** (already present) documents architecture, conventions, and
  gotchas. Keep it in sync as Phases D/F land (especially any dependency-pin or
  pipeline-reordering changes).
- **Javadoc:** the `exec` package is reasonably documented; the `ui` panels have
  little class/method Javadoc. Add it to the public API as part of the refactor.

### E1. Consolidate ReadTheDocs into this repo

**Status: complete; content review text done 2026-11-03, screenshots and two
verifications outstanding (see step 3).** GIANI's user docs live in a separate repo
(`djpbarry/giani-docs`), a Sphinx + ReadTheDocs project forked from
`readthedocs/tutorial-template`. It contains `.rst` content under
`docs/{overview,start,cells,nuclei,measure,cluster,complete,test}` plus PNG
screenshots, with `conf.py`/`index.rst` at the repo root, `.readthedocs.yaml`
(Python 3.10, `sphinx.configuration: conf.py`, PDF output), and a single
dependency `sphinx_rtd_theme`. Its `conf.py` has `version = '3.4.9'` (stale) and
`html_logo = 'docs/overview/images/Icon.png'`.

**Decision:** pull the docs into this repo (matching ADAPT's in-repo `docs/`
pattern), so they are versioned and reviewed with the code instead of drifting.

Steps:

1. **Re-root into `docs/`.** Create `docs/` and move the Sphinx project so the
   source root is `docs/` (matching ADAPT): `docs/conf.py`, `docs/index.rst`,
   `docs/requirements.txt`, `docs/Makefile`, `docs/make.bat`, and the content
   subdirs + `images/`. Add `.readthedocs.yaml` at the repo root pointing at
   `docs/conf.py`.
2. **Fix `conf.py`.** Update `version` to the current `3.4.x` (and keep it in
   step with `pom.xml`, as `CITATION.cff` is) and correct the `html_logo` path
   for the new source root.
3. **Content review (after the move).** The docs describe the wizard/installation
   and predate D5's `plugins.config` and the other modernisation; update the
   installation page (Fiji update-site screenshots) and any stale parameter/UI
   text once the code settles. **Text done (2026-11-03).** Outstanding, marked
   with `.. TODO(...)` comments in the `.rst` sources: (a) recapture the
   v2.0-era screenshots and add new ones — **the 11 wizard-panel images, the
   Select Input dialog, the Plugins menu and two new ones (Tracking panel,
   Advanced Options button) were recaptured from 3.19.1 on 2026-11-29 (3.19.2)**;
   still outstanding: the `…_Preview*.PNG` images (they show panels as well as
   image windows, so they are likely stale too), a Grey Level Thresholding
   preview, `Add_Sites.png`, and the 2021 `GIANI_Tool_Tip.PNG`, `GIANI_FIJI_Menu.png`
   and `GIANIPhilosophy.PNG`, not yet checked; (b) ~~verify how the macro extension is
   activated~~ — answered 2026-11-29: it could not be; fixed in 3.19.0 with the
   `GIANI Macro Extensions` command, and `docs/cluster/index.rst` now gives the
   real activation line and `Ext.<function>` names; the example was run in Fiji
   on 2026-11-29 and its output-folder behaviour is now documented (3.19.1).
4. **Repoint ReadTheDocs** from `djpbarry/giani-docs` to `djpbarry/Giani`
   (one-time RTD dashboard action). Done 2026-10-16; the `development` build
   succeeds at https://giani-docs.readthedocs.io/en/development/.
5. **Archive `giani-docs`** (leave a README pointer to the new location). Done 2026-10-16.
6. **Update links** in `README.md`/`AGENTS.md` if the RTD URL changes. No change
   needed: the RTD slug is still `giani-docs`, so `README.md` and `CITATION.cff`
   already point at the right host.

Open decision: keep `.rst` (least work) or migrate to Markdown/MyST to match
ADAPT's docs. Recommend keeping `.rst` for the move and doing a MyST migration
separately (deferred).

---

## Phase F — Upstream coordination & re-pin

**Status (2026-10-16): resolved — no package migration required (pin since moved
to `v2.5.0`).** GIANI already pinned the then-latest `IAClassLibrary` release
`v2.0.23`. Investigation of
`djpbarry/IAClassLibrary` shows `master` HEAD is the `v2.0.23` tag and the
library has **not** renamed its package: its source is still
`net.calm.iaclasslibrary`, and its pom declares
`net.calm:iaclasslibrary:2.0.23` (`<package-name>net.calm.iaclasslibrary</package-name>`).
The earlier assumption of a rename to `io.github.djpbarry.iaclasslibrary` was
incorrect. What the library did modernise: Java 21 (`scijava.jvm.version=21`),
GPL-3.0-or-later, parent `pom-scijava:45.1.0`.

### F1. Re-pin `IAClassLibrary` to a tagged release — ✔ Done (2026-10-16)

1. Confirm the target tag — `v2.0.23` was the latest at the time (since moved to `v2.5.0`).
2. Migrate `net.calm.iaclasslibrary.*` imports — not needed; no rename occurred.
3. Reconcile API changes — none at the same coordinate.
4. Gate on `mvn verify` + the Phase C pipeline-wiring tests (10/10 green).

Optional low-value cleanup: switch the dependency from the JitPack alias
`com.github.djpbarry:IAClassLibrary:v2.5.0` to the library's real coordinate
`net.calm:iaclasslibrary:2.5.0`, but only if that artifact is published to a
real Maven repo (it currently is not). If a future `v3.x` performs the package
rename, revisit this phase.

### F2. Coordinate the Java / TrackMate / pom-scijava bump — ✔ Done (2026-10-16)

- Parent `pom-scijava:45.1.0` + **Java 21** (`scijava.jvm.version=21`) already
  landed in M4 (dependency modernisation).
- TrackMate resolves to `8.0.0` (managed by `pom-scijava:45.1.0`, pulled
  transitively via `IAClassLibrary`; confirmed with `dependency:tree`). GIANI's
  only TrackMate use was the dead `fiji.plugin.trackmate.Spot` code in the
  results browser, removed along with it in F3.

### F3. Decide on `mcib3d-plugins` — ✔ Done (2026-10-16): dropped

Retired the unwired results browser (`GianiResultsBrowser` + `GianiResultsTable`,
dead code) and removed the `com.github.mcib3d:mcib3d-plugins:3.96.3` dependency
and its exclusions. `mcib3d-plugins` existed only to provide
`mcib_plugins.tools.RoiManager3D_2` for that browser, so dropping it resolves the
`3.96.3` vs `4.0.93` core version split. The orphaned NetBeans `.form` files left
behind by the deletion were removed separately (2026-10-18).

`mcib3d-core` (transitive via `IAClassLibrary`, `4.0.93`) remains and is
unavoidable: `mcib3d.geom.Objects3DPopulation` is the segmentation-result
container threaded through IAClassLibrary's pipeline API. No further action.

---

## Phase G — Modern Java modernisation (Java 21)

Once Phase F lands, apply the same mechanical modernisation the siblings used,
ordered by risk (behaviour-preserving first):

1. **Collections/generics:** ✔ Done (2026-10-16). Replaced the raw
   `new ArrayList()`/`new LinkedList()`/`new LinkedHashMap()` instantiations with
   diamond (`<>`) across `GIANIUI`, `PipelineExecutor`, `SelectInputPanel`,
   `FilteringPanel`, `MaximaFinderPanel`, `GianiResultsBrowser`, and
   `GianiResultsTable` (14 sites; the last two retired in F3).
2. **Try-with-resources:** ✔ Done (2026-10-16). Wrapped the per-file
   `BioFormatsImg` in `PipelineExecutor.run()` in try-with-resources (reader is
   now closed per file), and converted `GianiResultsBrowser.openImage`'s
   (later retired in F3)
   `BioFormatsImg` field to a local try-with-resources (reader closed after
   loading; the in-memory `CompositeImage` is unaffected). `GianiResultsTable`
   needs no change — `DataReader.readCSVFile` already closes its reader in
   IAClassLibrary. Then fixed the two flagged leaks: `PipelineExecutor`'s
   `ExecutorService` is now `shutdown()`, and `GIANI.getJobDetails`'s
   `BufferedReader` is now try-with-resources.
3. **Language features:** ✔ Done (2026-10-16). Converted the three `switch`
   statements to arrow `switch` (`GIANI`'s arg parser, `GIANIMacroExecutor`'s
   `handleExtension`, `MaximaFinderPanel`'s method selector) and replaced
   `instanceof` + cast with pattern matching in `GianiResultsBrowser` (later
   retired in F3)
   (`addListenerToRoiManager3DObjectList`, `enableRoiManagerLiveMode`) and
   `GIANIUI.updateLayer`. No anonymous-inner-class→lambda candidates existed in
   hand-written code (they are all in generated `initComponents()`, left alone).
4. **Static-state removal (D3) and logging (D4)** land here as behaviour-preserving
   follow-ups.

---

## Phase H — Timelapse (4D) processing & lineage tracking

Extend GIANI from per-series 3D stacks to 4D (3D + time) datasets, and add
across-time lineage tracking of the segmented objects.

### H1. Treat each timepoint as an independent 3D stack

**Status: done (headless; `IAClassLibrary v2.4.0`).** The timelapse GUI panel is
deferred to I1.

- **IAClassLibrary loader — done (v2.0.30):** `BioFormatsImg` has the 8-arg
  `loadPixelData(series, cBegin, cEnd, zBegin, zEnd, tBegin, tEnd, dimOrder)`,
  `getSizeT(series)`, and time metadata.
- **IAClassLibrary process time selection — done (v2.2.1, R3):** `setTime(int)` /
  `getTime()` live on `MultiThreadedProcess`, and `SourceProcess.loadPixels(...)`
  already loads `tBegin = tEnd = time`. `MaximaFinder` / `GaussianFilter` are
  sources using it; `TopHatFilter` is a transform (reads `inputs[0]`, no pixel
  load). Verified against `v2.3.0`.
- **GIANI (headless) — done:** `PipelineExecutor.run()` nests a time loop inside
  the series loop. After the `getSizeZ(s) < 2` skip and setting
  `SERIES_SELECT_LABEL` / `UNITS`, it computes `nTime = img.getSizeT(s)` and
  resolves the range via the pure `timeRange(nTime, timeSelect, trackTimelapse)`
  helper:
  - `TIME_SELECT` valid (`>= 0 && < nTime`) → that single timepoint;
  - else `TRACK_TIMELAPSE == "true"` → `0..nTime`;
  - else → `0..1` (legacy behaviour, `t = 0` only).
  For each `t` it calls `process.setTime(t)` before `setup(...)` / `submit` /
  `get` per process. `series`/`channel` still come from props; `time` comes from
  `setTime(t)` (harmless on transforms, consumed by sources via `loadPixels`).
- **Parameters — done:** `TRACK_TIMELAPSE` ("Track Timelapse", boolean, default
  `"false"`) and `TIME_SELECT` ("Specific Timepoint", int, default `"-1"`) are
  now in `GianiDefaultParams`. They are GIANI-level params read by
  `PipelineExecutor`, not process slots — no `propLabels` wiring.
- **Decision:** `TRACK_TIMELAPSE` is **explicit** (opt-in), not auto-detected from
  `T > 1` — auto-detection would silently change output shape/runtime for
  existing 4D users (mirrors the `SPECIFIC_SERIES` precedent).
- **H2 coupling — resolved:** the `cells`-reset and the `Time`/`Series` columns
  land in `IAClassLibrary v2.3.0`, so the loop's output is correct and
  distinguishable.
- **Testing — done:** `PipelineExecutorTest` unit-tests the pure
  `timeRange(nTime, timeSelect, trackTimelapse)`; `TimelapseApiTest` guards
  `MultiThreadedProcess.setTime(int)` / `BioFormatsImg.getSizeT(int)`; the
  existing `PipelineExecutorIntegrationTest` covers the `T=1` regression; and
  `TimelapseFixtureTest` + `PipelineExecutorTimelapseIntegrationTest` run the
  full pipeline over the real `Fluo-N3DH-CHO.ome.tiff` fixture (`C=1, Z=5,
  `T=10`) with `TRACK_TIMELAPSE=true` (tagged `integration`).
- **Sequencing — done (headless-first):** executor time loop + params via a
  properties file landed with **no GUI panel**. The timelapse UI panel is
  deferred to Phase I (I1).

### H2. Persist per-timepoint segmentations and measurements (not just the last one)

**Status: done (via `IAClassLibrary v2.4.0`).**

The segmentation state is a single shared `Objects3DPopulation cells` created in
`GIANI.run()` and passed through the pipeline; the measurement stage reads it.
Each timepoint is processed independently because the nuclear watershed's
`initialiseCellsWithNuclei` clears `cells` at the start of each run (verified in
`MultiThreadedWatershed`), so there is no cross-timepoint accumulation.

- ✔ `cells` reset per timepoint — handled by `initialiseCellsWithNuclei`
  (clears the population before re-seeding from nuclei).
- ✔ `Time` column in `GIANI_Output.csv` — written by
  `MultiThreadedROIConstructor.processObjectPop` (groups rows by frame).
- ✔ `-T{time}` index on the per-object exports — `saveAllRois`/`saveAllMasks`
  append a time suffix when `getSizeT > 1`.
- ✔ Output cleanup (`IAClassLibrary v2.4.0`):
  - (a) per-object ROI-manager `*.zip` exports dropped
    (`MultiThreadedROIConstructor.saveAllRois`).
  - (b) masks written into a single folder per object type with Z and T indices
    in the filenames (`MultiThreadedROIConstructor.saveAllMasks`, now using
    idempotent `Files.createDirectories`).

### H3. Tracking: use the TrackMate API *inside* GIANI (recommend option (b))

**Recommendation: (b) — track within GIANI via the TrackMate API**, not (a)
export-and-track-in-TrackMate. Rationale grounded in the object model:

- **TrackMate tracks a single, flat object type** (`Spot` with position, radius,
  and numeric features, grouped into tracks per frame). GIANI's objects are
  **hierarchical**: a cell owns exactly one nucleus (the watershed seed) and N
  punctae/spots (`Spot_Data.csv` already links punctae to cells via `Cell ID`).
- Option (a) requires **flattening** that hierarchy into one spot type and
  round-tripping through TrackMate's GUI/XML, which cannot represent the
  parent–child links; the hierarchy has to be reconstructed afterwards from
  foreign keys. Option (b) keeps the hierarchy in GIANI and uses TrackMate only
  for the lineage, so nothing is lost.
- GIANI **already depends on TrackMate** transitively via `IAClassLibrary` (its
  maxima finder uses TrackMate's `LogDetector`), so (b) adds no new dependency.

**Design for (b):**

1. Build a TrackMate `SpotCollection` with one spot per cell per timepoint, keyed
   by TrackMate `frame = time`. Represent each cell by its **nucleus centroid +
   equivalent radius** (nuclei are the seeds, so the cell↔nucleus map is 1:1, and
   nucleus centroids are more stable than whole-cell centroids). Attach GIANI's
   per-object measurements (intensity, morphology) as `Spot` features so they
   survive into the tracking and can gate/display tracks.
2. Run TrackMate's **`SimpleFastLAPTracker`** (Brownian motion, default
   linking/gap-closing penalties) with the calibration from
   `img.getCalibration(series)` so linking distances are in physical units, not
   pixels.
3. Read back the `TrackModel`: each track ID is the **cell lineage**. Because
   cells↔nuclei are 1:1 and punctae already carry a `Cell ID`, the children
   (nucleus measurements, punctae) **inherit the parent cell's track ID** — no
   independent tracking of children required.
4. Emit the lineage as a `Track ID` column in `GIANI_Output.csv` (building on the
   R5 `Time`/`Series` columns); H4 writes the separate Ultrack `GIANI_tracks.csv`.
   There is no results browser, so lineage is surfaced via the exported CSVs.

**Note on punctae/spot tracking:** if the goal is to track punctae themselves as
independent objects (rather than cell lineage), that is a separate, second
TrackMate run over the punctae — but it should still happen inside GIANI using
the same (b) pattern, retaining the `Cell ID`/`Track ID` association.

**Resolved decisions (2026-10-21) and implementation plan:**

- **Lineage target = cells**, tracked via the **nucleus centroid + equivalent
  radius** (more stable than whole-cell centroids). Cells↔nuclei are 1:1 in
  GIANI's model, so there is no meaningful "cells vs nuclei" toggle; the only
  genuinely different object type is punctae (`Track Spots`, deferred).
- **Parameter:** `TRACK_LINEAGE` (boolean, default `"true"`), read by
  `PipelineExecutor` — headless-first like H1; the GUI checkbox lands in I1.
- **Spot collection:** extract each timepoint's per-cell nucleus centroid/radius
  from the `cells` population *inside* the time loop (before the next frame
  resets it). This passes the `cells` `Objects3DPopulation` into
  `PipelineExecutor` (today only `buildFullPipeline` holds it).
- **Tracker:** `SparseLAPTrackerFactory` (sparse LAP) with a data-derived
  linking/gap-closing/splitting distance (3× median nucleus radius, 2026-11-01),
  and `allowTrackSplitting(true)` (to detect divisions for H4). Spot coordinates
  are already in physical units via `getCenterAsVectorUnit()`. Tracking-tuning
  parameters remain to be exposed (Phase I1).
- **Output:** a `Track ID` column in `GIANI_Output.csv` (builds on the R5
  `Time`/`Series` columns); H4 separately exports the lineage in inTRACKtive's
  Ultrack format (`GIANI_tracks.csv`).
- **Gap (flagged 2026-10-22):** the `Track ID` column is not yet written to
  `GIANI_Output.csv` — track IDs live only in `GIANI_tracks.csv`, and neither CSV
  carries a shared cell identifier, so the two can only be cross-referenced by
  (time + centroid). Add a `Track ID` column to `GIANI_Output.csv` (and/or a
  `Cell_Index`/label column to `GIANI_tracks.csv`) so the two are directly
  linkable.
- **Dependency:** declare `sc.fiji:TrackMate` directly in `pom.xml` (package
  `fiji.plugin.trackmate.*`), version left to `pom-scijava`'s dependency
  management (currently `8.0.0`), rather than relying on the transitive pull via
  `IAClassLibrary`.
- **Code shape:** a new `CellLineageTracker` (testable in isolation) collects
  spots per frame and runs TrackMate; `PipelineExecutor` orchestrates it.

### H4. Export the lineage for inTRACKtive

**Status: done (2026-10-22; lineage re-labelling 2026-11-01).** `UltrackCsvWriter`
writes `GIANI_tracks.csv` (`track_id,t,z,y,x,parent_track_id,radius`) from
`CellLineageTracker.CellTrack`, using the public lineage label
(`2 + lineage id`, shared with the H5 masks); `parent_track_id` is the parent
lineage's public label, or `-1` for roots. Wired into `PipelineExecutor` after the
time loop; unit-tested.

`inTRACKtive` (royerlab/inTRACKtive) is a **browser-based** viewer for cell
tracking data — not a Fiji plugin. It consumes the **Ultrack CSV format**,
`track_id, t, z, y, x, parent_track_id` (plus optional `radius` and arbitrary
attribute columns), converted to a Zarr bundle via `intracktive convert` /
`intracktive open`. This is an easy, high-value target for the H3 lineage and
reinforces tracking **cells** as the primary lineage object:

- Emit a `GIANI_tracks.csv` in Ultrack format: `track_id` = public track label
  (`2 + TrackMate track ID`, matching the H5 track-labelled masks), `t` = time
  index (continuous, 0-based), `z/y/x` = cell centroid in calibrated physical
  units (`img.getCalibration(series)`), `parent_track_id` = `-1` for now
  (division hierarchy deferred — see the model-mapping note below).
- Optionally add a `radius` column (cell equivalent radius) and per-cell
  attributes (intensity, punctae count, etc.) so the viewer's `--add_radius` /
  `--add_attribute` can size/colour cells.
- **No inTRACKtive/Python dependency inside GIANI:** GIANI only writes the CSV;
  the user runs `intracktive open GIANI_tracks.csv` (or `convert`/`serve`) to
  view it. A bundled helper script is a later optional nicety.
- **Model-mapping (done 2026-11-01):** Ultrack uses a forest/tree model (each
  track is one lineage; `parent_track_id` encodes division), whereas TrackMate
  uses a graph (division = a spot with two successors; the daughters stay in the
  same connected component). `CellLineageTracker` now walks the `TrackModel`
  with `TimeDirectedNeighborIndex`: a spot with more than one successor is a
  division, and each post-division branch is re-labelled as its own
  `track_id` + `parent_track_id` to produce true lineage IDs (shared with H5).
- **Hierarchy note:** inTRACKtive visualises one track type (the cell lineage);
  nuclei and punctae are not shown as separate objects, so their parent–child
  relationships stay in `GIANI_Output.csv` / `Spot_Data.csv` rather than
  inTRACKtive.

### H5. Track-labelled mask output (visualise the lineage)

**Status: done (2026-10-22).** `TrackMaskWriter` post-processes the Cell/Nucleus
mask PNGs into parallel `<type>_track_masks/` folders, relabelling each pixel to
`TRACK_LABEL_OFFSET (2) + trackId` (0 = background, 1 = untracked). Wired into
`PipelineExecutor` after tracking; unit-tested (`buildRemap` + `remapPixels`).

The H2 masks label each object by its per-timepoint index, so the same physical
cell gets a different label in every timepoint. For tracking, the masks should
instead be labelled by the cell's **TrackMate track ID** so a tracked cell keeps
the same label across all timepoints — making the tracking visually inspectable
directly in Fiji (colour-by-label), complementing H4's `GIANI_tracks.csv` (which
gives centroids/tracks, while these masks give the actual lineage-shaped
segmentation).

- **Scope:** only when `TRACK_LINEAGE=true`. With tracking off, masks keep their
  current per-timepoint labels (behaviour-preserving).
- **Ordering problem:** masks are written per-timepoint inside the time loop, but
  TrackMate's LAP tracker only produces track IDs after all timepoints have been
  seen. Labelling must therefore happen in a post-tracking pass.
- **Two options:**
  - **Post-process the written PNGs (preferred):** after `CellLineageTracker`
    yields `(timepoint, Cell_Index) → track ID`, re-read each `*_masks/*.png`,
    remap the label values, and re-write. Self-contained in GIANI, no
    IAClassLibrary change, disk-bound and scalable to large `T`.
  - **Defer writing:** snapshot each timepoint's label stack (or `cells`) during
    the loop, then write all masks with track IDs after tracking. Cleaner output
    but holds `T` stacks in memory.
- **Label scheme:** in `<type>_track_masks/`, `0` = background, `1` = untracked
  cell (a reserved sentinel), and `2 + trackId` = tracked cell. The same public
  label (`2 + trackId`) is used in `GIANI_tracks.csv`, so masks and CSV agree.
  Shifting track IDs by 2 keeps background/untracked unambiguous; the
  per-timepoint object labels remain available in `<type>_masks/` for
  distinguishing individual objects. A dividing cell and its daughters share one
  label.
- **Done 2026-11-01:** true **lineage IDs** — re-label each post-division branch
  as its own ID with a `parent_track_id` so divisions read as distinct lineages
  (shared with H4; TrackMate's `TimeDirectedNeighborIndex` provides the graph
  primitives).
- **Hierarchy:** cell masks carry the lineage label; nucleus/punctae masks inherit
  the parent cell's track ID via the existing `Cell ID` association (same as H3).
- **Output shape:** write to a parallel folder set (e.g. `<type>_track_masks/`)
  rather than overwriting `<type>_masks/`, so the per-timepoint and track-labelled
  views coexist.

### Phase H decisions to confirm

1. ~~IAClassLibrary time-loading design~~ — resolved: v2.0.30 added the 8-arg
   `loadPixelData` + time metadata, and v2.2.1 (R3 `SourceProcess.loadPixels`)
   added the process-level `setTime` selector.
2. ~~**`TRACK_TIMELAPSE`**~~ — resolved (2026-10-19): explicit opt-in boolean
   (default `false`), not auto-detect `T > 1`.
3. ~~**Lineage target**~~ — resolved (2026-10-21): cells, via nucleus centroid.
4. ~~**Output shape**~~ — resolved (2026-10-21): `Time`/`Series` columns (done in
   `v2.3.0`) plus a `Track ID` column (H3).
5. ~~**Watershed `cells` reset**~~ — resolved: the library's
   `initialiseCellsWithNuclei(...)` empties `cells` per run (see H2).

Cross-repo consequence: v2.0.30 (loader) and v2.2.1 (process-level `setTime`) are
released, and GIANI re-pinned to `v2.4.0` to pick up the per-timepoint
measurement output. H1 (the GIANI time loop) is now done; no further
IAClassLibrary work is required for H1.

---

## Proposed decisions

To be confirmed with the maintainer; the defaults follow the sibling repos'
already-resolved decisions.

1. **License — GPL-3.0-or-later.** `LICENSE` and headers are already GPL-3;
   correct `pom.xml` from BSD-2. `license.copyrightOwners` to be confirmed
   (**David Barry** per the sibling precedent).
2. **Dependencies — stay on JitPack, pin to tags.** Do not vendor; do not use
   GitHub Packages for *dependencies*. Re-pin `IAClassLibrary` from the
   `fe92f24c6e` commit hash to a tagged release (`mcib3d-plugins` later dropped
   in F3).
3. **Target JDK — Java 21.** ✔ Adopted (2026-10-10). Align with `IAClassLibrary`,
   Fiji's runtime, and TrackMate ≥ 8; `pom-scijava` bumped to `45.1.0` and
   `scijava.jvm.version=21` set.
4. **Package namespace.** The library has **not** moved off `net.calm.*` (still
   `net.calm.iaclasslibrary` at `v2.5.0`), so there is no library-import
   migration to mirror. Any future rename of GIANI itself
   (`net.calm.giani` → `io.github.djpbarry.giani`) is an independent decision,
   not coupled to a library rename.
5. **Versioning — plain `X.Y.Z`, tag `vX.Y.Z`.** ✔ Adopted (2026-10-10). Follow the
   sibling convention: no `-SNAPSHOT` suffix; bump `<version>` on every code
   change (`fix`→patch, `feat`→minor, breaking→major); use Conventional Commits.
   (Version bumped `3.4.9` → `3.4.10` for the dependency `chore`.)
6. **Plugin framework — stay ImageJ 1.x.** Keep the Swing GUI + `PlugIn`-style
   model; establish the missing `plugins.config` (D5). A SciJava `Command`
   rewrite is out of scope.
7. **Version source.** ✔ Done (2026-11-02). `GianiDefaultParams.TITLE` now
   reads `Implementation-Version` from the JAR manifest (already written by
   `pom-scijava`) instead of the JAR filename, falling back to `"GIANI"` with no
   manifest. Output file/folder names still embed the version; decoupling them
   (stable `GIANI_Output` names + version recorded in `properties.xml`) was
   considered and not adopted for now.
8. **Timelapse tracking — TrackMate API in-process (option (b)).** For 4D
   datasets, treat each timepoint as an independent 3D stack and track the
   segmented **cells** (via their nucleus seeds) using the TrackMate API inside
   GIANI, rather than exporting to TrackMate. TrackMate supplies only the
   lineage; GIANI's hierarchy (cell → nucleus → punctae) is preserved by
   inheriting the parent cell's track ID in the children.
9. **Positioning — finish the plan, then feature-freeze; compete on interface.**
   ✔ Adopted (2026-10-10). MIA is the stronger general tool; GIANI's niche is
   simple, guided cell detection (its original Imaris-alternative purpose).
   Complete Phases A–H, then stop adding features and invest effort in making the
   wizard friendlier and the defaults sensible, pointing users at MIA for
   anything more ambitious. See "Scope & positioning".
10. **IAClassLibrary process parameters (R2) — accept R2a; R2b conditional,
    after Phase H.** Proposed (2026-10-18), in response to
    `GIANI-process-params-note.md`. IAClassLibrary plans to replace the
    `Properties` + `String[] propLabels` + integer-index contract with a typed
    `ProcessParams` facade (R2a, label strings stay as keys, no GIANI change) and
    later a canonical `Parameter` with a stable `key()` separate from `label()`
    (R2b, coordinated GIANI migration). GIANI's position:
    - **R2a:** welcome; verify each release against `PipelineExecutorIntegrationTest`
      / `PipelineBuilderTest` before re-pinning.
    - **R2b:** willing, but not before Phase H lands (ideally folded into Phase I),
      and only if: (a) label-keyed property files (CLI `-p`, HPC job lists, macro
      `loadPropertiesFile`, GUI "Load Parameters") still load via a label→key alias
      layer, alongside `DeprecatedProps`; (b) per-channel indexed parameters
      (`%s%d` labels such as `"Detect Spots in Channel 3"`) are supported, e.g.
      `Parameter.forChannel(i)`; (c) parameters are namespaced per process instance,
      because the same class runs twice (nuclear vs cell Gaussian filter/watershed)
      while `SERIES_SELECT_LABEL` stays intentionally shared; (d) the
      `Properties`/label `setup()` path survives as a deprecated overload for at
      least one transition release; (e) the macro API (`Ext.GIANI.setProperty`,
      `getPropertyList`) keeps accepting label strings. GIANI-specific vocabulary
      ("Nuclear Channel") and `GIANIParamInfos` tooltips stay owned by GIANI; the
      library defines generic parameters.
    - **Fallback:** if those conditions are too costly, keep R2a label keys
      indefinitely for GIANI (acceptable given the feature freeze, decision 9).
    - The process-level `setTime(int)` request for Phase H1 must not be coupled
      to, or blocked by, R2b.
11. **Retire the CALM suite; GIANI ships standalone.** ✔ Decided (2026-10-20).
    GIANI originally lived inside CALM (`net.calm.calm.GIANI_` in
    `calm-3.0.6.jar`), alongside BALM/FRAP/particle-analysis/tracking tools that
    are now largely redundant (superseded by GIANI, MIA, or other modern Fiji
    plugins). CALM is retired entirely; GIANI continues as the standalone
    `net.calm.giani` plugin (already the case since it was extracted). No CALM
    dependency or coexistence is required — old `calm-*.jar` /
    `iaclasslibrary-1.0.37.jar` installs should be removed when upgrading.

---

## Phase I — User-interface friendliness (the post-freeze priority)

With feature development stopping after Phase H, the interface is where GIANI
earns its place next to MIA.

### I1. Wizard architecture simplification

**Status: mostly done (2026-10-22 / 2026-11-01).** The factory-based preview
refactor landed (panels take a `Supplier<MultiThreadedProcess>`, and
`PipelineBuilder.buildPreviewProcess`/`buildLocalisationProcess` are the single
wiring source). A dedicated `TrackingPanel` now surfaces `PROCESS_ALL_TIMEPOINTS`
(renamed from `TRACK_TIMELAPSE`), `TRACK_LINEAGE`, `TIME_SELECT`, plus
`TRACK_LINKING_DISTANCE` (auto by default) and `TRACK_MAX_FRAME_GAP` after input
selection. Remaining: expose the motion model and `Track Spots` tunings, which
are deferred to a later pass.

**Known UX / bug follow-ups (logged 2026-10-31):**

- **`Track Timelapse` naming was misleading — renamed in `bcfa31a` (3.10.0).**
  It only widens the per-series `Time` loop (`PipelineExecutor.timeRange`) to
  analyse every timepoint; it does not generate any tracking/linkage.
  `Track Lineage` independently runs TrackMate and emits `GIANI_tracks.csv` +
  `*_track_masks`. The key is now `PROCESS_ALL_TIMEPOINTS` ("Process All
  Timepoints"), with a `DeprecatedProps` entry mapping the old label.
  **The underlying trap is still open:** the two flags remain independent, so at
  defaults (`TRACK_LINEAGE=true`, `PROCESS_ALL_TIMEPOINTS=false`) only `t=0` runs
  and tracking silently produces no output. I3 Step 2 closes it by disabling
  *Track Lineage* unless all timepoints are selected.
- **Toggle-persistence bugs (same class) — fixed in `fc89226`:** (a) `TopHatFilterPanel`
  inits its enable toggle with `setSelected(...)` so it reflects `ENABLE_TOP_HAT_FILTER`;
  (b) `GIANIUI.collectPanelState()` (reentrancy-guarded) persists every panel's state
  before a preview builds its fresh pipeline.
- **Startup crash (eager preview build) — fixed 2026-11-01.** `initComponents()` built a
  full preview pipeline per panel just to read `.getPropLabels()`, each running
  `collectPanelState()` and persisting the unpopulated series combo's `"Item 1"` into
  `SERIES_SELECT`, crashing the watershed. Fixed via `PipelineBuilder.getStagePropLabels(int)`
  + per-stage `get*PropLabels()` helpers (the `getFociPropLabels` pattern), so panels no
  longer build processes at startup.

**Original problem statement (2026-10-18) — resolved; kept for rationale.** The
wizard was over-built: `GIANIUI.initComponents()` assembled the fixed pipeline
inline (each `PipelineBuilder.getDefault…()` call creating a process) and wired
each process into a panel for preview, while `nextButton`/`previousButton`
called `addProcess()`/`removeProcess()` to grow and shrink a `ProcessPipeline`
during navigation. That duplicated `buildFullPipeline` (headless) and was the
source of the index-coupling fragility; the pipeline is fixed, so the
incremental "build" was theatre, and the only real reason panels held process
instances was per-stage preview.

The three refactor goals have all landed:

1. ✔ **Single source of truth** — `PipelineBuilder.buildFullPipeline(props, cells)`
   is the only place the pipeline is assembled.
2. ✔ **Wizard as a parameter collector** — `addProcess`/`removeProcess` and the
   inline pipeline are gone; `nextButton`/`previousButton` only move
   `layerIndex` and toggle panel visibility.
3. ✔ **Decoupled preview** — each panel holds a `Supplier<MultiThreadedProcess>`
   that builds its stage on demand from the current config
   (`GIANIUI.buildPreviewProcess` → `collectPanelState()` +
   `PipelineBuilder.buildPreviewProcess`), rather than holding a shared process.
   Since 3.13.10 the prop-label arrays come from
   `PipelineBuilder.getStagePropLabels(int)`, so no processes are built at
   startup at all.

The `componentList` ↔ `ProcessPipeline` coupling and the `checkIfStarDist`
re-wiring hack are both removed. The guided wizard UX stays — GIANI's niche is
opinionated cell detection for non-experts; TrackMate's Settings/execution
separation was a partial template, but its plugin-style extensibility was
deliberately not adopted for a fixed pipeline.

The timelapse and tracking controls that H1/H3 deferred to this phase have also
landed, as `TrackingPanel` (see the status note above). Still outstanding: the
motion model and `Track Spots` tunings, and the control redesign in I3 Step 2.

### I2. Friendliness & polish

- **Sensible, non-zero defaults** ✔ Done (2026-11-02). The hard-coded developer
  paths in `GianiDefaultParams.initialise()` were already replaced with
  `user.home` (D1); the degenerate `"0.0"` filter/detection radii are now
  biological starting values (nuclear/cell filter `1.0`, top-hat `10.0`, nuclear
  radius `5.0`). The `"0.0"` quality thresholds remain as "detect all".
- **Reduce the number of required decisions.** ✔ Done (2026-11-02). An
  "Advanced Options" toggle in the wizard's button bar collapses the fine-tuning
  panels (nuclear detection/filtering/top-hat/segmentation, cell filtering/
  segmentation, tracking) behind the default path of: pick folder → pick
  channels → run. Advanced mode still exposes the full pipeline.
- **Validate input and explain failures in the UI.** ✔ Done (2026-11-02). The
  wizard's Run action now calls `validateInput()` first: it checks the input path
  exists (and, for a directory, that it contains valid image files) and surfaces
  a `GenUtils.error` dialog on failure instead of falling through to log-only
  errors. Follow-up (2026-11-02): `PipelineExecutor` now skips a file that
  Bio-Formats cannot open instead of aborting the whole run (single-file inputs
  bypass the directory validity check).
- **Inline help and tooltips.** ✔ Done (2026-11-02). Audited the panels and filled
  the gaps: added `GIANIParamInfos` entries for the tracking parameters
  (`PROCESS_ALL_TIMEPOINTS`, `TIME_SELECT`, `TRACK_LINEAGE`,
  `TRACK_LINKING_DISTANCE`, `TRACK_MAX_FRAME_GAP`), `ENABLE_TOP_HAT_FILTER`, and
  `NUC_DETECT_MODE` (whose method combo had a null tooltip); switched
  `TrackingPanel` to look up tooltips from `GIANIParamInfos`; and added the
  missing tooltip to the top-hat enable toggle.
- **A quick-start flow.** ✔ Done (2026-11-02). Added a "Quick Start" section to
  `README.md` (launch → pick folder → pick channels → run → open results), plus a
  note pointing at `Advanced Options` for parameter control and at MIA for
  workflows beyond GIANI's focused scope.
- **Preview fidelity:** the preview panels are the main differentiator over a
  config file; make sure defaults and previews make it obvious when a
  segmentation is wrong.

This phase is deliberately broad and is expected to be driven by user feedback
once the modernisation lands.

### I3. GUI label and control review (planned 2026-11-03)

Prompted by live testing of 3.13.6: sentinel defaults such as `Specific
Timepoint = -1` and `Linking Distance = -1` are confusing, and many labels are
jargon-heavy or over-long. Planned in three steps, to follow the bug fixes
listed under "Prerequisite" below.

**Key constraint.** On-screen labels *are* the parameter keys:
IAClassLibrary's `PropertyExtractor` pairs each `JLabel` (via `setLabelFor`)
or `JToggleButton` text with its control, and that text is the key written to
`properties.xml` and accepted by the macro function `Ext.setProperty`. Likewise, dropdown
options are the stored values. Therefore:

- Panel *titles* are display-only and can change freely.
- Parameter *labels* can only change by renaming the key, with an old→new
  `DeprecatedProps` entry so saved files and macros keep working.
- Changing stored *values* (e.g. 1-based channel/series numbering to match
  Fiji) is not GIANI-only: IAClassLibrary parses values such as `"0"`
  directly. **Deferred**; cover with tooltips meanwhile.

**Prerequisite (bug, fix first) — ✔ Fixed 2026-11-03 (3.13.8):** all three
paths now load via `GianiDefaultParams.loadProperties`. Previously,
`updateDeprecatedProps` was only called by `GIANIUI.loadParameters`. Headless (`GIANI.init`) and macro
(`GIANIMacroExecutor.loadPropertiesFile`) loading never migrate old names, so
renames silently drop settings on those paths (already true for
`Track Timelapse` → `Process All Timepoints`). `AGENTS.md` wrongly states
otherwise.

**Step 2 — Tracking panel redesign — ✔ Done (2026-11-06, 3.14.0).**

As planned: a **Timepoints to Analyse** dropdown (*First timepoint only* / *All
timepoints* / *A single timepoint*) plus a 1-based **Timepoint** field; **Track
Lineage** unavailable unless *All* is selected; **Linking Distance** as
*Automatic* / *Specify below* with a **Max Linking Distance** field and a units
suffix; `Max Frame Gap` → **Max Missing Timepoints** (with a `DeprecatedProps`
entry). Tooltips and `docs/start/tracking.rst` updated. Storage is unchanged —
`PROCESS_ALL_TIMEPOINTS`, `TIME_SELECT` (still 0-based, `-1` unset) and
`TRACK_LINKING_DISTANCE` (`-1` automatic) — so old files, the CLI and the macro
API are unaffected.

Two implementation findings worth keeping:

- **The new controls are deliberately *unbound* from `PropertyExtractor`** (their
  labels do not `setLabelFor`), and `TrackingPanel` maps them to and from the
  stored keys itself. Binding them cannot work: `PropertyExtractor` recurses into
  a panel *after* calling its `update()`, so a raw read of a bound control always
  overwrites whatever `update()` derived. This also keeps the friendlier
  vocabulary out of `properties.xml` entirely, so no new keys were introduced.
- **Disabling *Track Lineage* is not sufficient** to close the trap:
  `PropertyExtractor` harvests disabled controls too (its `isEnabled` check is
  commented out), so a disabled-but-selected toggle would still write
  `Track Lineage=true`. The panel therefore *deselects* it whenever the mode
  cannot produce tracking, in both `update()` and `setVariables()`.

**Not changed:** the shipped defaults remain `PROCESS_ALL_TIMEPOINTS=false` with
`TRACK_LINEAGE=true`. The GUI now reconciles that pair at run time, but changing
the stored default would silently disable tracking for headless/HPC users who
set only `PROCESS_ALL_TIMEPOINTS`.

**Step 3 — Panel titles and small text fixes (display-only, low risk). ✔ Done
(2026-11-28, 3.15.0)**, as tabled below, except the ilastik capitalisation, which
turned out to be key renames and moved to Step 4. The three StarDist checks that
compared `this.title` against these constants used `String.matches` (a regex), so
the parenthesised "Remove Background (Nuclear Channel)" would have silently
stopped StarDist disabling the top-hat panel; they now use `equals`, and
`TopHatFilterPanelEnabledStateTest` was shown to fail with `matches` plus the new
title.

| Current title | Proposed |
|---|---|
| Blob Detection to Approximate Locations of Nuclear Centroids | Find Nuclei |
| Gaussian Filtering to Suppress Noise in Nuclear Channel Prior to Segmentation | Smooth Nuclear Channel |
| Top Hat Filtering to Homogenise Background in Nuclear Channel Prior to Segmentation | Remove Background (Nuclear Channel) |
| Segmentation of Nuclei Using Centroids as Seeds | Segment Nuclei |
| Gaussian Filtering to Suppress Noise in Cell Channel Prior to Segmentation | Smooth Cell Channel |
| Segmentation of Cells Using Nuclei as Seeds | Segment Cells |
| Blob Detection to Approximate Locations of Spots in Channel N | Find Spots in Channel N |

Also: "Specify Location" → "Browse…"; "Measure Preview" → "Preview
Measurements"; consistent capitalisation of the ilastik labels. Caveats:
`FilteringPanel`/`TopHatFilterPanel`/`SegmentationPanel` compare
`this.title` against the `*_TITLE` constants (StarDist panel-disabling), so
change the constants, not the call sites; and check
`FOCI_CENTROID_LOCALISATION_TITLE`, which appears in `DeprecatedProps` (may
double as a key) before renaming it.

**Step 3b — Titles for the four untitled panels. ✔ Done (2026-11-28, 3.17.0)**
with the four titles below, plus three rewordings agreed the same day so the
wizard reads consistently: *Find Nuclei* → **Detect Nuclear Centres** (it places
one seed per nucleus, which *Segment Nuclei* then outlines), *Remove Background
(Nuclear Channel)* → **Remove Background in Nuclear Channel** (parallel with the
other channel titles, no parentheses), and *Find Spots in Channel N* → **Detect
Spots in Channel N** (matching the "Detect" wording of the labels inside the
panels, which cannot change without key renames). The headings are added by
`PanelTitle.addTo`, which shifts the existing rows down. Not yet seen in Fiji.
Original plan, spotted in the 3.15.0 live test: the Tracking panel has no title.
Only the six pipeline-step panels (`FilteringPanel`, `MaximaFinderPanel`,
`SegmentationPanel`, `TopHatFilterPanel`) show the bold `TITLE_FONT` heading;
`TrackingPanel` (hand-written without one), `SelectInputPanel`,
`MeasurementPanel` and `LocalisationPanel` have none. Proposed:

| Panel | Title |
|---|---|
| `SelectInputPanel` | Select Input |
| `TrackingPanel` | Timelapse and Tracking |
| `MeasurementPanel` | Measure |
| `LocalisationPanel` (the final "click Run" panel) | Ready to Run |

Display-only and low risk, provided each title is a plain `JLabel` that does
**not** call `setLabelFor` (otherwise `PropertyExtractor` would treat its text
as a key). Add `*_TITLE` constants alongside the others in
`GianiDefaultParams`, use `TITLE_FONT`, and check the layout in Fiji; the
`MeasurementPanel` and `SelectInputPanel` grids will need a new top row.

**Step 4 — Parameter renames (each needs a `DeprecatedProps` entry).**

**Status (2026-11-28):** Dave scoped this release to the plain label renames
(rows 1–5 and the ilastik row), ✔ done in 3.16.0. One departure: the simple and
advanced nuclear thresholds became *Simple Detection Threshold* / *Advanced
Detection Threshold*, not one shared "Detection Threshold", because the label is
the key and the two controls would overwrite each other. The separation dropdown,
the detection-method option strings and the per-channel spot labels are deferred
to a later release.

The three rows marked *(added 2026-11-28)* — the two look-alike nuclear channel
choices, "Select Channels to Measure", and the "blob"/"spot" wording — were
written up on one machine (3.15.2) while 3.16.0 was being implemented on another;
the two met in a merge (3.16.1). They are not in 3.16.0.

**Group 2 — scoped 2026-11-29 (Dave). ✔ Done 2026-11-29 (3.18.0)**, exactly as
tabled below (Dave confirmed the per-channel wording), with `DeprecatedProps`
entries (`*_3_17`) and tests in `ParameterRenameMigrationTest`. All of the following
go into this release as plain renames, each with a `DeprecatedProps` entry
(names checked against current source on 2026-11-29; none collides with the
migration prefix rule, but `noCurrentKeyStartsWithADeprecatedName` must stay
green):

| Constant | Current key | New key |
|---|---|---|
| `BLOB_NUC_CHAN_SELECT_LABEL` | Nuclear Channel | Channel for Finding Nuclei |
| `NUC_SEG_CHAN_SELECT_LABEL` | Channel for Nuclear Segmentation | Channel for Segmenting Nuclei |
| `CELL_SEG_CHAN_SELECT_LABEL` | Channel for Cell Segmentation | Channel for Segmenting Cells |
| `CHAN_FOR_MEASURE` | Select Channels to Measure | Channels to Measure |
| `BLOB_CHAN_DETECT_THRESHOLD` | Grey Level Thresholding for Blobs in Channel N | Grey Level Thresholding for Spots in Channel N |
| `BLOB_CHAN_SEG_THRESH_METHOD` | Threshold Method for Blob Detection for Channel N | Threshold Method for Spot Detection for Channel N |
| `BLOB_CHAN_CENTROID_LOCALISATION_METHOD` | Choose a Method to Detect Blobs in Channel N | Choose a Method to Detect Spots in Channel N |

The per-channel names keep the existing "… Channel " prefix form (see
`isBarePerChannelKey`). The exact per-channel wording above is a proposal made
while scoping; confirm it when implementing. This reverses the 3.16.0 deferral
of the per-channel spot labels; the two control redesigns (4b) stay deferred.

**Also decided 2026-11-29: `Ext.GIANI.setProperty` must migrate deprecated
names. ✔ Done 2026-11-29 (3.17.3)** via the shared
`GianiDefaultParams.currentName`; `GIANIMacroExecutorTest`. Original
description: it stored whatever name it was given, so a macro written before a
rename (e.g. `setProperty("Localise Spots", "true")`, renamed in 3.16.0) silently
sets a key nothing reads: the setting is lost with no warning. Files loaded with
`loadPropertiesFile` are migrated; single `setProperty` calls are not. Fix: map
the name through `DeprecatedProps` (same longest-prefix rule as
`updateDeprecatedProps`), store it under the current name, and `IJ.log` a
deprecation notice naming both; add a unit test. Do this with or before the
group 2 renames, since each rename widens the gap.

| Current key / label | Proposed |
|---|---|
| Nuclear Radius for Simple Centroid Detection | Approximate Nuclear Radius |
| Quality of Simple / Advanced Nuclear Centroid Detections | Detection Threshold |
| Minimum Nuclear Radius for Advanced Centroid Detection | Minimum Nuclear Radius |
| Downsizing Factor for Top Hat Filter for Nuclear Channel | Downsampling Factor (speed-up) |
| Localise Spots | Detect Spots |
| Nuclear / Cell Volume Marker + Membrane Marker (two mutually exclusive toggles) | One dropdown, **Separate Touching Nuclei/Cells By**: *Distance Only* / *Distance + Intensity Edges*; disable *Distance Weighting* for *Distance Only* |
| Detection Method options: Simple Nuclear Centroid Detector / Advanced Nuclear Centroid Detector / Grey Level Thresholding | Simple (fixed size) / Advanced (variable size) / Intensity Threshold |
| ilastik labels with inconsistent capitalisation: Location of ilastik installation; Select channel to use in ilastik output; Probability threshold for ilastik output; Filter radius to smooth ilastik output (and their per-channel `… for Channel N` forms) | Title Case, matching the other labels (moved from Step 3 on 2026-11-28: these labels are `MaximaFinderPanel` property keys, so this is a rename) |
| Nuclear Channel (`BLOB_NUC_CHAN_SELECT_LABEL`, the channel used to *find* nuclear centres) vs Channel for Nuclear Segmentation (`NUC_SEG_CHAN_SELECT_LABEL`) — read as the same thing *(added 2026-11-28)* | Channel for Finding Nuclei / Channel for Segmenting Nuclei |
| Select Channels to Measure *(added 2026-11-28)* | Channels to Measure |
| Grey Level Thresholding for Blobs in Channel N — mixes "blobs" with "spots" used elsewhere *(added 2026-11-28)* | Intensity Threshold for Spots in Channel N (and review the other per-channel "Blob" labels, e.g. Threshold Method for Blob Detection for Channel N, for the same inconsistency) |

**Suggested split (2026-11-28):**

- **4a — plain renames:** every row above except the two control redesigns
  (the first group is done in 3.16.0; what remains is the three *added* rows and
  the per-channel spot labels). Each is a key rename plus a `DeprecatedProps`
  entry; the 3.14.3 migration
  semantics (old key removed, current name wins) make these safe, and
  `noCurrentKeyStartsWithADeprecatedName` must stay green, so no new name may
  extend an old one. Update `GIANIParamInfos` tooltips, the user docs, and any
  test that pins a label.
- **4b — control redesigns, separately and last:** the volume/membrane-marker
  toggles → one *Separate Touching Nuclei/Cells By* dropdown, and the
  detection-method option strings. Both change control types or stored values,
  not just names: the detection-method options double as boolean keys
  (`NUC_MAXIMA_DETECT_BLOBS` etc., reconciled by
  `DeprecatedProps.mapControlChanges`), and the marker toggles are two keys that
  would become one. Consider the I3 Step 2 pattern (unbound controls mapping
  onto unchanged stored keys) to avoid touching `properties.xml` at all.

Per-channel spot labels (`... in Channel N`) follow the same renames. Decide
before release how far Step 4 goes, since it touches every saved parameter
file.

**Output-format questions raised by the same run (decided 2026-11-29, not yet
implemented):**

- Spot rows go into the main results CSV (3,455 of 3,686 rows in the
  CHO test run), adding `Nuclear`/`Channel` columns that are blank for
  nucleus/cell/cytoplasm rows, and each spot row inherits its cell's
  `Track ID`. Spots already have `spot_summary_data.csv`; consider a separate
  per-spot CSV. **Decision (Dave): split them out in this release. ✔ Done
  2026-11-29 (3.18.1)**: `PipelineExecutor.splitSpotRows` (label pattern
  `-S<n>_Spot_`), `<TITLE>_Spots.csv`, and an unsaved spots CSV fails the run
  like the results CSV (its rows used to be part of it);
  `PipelineExecutorSpotSplitTest`. Verified live 2026-11-29 on
  `test_data/single_timepoint` (see the revision log). Original plan:
  Just before
  `PipelineExecutor` saves the results table, move the spot rows (identifiable by
  `Label` `…_Spot_T<t>_Channel_<n>…`; confirm against a live table when
  implementing) into a separate CSV, e.g. `<TITLE>_Spots.csv`, keeping
  `Cell_Index`, `Time`, `Series` and `Track ID`; the main CSV keeps only nucleus,
  cell and cytoplasm rows and loses the spot-only `Nuclear`/`Channel` columns.
  No IAClassLibrary change needed. Decide when implementing whether a spots CSV
  that cannot be saved fails the run like the results CSV
  (`PipelineExecutor.csvOutputsSaved()`). Update `docs/complete/index.rst` and
  the integration tests that read the main CSV.
- `Label` values are inconsistent: Nucleus/Cytoplasm/Spot labels include
  `_T<t>` but Cell labels do not (from IAClassLibrary), so Cell labels are not
  unique without the `Time` column. **Decision (Dave): fix in IAClassLibrary in
  a later library release; no GIANI change.** Meanwhile document in
  `docs/complete/index.rst` that a row is identified by `Label` together with
  `Time`. Raise it with the IAClassLibrary repo (outward-facing, so Dave's call
  when and how).

### Known issues (deferred, logged 2026-11-03)

Found while fixing the unreadable-input abort (3.13.4); judged lower priority
than the release and deferred.

- **Header-valid but truncated files in a directory batch (unverified).**
  `BioFormatsFileLister.obtainValidFileList` rejects files Bio-Formats cannot
  identify, but a file with a valid header and truncated/corrupt pixel data may
  pass the lister and `setId`, then fail later in a process's
  `loadPixelData`. Such failures surface as `ExecutionException`s that are
  logged per process, but anything unchecked outside the process loop would
  still escape `PipelineExecutor.run()` and abort the batch without writing
  output. To do: reproduce with a deliberately truncated OME-TIFF, then decide
  on per-file error isolation (catch per file, log, skip, keep going).
- ~~**CLI exit code is always `0`.**~~ ✔ **Fixed 2026-11-06 (3.13.14).**
  `main` now delegates to `GIANI.runHeadless(String[])`, which returns
  `EXIT_SUCCESS`/`EXIT_FAILURE` and is unit-testable without killing the JVM;
  `init` returns a boolean, and `run(Properties)` returns whether the pipeline
  completed, using an uncaught-exception handler on the `PipelineExecutor`
  thread (an `Error` such as `OutOfMemoryError` is wrapped, since
  `GenUtils.logError` takes an `Exception`). Validation early-exits now return
  non-zero too: a scheduler should see a bad invocation as a failed job.
  Loading an unreadable properties file is now fatal rather than silently
  continuing with defaults, which would have produced plausible-but-wrong
  output. Six tests in `GianiExitCodeTest` pin the failure paths.
  ~~**Still open:** errors that `PipelineExecutor` catches and logs internally
  do not mark the run as failed.~~ ✔ **Decided and fixed 2026-11-26
  (3.14.11):** failing to save the results CSV, or `GIANI_tracks.csv` when
  tracking produced tracks, now fails the run (exit `1`); the other outputs are
  still attempted. Masks, `properties.xml` and the spot-summary annotation stay
  log-only. `PipelineExecutor.saveCsvOutputs` / `csvOutputsSaved()`, checked by
  `GIANI.run`; five tests in `PipelineExecutorCsvOutputTest`, and both
  integration tests now assert `GIANI.run` returns `true`.
  **New open question (found while testing):** `DataWriter.saveResultsTable`
  writes nothing for an empty results table, so a run that measured nothing
  (every input unreadable, or no objects found) has no CSV and still exits
  `0`. Decide whether that should fail, or at least write a header-only CSV;
  `runThatMeasuredNothingWritesNoCsvAndStillSucceeds` pins today's behaviour.

Found during the docs content review (2026-11-03):

- ~~**Wizard help buttons point at the retired GitHub wiki.**~~ ✔ **Fixed
  2026-11-26 (3.14.7).** The nine help links now open
  `giani-docs.readthedocs.io/en/development/<page>.html`, built from a single
  `GIANIUI.DOCS_BASE_URL` and per-panel `HELP_*` page constants;
  `GIANIUIHelpPagesTest` checks each page exists under `docs/` and that no wiki
  link remains. (`GIANI -h` and the `GIANI.main` Javadoc had already moved to
  the RTD root.) **Still open:** the site's default `latest` build (which the RTD
  root redirects to) is a stale copy of the retired giani-docs repo, with
  `docs/`-prefixed paths and no tracking page; master has no `docs/` folder, so
  only `development` is current. Either set the RTD default version to
  `development` (dashboard) or switch `DOCS_BASE_URL` once master/stable carries
  the docs. `TrackingPanel` has no help link yet (`docs/start/tracking.rst`
  exists).
- ~~**`GIANI -h` on its own is never parsed.**~~ ✔ **Fixed 2026-11-26
  (3.14.8).** The argument loop runs `i < args.length - 1` (it reads each
  flag's value from `args[i + 1]`), so a lone `-h` was skipped and the run
  failed with "No valid properties file specified". `runHeadless` now checks
  for `-h`/`--help` anywhere before the loop, logs `GIANI.USAGE` (a flag
  summary) and exits `0` without running anything. Four tests in
  `GianiExitCodeTest`; `-h` is back in `docs/cluster/index.rst`.
- ~~**Spot-detection panels are hidden unless Advanced Options is on.**~~
  ✔ **Fixed 2026-11-27 (3.14.13)**; implementation notes follow the decisions
  below. Original report:
  `addAdditionalBlobDetectionPanels` adds the per-channel spot panels only to
  `componentList`, not `corePanels`, so on the default path *Localise Spots*
  silently uses default detection settings (blob radius/threshold `0.0`).
  Documented in `measure/localising_spots.rst`.
  **Investigated 2026-11-26 — worse than "default settings":** a radius of `0`
  makes TrackMate's `LogDetector` (called exactly as
  `MultiThreadedMaximaFinder.run` does, radius in calibrated units) return
  **every voxel as a spot**, whatever the threshold. Probe on a synthetic
  64×64×16 stack (0.2 µm pixels, noise plus three ~0.5 µm spots):

  | radius | threshold | spots found |
  |---|---|---|
  | 0.0 | 0 | 65,536 (every voxel) |
  | 0.0 | 50 | 65,536 |
  | 0.5 µm | 0 | 626 (mostly noise) |
  | 0.5 µm | 50 | 3 (correct) |

  So *Localise Spots* on the default path currently produces meaningless spot
  data (and is likely slow and memory-hungry on real stacks; not run on real
  data). The threshold has no universal default, since it depends on image
  intensity, so the user must see a preview.
  **Decided (Dave, 2026-11-26); ✔ implemented 2026-11-27 (3.14.13):**
  1. Show the per-channel spot panels (with Preview) on the default path
     whenever *Localise Spots* is ticked, not only with Advanced Options on
     (add them to `corePanels` after the measurement panel). UI only.
  2. Default spot radius `0.5` µm instead of `0.0` in
     `PipelineBuilder.setDefaultFociParams` (`putIfAbsent`, so saved files keep
     their values and old analyses stay reproducible). Threshold default stays
     `0`; the visible panel and preview cover it.
  3. Refuse to run when a channel using the simple (LoG) spot detector has a
     radius ≤ 0: a dialog in the GUI (`validateInput`), and a logged error plus
     exit `1` headless. This catches old `properties.xml` files that store
     `0.0` explicitly, which today silently produce every-voxel spots.

  Update `measure/localising_spots.rst` (drop the "default settings" note) and
  the tooltip, and add tests: default radius, validation for each detector
  method (Hessian/StarDist/ilastik/thresholding must not be blocked by a 0
  blob radius), and panel visibility.

  **Implemented as:** (1) `GIANIUI.addAdditionalBlobDetectionPanels` slots the
  per-channel spot panels into `corePanels` after the measurement panel, through
  the static `GIANIUI.insertAfter`; the colocalisation panel stays
  advanced-only. (2) `PipelineBuilder.DEFAULT_SPOT_RADIUS = "0.5"`, used by
  `setDefaultFociParams` with `putIfAbsent`. (3) `PipelineBuilder.spotRadiusProblems`,
  shared by `GIANIUI.validateInput()` (dialog) and `GIANI.run` (logged `ERROR:`,
  exit `1`; this also covers the macro API). Choices made while implementing:
  - **The detector is decided by the four `*_DETECT` flags, not the method
    string.** Read from `MultiThreadedMaximaFinder.run` in IAClassLibrary
    v2.5.0: threshold, then Hessian, then StarDist, then ilastik, else LoG. The
    `METHOD` string and `BLOB_DETECT` play no part, so keying the check on the
    string would have been wrong. `usesSimpleSpotDetector` mirrors this and must
    be revisited when the pin changes.
  - **A missing, blank, non-numeric or non-finite radius also counts as
    invalid**, not only one that is ≤ 0. A hand-written file lacking the key
    would otherwise fail later with the library's "Missing value" error.
  - **The headless check is in `GIANI.run`, not `GIANI.init`**, so the macro
    API and tests get it too; the cost is that an empty output folder has
    already been created when it fails.
  - Version bump chosen as `fix` (3.14.13), not `feat`, since the headline is
    removing silently meaningless output; easy to revise if you disagree.

  **Live-tested 2026-11-27 (3.14.13, installed in Fiji):** Dave confirmed all
  four checks first-hand (panels on the default path, the refusal dialog, an old
  file not wrongly blocked, saved parameters). The panels and dialog are
  on-screen behaviour that only a live run shows; the output folder
  (`test_data/single_timepoint/GIANI-3.14.13_Output`) evidences only the
  old-file check, and the full detail is in `REVISION_LOG.md`. That run loaded a
  saved file, so its stored radius (`0.0`, with the advanced detector) was kept
  as designed. **The 0.5 µm default was then checked on real data** from a fresh
  session (same day, `GIANI-3.14.13_Output_(1)`): channel 0 reproduced the 3.7.4
  baseline at identical settings (2,893 spots vs 2,891); channels 1 and 2 were
  run at a different threshold from the baseline and are not comparable. Panel
  ordering is unit-tested only through the static helper, since `GIANIUI` is a
  `JFrame`.
- ~~**`Max Missing Timepoints` is stored blank on a fresh session (regression
  from 3.14.0, found 2026-11-27).**~~ ✔ **Fixed 2026-11-27 (3.14.16).**
  Original report: `TrackingPanel` never sets `maxMissingField`'s
  text, so the first collect of panel state writes `""` over the default `2`; the
  executor then logs `Max frame gap not a parsable integer - using default.` and
  falls back, so results are unaffected, but every saved `properties.xml` carries
  a blank value and the Advanced Tracking panel shows an empty field. Loading a
  parameters file first (READ before WRITE) masks it, which is why the 3.14.0
  live test missed it. Reproduced in isolation; detail in `REVISION_LOG.md`.
  **Fix:** the field's text is set once at construction, not in
  `readFromProps()`, which would have extended the navigation problem in the next
  item to this field too. `TrackingPanelStateTest` (5) builds the panel and
  checks what a collect writes.
- ~~**Uncollected edits to the Tracking panel's timepoint and linking controls are
  discarded when the panel is re-entered (found 2026-11-27; from the 3.14.0
  design).**~~ ✔ **Fixed 2026-11-27 (3.14.17).** Original report:
  `GIANIUI.updateLayer` calls `update()` on the panel
  being navigated to, and `TrackingPanel.update()` calls `readFromProps()`, which
  rebuilds the unbound controls from `props`. Nothing collects the panel's state
  when you leave it, so Next then Previous resets them. Probe against the built
  classes: after selecting *Specify below*, typing `7.5` and calling `update()`,
  the mode reads *Automatic* and the distance is empty. Edits survive if
  something collects in between (a Preview on any panel, or Run), so it bites
  only a user who goes back to the Tracking panel without previewing first, and
  then the value actually used is the stale one. Not reachable headless.
  **Fix (Dave chose collect-on-leave):** `TrackingPanel.setVisible` collects the
  panel's state when it goes from visible to hidden, so `props` is authoritative
  again before `update()` re-reads it. Only the visible-to-hidden transition
  counts, because `updateLayer` hides every panel on every navigation and an
  already-hidden panel must not write stale controls over `props`. This also
  covers the Advanced Options toggle. Covered by `TrackingPanelNavigationTest`
  (3). The other panels were audited the same day; see the next item.
- ~~**Uncollected channel selections on the Filtering, nuclear Maxima Finder and
  Measurement panels are discarded on re-entry (found 2026-11-27 by auditing
  every `update()`).**~~ ✔ **Fixed 2026-11-27 (3.14.19), option A.** Original
  report: same mechanism as the Tracking panel:
  `GIANIUI.updateLayer` calls `update()` on the panel it shows, these panels
  rebuild a combo or list model and re-select from `props`, and nothing collects
  the panel when it is left. Probed against the built classes and the 3-channel
  fixture (simulate an edit, then the re-entry `update()`):

  | panel | control | after re-entry |
  |---|---|---|
  | `FilteringPanel` (nuclear and cell) | channel combo | **lost** (`2` → `0`) |
  | `MaximaFinderPanel` (nuclear) | channel combo | **lost** (`2` → `0`) |
  | `MeasurementPanel` | channel list | **lost** in isolation (`[1, 2]` → none) |
  | `FilteringPanel`, `MaximaFinderPanel` | radius / threshold text fields | kept |
  | per-channel spot `MaximaFinderPanel` | radius field (channel combo is hidden) | kept |
  | `TopHatFilterPanel` | enable toggle, radius | kept |
  | `SegmentationPanel` | threshold combo, weighting, volume/membrane toggles | kept |

  The channel combos matter most: the nuclear and cell segmentation channels are
  chosen there. The control visibly reverts, so it is noticeable, but a user who
  does not re-check goes on to run with the stale channel. It bites only after
  Next then Previous with no Preview in between; going forward only is safe,
  because Run collects every panel. `MeasurementPanel` is probably protected in
  the wizard because mouse clicks on its list and toggle are forwarded to
  `GIANIUI`, which collects the whole frame (by code reading; not verified
  live), leaving keyboard-only changes uncovered.
  **Tested remedy:** a plain `panel.setProperties(props, panel)` (a WRITE of the
  bound controls) before `update()` preserved the combo edit on both panels.
  `setVariables()` is **not** a suitable collect for these panels: it also calls
  `setupProcess()`, which builds a preview pipeline, and eager collects of
  unpopulated panels caused the 2026-11-01 startup crash. Options were (A)
  collect in `GIANIUI.updateLayer`, (B) a `setVisible` override per panel, (C)
  accept it.
  **Fix (Dave chose A):** the navigation sequence is now the static
  `GIANIUI.navigate`, which first calls `panel.setProperties(props, panel)` on
  every *visible, `Updateable`* panel and only then hides everything and updates
  the panel shown. Visible-only because a hidden panel's controls may be stale;
  `Updateable`-only because only those re-read `props`. `TrackingPanel` keeps its
  own `setVisible` collect (it has unbound controls that `setProperties` does not
  write). Covered by `GIANIUINavigationTest` (8): the order of events on stub
  panels, and the real Filtering, nuclear Maxima Finder and Measurement panels on
  the fixture. **Not seen in the wizard.**
- ~~**`TopHatFilterPanel` re-enables its fields on re-entry even when top-hat is
  switched off (found 2026-11-27; cosmetic).**~~ ✔ **Fixed 2026-11-27
  (3.14.19):** `update()` now re-applies the toggle's enabled state after
  `setComponentsEnabled()`, and only when the panel itself is enabled, so a panel
  disabled by StarDist stays disabled. `TopHatFilterPanelEnabledStateTest` (4).
  Original report: `update()` calls
  `setComponentsEnabled()`, which enables every child, overriding the toggle's
  own disabling. Probe: toggle off → radius field disabled; after `update()` →
  enabled. The stored value is unaffected and the filter still does not run, so
  only the display is misleading.
- **✔ Fixed 2026-11-29 (3.19.0); live-tested in Fiji the same day** (activation,
  `Ext.getPropertyList`, `Ext.setProperty` with a renamed key; a full `Ext.run()`
  exposed the missing-output-folder bug fixed in 3.19.1). Confirmed
  broken by reading CALM's `GIANI_Macro_Extensions`, the `PlugIn` that used to
  register the extension: ported as `GIANIMacroExtensions`
  (`Plugins > GIANI > GIANI Macro Extensions`), with `PluginsConfigTest`
  guarding `plugins.config`. Functions are `Ext.<name>`, not `Ext.GIANI.<name>`.
  Original report: **Macro extension activation unverified.** `plugins.config` registers
  `GIANIMacroExecutor` under `Extensions`, but the class implements only
  `MacroExtension` (not `PlugIn`) and never calls
  `Functions.registerExtensions`, so `Ext.GIANI.*` may not be reachable from a
  macro. To do: test in Fiji; if broken, add a small `PlugIn` that registers
  the extension (the usual ImageJ pattern) and document the activation line
  in `docs/cluster/index.rst` (TODO marker there).

Found during the 3.14.0 live test (2026-11-06):

- **✔ Fixed 2026-11-12 (3.14.3)** — `loadProperties` now migrates the file's
  own contents before merging them over defaults: a legacy-only key moves to its
  current name, the current name wins when a file holds both, and the deprecated
  key is always removed (so polluted files heal on their next save). Original
  report: **Deprecated-name migration leaves the old key behind, and the stale key
  overrides the user's choice on reload.** `GianiDefaultParams.updateDeprecatedProps`
  copies each deprecated key's value onto its replacement but never removes the
  deprecated key. So after loading a legacy file the stale key is carried into
  every `properties.xml` saved afterwards (the 3.14.0 test output still held
  `Track Timelapse=true` alongside `Process All Timepoints=true`). Worse, because
  `GianiDefaultParams` pre-populates every current key with its default before a
  file is merged, the migration always overwrites it, so a stale key beats an
  explicit user choice: probed against the real classes, a file with
  `Track Timelapse=true` and `Process All Timepoints=false` reloads as `true`.
  The file never heals, since the stale key is rewritten on each save. This
  predates I3 and affects every `DeprecatedProps` entry (all matched by
  `startsWith`), not just this one. Step 2 widens the impact, because
  *Track Lineage* is now gated on the timepoint mode, so a silently reverted
  mode can silently re-enable tracking. To do: remove the deprecated key after
  migrating it, so legacy files behave as now and polluted files heal on their
  next save, and add tests for both cases (a legacy-only file; a file holding
  both keys).
- **Division re-labelling not exercised by the live test.** All 8 lineages in the
  3.14.0 CHO run have `parent_track_id = -1` (linking distance 20, 10 frames), so
  no division occurred and the 3.8.0 branch re-labelling path was not covered.
  Worth a run on dividing data or with a tighter linking distance.

Found during the 3.13.6 live test and review (2026-11-03), previously recorded
only in `REVISION_LOG.md`; added here 2026-11-12 so they are tracked. All three
verified still present in 3.14.1 source:

- ~~**StarDist probability/overlap labels are swapped.**~~ ✔ **Fixed 2026-11-12
  (3.14.4).** In `MaximaFinderPanel.initComponents()`, `starDistProbLabel`
  (paired by `setLabelFor` with the probability field) was given the *overlap*
  key's text, and `starDistOverlapLabel` the *probability* key's text.
  `PropertyExtractor` pairs label text with field, so every collect of panel
  state wrote the probability value under `StarDist Overlap Threshold` and vice
  versa (per channel too, via the spot panels). The two `setText` arguments are
  swapped back. **Behaviour change:** an untouched run previously used
  probability 0.6 / overlap 0.75 rather than the documented 0.75 / 0.6, so
  StarDist results at default settings will now differ. Covered by
  `MaximaFinderPanelStarDistTest`, including a broad round-trip guard over every
  text-field parameter of the panel.
- ✔ **Fixed 2026-11-26 (3.14.10)** — `TrackMaskWriter` now only processes
  folders ending `_Nucleus_masks`, `_Cell_masks` or `_Cytoplasm_masks`
  (`isTrackableMaskDir`), so spot masks are left alone; two tests in
  `TrackMaskWriterTest`, one writing real PNGs. Original report:
  **`TrackMaskWriter` remaps spot masks with the cell map.** It selects every
  `*_masks` folder (`listFiles` filter at `:59`), including
  `*_Channel_N_Spot_masks`, and relabels them with the cell label → track map.
  Spot masks are labelled by spot index, so `*_Spot_track_masks` are
  meaningless (seen in the 3.13.6 run; not exercised in the 3.14.0 run, which
  had no spots). To do: restrict to the Cell, Nucleus and Cytoplasm mask folders
  (cytoplasm shares the cell label via `remap=true`), with a unit test.
- ✔ **Fixed 2026-11-26 (3.14.9)** — the three `setProperty` lines are removed
  (only numbered keys are ever read, and `setDefaultFociParams` gives them the
  same defaults), and `loadProperties` now drops any bare key ending in
  `"Channel "` from a loaded file, so old `properties.xml` files heal on their
  next save. Two tests in `GianiDefaultParamsTest`. Original report:
  **Per-channel prefix constants are stored as keys.**
  `GianiDefaultParams.initialise()` sets `BLOB_CHAN_SELECT_LABEL`,
  `BLOB_CHAN_NOISE_TOL_LABEL` and `BLOB_CHAN_RAD_LABEL` (`:160`, `:166`,
  `:167`), which are prefixes ending in `"Channel "`, not keys. The result is
  junk unsuffixed entries in every `properties.xml` (e.g.
  `Radius for Simple Spot Detection in Channel =0.0`). Real per-channel
  defaults come from `PipelineBuilder.setDefaultFociParams`. To do: remove the
  three lines, after checking that no code reads the unsuffixed keys.

---

## Phase J — Release & discoverability (added 2026-11-26)

**Goal:** when someone asks a search engine or an AI assistant (Claude, ChatGPT
and so on) "Can I analyse 3D cells in ImageJ/Fiji?" or "Is there a Fiji plugin
for analysing 3D data?", GIANI should come up, described accurately. Assistants
answer from what they were trained on and from live web search, so the facts
need to appear, in the words people actually use, in the places those sources
index: the GitHub repo page, the docs, imagej.net, the image.sc forum,
software registries and the paper. Do this **once the release is ready** (after
M7), so the descriptions match the shipped version. Every step is
outward-facing, so Dave makes or approves each one.

### J1. GitHub repository metadata

- **Description** (the one line shown in search results): say what it is and
  for whom in plain terms, e.g. "Fiji/ImageJ plugin for automated batch
  analysis of 3D and 4D microscopy images: segments nuclei and cells, measures
  morphology and intensity, and tracks cell lineages over time."
- **Website**: the ReadTheDocs docs.
- **Topics** (GitHub search and indexing use these), e.g. `fiji`, `imagej`,
  `fiji-plugin`, `imagej-plugin`, `bioimage-analysis`, `microscopy`,
  `image-analysis`, `3d`, `3d-segmentation`, `cell-segmentation`,
  `nuclei-segmentation`, `cell-tracking`, `lineage-tracking`, `time-lapse`,
  `bio-formats`, `stardist`, `java`.
- **Social preview image** (shown when the link is shared): the GIANI icon or a
  segmentation screenshot.
- A **GitHub Release** for the tag (`vX.Y.Z`) with readable release notes, not
  just the tag.

### J2. README

- Make the first paragraph answer the target questions directly, using the
  search terms: Fiji/ImageJ plugin, 3D (z-stack) and 4D (time-lapse),
  nucleus and cell segmentation, batch processing, proprietary formats via
  Bio-Formats, lineage tracking, no coding needed.
- A short "What can GIANI do?" list and one or two screenshots (wizard and
  segmentation result).
- Installation via the Fiji update site, as numbered steps.
- A "Which tool should I use?" note naming the neighbours (MIA for custom
  pipelines, TrackMate for tracking alone, 3D ImageJ Suite for 3D object
  tools), so GIANI is recommended for the cases it actually fits (see "Scope &
  positioning").
- Keep the citation (J Cell Sci 2022) and the docs link prominent.

### J3. Listings outside GitHub (these carry the most weight)

- **Fiji update site.** GIANI currently ships on the **CALM** update site
  (`docs/overview/installation.rst`), so a user searching the update-site list
  for "GIANI" won't find it, and the CALM suite is retired. Decide whether to
  register a `GIANI` update site, or at least rename or re-describe the existing
  one. **Also clean out what the CALM site still ships:** on 2026-11-28 a
  CALM-era `plugins/iaclasslibrary-1.0.37.jar` (dated 2026-11-18) had reappeared
  in a Fiji it had been removed from, most likely via the updater from the CALM
  site. Users who enable CALM to get GIANI 3.x would get that jar alongside
  `IAClassLibrary-v2.5.0`, the `net.calm.iaclasslibrary` clash `AGENTS.md` warns
  about. Unverified: check the CALM site's file list before relying on this.
- **imagej.net plugin page** (`imagej.net/plugins/...`): the place assistants
  and users look first for Fiji plugins. Create or refresh it, linking to the
  docs, the paper and the update site.
- **image.sc forum**: a release announcement under the existing `giani` tag.
- **Registries**: bio.tools and BIII (biii.eu) entries; a Zenodo DOI per release
  via the GitHub–Zenodo integration (add it to `CITATION.cff`).
- **Docs site**: make the RTD default version a current build. `latest` is
  currently stale (see the help-link known issue), and the bare docs URL is
  what README, `GIANI -h` and external links point to.

### J4. Check that it worked

Before and a few weeks after release, ask several assistants and search
engines the target questions (both with and without web search) and record in
`REVISION_LOG.md` whether GIANI is named, and whether it is described
correctly.

---

## Suggested sequencing & milestones

1. **M1 — Foundations (low risk, high value):** `.gitignore`, Maven wrapper, CI
   hardening, remove `mvn_settings.xml` from CI, license-metadata fix. (Phase A, B1)
2. **M2 — Test harness:** JUnit 5 + `gianiparams`/`DeprecatedProps` tests +
   pipeline-wiring golden tests. (Phase C)
3. **M3 — Hygiene:** remove hard-coded paths/dead code, de-duplicate the
   per-channel wiring, remove static state, fix the LUT fallback. (Phase D)
4. **M4 — Upstream re-pin (the breaking change):** migrate library imports,
   bump Java/pom-scijava, reconcile API changes. Gated on M2. (Phase F)
5. **M5 — Modern Java + docs:** generics/try-with-resources/language features,
   Javadoc, README build/install docs, resolve `plugins.config`. (Phase E, G)
6. **M6 — Timelapse & tracking (Phase H):** the 4D frame loop (H1) and
   per-timepoint persistence (H2) are self-contained and can land early; the
   TrackMate lineage tracking (H3) and the inTRACKtive Ultrack-CSV export (H4)
   depend on M2 (tests) and M4 (the re-pin, to fix the TrackMate version under
   `pom-scijava:45.1.0`) and are a separate, later increment.
7. **M7 — Interface friendliness (Phase I):** the final milestone before the
   feature freeze — wizard architecture simplification (I1), friendlier wizard,
   sensible defaults, inline help, quick-start docs. This is where GIANI
   differentiates itself from MIA, so it is a first-class deliverable rather than
   an afterthought.
8. **M8 — Release & discoverability (Phase J):** once M7 is done: tag and
   publish the release, then update the GitHub metadata and README and the
   external listings (update site, imagej.net, image.sc, registries) so GIANI
   is easy to find. Mostly outward-facing, so done or approved by Dave.

Each milestone is independently shippable.

**Status (2026-11-06, 3.13.13): M1–M6 are done. M7 (Phase I) is the only one
left** for development, and is the last planned *development* milestone — after
it, GIANI is feature-complete and maintained, with new functionality directed
to MIA. M8 (Phase J, added 2026-11-26) is release and discoverability work
with no new features.

Within M7: I1 is done bar the motion-model / `Track Spots` tunings; I2 is done
bar "preview fidelity" (never given a concrete definition); in I3, Step 2
(tracking panel redesign, 3.14.0) and Step 3 (panel titles, 3.15.0) are done,
the first group of Step 4 renames landed in 3.16.0, and Step 3b (titles for the
four untitled panels, plus three rewordings) in 3.17.0. Everything scoped for
this release on 2026-11-29 is now done: the `Ext.setProperty` migration fix
(3.17.3), the Step 4 group 2 renames (3.18.0) and the spots CSV split (3.18.1,
verified live), plus the macro-extension command (3.19.0, pending a live macro
run). Deferred to a later release: the separation dropdown and the
detection-method strings (4b), and the Cell `Label` fix (IAClassLibrary). Step 4
touches every saved `properties.xml`. The deferred items under "Known
issues" below are not part of any milestone and are prioritised separately.
