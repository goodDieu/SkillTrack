# Security policy

## Supported versions

| Version | Supported |
|---|---|
| 1.1.0 | Yes |
| 1.0.0 | No: upgrade to 1.1.0, which encrypts the database and its backups |

## Reporting a vulnerability

Report suspected vulnerabilities privately to the repository maintainer. Do not publish credentials or private learning data in issue reports, and use a test profile for screenshots.

## Data protection

- SQLite database encrypted with the SQLCipher v4-compatible cipher provided by SQLite3 Multiple Ciphers
- Managed SQLite snapshots are encrypted with the same database passphrase and retained for 30 days
- On Unix-like systems, database, WAL, SHM, migration and backup files are restricted to the owner where POSIX permissions are supported
- Existing plaintext database files, pending restores and managed backups are migrated during startup; keep an independent copy before upgrading if you need a rollback copy
- The database passphrase is at least 14 characters, separate from the local account password, and is not stored by the application
- AES-GCM 256 for notification secrets
- PBKDF2-HMAC-SHA256 (210,000 iterations for account passwords, 100,000 for the notification secret key derivation)
- One-time recovery code (hashed, rotated on use) required to reset a forgotten password
- Progressive login lockout (5 free attempts, then 5 to 60 minutes)
- Remembered-session tokens are random, rotated on use, and stored as hashes
- Telegram requests use HTTPS; SMTP uses STARTTLS or implicit SSL/TLS and validates certificates
- The recovery code is shown once, with a Copy button; it is never stored in clear text
- JSON exports exclude password hashes, salts, recovery code columns and remembered sessions
- Imported images (profile photo, banner, texture) are decoded and re-encoded before storage; files over 10 MB or with excessive dimensions are refused
- Every query uses prepared statements and is scoped to the active profile
- No telemetry and no network access except the notification channels the user enables

## Known limitations

- Losing the database passphrase makes the encrypted database and its backups unrecoverable. Store it safely outside SkillTrack; the application does not provide a reset or recovery mechanism for it.
- The database passphrase's show/hide control affects only its display in the startup dialog. Do not reveal it where others can see the screen.
- Encryption at rest does not protect data while the application is unlocked, from malware or a person with access to the active user session, or from compromise of the device or operating system. Unix-like file permissions supplement encryption; Windows access relies on the user's filesystem and account permissions.
- The optional JSON data export is plaintext and is not covered by database encryption. Protect or delete exported files according to their contents.
- The notification encryption key is stored beside the encrypted settings (`settings/notifications.key`). This protects against accidental disclosure of the settings file, not an attacker with access to the same directory.
- On Windows, private app files inherit the ACLs of the per-user `%APPDATA%\SkillTrack` directory; POSIX permission bits are applied only on filesystems that support them.
- Windows MSI releases are unsigned unless a release is separately signed with an Authenticode certificate. The `--vendor` metadata alone does not establish a trusted publisher.
- Login lockout state is stored in the local SQLite database. It raises the cost of repeated attempts through the application, but it is not a boundary against someone who can modify the database directly.

## Backups and migration

Backups created in the application are encrypted snapshots. To transfer one to another installation, choose **Restore a backup** on the sign-in screen and provide the passphrase used to create that backup. The imported database is validated and re-encrypted with the destination installation's database passphrase; the source passphrase is not stored. Before replacement, the current database is retained as a safety backup in the managed backup directory. A restore from Settings continues to use the current installation's database passphrase and is applied at the next startup. On first startup after upgrading, existing plaintext database files and backups in SkillTrack's managed backup directory are converted in place; make an independent copy before upgrading if you need to preserve the original files unchanged.

## Signing and integrity

Windows installers should be signed with a code-signing certificate. Linux release packages should be signed with GPG. Publish SHA-256 checksums for every release asset.
