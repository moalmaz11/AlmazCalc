# Contributing to AlmazCalc

Thanks for helping improve AlmazCalc. The project is MIT-licensed and open to contributions of all sizes.

## Getting set up

1. Install JDK 17, the Android SDK (platform 36), and Gradle 8.11.1.
2. Create the Gradle wrapper once (the repository does not commit it yet): `gradle wrapper --gradle-version 8.11.1`.
3. Run the checks:

   ```bash
   ./gradlew testDebugUnitTest
   ./gradlew assembleDebug
   ```

## Making a change

- Keep the math engine (`app/src/main/java/almazcalc/moalmaz/com/engine/`) deterministic and free of Android dependencies, so it stays unit-testable.
- Add or update a unit test in `app/src/test/java/almazcalc/moalmaz/com/` for every behavior change, especially numerical ones. Include the exact expected value and a tolerance.
- Run the full test suite before opening a pull request. CI runs it on every push and pull request.
- Keep user-visible strings in `AppStrings.kt` in both English and Arabic.

## Reporting bugs

Open an issue with the expression you entered, the mode and angle unit, what you expected, and what the calculator showed. A minimal failing expression is the most useful report for math bugs.

## Security and privacy

AlmazCalc has no network access and collects no data. Please do not add analytics, network calls, or new permissions without discussing it in an issue first.
