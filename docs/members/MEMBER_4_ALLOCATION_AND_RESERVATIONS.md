# Member 4 Execution Guide — Allocation & Reservation Policies

- **Role:** Allocation Engine Lead
- **Module:** Module 4 — Allocation & Reservation Policies
- **GoF Patterns Owned:**
  1. **Strategy** — *Behavioral, GoF p. 315*
  2. **Memento** — *Behavioral, GoF p. 283*
- **Git Branch:** `feat/member-4-allocation-strategy-memento`
- **Rubric Value:** 10 pts (Module) + 10 pts (2 GoF Patterns) + GUI Tab 4

---

## 1. Files You Own (Zero-Conflict Boundary)

**Safe to create & edit:**
- `src/main/java/com/relief/allocation/**`
- `src/main/java/com/relief/ui/tabs/AllocationTabView.java`
- `src/test/java/com/relief/allocation/**`

**DO NOT edit:** `com.relief.shared/**`, `MainApp.java`, or other members' packages/tabs.

---

## 2. Exact Implementation Steps

### Step A — Complete GoF Pattern #7: Strategy (`com.relief.allocation.strategy`)
Already scaffolded:
- `AllocationStrategy` *(Strategy interface)*

**Classes you must create (all 3 ConcreteStrategies):**
1. **`FifoAllocationStrategy.java`** (`getName()` -> `"FIFO"`):
   - Sorts approved requests by `createdAt` ascending (earliest submitted first).
   - Allocates `min(requestedQuantity, remainingStock)` to each request in order.
2. **`UrgencyFirstAllocationStrategy.java`** (`getName()` -> `"URGENCY_FIRST"`):
   - Sorts approved requests by `urgency.getWeight()` **descending** (`CRITICAL -> HIGH -> MEDIUM -> LOW`), breaking ties by `createdAt` ascending.
   - Allocates `min(requestedQuantity, remainingStock)` to highest-urgency requests first.
3. **`FairShareAllocationStrategy.java`** (`getName()` -> `"FAIR_SHARE"`):
   - Groups approved requests by `itemOrKitId`.
   - When total demand for an item `<= availableStock`, gives every request 100%.
   - When total demand `> availableStock`, allocates **proportionally** (`floor(availableStock * reqQty / totalDemand)`), then distributes any leftover remainder units round-robin (1 unit each to requests with remaining shortfall, ordered by urgency) so **every partner receives a fair share** and **total allocated NEVER exceeds available stock**!
4. Register all 3 strategies in `DefaultAllocationService` constructor (removing the starter anonymous FIFO class).

### Step B — Complete GoF Pattern #8: Memento (`com.relief.allocation.memento`)
Already scaffolded:
- `ReservationMemento` *(Memento)*

**Classes you must create:**
1. **`ReservationLedgerOriginator.java`** *(Originator)*:
   - Tracks current committed reservations (`Map<String, Integer> activeReservationsByItem` and `List<AllocationPlan> committedPlans`).
   - `ReservationMemento createSnapshot(AllocationPlan committedPlan, Map<String, Integer> batchReserved)` — creates an immutable `ReservationMemento` without exposing mutable internal maps.
   - `Map<String, Integer> restoreFromMemento(ReservationMemento memento)` — restores ledger state and returns the exact item quantities that `InventoryService` must release.
2. **`ReservationHistoryCaretaker.java`** *(Caretaker)*:
   - Encapsulates `Deque<ReservationMemento>` (never inspects or mutates Memento contents!).
   - Methods: `save(ReservationMemento)`, `popLatest()` (returns `Optional<ReservationMemento>`), `size()`, `listSnapshotSummaries()`.
3. Wire `ReservationLedgerOriginator` + `ReservationHistoryCaretaker` into `DefaultAllocationService`:
   - In `commitAllocation(...)`:
     - Guard against over-allocation: before reserving, verify every allocation entry fits available stock; wrap reservation loop in `try/catch` so if any reservation throws `OverAllocationException`, all partial reservations in that batch are immediately released!
     - Save a `ReservationMemento` into `ReservationHistoryCaretaker`.
   - In `rollbackLastAllocation(...)`:
     - Pop the latest `ReservationMemento`, restore originator state, release exact reserved quantities back to `InventoryService`, and publish `ReliefEventType.ALLOCATION_ROLLED_BACK`.

### Step C — Build Tab 4 GUI (`AllocationTabView.java`)
1. **Top Control Bar:**
   - Button: **"Compare All 3 Policies (Dry Run)"** -> calls `facade.compareAllocationStrategies()`.
   - Strategy `ComboBox<String>` (`FIFO`, `URGENCY_FIRST`, `FAIR_SHARE`).
   - Button: **"Commit Selected Allocation"** -> calls `facade.commitAllocation(selectedStrategy)`.
   - Button: **"Rollback Last Allocation (Memento)"** -> calls `facade.rollbackLastAllocation()`.
   - Live Label: `Saved Memento Checkpoints: N`.
2. **Side-by-Side Comparison Panel (Strategy Pattern Demo):**
   - `TableView` comparing `Strategy Name`, `Total Requested`, `Total Allocated`, `Fulfillment %`, `Fully Satisfied`, `Partially/Unfulfilled`.
3. **Allocation Line-Item Breakdown Panel:**
   - Clicking any strategy row displays its exact `List<AllocationEntry>` (`Request ID`, `Partner`, `Item/Kit`, `Requested`, `Allocated`, `Shortfall`) so the professor can clearly see the difference between FIFO, Urgency-First, and Fair-Share!

### Step D — Write JUnit 5 Tests (`src/test/java/com/relief/allocation/AllocationStrategyMementoTest.java`)
Write and pass at least 7 tests:
1. `fifoSatisfiesEarliestRequestFirstUnderScarcity()`
2. `urgencyFirstPrioritizesCriticalRequestOverEarlierLowRequest()`
3. `fairShareSplitsScarceStockProportionallyAcrossAllRequests()`
4. `noStrategyEverOverAllocatesAvailableStock()`
5. `commitSavesMementoAndDecrementsInventory()`
6. `rollbackRestoresExactPreAllocationInventoryCounts()`
7. `partialFailureDuringCommitRollsBackAtomicallyWithZeroLeak()`

---

## 3. Git Commands to Start & Submit

```bash
git checkout -b feat/member-4-allocation-strategy-memento
# ... implement code & tests ...
mvn test
mvn javafx:run
git add src/main/java/com/relief/allocation src/main/java/com/relief/ui/tabs/AllocationTabView.java src/test/java/com/relief/allocation
git commit -m "feat(member-4): implement 3 Allocation Strategies, Memento checkpoint/rollback, and Allocation tab"
git push -u origin feat/member-4-allocation-strategy-memento
```

---

## 4. Definition of Done Checklist
- [ ] `FifoAllocationStrategy`, `UrgencyFirstAllocationStrategy`, and `FairShareAllocationStrategy` all implemented and compared side-by-side
- [ ] Zero over-allocation verified even under scarce stock and failure scenarios
- [ ] `ReservationLedgerOriginator`, `ReservationMemento`, and `ReservationHistoryCaretaker` cleanly separate Originator/Memento/Caretaker roles
- [ ] Tab 4 clearly shows policy comparison, commit, and Memento rollback
- [ ] All JUnit 5 tests in `AllocationStrategyMementoTest` pass with `mvn test`
