# System Architecture & UML Class Diagrams

This document defines the package architecture, dependency boundaries, and UML class diagrams showing all **12 Gang of Four (GoF) design patterns** and their concrete participants.

---

## 1. High-Level Acyclic Module Architecture

```mermaid
flowchart TD
    UI["JavaFX UI Layer (MainApp + 6 Isolated Tabs)"]
    FACADE["com.relief.facade.ReliefCoordinatorFacade (Facade)"]
    PROXY["com.relief.auth.proxy.RoleAccessControlProxy (Protection Proxy)"]
    SHARED["com.relief.shared (Models, Enums, Exceptions, Service Contracts)"]

    M1["com.relief.auth (Member 1)"]
    M2["com.relief.inventory (Member 2: Composite + Builder)"]
    M3["com.relief.requests (Member 3: Factory Method + Adapter)"]
    M4["com.relief.allocation (Member 4: Strategy + Memento)"]
    M5["com.relief.dispatch (Member 5: Command + State)"]
    M6["com.relief.notifications (Member 6: Observer + Chain of Resp.)"]

    UI --> FACADE
    FACADE --> PROXY
    FACADE --> M1
    FACADE --> M2
    FACADE --> M3
    FACADE --> M4
    FACADE --> M5
    FACADE --> M6

    M1 --> SHARED
    M2 --> SHARED
    M3 --> SHARED
    M4 --> SHARED
    M5 --> SHARED
    M6 --> SHARED
```

**Golden Rule:** Modules M1–M6 **never** import concrete classes from one another. All cross-module types live in `com.relief.shared`.

---

## 2. Master UML Class Diagram — Creational & Structural Patterns (Members 1–3)

```mermaid
classDiagram
    %% Member 1: Protection Proxy & Facade
    class ProtectedOperationGateway {
        <<interface>>
        +executeAuthorized(Permission, String, Supplier~T~) T
    }
    class CoreOperationGateway {
        +executeAuthorized(Permission, String, Supplier~T~) T
    }
    class RoleAccessControlProxy {
        -realSubject: ProtectedOperationGateway
        -authService: AuthService
        +executeAuthorized(Permission, String, Supplier~T~) T
        +getAccessAuditLog() List~String~
    }
    class ReliefCoordinatorFacade {
        -accessProxy: RoleAccessControlProxy
        -authService: AuthService
        -inventoryService: InventoryService
        -requestService: RequestService
        -allocationService: AllocationService
        -dispatchService: DispatchService
        -notificationReportService: NotificationReportService
    }
    ProtectedOperationGateway <|.. CoreOperationGateway
    ProtectedOperationGateway <|.. RoleAccessControlProxy
    RoleAccessControlProxy --> ProtectedOperationGateway : delegates
    ReliefCoordinatorFacade --> RoleAccessControlProxy : guards calls

    %% Member 2: Composite & Builder
    class InventoryComponent {
        <<interface>>
        +getId() String
        +getName() String
        +getAvailableQuantity() int
        +getEarliestExpirationDate() LocalDate
        +describe(int) String
    }
    class SupplyItem {
        -quantity: int
        -expirationDate: LocalDate
        +reserve(int)
        +release(int)
    }
    class AidKit {
        -components: Map~InventoryComponent, Integer~
        +addComponent(InventoryComponent, int)
        +getAvailableQuantity() int
    }
    class AidKitBuilder {
        <<interface>>
        +withName(String) AidKitBuilder
        +addComponent(InventoryComponent, int) AidKitBuilder
        +build() AidKit
    }
    class StandardAidKitBuilder
    class AidKitDirector {
        +buildFamilyFoodKit(AidKitBuilder) AidKit
        +buildEmergencyHygieneKit(AidKitBuilder) AidKit
        +buildWinterShelterKit(AidKitBuilder) AidKit
    }
    InventoryComponent <|.. SupplyItem
    InventoryComponent <|.. AidKit
    AidKit o--> InventoryComponent : contains leaves & nested kits
    AidKitBuilder <|.. StandardAidKitBuilder
    AidKitDirector --> AidKitBuilder : directs
    StandardAidKitBuilder ..> AidKit : creates

    %% Member 3: Factory Method & Adapter
    class AssistanceRequest {
        <<abstract>>
        +validateCategoryRules()*
    }
    class FoodAssistanceRequest
    class HygieneAssistanceRequest
    class ShelterAssistanceRequest
    class AssistanceRequestCreator {
        <<abstract>>
        #createRequest(String, RequestIntakeDTO)* AssistanceRequest
        +processIntake(String, RequestIntakeDTO) AssistanceRequest
    }
    class FoodRequestCreator
    class HygieneRequestCreator
    class ShelterRequestCreator
    AssistanceRequest <|-- FoodAssistanceRequest
    AssistanceRequest <|-- HygieneAssistanceRequest
    AssistanceRequest <|-- ShelterAssistanceRequest
    AssistanceRequestCreator <|-- FoodRequestCreator
    AssistanceRequestCreator <|-- HygieneRequestCreator
    AssistanceRequestCreator <|-- ShelterRequestCreator
    FoodRequestCreator ..> FoodAssistanceRequest : creates
    HygieneRequestCreator ..> HygieneAssistanceRequest : creates
    ShelterRequestCreator ..> ShelterAssistanceRequest : creates

    class PartnerRequestImporter {
        <<interface>>
        +getSupportedFormat() String
        +importRequests(String) List~RequestIntakeDTO~
    }
    class CsvPartnerAdapter
    class JsonPartnerAdapter
    class PipeFeedPartnerAdapter
    PartnerRequestImporter <|.. CsvPartnerAdapter
    PartnerRequestImporter <|.. JsonPartnerAdapter
    PartnerRequestImporter <|.. PipeFeedPartnerAdapter
```

