# Community Relief Inventory & Volunteer Coordination System

> **Simulated Prototype Notice:** This application uses **100% fictional data** for an academic Software Design Patterns course project (Project 5). It is **not** a live emergency-response service.

A Java 21 + JavaFX desktop application built strictly following *Design Patterns: Elements of Reusable Object-Oriented Software* (Gamma, Helm, Johnson, Vlissides — Gang of Four / GoF), featuring **12 distinct, genuinely integrated GoF design patterns** (7 required + 5 bonus) split cleanly across a **6-member team**.

---

## Quick Start (Zero-Error Setup)

### Prerequisites
- **Java 21 (JDK 21)** — verify with `java -version`
- **Apache Maven 3.9+** — verify with `mvn -version`
- **Git**

### Run Immediately
```bash
git clone https://github.com/abdelrahman-666/community-relief-system.git
cd community-relief-system

# 1. Compile and run all JUnit 5 tests
mvn test

# 2. Launch the JavaFX desktop application
mvn javafx:run
```
*(In IntelliJ IDEA / VS Code / Eclipse, you can also run `com.relief.Launcher` directly.)*

---

## 6-Member Team Split & 12 GoF Design Patterns

Every member owns **1 module**, **2 GoF patterns**, **1 isolated Java package**, **1 JavaFX tab**, and **dedicated unit/scenario tests** — eliminating merge conflicts!

| Member | Module & Tab | GoF Pattern #1 | GoF Pattern #2 | Owned Package & UI Tab | Personal Guide |
|---|---|---|---|---|---|
| **Member 1** *(Team Lead)* | Accounts, Partners, Roles & Shell | **Proxy** *(Structural, p. 207)* | **Facade** *(Structural, p. 185)* | `com.relief.auth`, `com.relief.facade`, `AccountsTabView` | [Member 1 Guide](docs/members/MEMBER_1_ACCOUNTS_AND_SHELL.md) |
| **Member 2** | Donations, Inventory & Aid Kits | **Composite** *(Structural, p. 163)* | **Builder** *(Creational, p. 97)* | `com.relief.inventory`, `InventoryTabView` | [Member 2 Guide](docs/members/MEMBER_2_INVENTORY_AND_KITS.md) |
| **Member 3** | Assistance Requests & Verification | **Factory Method** *(Creational, p. 107)* | **Adapter** *(Structural, p. 139)* | `com.relief.requests`, `RequestsTabView` | [Member 3 Guide](docs/members/MEMBER_3_REQUESTS_AND_IMPORT.md) |
| **Member 4** | Allocation & Reservation Policies | **Strategy** *(Behavioral, p. 315)* | **Memento** *(Behavioral, p. 283)* | `com.relief.allocation`, `AllocationTabView` | [Member 4 Guide](docs/members/MEMBER_4_ALLOCATION_AND_RESERVATIONS.md) |
| **Member 5** | Volunteer Dispatch & Delivery | **Command** *(Behavioral, p. 233)* | **State** *(Behavioral, p. 305)* | `com.relief.dispatch`, `DispatchTabView` | [Member 5 Guide](docs/members/MEMBER_5_DISPATCH_AND_DELIVERY.md) |
| **Member 6** | Notifications, Shortages & Reports | **Observer** *(Behavioral, p. 293)* | **Chain of Responsibility** *(Behavioral, p. 223)* | `com.relief.notifications`, `ReportsTabView` | [Member 6 Guide](docs/members/MEMBER_6_NOTIFICATIONS_AND_REPORTS.md) |

**GoF Category Coverage (12 Patterns Total):**
- **Creational (2):** Builder, Factory Method
- **Structural (4):** Proxy, Facade, Composite, Adapter
- **Behavioral (6):** Strategy, Memento, Command, State, Observer, Chain of Responsibility

---

## Key Project Documents

- **[PROJECT_PLAN.md](PROJECT_PLAN.md)** — Complete step-by-step execution roadmap, sprint schedule, Git workflow, and rubric checklist
- **[docs/ARCHITECTURE.md](docs/ARCHITECTURE.md)** — Package boundaries, dependency rules, and Mermaid UML Class Diagrams for all 12 patterns
- **[docs/PATTERN_MATRIX.md](docs/PATTERN_MATRIX.md)** — Course deliverable matrix (Pattern, Design Problem, Participants, Runnable Scenario, Benefit/Trade-off)
- **[docs/members/](docs/members/)** — Individual step-by-step blueprints for Members 1–6
