# Changelog

## 1.1.0 - 2026-12-06

### Added

- Programmes screen: user-defined plans with a name, a duration of 1 to 366 days and one step
  per day, nothing prefilled. Each programme creates an objective with one milestone per day, a
  stopwatch for accumulated time, a streak and carry-over of missed days. Plans can be created,
  viewed, edited and deleted; shrinking a plan asks for confirmation and removes the data of the
  removed days. Migration `V10__programmes.sql`. See `docs/programmes.md`.
- Milestones can be edited (label, and completion date when done) and deleted from the
  Objectives screen, with confirmation; following milestones are renumbered and the objective
  progress is recomputed. Milestones that are days of a programme are read-only there, the
  dialog says they are edited from the Programmes screen, and the service refuses adding,
  editing or deleting them.
- Collapsible sidebar (`ui/Sidebar`): a button at the bottom of the sidebar (Collapse the menu,
  Expand the menu) or Ctrl+B reduces it to its icons. Collapsed, the screen name shows as a
  tooltip and the selection stays visible. The width changes in 150 ms and the state is kept
  between launches. Below 900 px the sidebar collapses on its own without changing the user's
  choice. The smallest window is 860 px wide.
- `ui/InlineMessage`: one inline message component for every screen and dialog. An error stays
  until the next successful action, an edit of the field concerned, a selection change or a
  screen change; a success clears itself after 4 s. The faulty field gets the error outline and
  the message as accessible description. Long messages wrap instead of being cut.
- Forms (objective, milestone, challenge, step, method, skill, programme) stay open after a
  validation error, keep what was typed and focus the faulty field.
- Keyboard shortcuts: Ctrl+B (sidebar), Ctrl+D (light or dark theme), Ctrl+F (Challenges).
- Unread notification counter on the Notifications entry of the sidebar: a pill in the danger
  color of the theme (text contrast of at least 4.5:1 in every theme), right of the label when
  the sidebar is expanded and at the top right of the icon when it is collapsed, 99+ above 99,
  hidden when everything is read. The tooltip and the accessible name include the count
  (Notifications, 3 unread). The count comes from a `COUNT` query scoped to the active profile
  (`NotificationDao.countUnread`), run off the Swing thread; it is updated after reminders and
  the weekly recap are created, after marking one or all notifications as read, after a
  deletion, every minute in the background and after signing in again. It follows hot theme
  switches and language changes. Double-clicking a notification marks it as read. The existing
  `lu` column (V1) is used: no migration.
- Due notifications are created in the background during the session: every minute, off the
  Swing thread and for the active profile only, the cycle creates the deadline reminders and the
  weekly recap that became due, sends each new one once on the enabled channels (email,
  Telegram, system tray, file journal) and recounts the unread notifications. A reminder that
  becomes due while the application is open shows in the sidebar counter at the next cycle,
  without opening the Notifications screen. The cycle (`notification/NotificationScheduler`)
  starts after sign-in, stops at sign-out and ends before the database is closed when the window
  closes; its errors are logged once per series, without dialogs. The Notifications screen and
  the cycle share the same code (`notification/DueNotificationGenerator`). When notifications
  arrive, an opened Notifications screen reloads its list and keeps the selection and the scroll
  position.
- Register of emitted notifications (`notification_emise`, migration
  `V11__notification_emissions.sql`): a deadline reminder or weekly recap is created, and sent,
  once per profile and reference, checked and inserted in one transaction, so that the cycle and
  the Notifications screen running together cannot duplicate it. Duplicate deadline reminders of
  older databases are removed at upgrade (the oldest is kept, unread if one of the copies was),
  a unique index then refuses them, and existing reminders and recaps are registered as emitted.

### Changed

- Visual redesign: neutral palette with a single accent color per theme, desaturated status
  colors, 1 px neutral borders, 8 px corner radius, 8 px spacing grid and a four-level type
  scale (page title, section title, body, caption). No gradients or heavy shadows.
- Design tokens (colors, spacing, radius, fonts) are centralized in `ui/DesignTokens` and
  `ui/AppThemePalette`; screens use them instead of hard-coded values. Light and dark themes
  are tested for WCAG AA contrast.
- The four Studio styles become Light, Dark, Slate and Sand, and the Studio screen is renamed
  Appearance. The selected theme follows a change made from the header, Settings or Ctrl+D.
- Every screen was reviewed: sidebar and header, sign-in, dashboard, challenges board,
  objectives, methods, career, programmes, notifications, settings, profile and passphrase
  dialogs. Simple confirmations and errors are shown inline instead of in modal dialogs.
- Interface texts are shorter and neutral; statuses use normal case; decorative symbols, dashes
  and HTML labels were removed. Remaining hard-coded French strings moved to the message
  bundles.
- Destructive confirmations (delete, replace an export, restore, reset the password, shorten a
  programme) name their action in the danger style; Cancel is focused and is the default
  button, and Escape cancels.
- Programmes are created from blank user-defined plans instead of prefilled reading templates.
  Legacy reading packs stay available internally so existing programmes remain readable.
