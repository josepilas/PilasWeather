# Localization guide — XML language packs

Pilas Weather's user interface is not compiled into the APK as Android
string resources. Every user-facing string lives in **XML language packs**
that can be installed at runtime. Adding a new language requires **no
Kotlin changes, no rebuild, and no app release**.

## Pack file

Copy `languages/example.xml` to `languages/<code>.xml` (e.g. `de-DE.xml`):

```xml
<?xml version="1.0" encoding="UTF-8"?>
<language
    schemaVersion="1"
    code="de-DE"
    name="German"
    nativeName="Deutsch"
    baseLanguage="en-US"
    baseVersion="1.0.0"
    direction="ltr">
    <section name="general">
        <string id="loading">Lädt…</string>
        <string id="source_and_time">Quelle: %1$s · Aktualisiert %2$s</string>
    </section>
</language>
```

Rules:

- `code` — BCP-47-ish tag; also the file name.
- `direction` — `ltr` or `rtl` (RTL is honored by the whole UI, widgets
  included).
- Section names and string ids are **fixed** — they are the lookup keys.
- Placeholders (`%1$s`, `%2$d`, …) must match the base pack **exactly**;
  they are validated mechanically.
- Escape XML entities (`&amp;` etc.). Keep text on one line per string.
- Dates, weekday names, decimal separators and units are **never** in the
  pack — they are formatted by `java.time`/`java.util.Locale` using the
  pack's `code` tag. Packs contain only translatable prose.
- English (en-US) is the canonical base. Missing ids in a pack fall back to
  English at runtime (never blank, never a crash).

## Validation

The same rules run in three places:

1. **In-app import** (Settings → Language → Import language pack) — the
   parser is XXE-hardened (no DTD processing, DOCTYPE rejected), reports
   errors (blocking) and warnings (allowed) before installing.
2. **Go CLI for contributors:**
   ```bash
   go run ./tools/langcheck languages/de-DE.xml
   go run ./tools/langcheck languages/de-DE.xml languages/en-US.xml
   ```
   Exit code 0 = no errors; warnings (missing translations) don't block.
3. **CI/unit tests** — `langcheck`'s Go test suite validates every pack in
   `languages/`.

Errors: malformed XML, DOCTYPE/XXE attempt, unsupported schemaVersion,
duplicate id, empty string, placeholder mismatch.
Warnings: id missing from the pack (falls back to English), id unknown to
the base pack.

## Install / export / remove (on device)

- **Import**: Settings → Language → *Import language pack* (Storage Access
  Framework; any `.xml` from any provider). The pack is parsed, validated,
  and stored locally in Room.
- **Export**: *Export language pack* writes the currently selected language
  back to XML via SAF — share your work instantly.
- **Remove**: user-installed packs are listed under Installed with a remove
  button; the three built-in packs (en-US, pt-BR, es-ES) always remain.
- **Select**: the picker shows native names (`Português (Brasil)`).
  Switching re-renders the UI, notifications, and every home-screen widget.

## Schema evolution

`schemaVersion` gates compatibility. Bump the version when section or id
sets change, update `en-US.xml` first, then translations follow at their own
pace — old packs keep working through fallback until updated.
