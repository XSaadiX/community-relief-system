# System Architecture & UML Class Diagrams

> **Simulated Academic Prototype Notice:** Uses 100% fictional data for Design Patterns 2026 (Project 5). Not a live emergency-response service.
> **Stack:** Java 21 + JavaFX 21 + Maven | **GoF Patterns:** 12 Distinct (7 Core + 5 Bonus)

---

## 1. High-Level Acyclic Module Architecture

Modules M1–M6 never import concrete classes from one another. All cross-module interfaces, DTOs, enums, and exceptions live in `com.relief.shared`.

```mermaid
flowchart TD
    UI["JavaFX UI Layer (MainApp + 6 Isolated Tabs)"] --> Facade["ReliefCoordinatorFacade (Facade)"]
    Facade --> Proxy["RoleAccessControlProxy (Protection Proxy)"]
    Facade --> M1["M1: com.relief.auth (Proxy + Facade | Tab 1)"]
    Facade --> M2["M2: com.relief.inventory (Composite + Builder | Tab 2)"]
    Facade --> M3["M3: com.relief.requests (Factory Method + Adapter | Tab 3)"]
    Facade --> M4["M4: com.relief.allocation (Strategy + Memento | Tab 4)"]
    Facade --> M5["M5: com.relief.dispatch (Command + State | Tab 5)"]
    Facade --> M6["M6: com.relief.notifications (Observer + Chain | Tab 6)"]

    M1 --> Shared["com.relief.shared (Contracts, LeafDemandResolver, Enums, DTOs, Exceptions)"]
    M2 --> Shared
    M3 --> Shared
    M4 --> Shared
    M5 --> Shared
    M6 --> Shared
```

---

## 2. UML Class Diagrams — All 12 GoF Patterns

### Module 1: Protection Proxy (p. 207) & Facade (p. 185)

```mermaid
classDiagram
    class ProtectedOperationGateway {
        <<interface>>
        +executeAuthorized(Permission, String, Supplier~T~) T
    }
    class CoreOperationGateway {
        +executeAuthorized(Permission, String, Supplier~T~) T
    }
    class RoleAccessControlProxy {
        -ProtectedOperationGateway realSubject
        -AuthService authService
        -List~String~ accessAuditLog
        +executeAuthorized(Permission, String, Supplier~T~) T
        +getAccessAuditLog() List~String~
    }
    class ReliefCoordinatorFacade {
        -AuthService authService
        -InventoryService inventoryService
        -RequestService requestService
        -AllocationService allocationService
        -DispatchService dispatchService
        -NotificationReportService notificationReportService
        -RoleAccessControlProxy accessProxy
        +recordDonation(...)
        +assemblePresetKit(...)
        +assembleCustomKit(...)
        +commitAllocation(String) AllocationPlan
        +rollbackLastAllocation() boolean
        +cancelMission(String, String) DeliverySummary
        +undoLastDispatchAction() boolean
        +getInventoryReport() String
    }

    ProtectedOperationGateway <|.. CoreOperationGateway
    ProtectedOperationGateway <|.. RoleAccessControlProxy
    RoleAccessControlProxy o--> ProtectedOperationGateway : delegates
    ReliefCoordinatorFacade --> RoleAccessControlProxy : guards calls
    ReliefCoordinatorFacade --> AuthService
    ReliefCoordinatorFacade --> InventoryService
    ReliefCoordinatorFacade --> RequestService
    ReliefCoordinatorFacade --> AllocationService
    ReliefCoordinatorFacade --> DispatchService
    ReliefCoordinatorFacade --> NotificationReportService
```

---

### Module 2: Composite (p. 163) & Builder (p. 97)

```mermaid
classDiagram
    class InventoryComponent {
        <<interface>>
        +getId() String
        +getName() String
        +isKit() boolean
        +getAvailableQuantity() int
        +getEarliestExpirationDate() LocalDate
        +flattenLeafDemands(int) Map~SupplyItem, Integer~
        +describe(int) String
    }
    class SupplyItem {
        -int quantity
        -LocalDate expirationDate
        -String warehouseBin
        +mergeBatch(int, LocalDate, String)
        +reserve(int)
        +release(int)
    }
    class AidKit {
        -int minShelfLifeDays
        -int targetHouseholdSize
        -Map~InventoryComponent, Integer~ components
        +addComponent(InventoryComponent, int)
        +flattenLeafDemands(int) Map~SupplyItem, Integer~
    }
    class AidKitBuilder {
        <<interface>>
        +withId(String) AidKitBuilder
        +withName(String) AidKitBuilder
        +withCategory(String) AidKitBuilder
        +withMinShelfLifeDays(int) AidKitBuilder
        +withTargetHouseholdSize(int) AidKitBuilder
        +addComponent(InventoryComponent, int) AidKitBuilder
        +build() AidKit
    }
    class StandardAidKitBuilder
    class AidKitDirector {
        +buildFamilyFoodKit(AidKitBuilder, String) AidKit
        +buildEmergencyHygieneKit(AidKitBuilder, String) AidKit
        +buildWinterShelterKit(AidKitBuilder, String) AidKit
        +buildFullHouseholdBundle(AidKitBuilder, String) AidKit
    }

    InventoryComponent <|.. SupplyItem
    InventoryComponent <|.. AidKit
    AidKit o--> InventoryComponent : recursive children
    AidKitBuilder <|.. StandardAidKitBuilder
    AidKitDirector --> AidKitBuilder : directs
    StandardAidKitBuilder ..> AidKit : builds
```

