# AlmazCalc — Open-Source Scientific Calculator (Android)

[![Build](https://github.com/moalmaz11/AlmazCalc/actions/workflows/build-apk.yml/badge.svg)](https://github.com/moalmaz11/AlmazCalc/actions/workflows/build-apk.yml) [![Release](https://img.shields.io/github/v/release/moalmaz11/AlmazCalc)](https://github.com/moalmaz11/AlmazCalc/releases/latest) [![License: MIT](https://img.shields.io/badge/license-MIT-blue.svg)](LICENSE) ![Kotlin](https://img.shields.io/badge/Kotlin-2.0-7F52FF?logo=kotlin&logoColor=white) ![Min SDK](https://img.shields.io/badge/Android-API%2024%2B-3DDC84?logo=android&logoColor=white)

An advanced, 100% offline, privacy-first open-source scientific calculator for Android built with **Kotlin**, **Jetpack Compose**, and **Material 3**.

- **Package name:** `com.moalmaz.almazcalc`
- **Version:** set in [`version.properties`](version.properties) (the only place to change it). `versionCode` is computed from it as `MAJOR×1000000 + MINOR×1000 + PATCH` (MINOR and PATCH must stay below 1000), so it always grows with the version.
- **Android SDK:** `minSdk = 24`, `compileSdk = 36`, `targetSdk = 36` (full edge-to-edge)

## Features

- **Natural 2D math display and calculation tape**: stacked fractions, radical overbars, superscripts, lowered log bases, calculus blocks, multi-row history with per-row action menus, touch-to-place cursor, and expression details (exact fraction, scientific, engineering, DMS, prime factors, LaTeX).
- **Infinity (`∞`) and adaptive calculus**: `ALPHA + 8` inserts `∞`. Supports definite and improper integrals (`∫`, including infinite bounds), derivatives with singularity detection (`d/dx`), `Σ`, `Π`, and equation solving (`SOLVE`), with explicit divergence and convergence diagnostics.
- **16 built-in calculator skins**: AMOLED Pro, Pure AMOLED, Material You, Material Dark, Material Light, Slate, Modern, Solarized Dark, Solarized Light, Analog, Tavern, Turquoise White, Midnight Ocean, Emerald Forest, Cyber Neon, Nord Frost.
- **Calculation modes**: MATH, CMPLX, STAT/DISTR, BASE-N, TABLE, MATRIX, VECTOR, polynomial equations (degree 2–5), linear systems (2–4 unknowns), inequalities (degree 2–4), unit converter (12 categories), and 21 scientific constants.
- **Bilingual**: English and Arabic, with Arabic-Indic digits (`٠–٩`), Unicode mixed fractions (`2½`), thousands grouping (`1,000`), and decimal commas (`1,5`).
- **Modern and efficient**: R8 code and resource shrinking, adaptive and Material You monochrome launcher icons, predictive back support, and automated GitHub Actions tests and APK builds.
- **Privacy first**: 100% offline, no ads, no trackers, and only the vibration permission. See [PRIVACY_POLICY.md](PRIVACY_POLICY.md).

## Screenshots

<p align="center">
  <img src="docs/screenshots/light.jpg" width="200" alt="Light theme">
  <img src="docs/screenshots/dark.jpg" width="200" alt="Dark AMOLED theme">
  <img src="docs/screenshots/arabic-settings.jpg" width="200" alt="Arabic settings screen">
  <img src="docs/screenshots/matrix.jpg" width="200" alt="Matrix mode">
</p>

<p align="center">Light · Dark (AMOLED) · Arabic (RTL) · Matrix mode</p>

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
- **Expression nesting** is limited to 128 levels of nesting; deeper input reports `Expression Too Deep`.

## Download and install

Download the latest APK from the [Releases](../../releases) page and install it on your Android device (allow installing from your browser or file manager when prompted). Each release is built and signed by the repository's release workflow.

## Building

Requirements: JDK 17 and the Android SDK with platform 36. The project uses the included Gradle wrapper (`gradlew`), so you do not need to install Gradle.

Then:

```bash
./gradlew testDebugUnitTest      # unit tests
./gradlew assembleDebug          # installable debug APK
./gradlew assembleRelease        # release APK (signed if keystore.properties exists, otherwise unsigned)
```

## Release signing

Android only installs signed APKs, and an update installs over an existing app only when it is signed with the same key. Create one release keystore once, keep it private, and reuse it for every release:

```bash
keytool -genkeypair -v -keystore release.keystore -alias almazcalc \
        -keyalg RSA -keysize 2048 -validity 10000
```

Copy `keystore.properties.example` to `keystore.properties`, fill in the passwords, and place `release.keystore` in the project root. Both files are git-ignored. Losing the keystore means you can never publish an update under the same app identity, so back it up.

For CI, add these repository secrets instead of files:

| Secret | Value |
| --- | --- |
| `KEYSTORE_BASE64` | `base64 -w0 release.keystore` (the whole file, base64-encoded) |
| `STORE_PASSWORD` | the keystore (store) password |
| `KEY_ALIAS` | the key alias (for example `almazcalc`) |
| `KEY_PASSWORD` | the key password |

## Publishing a release

Once the secrets above are set, bump `versionName` in `version.properties`, commit it, and tag that same version (the tag must be `v` followed by the exact `versionName`):

```bash
git tag v1.0.6
git push origin v1.0.6
```

The `Release` workflow first checks that the tag matches `version.properties` and stops if it does not. It then runs the unit tests, builds a signed APK named after the tag (for example `AlmazCalc-v1.0.6.apk`), and publishes it to GitHub Releases with generated release notes. It also refuses to publish if any of the four signing secrets is missing, so every attached APK is installable.

The `Test & Build APK` workflow runs on pushes to `main` and on pull requests targeting `main`. Pushes to other branches do not run it, so open a pull request to get CI results. It produces downloadable build artifacts without publishing.

## Contributing

Bug reports, feature ideas, and pull requests are welcome. See [CONTRIBUTING.md](CONTRIBUTING.md).

## Project layout

- `app/src/main/java/com/moalmaz/almazcalc/engine/` — math engine: `MathEngine` (public API), `MathParser` (expression parser), `MathCalculus` (integrals, derivatives, sums, equations), `MathFormat` (display and LaTeX), `MathNumberTheory`, `ExpressionEditor`, `AdvancedModesEngine`, `NumberInputParser`
- `app/src/main/java/com/moalmaz/almazcalc/viewmodel/` — calculator state and evaluation, cursor and text editing (`CalculatorTextEditing`), display reformatting (`DisplayReformatter`)
- `app/src/main/java/com/moalmaz/almazcalc/data/` — settings and history storage (`CalculatorStorage`), localized strings (`AppStrings`), engine error translations (`EngineErrorText`), unit and constant data
- `app/src/main/java/com/moalmaz/almazcalc/ui/` — Compose screens, keypad, display, skins
- `app/src/test/java/com/moalmaz/almazcalc/` — unit tests for the engine, view model, display reformatting, storage and strings
- `app/src/test/java/com/moalmaz/almazcalc/ui/` — Compose UI tests (run with Robolectric in CI)
- `.github/workflows/build-apk.yml` — CI: tests, debug and release builds, artifacts
- `.github/workflows/release.yml` — tag-triggered signed release published to GitHub Releases

---
Made with love by Mostafa Almaz 🤍
