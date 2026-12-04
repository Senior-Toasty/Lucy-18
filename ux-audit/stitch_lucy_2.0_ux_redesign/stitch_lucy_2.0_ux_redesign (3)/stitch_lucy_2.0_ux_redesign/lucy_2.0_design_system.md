---
name: "Lucy 2.0 — Playful Minimalism"
description: "A warm, cohesive personal finance and financial-literacy design system pairing deep forest teal and terracotta accents with clean editorial typography and generous breathing room."
---

## Overview

Lucy 2.0 embodies **Playful Minimalism**: a calm, welcoming financial companion built for everyday Android users who want clarity over their money without sterile banking jargon or childish gamification. Neutral warm alabaster surfaces dominate the canvas so financial numbers, spending trends, and Lucy's companion moments stand out with effortless hierarchy. Playfulness lives in purposeful micro-interactions, expressive mascot reactions, and tactile squircle cards—never in decorative clutter, excessive gradients, or glassmorphism.

## Colors

The palette anchors on a trustworthy **Deep Forest Teal** (`#0D5C63` / `#004349`) primary, balanced by a warm **Terracotta** (`#E07A5F` / `#9A442D`) secondary and a sunlit **Marigold** (`#F2CC8F`) tertiary accent for milestones, coins, and Lucy companion highlights. Warm alabaster (`#FAF9F6`) in light mode and deep charcoal-olive (`#121412`) in dark mode keep screens airy and legible.

- **Primary (Forest Teal):** Primary actions, active navigation, and core financial anchors.
- **Secondary (Terracotta):** Warm highlights, spending alerts, and companion callouts.
- **Tertiary (Marigold):** XP, coin rewards, streaks, and milestone celebrations.
- **Semantic Financial Status:** `success` for income and positive progress, `warning` for budget cautions, and `error` for deficits or destructive actions—always paired with icons or labels, never colour alone.

```yaml
colors:
  accent: "#E07A5F"
  marigold: "#F2CC8F"
  success: "#1B6B46"
  on-success: "#FFFFFF"
  success-container: "#D3F4E2"
  on-success-container: "#0B3B24"
  warning: "#8F5100"
  on-warning: "#FFFFFF"
  warning-container: "#FFECD1"
  on-warning-container: "#4A2800"
  light:
    primary: "#004349"
    on-primary: "#FFFFFF"
    primary-container: "#0D5C63"
    on-primary-container: "#90D2DA"
    secondary: "#9A442D"
    on-secondary: "#FFFFFF"
    secondary-container: "#FC9174"
    on-secondary-container: "#742814"
    tertiary: "#503808"
    on-tertiary: "#FFFFFF"
    tertiary-container: "#6A4F1E"
    on-tertiary-container: "#E7C286"
    error: "#BA1A1A"
    on-error: "#FFFFFF"
    error-container: "#FFDAD6"
    on-error-container: "#93000A"
    background: "#FAF9F6"
    on-background: "#1A1C1A"
    surface: "#FAF9F6"
    surface-dim: "#DBDAD7"
    surface-bright: "#FAF9F6"
    surface-container-lowest: "#FFFFFF"
    surface-container-low: "#F4F3F1"
    surface-container: "#EFEEEB"
    surface-container-high: "#E9E8E5"
    surface-container-highest: "#E3E2E0"
    on-surface: "#1A1C1A"
    surface-variant: "#DBE4E5"
    on-surface-variant: "#3F484A"
    outline: "#6F797A"
    outline-variant: "#BFC8C9"
    inverse-surface: "#2F312F"
    inverse-on-surface: "#F1F1EE"
    inverse-primary: "#8FD1D9"
  dark:
    primary: "#8FD1D9"
    on-primary: "#00363B"
    primary-container: "#0D5C63"
    on-primary-container: "#90D2DA"
    secondary: "#FFB4A1"
    on-secondary: "#5D1805"
    secondary-container: "#7F301B"
    on-secondary-container: "#FFA087"
    tertiary: "#E6C185"
    on-tertiary: "#422C00"
    tertiary-container: "#6A4F1E"
    on-tertiary-container: "#E7C286"
    error: "#FFB4AB"
    on-error: "#690005"
    error-container: "#93000A"
    on-error-container: "#FFDAD6"
    background: "#121412"
    on-background: "#E3E2E0"
    surface: "#121412"
    surface-dim: "#121412"
    surface-bright: "#383938"
    surface-container-lowest: "#0D0F0D"
    surface-container-low: "#1A1C1A"
    surface-container: "#1F201E"
    surface-container-high: "#292A29"
    surface-container-highest: "#343533"
    on-surface: "#E3E2E0"
    surface-variant: "#3F484A"
    on-surface-variant: "#BFC8C9"
    outline: "#899294"
    outline-variant: "#3F484A"
    inverse-surface: "#E3E2E0"
    inverse-on-surface: "#2F312F"
    inverse-primary: "#20686F"
```

