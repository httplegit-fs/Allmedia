---
name: "BlackHole Media"
description: "Minimalist, dark-mode mobile media utility interface with warm amber accents and crisp geometric typography."
---

## Overview

BlackHole Media is a focused, minimalist dark-mode mobile utility designed around a single primary canvas and uncluttered navigation. The interface prioritizes calm visual hierarchy, generous negative space, and immediate legibility, pairing deep charcoal surfaces with a warm amber accent reserved exclusively for the active media destination.

## Colors

The palette pairs deep neutral charcoal surfaces (`#1A1A1A` fading to `#0E0E0E`) with crisp off-white typography and a signature warm amber accent (`#EFA950`) for the primary Videos action. Semantic light and dark roles support reusable components while keeping the primary screen in its signature dark mode.

```yaml
colors:
  accent: "#EFA950"
  canvas-top: "#1A1A1A"
  canvas-bottom: "#0E0E0E"
  on-canvas: "#E5E5E5"
  on-canvas-muted: "#A3A3A3"
  light:
    primary: "#865300"
    on-primary: "#FFFFFF"
    primary-container: "#EFA950"
    on-primary-container: "#673F00"
    secondary: "#765936"
    on-secondary: "#FFFFFF"
    surface: "#FFF8F4"
    surface-container-low: "#FEF1E7"
    surface-container: "#F9ECE1"
    on-surface: "#201B14"
    on-surface-variant: "#514537"
    outline: "#847465"
    outline-variant: "#D6C3B1"
    error: "#BA1A1A"
    on-error: "#FFFFFF"
  dark:
    primary: "#FFC98A"
    on-primary: "#472A00"
    primary-container: "#EFA950"
    on-primary-container: "#673F00"
    secondary: "#E7C095"
    on-secondary: "#432B0C"
    surface: "#141414"
    surface-container-low: "#1A1A1A"
    surface-container: "#222222"
    on-surface: "#EDE0D6"
    on-surface-variant: "#B8B8B8"
    outline: "#8C8C8C"
    outline-variant: "#3D3D3D"
    error: "#FFB4AB"
    on-error: "#690005"
```

## Typography

**Space Grotesk** handles display and geometric headings with wide tracking for brand titles, while **Geist** provides clean, legible neo-grotesque body and label text, paired with **Geist Mono** for technical metadata.

```yaml
typography:
  display-lg:
    fontFamily: "Space Grotesk"
    fontSize: 40px
    fontWeight: 400
    lineHeight: 48px
    letterSpacing: 1.5px
  display-lg-mobile:
    fontFamily: "Space Grotesk"
    fontSize: 28px
    fontWeight: 400
    lineHeight: 36px
    letterSpacing: 1px
  headline-lg:
    fontFamily: "Space Grotesk"
    fontSize: 32px
    fontWeight: 300
    lineHeight: 40px
    letterSpacing: 4px
  headline-md:
    fontFamily: "Space Grotesk"
    fontSize: 22px
    fontWeight: 300
    lineHeight: 28px
    letterSpacing: 6px
  title-lg:
    fontFamily: "Space Grotesk"
    fontSize: 20px
    fontWeight: 500
    lineHeight: 28px
    letterSpacing: 0.5px
  body-lg:
    fontFamily: "Geist"
    fontSize: 16px
    fontWeight: 400
    lineHeight: 24px
    letterSpacing: 0px
  body-md:
    fontFamily: "Geist"
    fontSize: 14px
    fontWeight: 400
    lineHeight: 20px
    letterSpacing: 0.1px
  label-lg:
    fontFamily: "Geist"
    fontSize: 14px
    fontWeight: 500
    lineHeight: 20px
    letterSpacing: 0.5px
  label-md:
    fontFamily: "Geist"
    fontSize: 12px
    fontWeight: 400
    lineHeight: 16px
    letterSpacing: 3px
  label-sm:
    fontFamily: "Geist Mono"
    fontSize: 11px
    fontWeight: 500
    lineHeight: 14px
    letterSpacing: 0.5px
```

## Layout & Spacing

A single-column mobile-first fluid layout with generous vertical breathing room and a strict 4px/8px spacing scale. Top utility actions sit in a clean 24px-padded header, the primary brand title and centerpiece occupy the vertical core, and the bottom navigation anchor rests cleanly above the safe area.

```yaml
spacing:
  gutter-xs: 4px
  gutter-sm: 8px
  gutter-md: 16px
  gutter-lg: 24px
  gutter-xl: 32px
  section: 48px
  page-margin: 24px
```

## Elevation & Depth

Flat tonal layering with subtle vertical background gradients and crisp 1.5px circular icon strokes. Depth is communicated through luminance contrast rather than drop shadows.

## Shapes

Circular icon buttons (`full`) and soft pill/rounded containers (`md` to `lg`) maintain a clean, geometric silhouette.

```yaml
rounded:
  sm: 4px
  DEFAULT: 8px
  md: 12px
  lg: 16px
  xl: 24px
  full: 9999px
```

## Motion & Micro-interaction

Interactive feedback is immediate and understated (`120ms ease-out` on press/hover opacity and scale), with no continuous decorative animations.

```yaml
motion:
  state-change:
    duration: 120ms
    delay: 0ms
    timingFunction: ease-out
  surface-enter:
    duration: 240ms
    delay: 0ms
    timingFunction: cubic-bezier(0.2, 0, 0, 1)
```

## Voice & Content Strategy

Concise, uppercase geometric labels for brand and navigation anchors (`BLACKHOLE`, `VIDEOS`), paired with clear, direct title-case branding (`ALL Media By Ayush`) at the centerpiece.

## Components

Component implementations live as individual HTML sticker sheet files in
`components/`. Each file contains the canonical, styled HTML components with
`<!-- COMPONENT: name -->` comment markers. Read each file before use.

- **Button** → `@components/button.html` — `button-primary`, `button-icon`, `button-with-icon`
- **Icon** → `@components/icon.html` — `icon-decorative`
- **Typography** → `@components/typography.html` — `typography-display`, `typography-body`, `typography-label`
