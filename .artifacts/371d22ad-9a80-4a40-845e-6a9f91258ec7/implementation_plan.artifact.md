# UI/UX Refactoring & Design System Alignment Plan

This plan outlines the comprehensive UI/UX overhaul to align the application with the **Botanical Jade & Golden Honey** design system, eliminate inappropriate red container backgrounds (`ProteinBgColor` misuse), enforce single-line text consistency, and modernize selection chips (removing check icons and redundant visual noise).

## User Review Required

> [!IMPORTANT]
> **Semantic Color Correction:** We will systematically replace inappropriate uses of `ProteinBgColor` (red/pink tint) across non-protein UI elements with clean theme-aligned tokens (`PrimarySoft`, `surfaceVariant`, `surface`, or `Primary` with proper contrast). True protein-related components (like protein macro indicators) will retain their correct protein identity (`ProteinColor`).

> [!WARNING]
> **Dark Mode Contrast:** Special care will be taken during color token replacement to ensure all text elements maintain optimal contrast ratios in both Light and Dark modes.

## Open Questions

- None. The design direction (Botanical Jade `#16A34A` and Golden Honey `#F59E0B`, clean modern selection states without check icons, single-line text consistency) is fully aligned with user requirements.

## Proposed Changes

### Theme & Design Tokens

#### [MODIFY] [Color.kt](file:///C:/Users/bahau/AndroidStudioProjects/Calories/composeApp/src/commonMain/kotlin/com/nafis/calories/ui/theme/Color.kt)
- Review and document semantic usage of macro colors vs neutral surface variants.

---

### Profile & Target Screens

#### [MODIFY] [ProfileScreen.kt](file:///C:/Users/bahau/AndroidStudioProjects/Calories/composeApp/src/commonMain/kotlin/com/nafis/calories/ui/profile/ProfileScreen.kt)
- Replace `ProteinBgColor` on the "Ubah Profiling" action button surface with `MaterialTheme.colorScheme.primaryContainer` or `surfaceVariant`.
- Ensure single-line text formatting (`maxLines = 1`, `TextOverflow.Ellipsis`) for all profile labels.

#### [MODIFY] [TargetScreen.kt](file:///C:/Users/bahau/AndroidStudioProjects/Calories/composeApp/src/commonMain/kotlin/com/nafis/calories/ui/profile/TargetScreen.kt)
- Replace `ProteinBgColor` on action surfaces with theme-compliant colors.
- Enforce clean typography layout.

---

### Scan & Result Screens

#### [MODIFY] [ResultScreen.kt](file:///C:/Users/bahau/AndroidStudioProjects/Calories/composeApp/src/commonMain/kotlin/com/nafis/calories/ui/scan/ResultScreen.kt)
- Modernize `PortionChip`: Remove any check icons, replace `ProteinBgColor` selection tint with clean `PrimarySoft` (light) / primary container (dark) with `Primary` border and text.
- Enforce `maxLines = 1` on portion chips to prevent 2-line wrapping.

#### [MODIFY] [CorrectionScreen.kt](file:///C:/Users/bahau/AndroidStudioProjects/Calories/composeApp/src/commonMain/kotlin/com/nafis/calories/ui/scan/CorrectionScreen.kt)
- Clean up incorrect `ProteinBgColor` / `DangerBgColor` usages on non-error item cards.
- Modernize item selection states.

#### [MODIFY] [HomeScreen.kt](file:///C:/Users/bahau/AndroidStudioProjects/Calories/composeApp/src/commonMain/kotlin/com/nafis/calories/ui/scan/HomeScreen.kt)
- Replace misplaced `ProteinBgColor` banner/card containers with theme-consistent surface colors (`surfaceVariant` or `primaryContainer`).
- Fix text wrapping on home summary items.

---

### Onboarding & History Screens

#### [MODIFY] [OnboardingScreen.kt](file:///C:/Users/bahau/AndroidStudioProjects/Calories/composeApp/src/commonMain/kotlin/com/nafis/calories/ui/onboarding/OnboardingScreen.kt)
- Replace hardcoded `ProteinBgColor` and `DangerBgColor` on selection options with clean Botanical Jade selected states (`PrimarySoft` / `Primary` border).
- Remove check/tick icons from selection options, relying purely on clean background/border/text state changes.

#### [MODIFY] [HistoryScreen.kt](file:///C:/Users/bahau/AndroidStudioProjects/Calories/composeApp/src/commonMain/kotlin/com/nafis/calories/ui/history/HistoryScreen.kt)
- Remove misplaced `ProteinBgColor` references.

---

## Verification Plan

### Automated Tests
- Run Gradle build to verify compilation across multiplatform targets:
  ```bash
  ./gradlew composeApp:compileKotlinCommon
  ```

### Manual Verification
- Deploy app to emulator/device using `deploy` or Gradle.
- Inspect `ProfileScreen`, `TargetScreen`, `ResultScreen`, `CorrectionScreen`, `HomeScreen`, and `OnboardingScreen` via UI inspection / screenshots to verify:
  1. No unintended red/pink background containers remain on non-protein elements.
  2. All chip and button texts remain strictly on 1 line.
  3. Selection states use clean Botanical Jade color transitions without check icons.