---

## 3. Master UML Class Diagram — Behavioral Patterns (Members 4–6)

```mermaid
classDiagram
    %% Member 4: Strategy & Memento
    class AllocationStrategy {
        <<interface>>
        +getName() String
        +computePlan(List~RequestSummary~, Map~String,Integer~) AllocationPlan
    }
    class FifoAllocationStrategy
    class UrgencyFirstAllocationStrategy
    class FairShareAllocationStrategy
    class DefaultAllocationService {
        -strategies: Map~String, AllocationStrategy~
        +simulateAllocation(String, List, Map) AllocationPlan
        +compareAllStrategies(List, Map) List~AllocationPlan~
    }
    class ReservationLedgerOriginator {
        +saveCheckpoint(AllocationPlan, Map) ReservationMemento
        +restore(ReservationMemento) Map~String,Integer~
    }
    class ReservationMemento {
        -snapshotId: String
        -reservedByItem: Map~String,Integer~
    }
    class ReservationHistoryCaretaker {
        -history: Deque~ReservationMemento~
        +push(ReservationMemento)
        +pop() ReservationMemento
    }
    AllocationStrategy <|.. FifoAllocationStrategy
    AllocationStrategy <|.. UrgencyFirstAllocationStrategy
    AllocationStrategy <|.. FairShareAllocationStrategy
    DefaultAllocationService --> AllocationStrategy : selects at runtime
    ReservationLedgerOriginator ..> ReservationMemento : creates/restores
    ReservationHistoryCaretaker o--> ReservationMemento : stores

    %% Member 5: Command & State
    class DispatchCommand {
        <<interface>>
        +execute()
        +undo()
        +getAuditSummary() String
    }
    class AssignVolunteerCommand
    class SchedulePickupCommand
    class ConfirmHandoffCommand
    class CancelDispatchCommand
    class RetryDispatchCommand
    class DispatchCommandInvoker {
        -undoStack: Deque~DispatchCommand~
        -auditLog: List~String~
        +executeCommand(DispatchCommand)
        +undoLast() boolean
    }
    class DeliveryMission {
        -currentState: DeliveryState
        +setCurrentState(DeliveryState)
    }
    class DeliveryState {
        <<interface>>
        +assignVolunteer(DeliveryMission, String)
        +schedulePickup(DeliveryMission, LocalDateTime)
        +startTransit(DeliveryMission)
        +confirmHandoff(DeliveryMission, String)
        +failDelivery(DeliveryMission, String)
        +cancel(DeliveryMission, String)
        +retry(DeliveryMission, String)
    }
    class PendingAssignmentState
    class AssignedState
    class PickupScheduledState
    class InTransitState
    class DeliveredState
    class CancelledState
    class FailedDeliveryState
    DispatchCommand <|.. AssignVolunteerCommand
    DispatchCommand <|.. SchedulePickupCommand
    DispatchCommand <|.. ConfirmHandoffCommand
    DispatchCommand <|.. CancelDispatchCommand
    DispatchCommand <|.. RetryDispatchCommand
    DispatchCommandInvoker o--> DispatchCommand
    DeliveryMission --> DeliveryState : delegates transitions
    DeliveryState <|.. PendingAssignmentState
    DeliveryState <|.. AssignedState
    DeliveryState <|.. PickupScheduledState
    DeliveryState <|.. InTransitState
    DeliveryState <|.. DeliveredState
    DeliveryState <|.. CancelledState
    DeliveryState <|.. FailedDeliveryState

    %% Member 6: Observer & Chain of Responsibility
    class ReliefEventPublisher {
        <<interface>>
        +subscribe(ReliefEventObserver)
        +unsubscribe(ReliefEventObserver)
        +publish(ReliefEvent)
    }
    class ReliefEventBus
    class ReliefEventObserver {
        <<interface>>
        +onEvent(ReliefEvent)
    }
    class PartnerNotificationObserver
    class ShortageMonitorObserver
    class AuditTrailObserver
    ReliefEventPublisher <|.. ReliefEventBus
    ReliefEventBus o--> ReliefEventObserver : notifies
    ReliefEventObserver <|.. PartnerNotificationObserver
    ReliefEventObserver <|.. ShortageMonitorObserver
    ReliefEventObserver <|.. AuditTrailObserver

    class ShortageEscalationHandler {
        <<abstract>>
        -nextHandler: ShortageEscalationHandler
        +linkWith(ShortageEscalationHandler) ShortageEscalationHandler
        +handle(ShortageIncident)
        #canHandle(ShortageIncident)* boolean
        #process(ShortageIncident)*
    }
    class WarehouseSupervisorHandler
    class RegionalCoordinatorHandler
    class NetworkDirectorHandler
    ShortageEscalationHandler <|-- WarehouseSupervisorHandler
    ShortageEscalationHandler <|-- RegionalCoordinatorHandler
    ShortageEscalationHandler <|-- NetworkDirectorHandler
    ShortageEscalationHandler --> ShortageEscalationHandler : nextHandler
```

