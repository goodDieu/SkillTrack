# SkillTrack

SkillTrack is a local desktop learning journal built with Java 25 (LTS) and Swing. It tracks challenges, approaches, reusable methods, objectives, skills and notifications while keeping the learning data on the user's computer.

**Author:** NIKIEMA ARSEN

## Features

- Challenge, objective, method and career management
- SQLite persistence with automatic Flyway migrations and SQLCipher-compatible AES-256 encryption
- SQLite WAL mode with foreign-key enforcement and a 5-second busy timeout
- Short-lived SQLite connections for profile and business DAO operations, with objective milestone and skill updates kept transactional
- Neutral FlatLaf themes (Light, Dark, Slate, Sand) with one accent color each, defined in a single `DesignTokens` class and remembered locally
- French and English interface text across the dashboard, account flows, settings, challenges, objectives, career skills, methods, and notifications (language changes apply immediately; some service-level validation messages may remain French)
- Dashboard with key figures, status donuts, priority objectives and a weekly activity journal
- In-app objective deadline reminders, a weekly challenge recap and a persistent notification inbox
- Optional SMTP email, Telegram bot, desktop tray and file journal outputs for newly generated objective deadline reminders
- SMTP and Telegram credentials are encrypted in the local notification settings; local OS account access remains the security boundary
- AES-GCM encrypted secret storage utility
- Consistent encrypted SQLite snapshot backups with 30-day retention, portable restore from sign-in, and local safety backups
- JSON data export without password hashes or salts; Markdown method export
- Dedicated database passphrase requested at startup, with show/hide control and no application-side storage
- Local account registration, login and password change with PBKDF2-HMAC-SHA256
- Progressive login lockout and one-time recovery code for password reset
- Optional 30-day remembered-device sessions with one-time rotating tokens
- Accessible show/hide password controls and icon-led navigation with hover descriptions
- Dashboard metrics and weekly activity derived from actual challenge data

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
mvn clean verify
mvn clean package
```

Test reports are in `target/surefire-reports`; coverage is in `target/site/jacoco`.

## Screenshots

Version 1.1 uses a neutral palette with a single accent color, 1 px borders, an 8 px spacing
grid and one type scale. All screens are available in light and dark themes in
[`docs/screenshots/refonte/`](docs/screenshots/refonte/).

| Light theme | Dark theme |
|---|---|
| ![Dashboard, light theme](docs/screenshots/refonte/accueil-clair.png) | ![Dashboard, dark theme](docs/screenshots/refonte/accueil-sombre.png) |
| ![Challenges board, light theme](docs/screenshots/refonte/defis-clair.png) | ![Challenges board, dark theme](docs/screenshots/refonte/defis-sombre.png) |
| ![Sign-in, light theme](docs/screenshots/refonte/connexion-clair.png) | ![Sign-in, dark theme](docs/screenshots/refonte/connexion-sombre.png) |
| ![Appearance, light theme](docs/screenshots/refonte/apparence-clair.png) | ![Settings, dark theme](docs/screenshots/refonte/parametres-sombre.png) |

## Packaging

Linux:

```sh
scripts/package-linux.sh
sudo apt install ./dist/skilltrack_1.1.0_amd64.deb   # version read from pom.xml
skilltrack
```

The Debian package provides the `skilltrack` command in `/usr/bin` as well as a desktop
application launcher. If a previous package with the same version is already installed,
remove it before installing a rebuilt package with that unchanged version.

Windows from PowerShell:

```powershell
scripts/package-windows.ps1
```

The Windows packaging script runs the full Maven test suite, stages only the application JAR,
and creates both `dist/SkillTrack-<version>.msi` and `dist/SkillTrack-<version>.exe` (version read from `pom.xml`) with the SkillTrack
icon. It requires JDK 25, Maven 3.9+, and WiX Toolset v3 (`candle.exe` and `light.exe`) on
`PATH`.

The Windows installers are currently unsigned. Windows may display **Unknown publisher** or a
SmartScreen warning during installation; the vendor name embedded in the package is descriptive
metadata, not a digital signature. A trusted publisher name requires signing each installer with
an Authenticode code-signing certificate. The release workflow creates GitHub artifacts when a
`v*` tag is pushed.

## Architecture decisions

- Swing remains the UI layer; JDBC access is isolated in `dao/` and transaction coordination is expected in `service/`.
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