---

### Module 3: Factory Method (p. 107) & Adapter (p. 139)

```mermaid
classDiagram
    class AssistanceRequest {
        <<abstract>>
        -RequestStatus status
        +validateCategoryRules()*
        +toSummary() RequestSummary
    }
    class FoodAssistanceRequest
    class HygieneAssistanceRequest
    class ShelterAssistanceRequest

    class AssistanceRequestCreator {
        <<abstract>>
        +processIntake(String, RequestIntakeDTO) AssistanceRequest
        #createRequest(String, RequestIntakeDTO)* AssistanceRequest
    }
    class FoodRequestCreator
    class HygieneRequestCreator
    class ShelterRequestCreator

    class PartnerRequestImporter {
        <<interface>>
        +getSupportedFormat() String
        +importRequests(String) List~RequestIntakeDTO~
    }
    class CsvPartnerAdapter
    class JsonPartnerAdapter
    class PipeFeedPartnerAdapter
    class LegacyCsvPartnerFeed
    class ExternalJsonAgencyFeed
    class PipeDelimitedPartnerFeed

    AssistanceRequest <|-- FoodAssistanceRequest
    AssistanceRequest <|-- HygieneAssistanceRequest
    AssistanceRequest <|-- ShelterAssistanceRequest
    AssistanceRequestCreator <|-- FoodRequestCreator
    AssistanceRequestCreator <|-- HygieneRequestCreator
    AssistanceRequestCreator <|-- ShelterRequestCreator
    FoodRequestCreator ..> FoodAssistanceRequest
    HygieneRequestCreator ..> HygieneAssistanceRequest
    ShelterRequestCreator ..> ShelterAssistanceRequest

    PartnerRequestImporter <|.. CsvPartnerAdapter
    PartnerRequestImporter <|.. JsonPartnerAdapter
    PartnerRequestImporter <|.. PipeFeedPartnerAdapter
    CsvPartnerAdapter --> LegacyCsvPartnerFeed
    JsonPartnerAdapter --> ExternalJsonAgencyFeed
    PipeFeedPartnerAdapter --> PipeDelimitedPartnerFeed
```

---

### Module 4: Strategy (p. 315) & Memento (p. 283)

```mermaid
classDiagram
    class AllocationStrategy {
        <<interface>>
        +getName() String
        +computePlan(List~RequestSummary~, Map~String, Integer~) AllocationPlan
    }
    class FifoAllocationStrategy
    class UrgencyFirstAllocationStrategy
    class FairShareAllocationStrategy

    class DefaultAllocationService {
        -Map~String, AllocationStrategy~ strategies
        +simulateAllocation(String, List, Map, LeafDemandResolver) AllocationPlan
        +compareAllStrategies(List, Map, LeafDemandResolver) List~AllocationPlan~
        +commitAllocation(String, List, InventoryService) AllocationPlan
        +rollbackLastAllocation(InventoryService) boolean
    }
    class ReservationLedgerOriginator {
        +createSnapshot(AllocationPlan, Map) ReservationMemento
        +restoreFromMemento(ReservationMemento) Map~String, Integer~
    }
    class ReservationMemento {
        -String snapshotId
        -LocalDateTime capturedAt
        -AllocationPlan committedPlan
        -Map~String, Integer~ reservedByItem
    }
    class ReservationHistoryCaretaker {
        -Deque~ReservationMemento~ stack
        +save(ReservationMemento)
        +popLatest() Optional~ReservationMemento~
        +size() int
    }

    AllocationStrategy <|.. FifoAllocationStrategy
    AllocationStrategy <|.. UrgencyFirstAllocationStrategy
    AllocationStrategy <|.. FairShareAllocationStrategy
    DefaultAllocationService o--> AllocationStrategy
    DefaultAllocationService --> ReservationLedgerOriginator
    DefaultAllocationService --> ReservationHistoryCaretaker
    ReservationLedgerOriginator ..> ReservationMemento : creates & restores
    ReservationHistoryCaretaker o--> ReservationMemento : stores
```

---

### Module 5: Command (p. 233) & State (p. 305)