## Typography

Lucy pairs **Plus Jakarta Sans** for friendly, geometric headlines with **Inter** for crisp, highly legible body copy and UI labels. All currency amounts, percentages, balances, and timestamps use **JetBrains Mono** with `tabular-nums` so numbers align cleanly across lists and comparisons.

```yaml
typography:
  display-lg:
    fontFamily: "Plus Jakarta Sans"
    fontSize: 40px
    fontWeight: 700
    lineHeight: 46px
    letterSpacing: -0.5px
  display-lg-mobile:
    fontFamily: "Plus Jakarta Sans"
    fontSize: 30px
    fontWeight: 700
    lineHeight: 36px
    letterSpacing: -0.4px
  headline-lg:
    fontFamily: "Plus Jakarta Sans"
    fontSize: 34px
    fontWeight: 700
    lineHeight: 40px
    letterSpacing: -0.3px
  headline-lg-mobile:
    fontFamily: "Plus Jakarta Sans"
    fontSize: 24px
    fontWeight: 700
    lineHeight: 30px
    letterSpacing: -0.25px
  headline-md:
    fontFamily: "Plus Jakarta Sans"
    fontSize: 20px
    fontWeight: 600
    lineHeight: 26px
    letterSpacing: -0.15px
  title-md:
    fontFamily: "Plus Jakarta Sans"
    fontSize: 17px
    fontWeight: 600
    lineHeight: 24px
    letterSpacing: 0px
  body-lg:
    fontFamily: "Inter"
    fontSize: 16px
    fontWeight: 400
    lineHeight: 24px
    letterSpacing: 0px
  body-md:
    fontFamily: "Inter"
    fontSize: 14px
    fontWeight: 400
    lineHeight: 21px
    letterSpacing: 0px
  label-lg:
    fontFamily: "Inter"
    fontSize: 15px
    fontWeight: 600
    lineHeight: 20px
    letterSpacing: 0.1px
  label-md:
    fontFamily: "Inter"
    fontSize: 13px
    fontWeight: 600
    lineHeight: 18px
    letterSpacing: 0.15px
  label-sm:
    fontFamily: "Inter"
    fontSize: 12px
    fontWeight: 600
    lineHeight: 16px
    letterSpacing: 0.2px
  mono-lg:
    fontFamily: "JetBrains Mono"
    fontSize: 28px
    fontWeight: 600
    lineHeight: 34px
    letterSpacing: -0.5px
  mono-md:
    fontFamily: "JetBrains Mono"
    fontSize: 15px
    fontWeight: 500
    lineHeight: 20px
    letterSpacing: 0px
  mono-sm:
    fontFamily: "JetBrains Mono"
    fontSize: 12px
    fontWeight: 500
    lineHeight: 16px
    letterSpacing: 0px
```

## Layout & Spacing

Designed mobile-first for Android (`390px` baseline) using a fluid single-column grid with `20px` horizontal page margins and an `8px` base rhythm (`4px` half-step for tight icon-label pairs). Screens breathe through generous vertical section gaps (`24px`–`32px`) and progressive disclosure—surfacing the primary action and key figure first while tucking secondary controls into expandable sheets or detail views. All interactive touch targets meet a minimum `48px` height.

