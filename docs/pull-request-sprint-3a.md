# Pull Request: Sprint 3a (Guided Reading Programmes) & Security Hardening Fixes

## Title
`feat(programmes): 30-day reading programmes foundation, startup bug fixes and security hardening`

---

## Summary of Changes

### 1. Guided Programmes Foundation & 30-Day Reading Plans (Sprint 3a)
- **New Programmes Screen**:
  - Accessible via the sidebar under **Programmes** with an accessible custom vector icon.
  - 3 pre-packaged 30-day reading models:
    1. **New Testament** (260 chapters, ~9 chapters/day, ~20 min).
    2. **Integral Bible** (1,189 chapters, ~40 chapters/day, ~2 h).
    3. **Quran by Juz'** (30 Juz' with verse bounds).
  - **Reading Tracker Architecture**: No scripture text is stored or bundled; only canonical references are handled, protecting copyright and transcription fidelity.
- **Unified Objective & Milestone Backing**:
  - Every programme creates a standard `Objectif` with 30 daily `Jalon` milestones in an atomic transaction (`ProgrammeDaoJdbc.create`).
  - Checking a day completes the milestone, which automatically feeds the dashboard Donut charts, progress bars, and the weekly journal with no duplicate logic.
- **Stopwatch & Time Accumulation**:
  - Built-in timer (`javax.swing.Timer` off the EDT) to log reading minutes directly to `programme_session`.
- **Missed Day Carry-Over & Streak Engine**:
  - `StreakCalculator` counts active days with a 1-day grace tolerance.
  - Missed days are deferred automatically without breaking the plan.
- **Database Migration**:
  - `V10__programmes.sql` introducing `programme` and `programme_session` tables with foreign key constraints, indexes, and CHECK validations.

### 2. Startup & Authentication Resilience Fixes
- **Resource Bundle Key Fix**:
  - Corrected `objective.status.achieved` to `objective.status.reached` in `DashboardPanel.java`.
  - Added alias keys in `messages_fr.properties` and `messages_en.properties`.
- **Startup Exception Isolation**:
  - `Main.java` startup catch block now differentiates between database decryption failure (`databaseManager.initialize()`) and post-unlock UI/runtime exceptions.
  - Prevents the false *"La phrase secrète est incorrecte ou la base est illisible"* dialog when runtime exceptions occur.
- **Automated Resource Integrity Test**:
  - Added reflection-free automated test in `MessagesTest.java` that walks all Java source files and verifies every hardcoded `Messages.get(...)` key exists in both English and French bundles.

### 3. Packaging & Distribution
- Portable zero-install distribution in `dist/SkillTrack/SkillTrack.exe`.
- Standalone MSI and EXE installers rebuilt with JDK 25 and WiX v3.

---

## Verification & Automated Tests

- **Maven Test Suite**: 148 automated tests passed (`mvn clean test`).
  - Unit tests for `StreakCalculator`, `ReadingPlan`, `ProgrammeService` (full Flyway migration V1->V10).
  - Automated i18n bundle key parity test.
- **Flyway Migrations**: Clean application of all migrations from V1 through V10.

---

## How to Test

1. Launch `dist/SkillTrack/SkillTrack.exe` (or build with `./run-dev.sh`).
2. Unlock the database with your 14+ character passphrase and sign in.
3. Navigate to **Programmes** in the left sidebar.
4. Click **Démarrer** on any of the 3 reading plans.
5. Verify:
   - Calendar grid of 30 days is rendered.
   - Day 1 displays the assigned reading reference.
   - Start and stop the stopwatch timer to record reading minutes.
   - Click **Marquer le jour comme lu** and verify the milestone updates in **Objectifs** and **Dashboard**.