```mermaid
classDiagram
    class DeliveryMission {
        -DeliveryState currentState
        -String assignedVolunteerId
        -LocalDateTime scheduledPickupTime
        -int retryCount
        +setCurrentState(DeliveryState)
    }
    class DeliveryState {
        <<interface>>
        +getStatus() DeliveryStatus
        +assignVolunteer(DeliveryMission, String)
        +schedulePickup(DeliveryMission, LocalDateTime)
        +startTransit(DeliveryMission)
        +confirmHandoff(DeliveryMission, String)
        +failDelivery(DeliveryMission, String)
        +cancel(DeliveryMission, String)
        +retry(DeliveryMission, String)
    }
    class AbstractDeliveryState {
        <<abstract>>
    }
    class PendingAssignmentState
    class AssignedState
    class PickupScheduledState
    class InTransitState
    class FailedDeliveryState
    class DeliveredState
    class CancelledState

    class DispatchCommand {
        <<interface>>
        +execute()
        +undo()
        +getAuditSummary() String
        +getExecutedAt() LocalDateTime
    }
    class DispatchCommandInvoker {
        -Deque~DispatchCommand~ undoStack
        -List~String~ auditLog
        +executeCommand(DispatchCommand)
        +undoLast() boolean
        +peekLastMission() DeliveryMission
    }
    class ConcreteCommands["7 ConcreteCommands: AssignVolunteer, SchedulePickup, StartTransit, ConfirmHandoff, ReportDeliveryFailure, CancelDispatch, RetryDispatch"]

    DeliveryMission o--> DeliveryState
    DeliveryState <|.. AbstractDeliveryState
    AbstractDeliveryState <|-- PendingAssignmentState
    AbstractDeliveryState <|-- AssignedState
    AbstractDeliveryState <|-- PickupScheduledState
    AbstractDeliveryState <|-- InTransitState
    AbstractDeliveryState <|-- FailedDeliveryState
    AbstractDeliveryState <|-- DeliveredState
    AbstractDeliveryState <|-- CancelledState

    DispatchCommand <|.. ConcreteCommands
    DispatchCommandInvoker o--> DispatchCommand
    ConcreteCommands --> DeliveryMission : Receiver
```

---

### Module 6: Observer (p. 293) & Chain of Responsibility (p. 223)

```mermaid
classDiagram
    class ReliefEventPublisher {
        <<interface>>
        +subscribe(ReliefEventObserver)
        +unsubscribe(ReliefEventObserver)
        +publish(ReliefEvent)
    }
    class ReliefEventObserver {
        <<interface>>
        +onEvent(ReliefEvent)
    }
    class ReliefEventBus
    class PartnerNotificationObserver
    class AuditTrailObserver
    class ShortageMonitorObserver
    class ReportsTabView

    class ShortageEscalationHandler {
        <<abstract>>
        -ShortageEscalationHandler nextHandler
        +linkWith(ShortageEscalationHandler) ShortageEscalationHandler
        +handle(ShortageIncident)
        #canHandle(ShortageIncident)* boolean
        #process(ShortageIncident)*
    }
    class WarehouseSupervisorHandler
    class RegionalCoordinatorHandler
    class NetworkDirectorHandler

    ReliefEventPublisher <|.. ReliefEventBus
    ReliefEventBus o--> ReliefEventObserver
    ReliefEventObserver <|.. PartnerNotificationObserver
    ReliefEventObserver <|.. AuditTrailObserver
    ReliefEventObserver <|.. ShortageMonitorObserver
    ReliefEventObserver <|.. ReportsTabView

    ShortageEscalationHandler --> ShortageEscalationHandler : nextHandler
    ShortageEscalationHandler <|-- WarehouseSupervisorHandler
    ShortageEscalationHandler <|-- RegionalCoordinatorHandler
    ShortageEscalationHandler <|-- NetworkDirectorHandler
```

---

## 3. Role-Based Permission Matrix (Protection Proxy)

| Role | Default Permissions | Allowed Core Actions | Blocked Actions (Throws `AccessDeniedException`) |
| :--- | :--- | :--- | :--- |
| `COORDINATOR` | All permissions | Full access across all 6 tabs | None |
| `WAREHOUSE_STAFF` | `RECORD_DONATION`, `MANAGE_INVENTORY`, `VIEW_REPORTS`, `ESCALATE_SHORTAGE` | Record donations, assemble kits, escalate shortages, view reports | Account management, request review, allocation, dispatch |
| `DONOR` | `RECORD_DONATION`, `VIEW_REPORTS` | Record donations, view reports | Assemble kits, submit/review requests, allocation, dispatch |
| `VOLUNTEER` | `UPDATE_DELIVERY`, `VIEW_REPORTS` | Field delivery updates (`startTransit`, `confirmHandoff`, `reportDeliveryFailure`), view reports | Record donations, assemble kits, assign/schedule/cancel/retry/undo missions, approve requests |
| Custom Sub-Roles (M1) | `INTAKE_OFFICER`, `REVIEW_OFFICER`, `DISPATCH_OFFICER` | Tailored permission subsets created in Tab 1 | Anything outside assigned permissions |
