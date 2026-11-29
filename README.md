# Smart Electric Vehicle Charging Management System

Java console application that simulates EV charging stations: vehicle registration,
stations and ports, reservations, charging sessions, and two allocation strategies.
The design follows [docs/uml/class-diagram.puml](docs/uml/class-diagram.puml).

## Run

Compile, in PowerShell (Windows):

```powershell
javac -d out (Get-ChildItem -Recurse -Filter *.java src,test).FullName
```

Compile, in Git Bash / macOS / Linux:

```bash
javac -d out src/evcharging/*/*.java test/evcharging/*.java
```

Run (any terminal):

```bash
java -cp out evcharging.app.Main demo        # the 4 demo scenarios
java -cp out evcharging.app.Main             # interactive menu (sample data preloaded)
java -cp out evcharging.ChargingSystemTest   # 29 tests
```

NetBeans: **File > Open Project** and select the `Final Project` folder (it is a Maven project, see `pom.xml`).
- **Run Project (F6)** starts the interactive menu; type your input in the Output window.
- To run the demo, right-click the project > Properties > Run, and set Arguments to `demo`.
- To run the tests, open `Test Packages > evcharging > ChargingSystemTest.java` and press **Shift+F6** (Run File).

## Packages

| Package | Classes |
|---|---|
| `evcharging.model` | `Vehicle`, `ElectricVehicle`, `ChargingStation`, `ChargingPort`, `Reservation`, `ChargingSession`, enums `Priority`, `ReservationStatus`, `SessionStatus`, `PortStatus` |
| `evcharging.strategy` | `ChargingStrategy`, `FirstComeFirstServedStrategy`, `PriorityBasedStrategy` |
| `evcharging.service` | `ChargingManager` (allocation + simulation), `ChargingCalculator` (maths), `ReportGenerator` |
| `evcharging.exception` | `ChargingException` and 4 subclasses, `InputCancelledException` (menu "x" = cancel) |
| `evcharging.app` | `Main`, `ConsoleMenu`, `ScenarioRunner` |

## Demo scenarios (`ScenarioRunner`)

1. **Port contention**: 2 vehicles, 1 port. The second vehicle waits and gets the port the minute the first one finishes.
2. **Reservation cancellation**: cancel a waiting reservation, then a charging one (the port goes to the next vehicle), then the errors for cancelling twice and for an unknown id.
3. **Strategy comparison**: the same 4 requests under FCFS and Priority-Based, with the order of service and waiting times.
4. **Port failure and repair**: a port fails mid-session, the vehicle goes back to the queue keeping its place, and resumes the moment the port is repaired.

## Where each course concept is used

| Chapter | Concept | Where |
|---|---|---|
| 1 Intro OOP | classes, objects, packages, `main` | all packages, `Main` |
| 2 Encapsulation | private fields, getters/setters with validation | `ElectricVehicle.setCurrentChargeKwh`, `Vehicle.setModel` |
| | constructor overloading, `this(...)` | `ElectricVehicle` (2 constructors), `ChargingManager` |
| | `static` field / method | `Reservation.nextNumber` (id counter), `ChargingStrategy.fromName`, `ScenarioRunner` |
| | access modifiers: private, public, protected, default | `Vehicle` protected constructor; `ChargingPort` and `ChargingSession` package-private constructors (composition) |
| 3 Inheritance & polymorphism | `extends`, `super(...)`, overriding | `ElectricVehicle extends Vehicle`, `getDescription()` |
| | `Object` methods: `equals`, `hashCode`, `toString` | `Vehicle`, `Reservation`, `ChargingPort`, `ChargingSession` |
| | `instanceof`, casting | `Vehicle.equals` |
| | `final` class / method / constant | `ChargingCalculator`, `Vehicle.getVehicleId()`, `EFFICIENCY` |
| | runtime polymorphism | `strategy.selectNext(...)` in `ChargingManager.allocatePorts`, `ChargingStrategy[]` in scenario 3 |
| 4 Abstract & interfaces | abstract class + abstract method | `Vehicle.getDescription()` |
| | interface, default method, static method | `ChargingStrategy` (`describe()`, `fromName()`) |
| | `Comparable` / `compareTo` | `Reservation` (arrival order, used by both strategies) |
| 5 Java applications | `Scanner`, `if/else`, `switch`, loops, String methods | `ConsoleMenu`, `Reservation.getDetails()` |
| 6 Arrays & methods | 1D arrays, parallel arrays, 2D jagged array | `ScenarioRunner.runStrategyComparison`, `ReportGenerator.buildPortUtilizationTable` |
| | varargs, method overloading, `Math` | `ChargingStation.addPorts(double...)`, `createReservation` ×2, `ChargingCalculator` |
| | file output (`PrintWriter`, `throws FileNotFoundException`) | `ReportGenerator.saveReport` |
| 7 ArrayList | `ArrayList<T>`, for-each, `Iterator`, `contains` | `ChargingManager` (lists, `Iterator<ChargingPort>`), `ChargingStation` |
| 8 Exceptions | custom checked exceptions, `throws`, `throw` | `evcharging.exception`, `ChargingManager` |
| | try / multiple catch / finally | `Main`, `ConsoleMenu.run`, `ReportGenerator.saveReport`, scenario 2 |

## Adding a new allocation strategy

1. Create a class that implements `ChargingStrategy` (for example `LowestBatteryFirstStrategy`) and write `getName()` and `selectNext(...)`.
2. Optionally add its name to `ChargingStrategy.fromName(...)` so the menu can select it.
3. Pass it to `manager.setStrategy(...)`. No other class changes, because `ChargingManager` only knows the interface.
