# Member 2 Execution Guide — Donations, Inventory & Aid Kits

- **Role:** Warehouse & Inventory Lead
- **Module:** Module 2 — Donations, Inventory & Aid Kits
- **GoF Patterns Owned:**
  1. **Composite** — *Structural, GoF p. 163*
  2. **Builder** — *Creational, GoF p. 97*
- **Git Branch:** `feat/member-2-inventory-composite-builder`
- **Rubric Value:** 10 pts (Module) + 10 pts (2 GoF Patterns) + GUI Tab 2

---

## 1. Files You Own (Zero-Conflict Boundary)

**Safe to create & edit:**
- `src/main/java/com/relief/inventory/**`
- `src/main/java/com/relief/ui/tabs/InventoryTabView.java`
- `src/test/java/com/relief/inventory/**`

**DO NOT edit:** `com.relief.shared/**`, `MainApp.java`, or other members' packages/tabs.

---

## 2. Exact Implementation Steps

### Step A — Complete GoF Pattern #3: Composite (`com.relief.inventory.composite`)
Already scaffolded:
- `InventoryComponent` *(Component)*
- `SupplyItem` *(Leaf)*
- `AidKit` *(Composite)*

**What you must finish:**
1. Verify and test **multi-level nesting** in `AidKit`:
   - Example: `KIT-FULL-HOUSEHOLD` *(Composite)* contains `KIT-FOOD-FAM` *(Composite)* + `KIT-HYGIENE-EMG` *(Composite)* + `ITM-BLANKET` *(Leaf)*.
2. Add cycle protection in `AidKit.addComponent(...)`:
   - Reject adding a kit to itself (or creating a circular kit graph) by throwing `ValidationException`.
3. Add expiration helpers on `InventoryComponent`:
   - `boolean isExpired()` (returns `earliestExpirationDate != null && earliestExpirationDate.isBefore(LocalDate.now())`)
   - `boolean expiresWithinDays(int days)` (for warning highlights in Tab 2 & Member 6's reports).
4. Ensure `DefaultInventoryService.reserveStock(...)` and `releaseStock(...)` recursively handle nested `AidKit`s atomically (if a leaf fails halfway through reserving a kit, no partial deduction occurs!).

### Step B — Complete GoF Pattern #4: Builder (`com.relief.inventory.builder`)
Already scaffolded:
- `AidKitBuilder` *(Builder interface)*

**Classes you must create:**
1. **`StandardAidKitBuilder.java`** *(ConcreteBuilder)* implementing `AidKitBuilder`:
   - Stores fields: `id`, `name`, `category`, `minShelfLifeDays`, `targetHouseholdSize`, and `Map<InventoryComponent, Integer> components`.
   - In `build()`:
     - Validate `id` and `name` are non-blank.
     - Validate at least 1 component has been added.
     - Validate **no component is expired** and every component's `getEarliestExpirationDate()` meets `LocalDate.now().plusDays(minShelfLifeDays)` (throw `ValidationException` with a clear message if violated!).
     - Return the constructed `AidKit` and reset builder state.
2. **`AidKitDirector.java`** *(Director)*:
   - Accepts a catalog lookup (`Map<String, InventoryComponent>`) and an `AidKitBuilder`.
   - Provides 4 reusable preset recipe methods:
     - `buildFamilyFoodKit(AidKitBuilder builder, String kitId)` -> 2× Rice + 2× Beans + 2× Water (min shelf life 90 days)
     - `buildEmergencyHygieneKit(AidKitBuilder builder, String kitId)` -> 2× Soap + 1× First-Aid Pouch (min shelf life 180 days)
     - `buildWinterShelterKit(AidKitBuilder builder, String kitId)` -> 2× Thermal Blanket + 1× Weatherproof Tarp (min shelf life 365 days)
     - `buildFullHouseholdBundle(AidKitBuilder builder, String kitId)` -> **Nested Composite!** 1× `KIT-FOOD-FAM` + 1× `KIT-HYGIENE-EMG` + 1× `ITM-BLANKET`
3. Refactor `DefaultInventoryService.assemblePresetKit(...)` and `assembleCustomKit(...)` to delegate completely to `AidKitDirector` and `StandardAidKitBuilder`.

### Step C — Build Tab 2 GUI (`InventoryTabView.java`)
Build a clean 2-column or top/bottom layout:
1. **Left/Top — Donation Intake Form:**
   - Inputs: `Item ID`, `Name`, `Category` (`FOOD`/`HYGIENE`/`SHELTER`), `Quantity`, `Expiration DatePicker`, `Warehouse Bin`.
   - Button: **"Record Donation"** -> calls `facade.recordDonation(...)` (remember: if active user is a Volunteer, catch `AccessDeniedException` and display an Alert!).
2. **Middle — Aid Kit Builder Panel (Builder Pattern Demo):**
   - Preset buttons via `AidKitDirector`: **"Build Family Food Kit"**, **"Build Hygiene Kit"**, **"Build Winter Shelter Kit"**, **"Build Nested Household Bundle"**.
   - Custom Kit section: enter Kit ID, Kit Name, select components + quantities, Min Shelf-Life Days -> **"Assemble Custom Kit"**.
3. **Right/Bottom — Inventory Table & Composite Hierarchy Tree:**
   - `TableView<InventoryItemSummary>` showing ID, Name, Type (`ITEM`/`KIT`), Available Qty, Earliest Expiration Date.
   - Formatted Composite Tree panel (`TextArea` or JavaFX `TreeView`) showing `facade.renderInventoryTree()` with live refresh after every donation or kit assembly!

### Step D — Write JUnit 5 Tests (`src/test/java/com/relief/inventory/InventoryCompositeBuilderTest.java`)
Write and pass at least 6 tests:
1. `compositeComputesBuildableKitCountFromLimitingLeaf()`
2. `nestedAidKitComputesEarliestExpirationRecursively()`
3. `reservingNestedKitDecrementsAllLeafItemsAtomically()`
4. `overAllocatingKitThrowsOverAllocationWithoutPartialDeduction()`
5. `builderRejectsEmptyKitOrExpiredComponent()`
6. `directorBuildsAllFourPresetKitsIncludingNestedBundle()`

---

## 3. Git Commands to Start & Submit

```bash
git checkout -b feat/member-2-inventory-composite-builder
# ... implement code & tests ...
mvn test
mvn javafx:run
git add src/main/java/com/relief/inventory src/main/java/com/relief/ui/tabs/InventoryTabView.java src/test/java/com/relief/inventory
git commit -m "feat(member-2): implement Composite nested AidKits, Builder/Director, and Inventory tab"
git push -u origin feat/member-2-inventory-composite-builder
```

---

## 4. Definition of Done Checklist
- [ ] `AidKit` supports nesting kits inside kits and prevents cycles
- [ ] `StandardAidKitBuilder` validates shelf-life & required components
- [ ] `AidKitDirector` builds 4 preset kits (including a nested composite bundle)
- [ ] Tab 2 lets users record donations, build preset/custom kits, and inspect the live Composite tree
- [ ] All JUnit 5 tests in `InventoryCompositeBuilderTest` pass with `mvn test`
