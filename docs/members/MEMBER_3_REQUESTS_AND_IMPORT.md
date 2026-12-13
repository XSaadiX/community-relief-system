# Member 3 Execution Guide — Assistance Requests & Verification

- **Role:** Partner Intake & Verification Lead
- **Module:** Module 3 — Assistance Requests & Verification
- **GoF Patterns Owned:**
  1. **Factory Method** — *Creational, GoF p. 107*
  2. **Adapter** — *Structural, GoF p. 139*
- **Git Branch:** `feat/member-3-requests-factory-adapter`
- **Rubric Value:** 10 pts (Module) + 10 pts (2 GoF Patterns) + GUI Tab 3

---

## 1. Files You Own (Zero-Conflict Boundary)

**Safe to create & edit:**
- `src/main/java/com/relief/requests/**`
- `src/main/java/com/relief/ui/tabs/RequestsTabView.java`
- `src/main/resources/sample-data/**` (`partner_a.csv`, `partner_b.json`, `partner_c.txt` already provided!)
- `src/test/java/com/relief/requests/**`

**DO NOT edit:** `com.relief.shared/**`, `MainApp.java`, or other members' packages/tabs.

---

## 2. Exact Implementation Steps

### Step A — Complete GoF Pattern #5: Factory Method (`com.relief.requests.factory`)
Already scaffolded:
- `AssistanceRequest` *(Product — abstract base class)*
- `AssistanceRequestCreator` *(Creator — abstract base class with `processIntake(...)`)*

**Classes you must create:**
1. **3 ConcreteProducts extending `AssistanceRequest`:**
   - **`FoodAssistanceRequest.java`**:
     - `validateCategoryRules()`: ensures `requestedQuantity <= householdCount * 4` (prevents unrealistic bulk errors) and `itemOrKitId` starts with `KIT-FOOD` or `ITM-` (valid SKU/kit prefix). Adds dietary/cold-chain compliance summary method.
   - **`HygieneAssistanceRequest.java`**:
     - `validateCategoryRules()`: ensures `householdCount >= 1` and `requestedQuantity <= 500`, validates sanitation note is non-empty for `CRITICAL` urgency.
   - **`ShelterAssistanceRequest.java`**:
     - `validateCategoryRules()`: ensures `householdCount >= 1`, `requestedQuantity >= 1`, and for `CRITICAL` urgency requires non-blank `specialNotes` describing shelter condition/weather hazard.
2. **3 ConcreteCreators extending `AssistanceRequestCreator`:**
   - **`FoodRequestCreator.java`** — overrides `createRequest(...)` returning `new FoodAssistanceRequest(...)`
   - **`HygieneRequestCreator.java`** — overrides `createRequest(...)` returning `new HygieneAssistanceRequest(...)`
   - **`ShelterRequestCreator.java`** — overrides `createRequest(...)` returning `new ShelterAssistanceRequest(...)`
3. In `DefaultRequestService`:
   - Maintain `Map<RequestCategory, AssistanceRequestCreator> creators` mapping `FOOD`, `HYGIENE`, `SHELTER` to their ConcreteCreators.
   - Replace the starter anonymous class in `createAndSubmitRequest(RequestIntakeDTO dto)` with:
     ```java
     AssistanceRequestCreator creator = creators.get(dto.category());
     AssistanceRequest req = creator.processIntake(id, dto);
     ```

### Step B — Complete GoF Pattern #6: Adapter (`com.relief.requests.adapter`)
Already scaffolded:
- `PartnerRequestImporter` *(Target interface)*
- 3 sample files in `src/main/resources/sample-data/`:
  - `partner_a.csv` (comma-separated with header row)
  - `partner_b.json` (nested JSON with `"agency"` and `"records"` using external keys `orgCode`, `aidType`, `priority`, `families`, `sku`, `units`, `remarks`)
  - `partner_c.txt` (pipe-delimited `PART-03|HYGIENE|HIGH|22|ITM-SOAP|44|...`)

**Classes you must create:**
1. **3 Adaptees (simulating external partner systems with incompatible APIs):**
   - `LegacyCsvPartnerFeed.java` — method `List<String[]> readCsvRows(String csvText)`
   - `ExternalJsonAgencyFeed.java` — uses **Gson** (`com.google.gson.JsonParser`, already in `pom.xml`!) with method `JsonArray extractAgencyRecords(String jsonText)`
   - `PipeDelimitedPartnerFeed.java` — method `List<String> splitPipeLines(String rawText)`
