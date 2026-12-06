# Changelog

## Unreleased

### Added

- Collapsible sidebar (`ui/Sidebar`): a discreet button at the bottom of the sidebar (Collapse the
  menu / Expand the menu, with an accessible name) or Ctrl+B reduces it to its icons. Collapsed, the
  icons are centred at the same x as when expanded, the screen name shows as a tooltip, the
  selection stays visible, the logo stays alone and no label is cut: labels hide before the column
  narrows and come back once it is wide. The width changes in 150 ms. The state is kept with the
  theme between launches. Below 900 px the sidebar collapses on its own without changing the user's
  choice, restored when the window is wide again; the smallest window is now 860 px, where the
  content is as wide as at 1024 px expanded. Works in light and dark, after a theme switch, in
  French and English. `SidebarTest` covers states, persistence, width and centring;
  `HorizontalScrollTest` covers both states and the smallest window.

### Fixed

- Service validation messages were hard-coded in French: `ValidationException` now carries a key
  of the `messages` bundles and its arguments, resolved in the interface language. Forms find the
  faulty field from the key instead of French keywords. Backup and passphrase errors keep their
  exception type with a translated text. A test checks every thrown key exists in both bundles.
- The file chooser mixed English labels (Look In, File Name) into the French interface:
  `ui/SwingTexts` installs every `FileChooser.*` text, tooltip, header, error and mnemonic from the
  bundles, with the theme and after each language change.
- Settings: field labels of the e-mail, Telegram and file blocks share one column width, so the
  fields start at the same x in both languages.
- Delete confirmations defaulted to Yes: every destructive confirmation (delete, replace an export,
  restore, reset the password, shorten a programme) now names its action (Delete, Replace...) in
  the danger style, and Cancel is focused and the default button; Escape cancels.
- Appearance: saving took several seconds without feedback. The account button read the profile
  from the encrypted database on every repaint, deriving the key on the Swing thread at each theme
  refresh; the name is now kept in memory. Saving reuses the loaded configuration (one connection
  instead of three). The button shows Saving... at a constant width and a success message fades
  out. Measured in the real application: 7.5 s before, 0.9 s after.
- Branch history: every commit compiles on its own (the caption commit merged with the one that
  introduced `WrappingCaption`, the Studio commit merged with the design tokens it needs, and the
  table header commit placed before its first use).

- No horizontal scroll bar on any screen at the default or minimum window size, also with a long
  error. Programmes was the reported case: its body now follows the viewport width
  (`ui/ViewportWidthPanel`, shared with Dashboard, Settings and Appearance) and the Mes programmes
  and timer rows wrap onto a new line (`ui/WrapLayout`). Settings cards are stacked by
  `ui/ColumnLayout`, so wrapped text is no longer cut by a height fixed at startup.
  `HorizontalScrollTest` lays out every screen at 1024 and 1280 px, light and dark, with a long
  error, and checks for scroll bars and controls drawn outside their container.
- Sign-up and Change password: the password policy caption wraps instead of being cut, in French
  and English, light and dark. The sign-up form is titled Create an account.
- Messages no longer move the layout under the pointer: page messages, the Programmes form, the
  milestones dialog, notification settings and dialog forms reserve one line for their message. A
  dialog reopened with an error keeps its size and position; the Profile goal area keeps its height.
- Programmes opened scrolled down after loading a programme (read-only text moved its caret).
- Read-only text kept or lost its font and indent after a theme change (Programmes subtitle, day
  step, theme descriptions, sign-in brand text, backups description).
- Methods offered no challenge to attach to after a challenge was created in the same session.
- Settings: an invalid notification setting brings the first faulty field back into view and focuses
  it; the backups title is left aligned.
- Appearance: a refused image is explained in the interface language and the profile photo has its
  own wording; the selected theme follows a change made from the header, Settings or Ctrl+D.
- Table headers are left aligned with the same margin as the cells; the focused cell no longer
  shifts its text.

