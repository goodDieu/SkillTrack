# Contributing

## Local development

Use JDK 25 and Maven 3.9+.

```sh
./run-dev.sh            # start the application from the sources
mvn spotless:apply      # format the sources (Google Java Format)
mvn -B clean verify     # compile, run every test, coverage report
```

`mvn -B clean verify` must pass before every commit. It is also the CI build
(`.github/workflows/build.yml`). Tests use their own Java preferences directory
(`target/test-preferences`), so the language and theme stored on your machine do not change the
results.

## Layers

- `ui/`: Swing screens and dialogs only. No SQL, no business rules.
- `controller/`: wiring between the screens and the services (`AppController`).
- `service/`: business rules, validation and transactions.
- `dao/`: JDBC access with prepared statements, every query scoped to the active profile.
- `model/`: immutable records and enums.
- `config/`, `notification/`, `util/`: database setup and encryption, notification channels,
  hashing and ciphers.

Schema changes go in a new Flyway migration (`src/main/resources/db/migration/V<n>__<name>.sql`);
never edit a migration that has already been released.

## Interface conventions

- Colors, spacing, radius and fonts come from `ui/DesignTokens` (and the palettes of
  `ui/AppThemePalette`). Do not hard-code a color or a size in a screen. A color that must follow
  a runtime theme change is a `ThemeColor` role, resolved when painted.
- Build common elements with `ui/UiComponents`: `pageHeader`, `pageTitle`, `sectionTitle`,
  `caption`, `card`, `primary`, `quiet`, `danger`, `iconButton`, `wrappingText`,
  `listWithEmptyText`.
- Feedback goes through `ui/InlineMessage`, placed in a reserved line (`InlineMessage.reservedLine`)
  so that it never moves the layout. Use `error(text, fields...)` to outline the faulty field,
  `success` for a confirmation that clears itself, and `InlineMessage.showForm` for dialogs that
  must stay open after a validation error. Do not use `JOptionPane` for simple errors or
  confirmations.
- Destructive actions use `UiComponents.confirmDestructive`: the action is named, shown in the
  danger style, and Cancel is the default button.
- Screens must not show a horizontal scroll bar at 860 px wide: use `ViewportWidthPanel`,
  `WrapLayout` and `ColumnLayout` instead of fixed widths.

## Texts and translations

- Every visible text is a key of `src/main/resources/messages_fr.properties` and
  `messages_en.properties`, read with `Messages.get` or `Messages.format`. Add each key to both
  bundles; `MessagesTest` checks the parity.
- Service validation throws `ValidationException` with a bundle key (`validation.*`) and its
  arguments, never a sentence. `ValidationExceptionTest` checks that every thrown key exists in
  both bundles.
- Texts are short and neutral: no emoji, no decorative symbols, no em or en dashes, statuses in
  normal case.

## Tests

- Services and DAOs: tests against an in-memory or temporary database with the real migrations.
- Interface: headless Swing tests for behavior that can break silently, such as theme switching
  (`ThemeSwitchTest`), horizontal scrolling (`HorizontalScrollTest`), the sidebar
  (`SidebarTest`), inline messages (`InlineMessageTest`) and destructive confirmations
  (`DestructiveConfirmTest`).
- A bug fix comes with a test that fails without it.

## Other rules

- Records for immutable entities.
- No secrets, credentials or personal data in source control, test data or screenshots. Take
  screenshots with a demonstration profile.
- English for code, package names and technical documentation; the user guide is in French.
