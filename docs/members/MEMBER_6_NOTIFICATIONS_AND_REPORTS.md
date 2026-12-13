# Member 6 Execution Guide — Notifications, Exceptions & Reporting

- **Role:** Events, Escalation & Reporting Lead
- **Module:** Module 6 — Notifications, Exceptions & Reporting
- **GoF Patterns Owned:**
  1. **Observer** — *Behavioral, GoF p. 293*
  2. **Chain of Responsibility** — *Behavioral, GoF p. 223*
- **Git Branch:** `feat/member-6-notifications-observer-chain`
- **Rubric Value:** 10 pts (Module) + 10 pts (2 GoF Patterns) + GUI Tab 6

---

## 1. Files You Own (Zero-Conflict Boundary)

**Safe to create & edit:**
- `src/main/java/com/relief/notifications/**`
- `src/main/java/com/relief/ui/tabs/ReportsTabView.java`
- `src/test/java/com/relief/notifications/**`

**DO NOT edit:** `com.relief.shared/**`, `MainApp.java`, or other members' packages/tabs.

---

## 2. Exact Implementation Steps

### Step A — Complete GoF Pattern #11: Observer (`com.relief.notifications.observer`)
Already scaffolded:
- `ReliefEventPublisher` *(Subject interface in `com.relief.shared.contracts`)*
- `ReliefEventObserver` *(Observer interface in `com.relief.shared.contracts`)*
- `ReliefEventBus` *(ConcreteSubject in `com.relief.notifications.observer`)*

**Classes you must create (3 ConcreteObservers implementing `ReliefEventObserver`):**
1. **`PartnerNotificationObserver.java`**:
   - Listens for events where `event.partnerId() != null` (such as `REQUEST_SUBMITTED`, `REQUEST_APPROVED`, `REQUEST_REJECTED`, `DISPATCH_UPDATED`).
   - Formats and stores readable partner update messages (e.g., `"[2026-12-13 10:15] TO PART-01 | REQUEST_APPROVED: Approved request REQ-001"`).
   - Provides `List<String> getNotifications()` and `List<String> getNotificationsForPartner(String partnerId)`.
2. **`AuditTrailObserver.java`**:
   - Records **every** `ReliefEvent` published across the entire application into an immutable chronological log (`List<ReliefEvent>`).
3. **`ShortageMonitorObserver.java`**:
   - Watches specifically for `ReliefEventType.STOCK_LOW` and `ReliefEventType.SHORTAGE_ESCALATED`.
   - Tracks active alert count and recent alert messages so coordinators immediately see low-stock warnings!
4. Wire all 3 ConcreteObservers into `DefaultNotificationReportService` constructor (replacing the starter inline lambdas).

### Step B — Complete GoF Pattern #12: Chain of Responsibility (`com.relief.notifications.chain`)
Already scaffolded:
- `ShortageEscalationHandler` *(Abstract Handler with `linkWith(...)` and `handle(...)`)*

**Classes you must create (3 ConcreteHandlers extending `ShortageEscalationHandler`):**
1. **`WarehouseSupervisorHandler.java`** *(Tier 1)*:
   - `canHandle(incident)`: returns `incident.getSeverity() == ShortageSeverity.LOW`.
   - `process(incident)`: marks resolved via `"Rebalanced local warehouse bins to cover deficit of " + incident.getDeficitQuantity() + " units."`
2. **`RegionalCoordinatorHandler.java`** *(Tier 2)*:
   - `canHandle(incident)`: returns `incident.getSeverity() == ShortageSeverity.MEDIUM || incident.getSeverity() == ShortageSeverity.HIGH`.
   - `process(incident)`: marks resolved via `"Approved cross-warehouse transfer & fair-share reprioritization for " + incident.getItemName()`.
3. **`NetworkDirectorHandler.java`** *(Tier 3)*:
   - `canHandle(incident)`: returns `incident.getSeverity() == ShortageSeverity.CRITICAL`.
   - `process(incident)`: marks resolved via `"Triggered emergency donor outreach appeal & partner reserve mobilization for deficit of " + incident.getDeficitQuantity() + " units."`
