# SkillTrack

SkillTrack is a local desktop learning journal built with Java 25 (LTS) and Swing. It tracks challenges, approaches, reusable methods, objectives, programmes, skills and notifications while keeping the learning data encrypted on the user's computer. Current version: 1.1.0.

**Author:** NIKIEMA ARSEN

## Features

- Challenges board: three-column Kanban (To do, In Progress, Completed) with drag and drop, quick add
  per column, up to three priority challenges, archives for abandoned challenges, and a table
  view with search and status filter
- Challenge steps (approaches) with result, notes and time spent; a challenge is resolved only
  after a successful step, which can be recorded in one gesture when a card is dropped on Completed
- Objectives with deadline date and time, priority, linked skills and milestones that can be
  added, ticked, renamed, re-dated and deleted, with progress recomputed
- Programmes: user-defined plans of 1 to 366 days, one step per day, backed by an objective,
  with a stopwatch, a streak and carry-over of missed days (see [docs/programmes.md](docs/programmes.md))
- Reusable methods with snippet, sources and Markdown export; career skills with current and
  target levels
- Dashboard with key figures, status donuts, priority objectives and a weekly journal that can be
  browsed week by week
- In-app deadline reminders, a weekly recap and a notification inbox; optional SMTP e-mail,
  Telegram, desktop tray and file journal outputs
- Four neutral themes (Light, Dark, Slate, Sand) with one accent color each, switched at runtime
  and remembered; profile photo shown in the header and on the dashboard
- Collapsible sidebar, inline messages next to the field concerned, no horizontal scrolling at
  the minimum window size
- French and English interface, including service validation messages and the file chooser;
  language changes apply immediately
- SQLite storage with Flyway migrations, SQLCipher-compatible AES-256 encryption, WAL mode,
  foreign keys and a 5-second busy timeout
- Encrypted snapshot backups kept 30 days, portable restore from the sign-in screen, JSON export
  without password hashes or salts
- Local accounts with PBKDF2-HMAC-SHA256, progressive login lockout, one-time recovery code and
  optional 30-day remembered-device sessions

## Keyboard shortcuts

| Shortcut | Action |
|---|---|
| Ctrl+B | Collapse or expand the sidebar |
| Ctrl+D | Switch between the light and dark themes |
| Ctrl+F | Open the Challenges screen |

## Requirements

- Development: JDK 25 and Maven 3.9+
- Runtime: no Java installation when launched from a packaged jpackage installer
- Linux packaging: `jpackage`, Debian packaging tools
- Windows packaging: JDK 25 `jpackage`, WiX toolset for MSI

## Quick start

```sh
./run-dev.sh
```

At startup, create or enter the database passphrase before using SkillTrack. See the
[user guide](GUIDE_UTILISATEUR.md) for first-run, migration, backup and recovery details.

The database is stored at:

- Windows: `%APPDATA%\SkillTrack\skilltrack.db`
- Linux: `~/.local/share/SkillTrack/skilltrack.db`

## Build

```sh
mvn spotless:apply     # format the sources
mvn -B clean verify    # compile, run the tests, coverage report
mvn -B clean package   # build target/skilltrack-1.1.0.jar
```

Test reports are in `target/surefire-reports`; coverage is in `target/site/jacoco`. Tests use their
own Java preferences directory (`target/test-preferences`) and never read the language or theme
stored on the build machine.

## Screenshots

Version 1.1.0 uses a neutral palette with a single accent color, 1 px borders, an 8 px spacing
grid and one type scale. Every screen is available in light and dark themes in
[`docs/screenshots/reference/`](docs/screenshots/reference/); see
[`docs/screenshots/README.md`](docs/screenshots/README.md) for the index.

