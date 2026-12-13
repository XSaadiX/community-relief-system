# Community Relief Inventory & Volunteer Coordination System

> **Simulated Prototype Notice:** This application uses **100% fictional data** for an academic Software Design Patterns course project (Project 5). It is **not** a live emergency-response service.

A Java 21 + JavaFX desktop application structured around *Design Patterns: Elements of Reusable Object-Oriented Software* (Gang of Four), split cleanly into 6 isolated modules.

## Quick Start

### Prerequisites
- **Java 21 (JDK 21)**
- **Apache Maven 3.9+**
- **Git**

### Build, Test & Run
```bash
git clone https://github.com/abdelrahman-666/community-relief-system.git
cd community-relief-system

# Compile and run all JUnit 5 tests
mvn test

# Launch the JavaFX desktop application
mvn javafx:run
```
*(You can also run `com.relief.Launcher` directly from IntelliJ IDEA, VS Code, or Eclipse.)*

## Module Layout
- `com.relief.shared` — Shared domain models, enums, exceptions, and service contracts
- `com.relief.auth` & `com.relief.facade` — Accounts, partners, volunteer roles, Protection Proxy & Facade
- `com.relief.inventory` — Donations, inventory, and aid kits (Composite & Builder)
- `com.relief.requests` — Assistance requests and multi-format partner import (Factory Method & Adapter)
- `com.relief.allocation` — Allocation policies and reservations (Strategy & Memento)
- `com.relief.dispatch` — Volunteer dispatch and delivery lifecycle (Command & State)
- `com.relief.notifications` — Event notifications, shortage escalation, and reporting (Observer & Chain of Responsibility)
- `com.relief.ui.tabs` — 6 isolated JavaFX tab views

## Documentation
- [docs/UML_CLASS_DIAGRAMS.md](docs/UML_CLASS_DIAGRAMS.md) — Module architecture, UML class diagrams for all 12 GoF patterns, and role permission matrix
- [docs/DESIGN_PATTERNS_DOC.md](docs/DESIGN_PATTERNS_DOC.md) — GoF design patterns matrix, runnable scenarios, and trade-offs