- Notifications: the channel column shows a translated name; the message column is wider.
- Settings: the button of the theme in use is shown pressed; field labels of the e-mail,
  Telegram and file blocks share one column.
- The passphrase dialog shows the visibility toggle inside the field, as on the sign-in screen.
- Empty step history and empty milestone list show a short explanation.
- Sign-up is titled Create an account; the password policy caption wraps in both languages.
- `ChallengesPanel` is split into `KanbanColumn`, `KanbanCard`, `ChallengeDialogs`,
  `ChallengeTableModel`, `ChallengeTexts` and `DefiTransferHandler`.
- The remembered-session rotation at startup runs in a background worker instead of the Swing
  thread.
- `scripts/package-linux.sh` reads the version from `pom.xml`; `docker-compose.yml` uses
  `maven:3.9-eclipse-temurin-25` and installs the Debian packaging tools.
- Tests use their own Java preferences directory (`target/test-preferences`), so the language
  and theme stored on the build machine no longer change test results.

### Fixed

- Notifications: a deleted deadline reminder or weekly recap is no longer created and sent again
  at the next start or visit of the Notifications screen.
- Switching between light and dark at runtime left text fields, text areas, combo boxes and
  buttons white in the dark theme. Look-and-feel values are now installed as `UIResource`,
  colors taken from `DesignTokens` carry their role (`ThemeColor`) and are resolved again on
  every window, including hidden cards. `ThemeSwitchTest` covers light, dark and light again.
- Service validation messages were hard-coded in French: `ValidationException` now carries a
  key of the `messages` bundles and its arguments, resolved in the interface language. A test
  checks that every thrown key exists in both bundles.
- The file chooser mixed English labels into the French interface: `ui/SwingTexts` installs
  every `FileChooser.*` text from the bundles, after each theme or language change.
- Appearance: saving took several seconds without feedback (7.5 s measured, 0.9 s after the
  fix). The account button no longer reads the profile from the encrypted database on every
  repaint; the button shows Saving... and a success message clears itself.
- No horizontal scroll bar on any screen at the default or minimum window size, also with a
  long error (`ui/ViewportWidthPanel`, `ui/WrapLayout`, `ui/ColumnLayout`).
- Messages no longer move the layout under the pointer: pages and dialogs reserve one line for
  their message.
- Programmes: an error no longer stays displayed after creation; the screen no longer opens
  scrolled down; the text area has the same border as the text fields.
- Read-only text kept or lost its font and indent after a theme change.
- The Objectives list is reloaded when the screen is shown.
- Methods offered no challenge to attach to after a challenge was created in the same session.
- Settings: an invalid notification setting brings the first faulty field into view and focuses
  it; the backups title is left aligned.
- Appearance: a refused image is explained in the interface language.
- Table headers are left aligned with the same margin as the cells.
- Interactive controls use the hand cursor; the profile goal editor is multi-line and Settings
  opens at the top.
- SQLite backups use a consistent snapshot while writes are in progress; connections enable
  WAL, foreign keys and a 5-second busy timeout.
- Weekly recaps are guarded by a unique index, so concurrent refreshes cannot create
  duplicates; a recap is generated at most once per profile and week.
- Objectives and challenges validate field limits, priority and difficulty in the service
  layer. Reads and mutations are scoped to the active profile.
- Deadline reminders include the objective's date and time.
- Markdown method export no longer prints `null` for missing fields and survives snippets that
  contain code fences.
- `dependency-reduced-pom.xml` is no longer generated into the source tree.
- The profile dialog no longer claims that no password is required.

### Removed

- HTML showcase export (`ShowcaseHtmlRenderer`, `renderShowcaseHtml`, `exportShowcaseHtml`)
  and its message keys.
- Unused notification strategy scaffolding. The legacy `corbeille` and `parametre` tables are
  kept because deleting them could discard data from existing installations.

### Security

- SQLite databases and managed backups use the SQLCipher v4-compatible cipher provided by
  SQLite3 Multiple Ciphers. Startup asks for a dedicated database passphrase of at least 14
  characters, separate from the account password and never stored by the application.
- Existing plaintext databases, pending restores and managed backups are migrated to encrypted
  files at startup. Restores are validated with the passphrase before they are scheduled.
- Password reset requires a one-time recovery code (100 bits), stored hashed and rotated after
  each use. The recovery code dialog has a Copy button.
- Login lockout is progressive: 5 failed attempts are tolerated, then 5, 10, 20, 40 and 60
  minutes. Failed-login counters increment atomically.
- Registration no longer overwrites an existing account.
- Password verification honours the stored iteration count and re-hashes old hashes at the
  current cost.
- Authentication SQL is isolated in a JDBC DAO; password recovery consumes the code atomically.
- JSON export excludes the `remembered_session` table, password hashes, salts and recovery
  columns. It remains a plaintext export, not an encrypted backup.

## 1.0.0

- Initial SkillTrack desktop application
- SQLite and Flyway storage
- Challenge, objective, method and career foundations
- Notification engine and channels
- Swing navigation and FlatLaf themes
- Backup, AES-GCM and Markdown utilities
- Maven test and coverage setup
