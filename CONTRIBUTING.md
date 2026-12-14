# Contributing to Pilas Weather

Thanks for helping! Pilas Weather is MPL-2.0 — by contributing you agree
your contributions are licensed under the same license.

## Ground rules

- No proprietary code, no proprietary data sources.
- The app must stay: ad-free, account-free, tracker-free.
- Respect API terms: Open-Meteo is the data source; do not add scrapers or
  key-requiring services without discussing it first.
- Every user-facing string goes through the XML language packs — never
  hardcode UI text in Kotlin (see docs/LOCALIZATION.md).

## Workflow

1. Fork, branch (`feature/…`, `fix/…`).
2. Keep PRs focused: one feature or fix per PR.
3. `./gradlew testDebugUnitTest` must pass; add tests for new logic
   (parsing, thresholds, fallback rules… — the pure logic in core/ and
   data/ is deliberately testable).
4. For language packs: `go run ./tools/langcheck languages/<your-file>.xml`
   must report zero errors.
5. Format with the IDE's Kotlin style; 4-space indent; keep imports ordered.
6. Open a PR describing *what* and *why* (link issues with `Fixes #N`).

## Where things live

| Change | Location |
| --- | --- |
| New screen/section | `feature/<section>` |
| New string | `languages/en-US.xml` first, then translations |
| New unit / format | `core/common` (`Units.kt`, `DateFormats.kt`) |
| New provider | implement `WeatherProvider`, register in `ProviderRegistry` DI |
| Widget behavior | `widgets/<style>` + shared `widgets/compact/.../shared` |
| DB schema change | `core/database` + bump `PilasDatabase` version |
| Notification rule | `core/notifications` |

## Testing philosophy

Behavior that users depend on (fallbacks, dedup, thresholds, offline paths)
must have a unit test — regression here is invisible in review. The
`ChangeDetectionTest` spec scenario is the canonical example.

## Reporting bugs

Use the issue templates (`.github/ISSUE_TEMPLATE`): include the app version,
Android version, language pack (if not builtin), and what the provider was
expected to return — never a screenshot alone.

## License headers

New files: add the MPL-2.0 header block (see any existing file style).
Keep the `NOTICE` file up to date when adding dependencies or data sources —
license compatibility is checked before merge.
