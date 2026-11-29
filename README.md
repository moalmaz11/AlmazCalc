# AlmazCalc v1.0 — Open-Source Scientific Calculator (Android)

An advanced, 100% offline, privacy-first open-source scientific calculator for Android built with **Kotlin**, **Jetpack Compose**, and **Material 3**.

- **Package name:** `AlmazCalc.moalmaz.com`
- **Version:** `1.0` (`versionName`). `versionCode` comes from the `VERSION_CODE` environment variable (CI sets it to the run number) and defaults to `1` for local builds.
- **Android SDK:** `minSdk = 24`, `compileSdk = 36`, `targetSdk = 36` (full edge-to-edge)

## Features

- **Natural 2D math display and calculation tape**: stacked fractions, radical overbars, superscripts, lowered log bases, calculus blocks, multi-row history with per-row action menus, touch-to-place cursor, and expression details (exact fraction, scientific, engineering, DMS, prime factors, LaTeX).
- **Infinity (`∞`) and adaptive calculus**: `ALPHA + 8` inserts `∞`. Supports definite and improper integrals (`∫`, including infinite bounds), derivatives with singularity detection (`d/dx`), `Σ`, `Π`, and equation solving (`SOLVE`), with explicit divergence and convergence diagnostics.
- **16 built-in calculator skins**: AMOLED Pro, Pure AMOLED, Material You, Material Dark, Material Light, Slate, Modern, Solarized Dark, Solarized Light, Analog, Tavern, Turquoise White, Midnight Ocean, Emerald Forest, Cyber Neon, Nord Frost.
- **Calculation modes**: MATH, CMPLX, STAT/DISTR, BASE-N, TABLE, MATRIX, VECTOR, polynomial equations (degree 2–5), linear systems (2–4 unknowns), inequalities (degree 2–4), unit converter (12 categories), and 21 scientific constants.
- **Bilingual**: English and Arabic, with Arabic-Indic digits (`٠–٩`), Unicode mixed fractions (`2½`), thousands grouping (`1,000`), and decimal commas (`1,5`).
- **Modern and efficient**: R8 code and resource shrinking, adaptive and Material You monochrome launcher icons, predictive back support, and automated GitHub Actions tests and APK builds.
- **Privacy first**: 100% offline, no ads, no trackers, and only the vibration permission. See [PRIVACY_POLICY.md](PRIVACY_POLICY.md).

## Known limits (verified)

The calculator is accurate to about 14 significant digits in the cases below. Where the math cannot be resolved in double precision, it reports an error instead of a number that only looks exact.

- **Power-law endpoint singularities** (for example `∫x^(−α)`):
  - At the lower bound `0`, exponents up to `α = 0.95` are exact to about `1e-11`. Steeper exponents report `Did Not Converge`.
  - At an upper bound or any nonzero bound, exponents up to about `0.5` are accurate to about `1e-7`. Steeper exponents report `Did Not Converge`. The limit comes from double precision: `1−x` cannot be represented below about `1e-14`.
- **Singularities strictly inside the interval** (for example `∫|x−0.3|^(−0.5)`) are not supported. They report `Did Not Converge` or `Divergent / ∞`, even when the integral converges.
- **Conditionally convergent improper integrals** (for example `∫₀^∞ sin(x)/x`) report `Did Not Converge`.
- **Slow tail decay** (for example `∫₁^∞ x^(−1.5)`) is accurate to about `1e-8`.
- **Discontinuities** (jumps) are integrated to about `1e-7`.
- **Memory letters** `A–F`, `X`, `Y`, `M` that have not been stored evaluate to `0`, as on most scientific calculators.
- **Expression nesting** is limited to 63 levels of parentheses; deeper input reports `Expression Too Deep`.

## Building

Requirements: JDK 17, the Android SDK with platform 36, and Gradle 8.11.1.

The repository does not include the Gradle wrapper (`gradlew`). Create it once with:

```bash
gradle wrapper --gradle-version 8.11.1
```

Then:

```bash
./gradlew testDebugUnitTest      # unit tests
./gradlew assembleDebug          # installable debug APK
./gradlew assembleRelease        # release APK (signed if keystore.properties exists, otherwise unsigned)
```

## Release signing

Google Play and most devices only accept signed release builds, so create your own upload keystore once and keep it private:

```bash
keytool -genkeypair -v -keystore release.keystore -alias almazcalc \
        -keyalg RSA -keysize 2048 -validity 10000
```

Copy `keystore.properties.example` to `keystore.properties`, fill in the passwords, and place `release.keystore` in the project root. Both files are git-ignored. Losing the keystore means you can never publish an update under the same app identity, so back it up.

For CI, add these repository secrets instead of files:

| Secret | Value |
| --- | --- |
| `KEYSTORE_BASE64` | `base64 -w0 release.keystore` (the whole file, base64-encoded) |
| `KEYSTORE_PASSWORD` | the store password |
| `KEY_ALIAS` | the key alias (for example `almazcalc`) |
| `KEY_PASSWORD` | the key password |

When `KEYSTORE_BASE64` is set, the workflow restores the keystore and produces a signed release APK. Each CI run uses its run number as the `versionCode`, so every upload is unique.

## Project layout

- `app/src/main/java/almazcalc/moalmaz/com/engine/` — math engine (`MathEngine`, `AdvancedModesEngine`, `NumberInputParser`)
- `app/src/main/java/almazcalc/moalmaz/com/viewmodel/` — calculator state and evaluation
- `app/src/main/java/almazcalc/moalmaz/com/ui/` — Compose screens, keypad, display, skins
- `app/src/test/java/almazcalc/moalmaz/com/` — engine unit tests
- `.github/workflows/build-apk.yml` — CI: tests, debug and release builds, artifacts

---
Made with love by Mostafa Almaz 🤍
