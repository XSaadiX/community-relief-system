# Master Project Execution Plan — Community Relief Inventory & Volunteer Coordination System

This plan is designed so all **6 team members** can start coding **immediately in parallel** with **zero merge conflicts**, **100% textbook GoF accuracy** (*Design Patterns: Elements of Reusable Object-Oriented Software*), and full coverage of the **100-point grading rubric + bonus patterns**.

---

## 1. Why This Architecture Has Zero Blockers

All shared data models, enums, exceptions, and module interfaces live in **`com.relief.shared`** (already built and verified on `main`).
- None of the 6 modules import each other directly — they communicate strictly through interfaces in `com.relief.shared.contracts`.
- `com.relief.facade.ReliefCoordinatorFacade` wires all 6 modules together for the JavaFX UI.
- Each member edits **only their own package, their own JavaFX tab, and their own test class**.

---

## 2. Team Structure & Work Split (6 Members)

| Member | Role Title | Module Owned | 2 GoF Patterns (Book Ref) | Branch Name |
|---|---|---|---|---|
| **Member 1** | Lead Architect & Core/Auth | Module 1: Accounts, Partners, Volunteer Roles & App Shell | **Protection Proxy** (p. 207) + **Facade** (p. 185) | `feat/member-1-auth-proxy-facade` |
| **Member 2** | Warehouse & Inventory Lead | Module 2: Donations, Inventory & Aid Kits | **Composite** (p. 163) + **Builder** (p. 97) | `feat/member-2-inventory-composite-builder` |
| **Member 3** | Partner Intake & Verification Lead | Module 3: Assistance Requests & Verification | **Factory Method** (p. 107) + **Adapter** (p. 139) | `feat/member-3-requests-factory-adapter` |
| **Member 4** | Allocation Engine Lead | Module 4: Allocation & Reservation Policies | **Strategy** (p. 315) + **Memento** (p. 283) | `feat/member-4-allocation-strategy-memento` |
| **Member 5** | Dispatch & Delivery Lead | Module 5: Volunteer Dispatch & Delivery | **Command** (p. 233) + **State** (p. 305) | `feat/member-5-dispatch-command-state` |
| **Member 6** | Events, Escalation & Reporting Lead | Module 6: Notifications, Exceptions & Reporting | **Observer** (p. 293) + **Chain of Responsibility** (p. 223) | `feat/member-6-notifications-observer-chain` |

> **Assigning Names:** Once all 6 teammates accept their GitHub invitations, Member 1 updates the table in `README.md` and assigns each of the 6 GitHub Issues (`#1` through `#6`) to the corresponding teammate.

---

## 3. Strict File Ownership Rules (Zero Merge Conflicts)

### Locked Shared Layer (DO NOT MODIFY without Team Lead approval)
- `pom.xml`
- `src/main/java/com/relief/shared/**`
- `src/main/java/com/relief/Launcher.java`

### Per-Member Exclusive Ownership
- **Member 1:** `com.relief.auth/**`, `com.relief.facade/**`, `MainApp.java`, `AccountsTabView.java`, `src/test/java/com/relief/auth/**`
- **Member 2:** `com.relief.inventory/**`, `InventoryTabView.java`, `src/test/java/com/relief/inventory/**`
- **Member 3:** `com.relief.requests/**`, `RequestsTabView.java`, `src/main/resources/sample-data/**`, `src/test/java/com/relief/requests/**`
- **Member 4:** `com.relief.allocation/**`, `AllocationTabView.java`, `src/test/java/com/relief/allocation/**`
- **Member 5:** `com.relief.dispatch/**`, `DispatchTabView.java`, `src/test/java/com/relief/dispatch/**`
- **Member 6:** `com.relief.notifications/**`, `ReportsTabView.java`, `src/test/java/com/relief/notifications/**`

---

## 4. Step-by-Step Execution Timeline (4 Phases)

### Phase 0 — Environment & Repo Setup (Day 1)
Every member completes these 4 commands:
```bash
git clone https://github.com/abdelrahman-666/community-relief-system.git
cd community-relief-system
mvn test
mvn javafx:run
```
Confirm you see the JavaFX window with the yellow fictional-data banner and 6 tabs. Then create your personal feature branch:
```bash
git checkout -b feat/member-X-<your-module>
```

### Phase 1 — Core Pattern Implementation & Unit Tests (Days 2–6)
All 6 members work in parallel following their dedicated guide in `docs/members/`:
- **Member 1:** Complete full `RoleAccessControlProxy` (including sub-roles Intake/Review/Dispatch & security audit trail) + `ReliefCoordinatorFacade` workflow orchestration.
- **Member 2:** Implement `StandardAidKitBuilder` + `AidKitDirector` (preset recipes including nested composite kits!) + shelf-life validation and expiration tracking.
- **Member 3:** Implement `FoodAssistanceRequest`, `HygieneAssistanceRequest`, `ShelterAssistanceRequest` + their 3 ConcreteCreators (Factory Method) + `CsvPartnerAdapter`, `JsonPartnerAdapter`, `PipeFeedPartnerAdapter` (Adapter) parsing `sample-data/`.
- **Member 4:** Implement `FifoAllocationStrategy`, `UrgencyFirstAllocationStrategy`, `FairShareAllocationStrategy` (Strategy) + `ReservationLedgerOriginator` & `ReservationHistoryCaretaker` (Memento) with zero over-allocation guarantees.
- **Member 5:** Implement all 7 `DeliveryState` classes (State) + 6 `DispatchCommand` classes & `DispatchCommandInvoker` (Command) supporting execution, undo, retry, cancellation, and audit logging.
- **Member 6:** Implement `PartnerNotificationObserver`, `ShortageMonitorObserver`, `AuditTrailObserver` (Observer) + `WarehouseSupervisorHandler -> RegionalCoordinatorHandler -> NetworkDirectorHandler` (Chain of Responsibility) + rich formatted reports.

