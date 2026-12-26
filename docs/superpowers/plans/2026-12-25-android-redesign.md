# RivetMSP Android Redesign Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Every Android screen matches the approved option B mockups with no loss of content or behaviour.

**Architecture:** Add brand tokens and a small set of shared composables, then move screens to them one group at a time. ViewModels, repositories and navigation routes do not change.

**Tech Stack:** Kotlin, Jetpack Compose, Material 3. No new dependencies.

**Spec:** docs/superpowers/specs/2026-12-25-android-redesign-design.md

Paths below are under `app/src/main/java/com/foleyit/itflow/ui/`.

## Global Constraints
- minSdk 34, compileSdk 36; no new libraries; system Roboto.
- Change layout and styling only. No edits under `data/`, no route changes, existing tests stay green.
- Keep `testTag`s, content descriptions and visible labels unless the mockup changes the text (the release smoke reads them).
- Touch targets at least 48dp; text contrast at least 4.5:1; font scale 1.3 must not clip.
- Five accent colours and light/dark/system all keep working.
- Ships after 1.35.0. Before starting, merge current `release` (with #38-#41 if merged) into the branch.
- Builds: `nice -n 15 ./gradlew --no-daemon`, one build and one emulator at a time, port 5564; test against the demo server only.
- No push, merge, tag or release without the owner's yes.

## Review Focus
- Long client, ticket and asset names at font scale 1.3: wrap or ellipsize, never push a button off screen.
- Teal, Sunset, Forest, Violet in both themes: header text stays readable.
- Loading, empty, error and offline: each rebuilt screen still shows all four as it did before.
- Keyboard open on a sheet or form: the send/save button stays reachable.
- Last list item with timer bar and bottom bar visible: it can be scrolled fully into view.

## Screen check (the last steps of every screen task)
1. `nice -n 15 ./gradlew --no-daemon testDebugUnitTest lintDebug assembleDebug` → BUILD SUCCESSFUL.
2. Install on the emulator, open each screen listed, light and dark, font 1.0 and 1.3; screenshot to `/home/sysadmin/rivetmsp-mobile-scratch/redesign-shots/<Name>.png`.
3. Compare with `redesign-mockups/png/<Name>.png`; check the Review Focus lines that apply.
4. Compare the labels and actions with `git show origin/release:<file>`; record every difference in `docs/superpowers/plans/redesign-mismatches.md` (screen, difference, kept which).
5. Commit: `git commit -m "feat(ui): redesign <group>"`.

---

### Task 1: Brand tokens and shared components

**Files:** Create `theme/Brand.kt`, `components/RivetHeader.kt`, `components/RivetCards.kt`, `components/RivetButtons.kt`; modify `theme/Theme.kt`; test `app/src/test/java/com/foleyit/itflow/BrandColorsTest.kt`.

**Produces:**
- `data class BrandColors(val header: Color, val onHeader: Color, val headerMuted: Color, val headerTile: Color)`
- `fun brandColorsFor(seed: ColorSeed, dark: Boolean): BrandColors`; `val MaterialTheme.brand: BrandColors`
- `RivetHeader(title: String, modifier: Modifier = Modifier, onBack: (() -> Unit)? = null, onMenu: (() -> Unit)? = null, actions: @Composable RowScope.() -> Unit = {}, content: (@Composable ColumnScope.() -> Unit)? = null)`
- `HeaderChips(options: List<String>, selected: Int, onSelect: (Int) -> Unit)` (scrolls horizontally, brings selected into view)
- `RivetCard(modifier: Modifier = Modifier, onClick: (() -> Unit)? = null, content: @Composable ColumnScope.() -> Unit)`
- `enum class Tone { Red, Amber, Blue, Green, Gray, Violet }`; `RivetPill(text: String, tone: Tone)`; `RivetBadge(tone: Tone, content: @Composable () -> Unit)`
- `data class KeyValue(val label: String, val value: String, val tone: Tone? = null, val onClick: (() -> Unit)? = null)`; `KeyValueCard(rows: List<KeyValue>)`
- `StatTile(value: String, label: String, onHeader: Boolean, modifier: Modifier = Modifier, alert: Boolean = false, onClick: (() -> Unit)? = null)`
- `ActionTile(icon: ImageVector, label: String, onClick: () -> Unit, modifier: Modifier = Modifier)`
- `PrimaryButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, icon: ImageVector? = null, enabled: Boolean = true)`; `SecondaryButton` with the same signature

**Values (light / dark):** page `#EEF2F8`/`#0A0F17`, card `#FFFFFF`/`#151D2A`, card radius 18dp, header bottom corners 28dp, buttons fully rounded 50dp high; headerMuted `#B8C7DD`, onHeader white, headerTile `#1C3356` for Rivet Blue (other accents: header lightened 10%).

| Accent | header light | header dark |
|---|---|---|
| Rivet Blue | #0B1D36 | #101F3A |
| Teal | #00363D | #06282D |
| Sunset | #3A1800 | #2A1405 |
| Forest | #0B2E11 | #0A2210 |
| Violet | #2A1239 | #221031 |

- [ ] Write `BrandColorsTest`: `rivetBlueLightHeaderIsMockupNavy` (`assertEquals(Color(0xFF0B1D36), brandColorsFor(ColorSeed.FOLEYIT, false).header)`) and `headerTextReadableForEverySeed` (for all seeds and both themes, contrast of onHeader and headerMuted against header and headerTile >= 4.5).
- [ ] Run `nice -n 15 ./gradlew --no-daemon testDebugUnitTest --tests '*BrandColorsTest'` → FAIL (unresolved reference).
- [ ] Add `Brand.kt`, set page/card colours in the FoleyIT schemes of `Theme.kt`, run again → PASS.
- [ ] Add the composables with a `@Preview` each; `assembleDebug` passes; commit.

### Task 2: App frame, drawer and Home
**Files:** `screens/main/MainScreen.kt`, `components/AppChrome.kt`, `components/WorkClockBar.kt`, `screens/dashboard/DashboardScreen.kt`.
**Consumes:** Task 1. **Mockups:** HomeB, Drawer, DarkHome, States.
- [ ] Replace the root `TopAppBar` with `RivetHeader` drawn behind the status bar with light status icons; check no double top inset on inner screens.
- [ ] Flat bottom bar (rename `FloatingBottomNavBar` to `RivetBottomBar`, same parameters); drawer and timer card restyled.
- [ ] Home: greeting and three stat tiles in the header; Ticket, Scan, Search, KB tiles (KB navigates to `Screen.KnowledgeBase`); schedule, queue, company tiles.
- [ ] Restyle `OfflineBanner`, `EmptyScreen`, `ErrorScreen`, `LoadMoreRow` to States.
- [ ] Screen check, including a running timer and airplane mode.

### Task 3: Ticket list
**Files:** `screens/tickets/TicketsScreen.kt`. **Mockups:** TicketsList, Filters, Preset.
- [ ] Header chips, ticket cards with number badge (tone from priority), filter sheet, New Ticket button.
- [ ] Screen check, including Saved Views and Load more.

### Task 4: Ticket detail and its sheets
**Files:** `screens/tickets/TicketDetailScreen.kt` (1466 lines: move sheets and dialogs to `TicketDetailSheets.kt` first, as its own commit with no visual change).
**Mockups:** TicketDetail, ReplySheet, LogTime, AddCharge, ChangeStatus, ResolveDialog, DarkTicket.
- [ ] Split the file; unit tests and debug build pass; commit.
- [ ] Restyle header, action tiles, replies, charges, worksheets, outtake forms, bottom buttons.
- [ ] Screen check, then by hand: send a reply offline (text kept), leave and return (draft restored), start/pause/log a timer.

### Task 5: Create ticket, search, chat, notifications, alerts
**Files:** `screens/tickets/CreateTicketScreen.kt`, `TicketChatScreen.kt`, `screens/search/SearchScreen.kt`, `screens/notifications/NotificationsScreen.kt`, `screens/alerts/AlertsScreen.kt`.
**Mockups:** CreateTicket, Picker, Chat, Search, Notifications, Alerts.
- [ ] Restyle; screen check, including creating a ticket from an asset.

### Task 6: Clients
**Files:** `screens/clients/ClientsScreen.kt`, `ClientDetailScreen.kt`. **Mockups:** Clients, ClientInfo, ClientTickets, ClientContacts, ClientAssets, ClientLocations, ClientCreds, ClientContracts, ClientFiles.
- [ ] Restyle with `HeaderChips` for the eight tabs; screen check, credentials tab still asks for identity.

### Task 7: Assets, scan, appointments
**Files:** `screens/assets/AssetsScreen.kt`, `AssetDetailScreen.kt`, `screens/scan/ScanBarcodeScreen.kt`, `screens/appointments/AppointmentsScreen.kt`.
**Mockups:** Assets, AssetDetail, Scan, ScanNone, Appointments, NewAppointment.
- [ ] Restyle; screen check.

### Task 8: Knowledge base
**Files:** `screens/kb/KnowledgeBaseScreen.kt`, `KbArticleDetailScreen.kt`, `KbArticleHtml.kt`; test `app/src/test/java/com/foleyit/itflow/KbArticleHtmlTest.kt`.
**Mockups:** KbList, KbSearch, KbArticle, DarkKb.
- [ ] Add a test that the article page uses the card and text colours passed in; see it fail, implement, pass. Keep every link and media check unchanged.
- [ ] Screen check with a long article with images, tables and attachments: it scrolls, and a sideways swipe does not open the drawer.

### Task 9: Projects, contracts, credentials
**Files:** `screens/projects/*.kt`, `screens/contracts/*.kt`, `screens/credentials/*.kt`.
**Mockups:** Projects, ProjectDetail, Contracts, ContractDetail, CredLock, Credentials, CredDetail, BiometricSetup.
- [ ] Restyle; screen check, credentials still locked until identity check, FLAG_SECURE unchanged.

### Task 10: Quotes, invoices, expenses, worksheets
**Files:** `screens/quotes/*.kt`, `screens/invoices/*.kt`, `screens/expenses/*.kt`, `screens/worksheets/*.kt`.
**Mockups:** Quotes, QuoteDetail, Invoices, InvoiceDetail, Expenses, AddExpense, Worksheet, OuttakeSign.
- [ ] Restyle; screen check, including drawing a signature (the pad must not scroll the page).

### Task 11: Reports
**Files:** `screens/reports/*.kt` (start with `ReportComponents.kt`).
**Mockups:** ReportsHub, TimeSummary, TicketVolume, ByClient, TimeByTech, TechPerf, Overview, Income, ExpenseSum, ProfitLoss, Unbilled, Balances, Expiring, Csat, Rmm, ServiceDesk, Utilization.
- [ ] Restyle shared report parts, then each report; existing charts keep their data; screen check.

### Task 12: Sign in and settings
**Files:** `screens/auth/*.kt`, `screens/profile/ProfileScreen.kt`.
**Mockups:** ServerSetup, Certificate, Login, TwoFactor, Profile, Password, ThemeDialog, SignOut, ChangeServer.
- [ ] Restyle; certificate warning keeps its full text and typed fingerprint check.
- [ ] Screen check, including a fresh install through setup and sign-in, and all five accents.

### Task 13: Whole-app check
- [ ] Unit tests, lint, `assembleRelease` with a test key, then `scripts/release-smoke.sh` → passes.
- [ ] Upgrade the released 1.35.0 install to this build: sign-in, running timer, reply draft and offline data survive.
- [ ] Give the owner before/after screenshots and `redesign-mismatches.md`. State what was not tried (real phone, production signing).