### Changed

- Notifications: the channel column shows a translated name instead of `IN_APP`; the message
  column is wider.
- Settings: the button of the theme in use is shown pressed.
- The passphrase dialog shows the visibility toggle inside the field, as on the sign-in screen.
- Empty step history and empty milestone list show a short explanation instead of a blank box.

## 1.1.0 - 2026-12-06

### Added

- Milestones can be edited (label, and completion date when done) and deleted from the
  Objectives screen, with confirmation; following milestones are renumbered and the objective
  progress is recomputed. Milestones that are days of a programme are read-only there and the
  dialog explains they are edited from the Programmes screen; the service refuses adding, editing
  or deleting them.
- `ui/InlineMessage`: one inline message component for every screen and dialog. An error stays
  until the next successful action, an edit of the field concerned, a selection change or a
  screen change; a success clears itself after 4 s; messages of a group never show together.
  The faulty field gets the FlatLaf error outline and the message as accessible description.
  Long messages wrap instead of being cut.
- Forms (objective, milestone, challenge, step, method, skill, programme edit) stay open after a
  validation error, keep what was typed and focus the faulty field.

### Fixed

- Programmes: an error message no longer stays displayed after the programme is created.
- The text area of the programme form has the same border as the text fields.
- The Objectives list is reloaded when the screen is shown (programmes created elsewhere appear).

### Changed

- Visual redesign: neutral palette with a single accent color per theme, desaturated status
  colors, 1 px neutral borders, uniform 8 px corner radius, 8 px spacing grid and a four-level
  type scale (page title, section title, body, caption). No gradients or heavy shadows.
- Design tokens (colors, spacing, radius, fonts) are centralized in `ui/DesignTokens` and
  `ui/AppThemePalette`; screens use them instead of hard-coded values. Light and dark themes are
  tested for WCAG AA contrast.
- The four Studio styles become Light, Dark, Slate and Sand; the Studio screen is renamed
  Appearance.
- Every screen was reviewed: sidebar and header, sign-in, dashboard, challenges board,
  objectives, methods, career, programmes, notifications, settings, profile and passphrase
  dialogs. Simple confirmations and errors are shown inline instead of in modal dialogs.
- Interface texts are shorter and neutral; statuses use normal case; decorative symbols, dashes
  and HTML labels were removed. Remaining hard-coded French strings in the main window and
  startup moved to the message bundles.
- `ChallengesPanel` is split into `KanbanColumn`, `KanbanCard`, `ChallengeDialogs`,
  `ChallengeTableModel`, `ChallengeTexts` and `DefiTransferHandler`.
- The remembered-session rotation and the related session store calls at startup run in a
  background worker instead of the Swing thread.
- `scripts/package-linux.sh` reads the version from `pom.xml`; `docker-compose.yml` uses
  `maven:3.9-eclipse-temurin-25` and installs the Debian packaging tools.

### Fixed

- Switching between light and dark at runtime (Settings, Appearance, header button or Ctrl+D)
  left text fields, text areas, combo boxes and buttons white in the dark theme and labels in
  the light text color. Look-and-feel colors, borders and insets are now installed as
  `UIResource` values, which Swing replaces on `updateUI()`; colors taken from `DesignTokens`
  carry their role (`ThemeColor`) and are resolved again on every window, including hidden
  cards; card, outline and separator borders and icons resolve their color when painted.
  `ThemeSwitchTest` builds the main screens and checks them after light, dark and light again.

### Removed

- Unused HTML showcase rendering (`ShowcaseHtmlRenderer`, `renderShowcaseHtml`,
  `exportShowcaseHtml`) and its message keys.

## 1.0.x (previous unreleased changes)

### Changed

- The light theme now uses soft sage surfaces instead of white; the dark theme uses Mineral Plum.
- Kanban cards now emphasize status, readable descriptions, and rounded metadata badges.
- Programmes are created from blank user-defined plans instead of prefilled reading templates.
- Form fields, text areas, selectors and disabled controls now follow the selected palette; the
  programme creation action uses its theme accent.