```yaml
spacing:
  gutter-xs: 4px
  gutter-sm: 8px
  gutter-md: 16px
  gutter-lg: 24px
  gutter-xl: 32px
  section: 32px
  page-margin: 20px
```

## Elevation & Depth

Hierarchy is built primarily through **tonal surface layering** (`surface` → `surface-container-low` → `surface-container-lowest` for elevated cards) paired with **soft ambient tinted shadows** rather than heavy drop shadows or crisp borders. Primary cards sit on `surface-container-lowest` (`#FFFFFF` in light mode) with subtle warmth and zero borders; secondary groupings rest on `surface-container-low` (`#F4F3F1`). Glassmorphism and backdrop blurs are never used.

## Shapes

Lucy uses a **friendly squircle** shape language: `20px` (`lg`) corners on primary cards and sheets, `14px` (`md`) corners on buttons and inputs, `12px` (`DEFAULT`) on inner list rows and thumbnails, and `9999px` (`full`) on filter chips, status pills, and progress bars. Nested rounded containers always step their inner radius down so corners stay concentric.

```yaml
rounded:
  sm: 8px
  DEFAULT: 12px
  md: 14px
  lg: 20px
  xl: 28px
  full: 9999px
```

## Motion & Micro-interaction

Motion is responsive, organic, and purposeful. Button presses and chip selections respond within `120ms`; card entrances and carousel slides decelerate smoothly over `260ms`; exiting sheets accelerate cleanly over `160ms`. Nothing loops purely for decoration, and all animations honour `prefers-reduced-motion` and animate only `transform`, `opacity`, and color.

```yaml
motion:
  state-change:
    duration: 120ms
    delay: 0ms
    timingFunction: cubic-bezier(0.2, 0, 0, 1)
  surface-enter:
    duration: 260ms
    delay: 0ms
    timingFunction: cubic-bezier(0.05, 0.7, 0.1, 1)
  surface-exit:
    duration: 160ms
    delay: 0ms
    timingFunction: cubic-bezier(0.3, 0, 0.8, 0.15)
```

## Voice & Content Strategy

- **Tone:** Warm, encouraging, and plain-spoken—like a thoughtful friend who is great with spreadsheets. Never judgmental, manipulative, or overly corporate.
- **Capitalisation:** Sentence case across all headings, buttons, tabs, and labels.
- **Terminology:** Use consistent everyday terms (*Spend*, *Income*, *Goals*, *Insights*, *Lucy*, *Coins*, *XP*). Clearly label estimates and suggestions as *Estimated* or *Suggestion* to distinguish them from recorded facts.
- **Action Labels:** Use clear verb phrases naming the outcome (*Continue with Google*, *Explore as Guest*, *Add transaction*, *Save goal*) rather than generic *OK* or *Submit*.
- **States:** Empty states explain what will appear and offer one helpful next step; error states explain what happened in plain language and provide a retry or fallback action.
- **Numbers & Dates:** Format currency with explicit symbol and two decimals when fractional (`$1,240.50`), use `tabular-nums`, and write relative dates concisely (*Today*, *Yesterday*, *12 Nov*).

## Components

Component implementations live as individual HTML sticker sheet files in
`components/`. Each file contains the canonical, styled HTML components with
`<!-- COMPONENT: name -->` comment markers. Read each file before use.

- **Button** → `@components/button.html` — `button-primary`, `button-icon`, `button-with-icon`
- **Card** → `@components/card.html` — `card-elevated`, `card-action`, `card-interactive`, `card-interactive-2`
- **Chip** → `@components/chip.html` — `chip-action`, `chip-input`, `chip-with-icon`
- **Input Field** → `@components/input-field.html` — `input-field-text`, `input-field-icon`
- **Typography** → `@components/typography.html` — `typography-display`, `typography-body`, `typography-label`