2. **3 Adapters implementing `PartnerRequestImporter`:**
   - `CsvPartnerAdapter.java` (wraps `LegacyCsvPartnerFeed`, `getSupportedFormat()` -> `"CSV"`)
   - `JsonPartnerAdapter.java` (wraps `ExternalJsonAgencyFeed`, `getSupportedFormat()` -> `"JSON"`)
   - `PipeFeedPartnerAdapter.java` (wraps `PipeDelimitedPartnerFeed`, `getSupportedFormat()` -> `"PIPE"`)
   - Each adapter converts its adaptee's incompatible format into `List<RequestIntakeDTO>` and throws `ValidationException` on malformed rows!
3. Wire all 3 adapters into `DefaultRequestService.importPartnerBatch(String format, String rawPayload)`:
   - Look up adapter by `format.toUpperCase()`.
   - Parse into `List<RequestIntakeDTO>`.
   - Submit each DTO through `createAndSubmitRequest(dto)` (so Adapter feeds cleanly into Factory Method!).

### Step C — Build Tab 3 GUI (`RequestsTabView.java`)
1. **Manual Request Intake Form:**
   - Partner dropdown (`facade.listPartners()`), Category (`FOOD`/`HYGIENE`/`SHELTER`), Urgency (`LOW`/`MEDIUM`/`HIGH`/`CRITICAL`), Households, Item/Kit ID dropdown (`facade.listInventory()`), Quantity, Notes -> **"Submit Request"** button.
2. **Partner Multi-Format Import Panel (Adapter Pattern Demo):**
   - 3 quick-load buttons: **"Import CSV (Partner A)"**, **"Import JSON (Partner B)"**, **"Import Pipe-Delimited (Partner C)"** — reading from `/sample-data/partner_a.csv`, `partner_b.json`, `partner_c.txt` (plus an editable `TextArea` so graders can paste custom CSV/JSON/PIPE payloads live!).
3. **Requests Queue Table & Verification Actions:**
   - `TableView<RequestSummary>` showing Request ID, Partner, Category, Urgency, Item/Kit, Qty, Status, Review Reason.
   - Select row -> **"Approve Selected"** (optional note) or **"Reject Selected"** (mandatory reason input; shows validation alert if blank!).
   - Catch `AccessDeniedException` and `ValidationException` gracefully with clear JavaFX Alerts.

### Step D — Write JUnit 5 Tests (`src/test/java/com/relief/requests/RequestFactoryAdapterTest.java`)
Write and pass at least 7 tests:
1. `foodCreatorProducesFoodAssistanceRequestAndValidatesRules()`
2. `shelterCreatorRejectsCriticalRequestWithoutHazardNotes()`
3. `csvAdapterImportsSamplePartnerAFileIntoCanonicalDTOs()`
4. `jsonAdapterImportsSamplePartnerBFileIntoCanonicalDTOs()`
5. `pipeAdapterImportsSamplePartnerCFileIntoCanonicalDTOs()`
6. `approveAndRejectUpdateStatusAndRequireRejectionReason()`
7. `malformedPayloadThrowsValidationException()`

---

## 3. Git Commands to Start & Submit

```bash
git checkout -b feat/member-3-requests-factory-adapter
# ... implement code & tests ...
mvn test
mvn javafx:run
git add src/main/java/com/relief/requests src/main/java/com/relief/ui/tabs/RequestsTabView.java src/main/resources/sample-data src/test/java/com/relief/requests
git commit -m "feat(member-3): implement Factory Method request creators, 3 Partner Adapters, and Requests tab"
git push -u origin feat/member-3-requests-factory-adapter
```

---

## 4. Definition of Done Checklist
- [ ] All 3 ConcreteProducts & 3 ConcreteCreators implemented and wired
- [ ] All 3 Adaptees & 3 Adapters (`CSV`, `JSON`, `PIPE`) parse sample partner files accurately
- [ ] Approve & Reject workflows enforce mandatory rejection reasons and emit Observer events
- [ ] Tab 3 supports manual intake, 3-format batch import, and review actions
- [ ] All JUnit 5 tests in `RequestFactoryAdapterTest` pass with `mvn test`