**Phase 1 Checkpoint:** Every member opens **PR #1** into `main` with passing JUnit 5 tests (`mvn test`) for both of their GoF patterns.

### Phase 2 — Interactive JavaFX Tabs & End-to-End Wiring (Days 7–11)
Pull latest `main` into your branch (`git pull origin main`), then build your polished JavaFX tab:
- **Member 1:** Role switcher, account/partner/volunteer registration tables, Protection Proxy live access-denied alert demo & audit log viewer.
- **Member 2:** Donation intake form, interactive Composite tree view (`TreeView` or formatted tree), Builder preset/custom kit builder, expiring-soon highlights.
- **Member 3:** Manual request form (Food/Hygiene/Shelter), one-click CSV/JSON/PIPE partner batch import buttons, Approve/Reject with mandatory reason dialog.
- **Member 4:** Side-by-side 3-strategy comparison table (FIFO vs Urgency-First vs Fair-Share), strategy selector, Commit Reservation button, Memento Rollback button with snapshot counter.
- **Member 5:** Delivery missions table, volunteer assignment dropdown, lifecycle action buttons (Schedule Pickup / Start Transit / Confirm Handoff / Report Failure / Retry / Cancel), Undo Last Command button, live Command Audit Log.
- **Member 6:** Live Observer event stream (auto-updates via `Platform.runLater`), Partner Notifications inbox, Shortage Escalation simulator showing the Chain of Responsibility trail, and 3 exportable reports (Inventory, Pending Needs, Delivery Outcomes).

**Phase 2 Checkpoint:** Every member opens **PR #2** into `main`. Member 1 merges all 6 tabs and verifies the complete end-to-end GUI flow!

### Phase 3 — Integration Testing, UML Diagram & Pattern Matrix Polish (Days 12–14)
1. **End-to-End Integration Test (`FullWorkflowIntegrationTest.java`):** Member 1 + Member 6 run one automated test covering all 12 patterns in sequence:
   - Proxy blocks unauthorized user -> Coordinator logs in -> Builder + Composite assemble nested kit -> Adapter imports CSV/JSON/PIPE requests -> Factory Method validates & creates typed requests -> Strategy compares 3 policies -> Memento commits & rolls back -> Command + State run full delivery lifecycle + undo/retry -> Observer notifies partners -> Chain of Responsibility escalates shortage.
2. **UML Class Diagram Verification:** Review `docs/ARCHITECTURE.md` (and export as crisp PNG/PDF using Mermaid Live / PlantUML / IntelliJ Diagram) ensuring every single concrete class name in the diagram matches the exact Java class names in `src/main/java`.
3. **Pattern Matrix Verification:** Finalize `docs/PATTERN_MATRIX.md` with exact class names and runnable test names.
4. **Live Demo Rehearsal:** Each member practices a **90-second demo** of their tab + 2 GoF patterns so the full 6-member presentation runs smoothly in under 10 minutes!

---

## 5. Git Workflow Rules (Preventing Broken Builds)

1. **Never push directly to `main`** during feature work — always work on your personal branch.
2. **Always run `mvn test` before pushing:**
   ```bash
   git add .
   git commit -m "feat(member-2): implement StandardAidKitBuilder and AidKitDirector"
   git push -u origin feat/member-2-inventory-composite-builder
   ```
3. **Open a Pull Request on GitHub** targeting `main`, link your GitHub Issue (e.g. `Closes #2`), and ask **1 teammate** to review before merging.
4. **Sync often:** After any PR merges into `main`, run:
   ```bash
   git fetch origin
   git merge origin/main
   ```

---

## 6. Grading Rubric Alignment (100 Marks + Bonus)

| Rubric Item | Weight | Owner(s) | Verification Evidence |
|---|---:|---|---|
| Accounts, Partners & Volunteer Profiles | 10 | Member 1 | Tab 1 + `DefaultAuthService` + `RoleAccessControlProxy` |
| Donations, Inventory & Kits | 10 | Member 2 | Tab 2 + `SupplyItem`/`AidKit` (Composite) + `AidKitBuilder` |
| Assistance Intake & Verification | 10 | Member 3 | Tab 3 + 3 ConcreteCreators + 3 Partner Format Adapters |
| Allocation & Dispatch Workflow | 10 | Members 4 & 5 | Tabs 4 & 5 + 3 Strategies + Memento + Commands + 7 States |
| Notifications, Exceptions & Reports | 10 | Member 6 | Tab 6 + `ReliefEventBus` Observers + 3-Tier Escalation Chain + 3 Reports |
| Seven appropriate GoF patterns (7 × 5 pts) | 35 | All 6 Members | **12 distinct GoF patterns implemented** (covers 7 required + **5 bonus**!) |
| Pattern documentation & UML evidence | 5 | All 6 Members | `docs/PATTERN_MATRIX.md` + `docs/ARCHITECTURE.md` UML Diagrams |
| GUI Design and Usability | 10 | All 6 Members | Clean JavaFX desktop app with disclaimer banner, role switcher & 6 tabs |
| **Bonus: Additional GoF Patterns** | **Bonus** | All 6 Members | 5 genuine extra GoF patterns beyond the 7 required, all integrated & tested |