### Added

- Programme plans can now be edited as well as created, viewed and deleted. Shrinking a plan
  requires confirmation and removes data for the days that are removed.
- Objective milestones can be deleted and are renumbered; programme days are edited through their
  programme to keep the schedule consistent.
- Mineral Plum and soft-sage programme panel screenshots are available in `docs/screenshots/`.
- **Programmes** screen (Sprint 3a): user-defined plans with a name, duration, and one custom step
  per day. Each programme creates an objective with daily milestones, a stopwatch for accumulated
  time, a streak, and carry-over of missed days. No values are prefilled. Legacy reading packs stay
  available internally so existing programmes remain readable. See `docs/programmes.md`.
  Migration `V10__programmes.sql`.

### Security

- SQLite databases and managed backups now use the SQLCipher v4-compatible cipher provided by
  SQLite3 Multiple Ciphers. Startup requests a dedicated database passphrase (at least 14
  characters), separate from the account password; it is not stored by the application.
- Existing plaintext databases, pending restores and managed backups are migrated to encrypted
  files during startup. Encrypted snapshots are retained for 30 days and restores are validated
  with the database passphrase before they are scheduled.
- The startup passphrase fields have an accessible show/hide control. JSON exports remain
  plaintext and are not encrypted database backups.
- Authentication SQL is isolated in a JDBC DAO, and password recovery consumes the verified code
  atomically so concurrent reset attempts cannot reuse it.
- Authentication actions open and close their own SQLite connections, and failed-login counters
  increment atomically so concurrent attempts cannot bypass the lockout threshold.
- Account registration no longer overwrites an existing account (the "create account" link was
  reachable from the login screen and silently replaced the stored credentials).
- Password reset now requires a one-time recovery code (100 bits, shown once at registration or via
  *Mot de passe → Générer un nouveau code de récupération*). The code is stored hashed and rotated
  after each use. Accounts created before this version must generate a code while logged in.
- Login lockout is progressive: 5 failed attempts are tolerated, then 5, 10, 20, 40, 60 minutes.
  Previously a single wrong password locked the account for 5 minutes.
- Password verification honours the iteration count stored with the hash and transparently re-hashes
  old hashes at the current cost.
- JSON export no longer includes the `remembered_session` table or the new recovery/lockout columns.

### Fixed

- Interactive controls now use the hand cursor; notification refresh and career profile actions
  retain compact sizing, the profile goal editor is multi-line, and settings opens at the top.
- Authentication screens use theme-aware accent text and a contrast-tested button color in both
  light and dark themes.
- SQLite backups use a consistent snapshot while writes are in progress.
- SQLite connections enable WAL, foreign-key enforcement and a 5-second busy timeout.
- Weekly recaps are guarded by a database-level unique index, so concurrent refreshes cannot
  persist duplicates.
- Objectives and challenges validate field limits and priority/difficulty in the service layer.
- Challenge, objective, milestone, method, process and notification reads and mutations are scoped
  to the active profile.
- Deadline reminders include the objective's date and time; a weekly recap is generated at most
  once per profile and week.
- Unused notification strategy scaffolding was removed; legacy `corbeille` and `parametre` tables
  remain intact because deleting them could discard data from existing installations.
- Markdown method export no longer prints `null` for missing fields and survives snippets that
  contain code fences.
- `dependency-reduced-pom.xml` is no longer generated into the source tree and is git-ignored
  (run `git rm --cached dependency-reduced-pom.xml` once).
- Profile dialog no longer claims that no password is required.

## 1.0.0

- Initial SkillTrack desktop application
- SQLite and Flyway storage
- Challenge, objective, method and career foundations
- Notification engine and channels
- Swing navigation and FlatLaf themes
- Backup, AES-GCM and Markdown utilities
- Maven test and coverage setup