4. Wire the chain inside `DefaultNotificationReportService` constructor:
   ```java
   ShortageEscalationHandler tier1 = new WarehouseSupervisorHandler();
   tier1.linkWith(new RegionalCoordinatorHandler())
        .linkWith(new NetworkDirectorHandler());
   this.setEscalationChain(tier1);
   ```

### Step C — Enhance Reporting in `DefaultNotificationReportService`
Upgrade the 3 report generators to include rich, structured summaries:
1. **`generateInventoryReport`**: Total items, total kits, total units in stock, count of items expiring within 30 days, and low-stock (`< 20`) warnings.
2. **`generatePendingNeedsReport`**: Breakdown by `RequestStatus` (`SUBMITTED`, `APPROVED`, `REJECTED`, `ALLOCATED`, `FULFILLED`), total unfulfilled units, and high/critical urgency count.
3. **`generateDeliveryOutcomesReport`**: Breakdown by `DeliveryStatus` (`DELIVERED`, `IN_TRANSIT`, `FAILED_RETRYABLE`, `CANCELLED`), total retries, and completion rate %.

### Step D — Build Tab 6 GUI (`ReportsTabView.java`)
1. **Live Observer Event Feed & Partner Inbox (Observer Pattern Demo):**
   - Subscribe `ReportsTabView` directly as a `ReliefEventObserver` on `facade.getEventPublisher()` using `Platform.runLater(...)` so actions performed in Tabs 1–5 appear **instantly in real time** inside Tab 6!
   - Show two panels side-by-side: **Live System Event Stream** and **Partner Notification Inbox** (with partner filter dropdown).
2. **Shortage Escalation Simulator (Chain of Responsibility Demo):**
   - Form: `Item Name`, `Deficit Qty`, `Severity` (`LOW` / `MEDIUM` / `HIGH` / `CRITICAL`) -> **"Escalate Shortage"** button.
   - Displays the exact **Escalation Trail** (`WarehouseSupervisor -> RegionalCoordinator -> NetworkDirector`) showing which tiers forwarded it and which tier resolved it!
3. **Operational Reports Panel:**
   - Buttons: **"Inventory Report"**, **"Pending Needs Report"**, **"Delivery Outcomes Report"** + **"Refresh"** displaying formatted monospace reports.

### Step E — Write JUnit 5 Tests (`src/test/java/com/relief/notifications/ObserverAndChainTest.java`)
Write and pass at least 7 tests:
1. `eventBusNotifiesAllSubscribedObservers()`
2. `unsubscribedObserverStopsReceivingEvents()`
3. `partnerNotificationObserverFiltersEventsWithPartnerId()`
4. `lowShortageResolvedAtTier1WarehouseSupervisor()`
5. `highShortageEscalatesPastTier1AndResolvesAtTier2RegionalCoordinator()`
6. `criticalShortageTraversesFullChainAndResolvesAtTier3NetworkDirector()`
7. `allThreeOperationalReportsIncludeAccurateSummaryMetrics()`

---

## 3. Git Commands to Start & Submit

```bash
git checkout -b feat/member-6-notifications-observer-chain
# ... implement code & tests ...
mvn test
mvn javafx:run
git add src/main/java/com/relief/notifications src/main/java/com/relief/ui/tabs/ReportsTabView.java src/test/java/com/relief/notifications
git commit -m "feat(member-6): implement Observer concrete listeners, 3-tier Shortage Escalation Chain, and Reports tab"
git push -u origin feat/member-6-notifications-observer-chain
```

---

## 4. Definition of Done Checklist
- [ ] `PartnerNotificationObserver`, `AuditTrailObserver`, and `ShortageMonitorObserver` implemented and subscribed to `ReliefEventBus`
- [ ] `WarehouseSupervisorHandler -> RegionalCoordinatorHandler -> NetworkDirectorHandler` escalation chain records clear trails for all 4 severity levels
- [ ] All 3 reports (Inventory, Pending Needs, Delivery Outcomes) show rich totals & warnings
- [ ] Tab 6 live-updates automatically via Observer when changes happen in other tabs
- [ ] All JUnit 5 tests in `ObserverAndChainTest` pass with `mvn test`
