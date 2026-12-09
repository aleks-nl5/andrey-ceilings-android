# Startup & Performance baseline

**Update 07.12.2026:** PERF APK #2 succeeded; owner smoke 8/8 and 18 physical reports captured. See [physical baseline evidence and next steps](STARTUP_PERFORMANCE_PHYSICAL_BASELINE.md). Earlier pending-build/physical-measurement statements below are historical. No optimization yet.

[Issue #214](https://github.com/aleks-nl5/andrey-ceilings-android/issues/214) · [Draft PR #215](https://github.com/aleks-nl5/andrey-ceilings-android/pull/215) · [15 decisions](STARTUP_PERFORMANCE_DECISIONS.md) · [Handoff](STARTUP_PERFORMANCE_CODEX_HANDOFF.md)

## Owner-selected no-PC baseline

Use [Startup PERF v1](STARTUP_PERFORMANCE_HUD.md) for initial phone/tablet evidence, rather than requiring a PC. The isolated build has instrumentation but no optimization; keep the same configuration for before/after. Original ADB/Perfetto plan remains valid for platform metrics, profiles and controlled later comparisons. CMP #1175 unavailable Apple runner and startup_failure are superseded for current main readiness by CMP #1176 4/4 on docs-only successor 65281dce; Android #1439 success. No actual physical measurements yet.

## Source and evidence

- The initial Draft head was `a07b2ee51cc220374dd7665d7c7d096a013625b8`, based on `65281dce143258f2e11afcf93a80cf84081e8f7b`. The diff between them is documentation only. Runtime is Libellaro 0.6.7 with SQLCipher/WAL schema 31 and installed floor 27.
- Prefer a trusted signed release APK with a receipt naming the base, initial Draft or this baseline-only checkpoint. The [N3 trusted signed APK](https://github.com/aleks-nl5/andrey-ceilings-android/actions/runs/47758302043/artifacts/16033147585) is an existing pre-optimization alternative. Its source is `fc245b85d2a89de0e31cc07d84501a08dc5d53ad` per the [N3 acceptance record](NAV3_N3_CLEANUP.md). The tree diff from that SHA to the initial Draft contains only Markdown. Record the actual source SHA, CI version and APK SHA-256 for whichever artifact you use. Keep the same before build for each matched comparison. A newer installed version may prevent installation without using a fresh test Android user/device.
- This checkpoint has no physical measurements. The Cloud host has no attached test device or KVM, and its ADB server could not start within the available filesystem permissions. The artifact metadata was available, but the Cloud download was denied by the artifact storage endpoint. Use the GitHub artifact download from the owner workstation.
- On the N3 merge SHA `633ab43c4a7298f3000233099cb809908f123b25`, [Objects Contract #12](https://github.com/aleks-nl5/andrey-ceilings-android/actions/runs/47892198422) and [Android #1438](https://github.com/aleks-nl5/andrey-ceilings-android/actions/runs/47892198186) succeeded. [CMP #1175](https://github.com/aleks-nl5/andrey-ceilings-android/actions/runs/47892198244) reported the iOS/macOS job cancelled with no executed steps visible. The reason remains unverified. These are separate from the [N3 accepted runtime receipts](NAV3_N3_CLEANUP.md).
- Local host verification passed for all 57 existing CI policy tests. With mocked ADB responses, the collector was exercised for cold/warm/hot launches, absent OS launch classification, APK mismatch, output filtering and refusal to overwrite a report. A physical-device smoke run remains pending.

## Static inventory at the initial Draft head

| Area | Existing path and what to measure |
| --- | --- |
| Activity | `MainActivity.onCreate` restores navigation, cancels the legacy backup trigger, and reads theme preferences before setting Compose content. Its IO startup block prunes PDF/CSV caches, checks advisory free space and opens the DB, then publishes DB readiness. Measure each phase independently and check whether background calendar or backup work overlaps. |
| Safe input | `AppRoot` uses one authoritative navigation state. Root selection, nested routing and Back are gated by `databaseOpening`; quick actions and scene admission have additional readiness checks. Track first successful safe root selection separately from first interactive DB screen. Include restored routes, early calendar intents, DB failure/replacement, dirty/operation guard, modal and IME behavior in the follow-up functionality check. |
| Encrypted DB | `CeilingsDatabase.get` takes the production read gate before the singleton monitor. Construction runs restore recovery, key admission, filename transition, SQLCipher open/create or migration, schema/WAL and session verification before initial feature reads. `EncryptedPrototypeDriver.android.kt` already classifies startup failures. Time the phases in order and distinguish existing DB, first create and actual recovery/migration. |
| Objects and search | `ObjectsClientsStore.observeVisibleCeilingContours` reads a bounded visible set of up to 40 and prepares contours under a mutex on `Dispatchers.Default`. `CeilingContourCache` is bounded, validates content identity and closes with the session. Project and registry screens subscribe separately. Profile read and preparation latency, frame timing, window churn and retention before considering query, cache or concurrency changes. |
| Editor and navigation | Profile Objects → Project → Ceiling, editor zoom/pan, clean predictive Back, ordinary Back and switching root sections. Distinguish frame jank, computation and retained editor resources. Preserve the accepted 300 ms peer crossfade, RTL-aware 24 dp/300 ms nested Shared Axis X and live predictive motion. |
| Calendar and calculator | `WorkCalendarScreen` uses separate period/options/search reads. `QuickCalculatorSession` already sends ready-catalog calculation to `Dispatchers.Default`. Compare first content and edit-to-result, and identify any duplicated reads, long UI-thread work or stale publications. |
| PDF, CSV and backup | Compare export preparation with output or chooser latency. `AutomaticBackupWorker` already uses IO and can open the same gated DB. Calendar effects can open it as well. Choose local SAF for controlled export/backup measurements and record provider time separately if investigated. [P8A](P8A_TECHNICAL_AUDIT.md) has historical functional receipts and approximate stopwatch samples, with no comparable current CPU, RAM or per-phase series. |
| Tooling | Existing `PerformanceDiagnosticsLog` is opt-in and debug-only, app-private until export. It appends under a lock and can perturb timing. The current Gradle setup has no Macrobenchmark/profile module or target profile configuration. Baseline/Startup Profiles and the manual Performance workflow belong to later gates in this PR. |

These are code observations. Trace evidence determines which paths merit optimization.

## Test installation and dataset

Use a dedicated device or Android user with no working Libellaro data or personal calendar/account. Install the trusted single release APK from its receipt, launch it once for setup, leave backup automations and external calendar integration off, and grant or dismiss first-use prompts consistently. Use the following fixture, created through the normal UI. Use the same backup of this synthetic fixture or recreate it identically for the candidate. Keep the built-in price catalog at its default and keep setup activity out of timing runs.

| Fixture | Contents |
| --- | --- |
| `small-v1` | Create client `PERF Client 01` with dummy phone `0000000000`, then link that client to an object whose required address is the literal `PERF Project 01`. Save one 4 × 3 m rectangular ceiling `PERF Ceiling 01` under that object and add a linked all-day in-app calendar item `PERF Work 01` on a fixed date chosen for the campaign. Leave optional fields blank. Start on Dashboard. |
| `project-15-v1` | Same client, project and calendar item. Save 15 identical 4 × 3 m rectangles named `PERF Ceiling 01` through `PERF Ceiling 15` in that project. Use the saved ceiling 01 for editing/zoom and let edits remain unsaved. Run the fixed list and search scenarios here. |

Record the calendar date and zone, app language, theme, orientation, build/signing receipt, APK digest, fixture/counts and whether the same synthetic snapshot was restored. For PDF add one frozen estimate for ceiling 01 using one default catalog entry and record the selected entry and estimate shape. For CSV export use the same built-in catalog, mode and encoding in the pair. Keep these additions in separately labeled runs so the startup fixture stays comparable. Escalate to a larger fixture only if the list/query trace calls for it.

## Launch capture on physical Android

On Xiaomi 12X, Redmi Pad 2 Pro and Redmi Note 9 Pro, record actual model and API. Use the same power/charging state, refresh mode, OS battery policy, build type, startup profile state, warmed-up install state and app animation scale in each pair. Keep the screen unlocked, use the same dashboard state and let the device cool between sets. Avoid concurrent tracing, mirroring or input during the ADB batches. Record whether the compilation/profile state is known, including any install or priming steps. Keep first-run creation and migration as separately labeled workloads.

Use Python 3.11+ and Android SDK Platform-Tools. Start with one smoke iteration on the isolated device, then use 10 observations per mode as an initial set. Substitute the values from the connected device and APK receipt.

```bash
adb devices -l
python3 ci/performance/startup.py \
  --serial DEVICE --apk /path/to/baseline.apk \
  --source fc245b85d2a89de0e31cc07d84501a08dc5d53ad \
  --dataset small-v1 --mode cold --iterations 10 --refresh-hz HZ \
  --synthetic-only --out before-cold.json
```

Repeat with `--mode warm` and `--mode hot`, each with a fresh report filename. Cold force-stops the test package while retaining its DB and OS caches. Warm primes the process and recreates the Activity via a new cleared launcher task. Hot brings the retained task to the foreground after Home. The collector verifies the APK hash against the installed package, checks that the process condition matches the intended state, and records the OS-reported launch classification. Filter on `matches_requested_state` before comparing. If a device omits the OS classification or the requested transition behaves differently, use Perfetto launch tracks and record the tool limitation. Keep raw samples and exclusion reasons. Compare medians with spread by device and mode. Collect at least 20 clean observations per batch before reporting p95 and retain the sample count.

The `am start -W` times are OS ActivityManager launch observations. Their availability and semantics vary by mode and OS. Use Perfetto Android App Startups or Macrobenchmark `StartupTimingMetric` for platform TTID. `pss_after_5s_kib` is a single PSS sample after the launch command returns. Use the memory workflow below for peak and retention. Android-reported thermal status is attached where available.

## Traces and manual scenarios

Collect traces separately from the launch batches. Use Android Studio System Trace or [Perfetto recording for Android](https://perfetto.dev/docs/quickstart/android-tracing). Capture short, scenario-specific traces on the isolated synthetic installation. Enable scheduler/CPU frequency, Activity/Window Manager and graphics categories and FrameTimeline where the OS supports it. Keep raw traces local and share numeric durations, counts and anonymized findings.

| Scenario | Reproducible action and endpoints |
| --- | --- |
| Initial draw and useful input | Cold launch to Dashboard. In a separate run, tap Calculator as soon as root navigation appears, then retry after the app becomes usable if the first tap does nothing. Measure platform TTID, launch to first stable Dashboard content, and tap to a successful Calculator selection. The baseline has no explicit `reportFullyDrawn` marker. Label video/UI estimates of first useful content and earliest successful tap as manual observations. Record first useful DB-backed content separately. |
| DB startup | On a matching debug build from the same before source, opt in to Settings performance diagnostics, clear its existing log with the UI, and collect cold launches in a separate session. Export only the numeric `database_open_ms` and `activity_to_database_ready_ms` pairs. These cover `CeilingsDatabase.get` and the interval from an in-Activity timestamp after earlier bootstrap work. Separate recovery, key, WAL/schema and first read durations are unavailable on the original release APK. Use test-only markers in a later instrumentation pass if those boundaries cannot be identified in trace. |
| Lists and registry | Dashboard → Objects → PERF Project 01 → scroll to end and back, then search for `PERF Ceiling 01` from Dashboard. Run in `project-15-v1`. Measure tap to populated screen, query to displayed result and frame timing over the same gesture interval. |
| Editor | From the same project open ceiling 01, pinch in twice, pan, open an edit control, discard any draft edit, then perform clean Back. Record time to first useful drawing, frame timing during gestures and any state/guard failure. Include one rapid root-switch cycle Dashboard → Objects → Calendar → Calculator → Dashboard. |
| Calendar and calculator | Navigate to the recorded fixture date, change period and return. In Calculator enter the same rectangle and one item count, then change the count and wait for the total. Time route to useful content and last input to result separately. |
| Export and background | Generate the same PDF and export CSV via the same local destination. Record tap to ready output separately from chooser/provider time. Measure backup or reminder work in a separate run with known trigger and local synthetic data if traces point to contention. |
| CPU and memory | For the traced scenarios record scheduler thread-time and frame-duration/jank distributions where available. In a separate capture, sample app process PSS at the same steps before entering the editor, during peak activity and 30 s after returning to Dashboard. Use Perfetto/Android Studio for a memory timeline where supported and report interval and collection overhead. A maximum sampled PSS is an observed sample, and frame data should name its Android source and coverage. |

Use at least three repeats of a manual scenario selected for comparison, with the same starting screen, gesture order and wait periods. For visual/input comparisons use a recording pass separate from unobstructed timing batches. Store only sanitized results. Include device/API, fixture, exact APK hash and source, refresh and thermal observations, startup/profile state, sample counts, median/spread and exclusions. Mark unavailable measurements explicitly.

The next gate is a physical baseline on the three devices. Use the trace and comparative evidence to select tuning work. The approved safe-readiness change also requires focused functional regressions. Independent review, exact-head checks, profiles, separate manual Performance CI and owner acceptance remain pending.
