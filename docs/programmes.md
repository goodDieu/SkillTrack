# Programmes (Sprint 3, delivery 3a): guided reading plans

## What it is

A new **Programmes** screen in the sidebar. A programme is a guided plan that turns into a normal
*Objectif* with one *Jalon* (milestone) per day. Delivery 3a ships the shared foundation plus three
**30-day reading programmes**:

| Pack id | Content |
|---|---|
| `bible-essentiel-30` | New Testament, 260 chapters, ~9 per day |
| `bible-integral-30` | Whole Bible, 1,189 chapters, ~40 per day |
| `coran-30` | One Juz' per day (30), with verse bounds |

Language learning (3b) and Finances (3c) are **not** part of this change.

> **Reading tracker only.** No scripture text is stored or displayed, only references
> (`Matthieu 1–9`, `Juz' 12 (11:6 – 12:52)`). This avoids translation copyright and any copy error in
> a sacred text. The reader uses their own Bible or Mushaf.

## How it works

- **Day state is the milestone.** Ticking a day sets the `jalon` done, so the progress bar,
  donuts and the *Weekly journal* of Sprint 2 reflect it with no parallel progress system. When all
  30 days are done the objective becomes `ATTEINT`; un-ticking a day sets it back to `EN_COURS`.
- **Accumulated time** lives in `programme_session` (a stopwatch on the screen, 1-1440 min per
  session, optional note up to 500 chars).
- **Missed days are carried over, not lost.** The current day is the first day not done yet; the
  screen shows "behind by N day(s)" instead of breaking the plan.
- **Streak** = consecutive days with activity (a day ticked or time recorded). Today is still open,
  and one missed day is bridged (`ProgrammeService.STREAK_GRACE_DAYS = 1`).
- **Atomic creation.** `ProgrammeDaoJdbc.create` inserts the objective, all milestones and the
  programme in one transaction; any failure rolls everything back.

## Architecture

```mermaid
erDiagram
  OBJECTIF ||--o{ JALON : "one per day (existing)"
  OBJECTIF ||--|| PROGRAMME : "backs"
  PROGRAMME ||--o{ PROGRAMME_SESSION : "accumulated time"
```

| Layer | Class |
|---|---|
| Migration | `V10__programmes.sql` (`programme`, `programme_session`, CHECK constraints, indexes) |
| Model | `Programme`, `ProgrammeType`, `ProgrammeSession` |
| DAO | `ProgrammeDao`, `ProgrammeDaoJdbc` (every query scoped by `user_id`) |
| Pure logic | `ReadingPlan` (pack loading, day split, carry-over), `StreakCalculator` |
| Service | `ProgrammeService` (wired in `AppController`) |
| UI | `ProgrammesPanel` (DB work in `SwingWorker`, timer is a `javax.swing.Timer`) |
| Data | `src/main/resources/packs/*.json` (adding a pack needs no logic change) |

Deviation from the original plan: there is **no `jour_courant` column**. The current day is derived
from the milestones, so it cannot drift out of sync.

## Security notes

- Pack ids are validated against `[a-z0-9]+(-[a-z0-9]+)*` before touching the classpath
  (no path traversal) and a pack's `id` must match its file name.
- All DAO reads/writes are scoped by `user_id`; one profile cannot read, tick, time or delete
  another's programme (covered by tests).
- No new network access, no new dependencies, no secrets.

## Verification

- `mvn clean test`: **148 tests, 0 failures** (new: `StreakCalculatorTest`, `ReadingPlanTest`,
  `ProgrammeServiceTest` against the real Flyway migrations V1-V10, `ProgrammeMessagesTest` for
  EN/FR key parity).
- Windows installers rebuilt with `scripts/package-windows.ps1`.

## Known limitations / follow-ups

- **Juz' bounds must be checked by a human** against a standard Mushaf before relying on them.
- Time sessions are not yet shown in the Weekly journal (ticked days are).
- No daily reminder yet (planned via `NotificationService`).
- Snyk Code scan could **not** be run: the Snyk MCP is not authenticated on the build machine.
- Not manually clicked through in the installed app; the UI is covered only by compilation,
  message-parity and icon-bounds tests.
