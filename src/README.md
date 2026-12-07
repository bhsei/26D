# NewEra POS – code

Java 17, Javalin 6 (local web server), Maven, JUnit 5, SQLite and PostgreSQL through JDBC (AD-02, AD-03, AD-05).

## Setup (once)

1. Install a JDK 17 or newer (for example [Eclipse Temurin 17](https://adoptium.net/)) and check it: `java -version`.
2. Install [Maven](https://maven.apache.org/download.cgi) and check it: `mvn -version`. IntelliJ IDEA also has Maven built in: open the folder `26D` and it reads `pom.xml`.
3. In the folder `26D`, run the tests: `mvn test`. The first time Maven downloads the libraries.

## Run the POS

```
mvn compile exec:java
```

Then open http://localhost:7070 (screens) or http://localhost:7070/api/health (answers `OK`).

## Where things are

| Folder | Content |
| --- | --- |
| `src/main/java/com/newera/pos/ui/api` | Controllers: the system API (system_interfaces.md §3) |
| `src/main/java/com/newera/pos/application` | Handlers, `ManagerApproval`, `AccountingSender`, payment methods (AD-08) and the result classes of the handlers |
| `src/main/java/com/newera/pos/application/interfaces` | Interfaces of the external systems, devices and repositories, with their request and result classes (system_interfaces.md §4) |
| `src/main/java/com/newera/pos/domain/...` | Domain classes: `store`, `catalog`, `transactions`, `payments`, `shared` (`Money`) |
| `src/main/java/com/newera/pos/technical/...` | Adapters (`external`), device drivers (`devices`), SQLite and JDBC storage (`storage`), `EventLog` (`logging`) |
| `src/main/resources/public` | Screens (HTML, CSS, JavaScript) |
| `src/main/resources/db` | Database scripts (see its README) |
| `tests/java` | Unit tests, same packages as the code |
| `tests/resources` | Test data |

## How to work on your use case

- The classes and their methods were generated from the design class diagrams (`assets/design_classes_*.puml`). A method that is not written yet throws `UnsupportedOperationException("TODO: ...")`. Write the body following your design sequence diagrams.
- The value and result classes (for example `LineResult`, `PaymentResult`) are still empty: add the fields you need, as in system_interfaces.md.
- Keep the layers of AD-01: a controller only calls its handler, a handler calls the domain and the interfaces of `application.interfaces`, never a class of `technical`.
- Every class you write gets at least one unit test in `tests/java`. Use a simple fake of an interface instead of a database or an external system (DC-01).
- If the code needs a change of the design, open an Issue and tell the owner of the document.
