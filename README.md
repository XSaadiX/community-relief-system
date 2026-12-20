<img src="docs/brand/logo.png" width="72" alt="ReliefHub logo">

# ReliefHub — community aid coordination

A desktop app for a community relief warehouse. It follows aid from the moment a donation arrives to the moment a family signs for it: stock and aid kits, partner requests, fair distribution when there isn't enough, volunteer deliveries, and live alerts.

Built with **Java 21 + JavaFX**, and designed around the classic **Gang of Four design patterns** (12 of them, each one visible in the app).

> Demo data only. Every organisation, person and item in the app is fictional — this is not a live emergency service.

![Dashboard](docs/screenshots/01-dashboard.png)

---

## What it does

| Step | Screen | What you can do |
| :--- | :--- | :--- |
| 1 | **Stock & kits** | Record donations, see what's running low or expiring, pack ready-made aid kits or design your own (a kit can even contain other kits). |
| 2 | **Requests** | Partner organisations ask for help by form, or by sending their own file format (spreadsheet, JSON or an older text format). Each request is approved, or rejected with a reason. |
| 3 | **Distribution** | When stock is short, compare three ways of sharing it — *first come, first served*, *most urgent first* and *fair share for all* — before confirming. Any confirmed plan can be undone. |
| 4 | **Deliveries** | Assign a volunteer, book the pickup, start the trip and confirm the handoff. A step-by-step tracker shows where each delivery is, and every step can be undone. |
| 5 | **Activity & alerts** | A live feed of everything that happens, automatic low-stock alerts, updates sent to partners, shortage escalation up the chain of command, and reports to copy into an email. |
| — | **People & partners** | Team accounts and what each role may do, partner organisations, volunteers, and a live permission check with its access log. |

Switch user from the bottom of the menu (coordinator, warehouse staff, donor, volunteer) to see the app limit what each role can do.

## Screens

| | |
| :---: | :---: |
| ![Distribution](docs/screenshots/02-distribution.png) **Distribution** — compare three fair ways to share scarce stock | ![Stock & kits](docs/screenshots/03-inventory.png) **Stock & kits** — donations, expiry and aid kits |
| ![Requests](docs/screenshots/04-requests.png) **Requests** — review queue with filters | ![Deliveries](docs/screenshots/05-deliveries.png) **Deliveries** — progress tracker and next step |
| ![Activity](docs/screenshots/06-activity.png) **Activity & alerts** — live feed, alerts and escalation | ![People](docs/screenshots/07-people.png) **People & partners** — roles and a live permission check |

## Run it

You need **Java 21** and **Maven 3.9+**.

```bash
git clone https://github.com/XSaadiX/community-relief-system.git
cd community-relief-system

mvn javafx:run   # start the app
mvn test         # run the 57 JUnit 5 tests
```

Or just double-click **`run.cmd`** on Windows (or run `./run.sh` on macOS/Linux). It checks that Java 21 and Maven are installed, tells you how to get them if not, and starts the app.

You can also run `com.relief.Launcher` from IntelliJ IDEA, VS Code or Eclipse.

## Under the hood: the design patterns

Each pattern solves a real problem in the app. Here is where you can see it working:

| Pattern | Where you see it in the app | What it solves |
| :--- | :--- | :--- |
| **Composite** | *Stock & kits* → "What's inside each kit" | Items and kits (even kits inside kits) are treated the same way, so "how many can we pack?" and "when does it expire?" work at any level. |
| **Builder** | *Stock & kits* → ready-made kits and "Design your own kit" | Kits are put together step by step and checked once at the end (contents, expiry, shelf life) before they exist. |
| **Factory Method** | *Requests* → New request | Food, hygiene and shelter requests each get their own rules while sharing one intake flow. |
| **Adapter** | *Requests* → Import from a partner | Three partner file formats are translated into one common request format. |
| **Strategy** | *Distribution* → the three options | The sharing rule can be swapped at runtime and compared side by side. |
| **Memento** | *Distribution* → Restore points / Undo | Each confirmed plan saves a snapshot, so stock and requests can be put back exactly. |
| **Command** | *Deliveries* → every step, the log and "Undo last step" | Each delivery action is an object that can be logged and undone. |
| **State** | *Deliveries* → progress tracker | A delivery only offers the steps that are legal for where it is now. |
| **Observer** | *Activity & alerts*, the dashboard and the menu badge | Screens, partner updates and alerts react to events without the sender knowing who listens. |
| **Chain of Responsibility** | *Activity & alerts* → Escalate a shortage | A shortage is passed up from warehouse supervisor to regional coordinator to network director until someone can handle it. |
| **Proxy** | *People & partners* → Permission check | Every protected action is checked against the user's role and logged. |
| **Facade** | Every screen | All screens talk to one coordinator class instead of six subsystems. |

More detail: [design patterns matrix](docs/DESIGN_PATTERNS_DOC.md) and [UML class diagrams](docs/UML_CLASS_DIAGRAMS.md). Those documents still use the original tab numbers: 1 = People & partners, 2 = Stock & kits, 3 = Requests, 4 = Distribution, 5 = Deliveries, 6 = Activity & alerts.

## Project layout

```
com.relief.shared          shared models, enums, exceptions and service contracts
com.relief.auth / facade   accounts, roles, permission proxy and the facade
com.relief.inventory       donations, stock and aid kits
com.relief.requests        requests and partner file import
com.relief.allocation      distribution options and restore points
com.relief.dispatch        delivery steps and lifecycle
com.relief.notifications   events, alerts, escalation and reports
com.relief.ui              app shell (menu + pages)
com.relief.ui.kit          shared UI pieces: cards, pills, icons, toasts
com.relief.ui.tabs         one class per screen
```

## Credits

Originally built as a six-person team project for a software design patterns course; the interface was later redesigned for this version.
Font: [Inter](https://github.com/rsms/inter) (SIL Open Font License). Icons: Material Icons (Apache License 2.0).
