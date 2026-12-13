# Member 5 Execution Guide — Volunteer Dispatch & Delivery

- **Role:** Dispatch & Delivery Operations Lead
- **Module:** Module 5 — Volunteer Dispatch & Delivery
- **GoF Patterns Owned:**
  1. **Command** — *Behavioral, GoF p. 233*
  2. **State** — *Behavioral, GoF p. 305*
- **Git Branch:** `feat/member-5-dispatch-command-state`
- **Rubric Value:** 10 pts (Module) + 10 pts (2 GoF Patterns) + GUI Tab 5

---

## 1. Files You Own (Zero-Conflict Boundary)

**Safe to create & edit:**
- `src/main/java/com/relief/dispatch/**`
- `src/main/java/com/relief/ui/tabs/DispatchTabView.java`
- `src/test/java/com/relief/dispatch/**`

**DO NOT edit:** `com.relief.shared/**`, `MainApp.java`, or other members' packages/tabs.

---

## 2. Exact Implementation Steps

### Step A — Complete GoF Pattern #10: State (`com.relief.dispatch.state`)
Already scaffolded:
- `DeliveryState` *(State interface)*
- `DeliveryMission` *(Context)*

**Create all 7 ConcreteState classes enforcing this exact transition table:**

| Current State Class | Allowed Actions -> Next State | Illegal Actions (Throw `InvalidStateTransitionException`) |
|---|---|---|
| `PendingAssignmentState` | `assignVolunteer` -> `AssignedState`; `cancel` -> `CancelledState` | `schedulePickup`, `startTransit`, `confirmHandoff`, `failDelivery`, `retry` |
| `AssignedState` | `schedulePickup` -> `PickupScheduledState`; `cancel` -> `CancelledState` | `startTransit`, `confirmHandoff`, `failDelivery`, `retry` |
| `PickupScheduledState` | `startTransit` -> `InTransitState`; `cancel` -> `CancelledState` | `confirmHandoff`, `retry` |
| `InTransitState` | `confirmHandoff` -> `DeliveredState`; `failDelivery` -> `FailedDeliveryState`; `cancel` -> `CancelledState` | `assignVolunteer`, `schedulePickup`, `retry` |
| `FailedDeliveryState` | `retry` -> `AssignedState` (increments `retryCount`); `cancel` -> `CancelledState` | `startTransit`, `confirmHandoff` |
| `DeliveredState` | *(Terminal — no outgoing transitions)* | All mutating actions throw `InvalidStateTransitionException` |
| `CancelledState` | *(Terminal — no outgoing transitions)* | All mutating actions throw `InvalidStateTransitionException` |

**Tip:** Create an abstract helper `AbstractDeliveryState implements DeliveryState` whose methods throw `InvalidStateTransitionException("Action X is not allowed in state " + getStatus())` by default, so each of the 7 ConcreteState subclasses only overrides its legal transitions cleanly!

### Step B — Complete GoF Pattern #9: Command (`com.relief.dispatch.command`)
Already scaffolded:
- `DispatchCommand` *(Command interface)*

**Classes you must create:**
1. **6 ConcreteCommands implementing `DispatchCommand`:**
   - `AssignVolunteerCommand` (saves `previousState` & `previousVolunteerId` for `undo()`)
   - `SchedulePickupCommand` (saves `previousState` & `previousPickupTime` for `undo()`)
   - `StartTransitCommand` (saves `previousState` for `undo()`)
   - `ConfirmHandoffCommand` (saves `previousState` for `undo()`)
   - `CancelDispatchCommand` (saves `previousState` & `previousAuditNote` for `undo()`)
   - `RetryDispatchCommand` (saves `previousState` & decrements `retryCount` on `undo()`)
2. **`DispatchCommandInvoker.java`** *(Invoker)*:
   - Maintains `Deque<DispatchCommand> undoStack` and `List<String> auditLog`.
   - `executeCommand(DispatchCommand cmd)`: executes `cmd.execute()`, pushes to `undoStack`, appends timestamped `cmd.getAuditSummary()` to `auditLog`.
   - `boolean undoLast()`: pops top command, calls `cmd.undo()`, records `"UNDO: " + cmd.getAuditSummary()` in `auditLog`.
   - `List<String> getAuditLog()`.
3. Wire `DispatchCommandInvoker` and `PendingAssignmentState` into `DefaultDispatchService` (removing `DeliveryMission.starterPendingState()`!).

### Step C — Build Tab 5 GUI (`DispatchTabView.java`)
1. **Missions Table (`TableView<DeliverySummary>`):**
   - Columns: `Mission ID`, `Request ID`, `Partner`, `Item/Kit`, `Qty`, `Volunteer`, `Status`, `Pickup Time`, `Retries`, `Last Note`.
2. **Action Toolbar (Command + State Demo):**
   - Volunteer selector `ComboBox<VolunteerProfile>` (`facade.listVolunteers()`).
   - Buttons:
     - **"Assign Volunteer"**
     - **"Schedule Pickup (+2h)"**
     - **"Start Transit"**
     - **"Confirm Handoff"**
     - **"Report Failure"**
     - **"Retry Mission"**
     - **"Cancel Mission"**
     - **"Undo Last Action (Command)"**
   - Catch `InvalidStateTransitionException` and `AccessDeniedException` and display friendly Alerts (great for demonstrating State pattern guarding illegal transitions live!).
3. **Live Auditable Command Log (`ListView<String>`):**
   - Displays `facade.getDispatchAuditLog()` refreshed after every button click!

### Step D — Write JUnit 5 Tests (`src/test/java/com/relief/dispatch/DispatchCommandStateTest.java`)
Write and pass at least 7 tests:
1. `happyPathLifecyclePendingToDelivered()`
2. `illegalTransitionThrowsInvalidStateTransitionException()` (e.g., `confirmHandoff` from `PENDING_ASSIGNMENT`, or `cancel` after `DELIVERED`)
3. `failedDeliveryCanBeRetriedAndIncrementsRetryCount()`
4. `commandInvokerRecordsAuditableLogForEveryAction()`
5. `undoRevertsSchedulePickupBackToAssignedState()`
6. `undoRevertsRetryAndDecrementsRetryCount()`
7. `cancelCommandTransitionsMissionToCancelledAndSupportsUndo()`

---

## 3. Git Commands to Start & Submit

```bash
git checkout -b feat/member-5-dispatch-command-state
# ... implement code & tests ...
mvn test
mvn javafx:run
git add src/main/java/com/relief/dispatch src/main/java/com/relief/ui/tabs/DispatchTabView.java src/test/java/com/relief/dispatch
git commit -m "feat(member-5): implement 7 DeliveryStates, 6 DispatchCommands + Invoker, and Dispatch tab"
git push -u origin feat/member-5-dispatch-command-state
```

---

## 4. Definition of Done Checklist
- [ ] All 7 `DeliveryState` classes enforce exact legal/illegal lifecycle transitions
- [ ] All 6 `DispatchCommand` classes support both `execute()` and `undo()` cleanly
- [ ] `DispatchCommandInvoker` logs every executed and undone action in an immutable audit trail
- [ ] Tab 5 lets users walk through full delivery, failure+retry, cancel, illegal-state alert, and Command Undo
- [ ] All JUnit 5 tests in `DispatchCommandStateTest` pass with `mvn test`
