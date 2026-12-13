# Member 1 Execution Guide — Accounts, Partners, Roles & App Shell

- **Role:** Team Lead & Core/Auth Architect
- **Module:** Module 1 — Accounts, Partners & Volunteer Roles + Application Shell
- **GoF Patterns Owned:**
  1. **Proxy (Protection Proxy)** — *Structural, GoF p. 207*
  2. **Facade** — *Structural, GoF p. 185*
- **Git Branch:** `feat/member-1-auth-proxy-facade`
- **Rubric Value:** 10 pts (Module) + 10 pts (2 GoF Patterns) + GUI Shell + Integration Lead

---

## 1. Files You Own (Zero-Conflict Boundary)

**Safe to create & edit:**
- `src/main/java/com/relief/auth/**`
- `src/main/java/com/relief/facade/ReliefCoordinatorFacade.java`
- `src/main/java/com/relief/MainApp.java`
- `src/main/java/com/relief/ui/tabs/AccountsTabView.java`
- `src/test/java/com/relief/auth/**`

**DO NOT edit:** `com.relief.inventory`, `com.relief.requests`, `com.relief.allocation`, `com.relief.dispatch`, `com.relief.notifications`, or Tabs 2–6.

---

## 2. Exact Implementation Steps

### Step A — Complete GoF Pattern #1: Protection Proxy (`com.relief.auth.proxy`)
Already scaffolded:
- `ProtectedOperationGateway` *(Subject)*
- `CoreOperationGateway` *(RealSubject)*
- `RoleAccessControlProxy` *(Proxy)*

**What you must finish:**
1. Enhance `DefaultAuthService` with:
   - Duplicate username validation (`ValidationException` if username already exists).
   - Sub-role permission presets helper (e.g., `INTAKE_OFFICER` = `INTAKE_REQUEST + VIEW_REPORTS`, `REVIEW_OFFICER` = `REVIEW_REQUEST + VIEW_REPORTS`, `DISPATCH_OFFICER` = `DISPATCH_VOLUNTEER + VIEW_REPORTS`).
   - Partner verification toggling (`setPartnerVerified(String partnerId, boolean verified)`) and duplicate partner ID validation.
   - Volunteer availability & zone updates.
2. Enhance `RoleAccessControlProxy`:
   - Pass `ReliefEventPublisher` into `RoleAccessControlProxy` so that **every denied access attempt** also publishes a `ReliefEventType.ACCOUNT_UPDATED` security alert to Member 6's `ReliefEventBus`.
   - Maintain an immutable timestamped `accessAuditLog` readable by the GUI.

### Step B — Complete GoF Pattern #2: Facade (`com.relief.facade.ReliefCoordinatorFacade`)
Already scaffolded with all 6 subsystems wired together!
**What you must finish:**
1. Expose clean facade methods for any additional operations Members 2–6 need in their tabs (e.g., `assembleCustomKit`, `startTransit`, `reportDeliveryFailure`, `cancelMission`, `retryMission`, `updateVolunteerAvailability`).
2. Ensure **every mutating method** passes through `accessProxy.executeAuthorized(...)` with the proper `Permission` enum value.
3. Keep `ReliefCoordinatorFacade` clean — business rules belong in the 6 modules, while the Facade only coordinates cross-module workflows (such as `commitAllocation` -> marking requests `ALLOCATED` -> creating dispatch missions -> triggering shortage escalation).

### Step C — Build Tab 1 GUI (`AccountsTabView.java`) & Polish `MainApp.java`
1. In `MainApp.java`:
   - Keep the yellow fictional-data disclaimer banner visible at all times.
   - Ensure the top-bar `ComboBox<UserAccount>` updates the active role badge and refreshes Tab 1.
   - Add a clean CSS stylesheet (`src/main/resources/styles/app.css`) for consistent padding, table styling, and readable buttons across all 6 tabs.
2. In `AccountsTabView.java`:
   - **Sub-panel 1 — User Accounts & Role Assignment:** `TableView<UserAccount>` showing ID, Username, Full Name, Role, Permissions + form to register a new account with Role dropdown and custom sub-role checkboxes (`Intake`, `Review`, `Dispatch`).
   - **Sub-panel 2 — Partner Organizations:** `TableView<PartnerOrganization>` + form to register new partner (`ID`, `Name`, `Email`, `Preferred Format: CSV/JSON/PIPE`, `Verified`).
   - **Sub-panel 3 — Volunteer Roster:** `TableView<VolunteerProfile>` + form to register volunteer + button to toggle `Available / Busy`.
   - **Sub-panel 4 — Protection Proxy Demo & Security Audit Log:** A **"Test Restricted Action"** button that attempts `MANAGE_INVENTORY` as the current user — showing a clear JavaFX `Alert(WARNING)` when blocked by `RoleAccessControlProxy` and appending to the live Security Audit `ListView`.

### Step D — Write JUnit 5 Tests (`src/test/java/com/relief/auth/AuthProxyFacadeTest.java`)
Write and pass at least 6 tests:
1. `coordinatorHasFullPermissionsViaProxy()`
2. `volunteerBlockedFromApprovingRequests()` — asserts `AccessDeniedException`
3. `donorBlockedFromModifyingInventoryAndDispatch()` — asserts `AccessDeniedException`
4. `customIntakeSubRoleAllowsSubmitButBlocksApprove()`
5. `deniedAccessIsRecordedInProxyAuditLog()`
6. `duplicateUsernameThrowsValidationException()`

---

## 3. Git Commands to Start & Submit

```bash
git checkout -b feat/member-1-auth-proxy-facade
# ... implement code & tests ...
mvn test
mvn javafx:run
git add src/main/java/com/relief/auth src/main/java/com/relief/facade src/main/java/com/relief/MainApp.java src/main/java/com/relief/ui/tabs/AccountsTabView.java src/test/java/com/relief/auth
git commit -m "feat(member-1): complete Protection Proxy, Facade wiring, and Accounts tab UI"
git push -u origin feat/member-1-auth-proxy-facade
```

---

## 4. Definition of Done Checklist
- [ ] `RoleAccessControlProxy` enforces permissions and logs allowed & denied calls
- [ ] `ReliefCoordinatorFacade` guards all mutating operations through the Proxy
- [ ] Sub-roles (`Intake`, `Review`, `Dispatch`), Partners, and Volunteers can be created and viewed in Tab 1
- [ ] Switching users in the top bar visibly demonstrates Protection Proxy blocking unauthorized actions
- [ ] All JUnit 5 tests in `AuthProxyFacadeTest` pass with `mvn test`