| Light theme | Dark theme |
|---|---|
| ![Dashboard, light theme](docs/screenshots/reference/accueil-clair.png) | ![Dashboard, dark theme](docs/screenshots/reference/accueil-sombre.png) |
| ![Challenges board, light theme](docs/screenshots/reference/defis-clair.png) | ![Challenges board, dark theme](docs/screenshots/reference/defis-sombre.png) |
| ![Programmes, light theme](docs/screenshots/reference/programmes-clair.png) | ![Programmes, dark theme](docs/screenshots/reference/programmes-sombre.png) |
| ![Appearance, light theme](docs/screenshots/reference/apparence-clair.png) | ![Appearance, dark theme](docs/screenshots/reference/apparence-sombre.png) |
| ![Sign-in, light theme](docs/screenshots/reference/connexion-clair.png) | ![Sign-in, dark theme](docs/screenshots/reference/connexion-sombre.png) |

## Packaging

Linux:

```sh
scripts/package-linux.sh
sudo apt install ./dist/skilltrack_1.1.0_amd64.deb
skilltrack
```

The script reads the version from `pom.xml`, runs the full test suite and calls `jpackage`, which
needs `fakeroot` and `dpkg-deb`. The same build runs in a container with
`docker compose run --rm skilltrack-builder`.

The Debian package provides the `skilltrack` command in `/usr/bin` as well as a desktop
application launcher. If a previous package with the same version is already installed,
remove it before installing a rebuilt package with that unchanged version.

Windows from PowerShell:

```powershell
scripts/package-windows.ps1
```

The Windows packaging script runs the full Maven test suite (`-SkipTests` skips it), builds a
minimal runtime with `jlink`, and creates in `dist/` (version read from `pom.xml`):

- `SkillTrack-<version>.msi` and `SkillTrack-<version>.exe`: per-user installers, no
  administrator rights needed;
- `SkillTrack-<version>-windows-portable.zip` and the `SkillTrack/` folder: portable version,
  started with `SkillTrack.exe` without installation.

It requires JDK 25 (`jpackage`, `jlink`), Maven 3.9+, and WiX Toolset v3 (`candle.exe` and
`light.exe`) on `PATH`.

The Windows installers are currently unsigned. Windows may display **Unknown publisher** or a
SmartScreen warning during installation; the vendor name embedded in the package is descriptive
metadata, not a digital signature. A trusted publisher name requires signing each installer with
an Authenticode code-signing certificate. The release workflow creates GitHub artifacts when a
`v*` tag is pushed.

## Architecture decisions

- Swing remains the UI layer. Screens use `ui/DesignTokens` and `ui/UiComponents` for colors, spacing and fonts, and `ui/InlineMessage` for feedback.
- JDBC access is isolated in `dao/` and transaction coordination is expected in `service/`.
- SQLite is selected for a single-user offline application and access uses prepared statements.
- Flyway upgrades the database automatically during startup.
- The database uses the SQLCipher v4-compatible cipher supplied by SQLite3 Multiple Ciphers through a cross-platform JDBC driver. Native libraries for Linux, Windows, and macOS are bundled with the driver.
- On startup, SkillTrack asks for a dedicated database passphrase of at least 14 characters, separate from the local account password. It is not stored by the application; the show/hide control only changes how it is displayed while typing. The same passphrase unlocks the database and its backups. Losing it makes the encrypted database and backups unrecoverable.
- Existing plaintext databases, pending restores and backups in SkillTrack's managed backup directory are migrated to encrypted files on startup. Keep an independent copy before upgrading if you need a separate rollback path.
- SQLite snapshots use the encrypted database's cipher configuration and are retained for 30 days. The optional JSON export is a separate, user-selected plaintext export and is not an encrypted backup.
- See [SECURITY.md](SECURITY.md) for the security boundary and known limitations.
- Application configuration and notification credentials are local-only.
- Desktop notifications never include HTML; user text is escaped before external presentation.
- Multi-profile support is prepared in the schema but the v1 interface uses one local profile.

## License

MIT. See `LICENSE`.