---

## 4. End-to-End Operational Data Flow

```mermaid
sequenceDiagram
    actor User as Coordinator (JavaFX GUI)
    participant Facade as ReliefCoordinatorFacade (Facade)
    participant Proxy as RoleAccessControlProxy (Proxy)
    participant Req as RequestService (Factory + Adapter)
    participant Alloc as AllocationService (Strategy + Memento)
    participant Inv as InventoryService (Composite + Builder)
    participant Disp as DispatchService (Command + State)
    participant Notif as NotificationReportService (Observer + Chain)

    User->>Facade: importPartnerBatch("CSV", csvPayload)
    Facade->>Proxy: executeAuthorized(INTAKE_REQUEST)
    Proxy->>Req: importPartnerBatch -> CsvPartnerAdapter -> FoodRequestCreator
    Req->>Notif: publish(REQUEST_SUBMITTED)

    User->>Facade: commitAllocation("URGENCY_FIRST")
    Facade->>Proxy: executeAuthorized(RUN_ALLOCATION)
    Proxy->>Alloc: commitAllocation()
    Alloc->>Inv: reserveStock() [recursively reserves Composite leaves]
    Alloc->>Alloc: save ReservationMemento
    Alloc->>Disp: createMissionFromAllocation()
    Alloc->>Notif: escalateShortage() [if shortfall > 0 -> Chain of Responsibility]
    Alloc->>Notif: publish(ALLOCATION_COMMITTED)

    User->>Facade: assignVolunteer / schedulePickup / confirmHandoff
    Facade->>Proxy: executeAuthorized(DISPATCH_VOLUNTEER)
    Proxy->>Disp: DispatchCommandInvoker.execute() -> DeliveryMission.State transitions
    Disp->>Notif: publish(DISPATCH_UPDATED)
```
