---
version: 1.2
name: LockItAll design system
description: A dark arcade-cabinet interface for a screen-time blocker. Warm ink surfaces, one signal amber, condensed scoreboard headings, monospace labels and numbers, hairline borders, and colour used only for meaning.
source: Structure follows VoltAgent/awesome-design-md (MIT). Tokens match app/src/main/java/com/lockitall/app/ui/Theme.kt and public/styles.css.

colors:
  ink: "#0E0F0B"
  panel: "#15160F"
  panel-raised: "#1D1E15"
  line: "#2B2D21"
  line-strong: "#3E4131"
  paper: "#F3EFE1"
  muted: "#A9A796"
  faint: "#83816F"
  amber: "#FFB31A"
  amber-hi: "#FFC554"
  on-amber: "#1B1200"
  win: "#8FE05A"
  danger: "#FF6A45"

typography:
  display-xl:
    fontFamily: Barlow Condensed, Arial Narrow, sans-serif
    fontSize: 4.9rem
    fontWeight: 700
    lineHeight: 0.94
    letterSpacing: 0.01em
    use: Home hero headline
  display-lg:
    fontFamily: Barlow Condensed, Arial Narrow, sans-serif
    fontSize: 3.1rem
    fontWeight: 700
    lineHeight: 0.94
    use: Section headings
  display-md:
    fontFamily: Barlow Condensed, Arial Narrow, sans-serif
    fontSize: 1.75rem
    fontWeight: 700
    lineHeight: 1
    use: Task and game titles
  body-lg:
    fontFamily: system-ui, -apple-system, Segoe UI, Roboto, sans-serif
    fontSize: 1.12rem
    fontWeight: 400
    lineHeight: 1.6
    use: Lead paragraphs
  body-md:
    fontFamily: system-ui, -apple-system, Segoe UI, Roboto, sans-serif
    fontSize: 1rem
    fontWeight: 400
    lineHeight: 1.6
    use: Default copy
  body-sm:
    fontFamily: system-ui, -apple-system, Segoe UI, Roboto, sans-serif
    fontSize: 0.95rem
    fontWeight: 400
    lineHeight: 1.5
    use: Supporting copy
  label-mono:
    fontFamily: ui-monospace, Cascadia Mono, SFMono-Regular, Consolas, monospace
    fontSize: 0.72rem
    fontWeight: 500
    letterSpacing: 0.12em
    use: Uppercase labels, counters, trust details, tags
  button:
    fontFamily: Barlow Condensed, Arial Narrow, sans-serif
    fontSize: 1.16rem
    fontWeight: 600
    letterSpacing: 0.06em
    use: Main actions

rounded:
  none: 0px
  xs: 4px
  sm: 6px
  md: 8px
  lg: 10px
  xl: 12px
  screen: 20px

spacing:
  xs: 4px
  sm: 8px
  md: 12px
  lg: 16px
  xl: 20px
  2xl: 24px
  3xl: 32px
  4xl: 40px
  5xl: 56px
  6xl: 64px
  7xl: 96px
---

# LockItAll Design System

## 1. Visual Theme & Atmosphere

LockItAll looks like a warm, dim arcade cabinet: near-black ink surfaces, one bright amber signal colour, condensed scoreboard headlines, and small monospace labels. It should feel focused and a little playful, never glossy or corporate.

The interface is built with flat panels, 1 px hairline borders, and generous spacing. There are no gradients, glass effects, glow shadows, stock photos, or decorative illustrations. Colour carries meaning:

- **Amber** = action, current selection, focus.
- **Win green** = success, earned points, straight body line.
- **Vermilion** = loss, risk, wrong form, destructive actions.

Both the Android app and the website use the same tokens. Keep them in sync.

> **Theme note (2026-12-29):** the tokens in this document still describe the website, which keeps the dark arcade look. The Android app in the uncommitted v1.8 work uses a light Duolingo-style theme instead (white surfaces, green #58CC02 buttons with a #58A700 lip, blue #1CB0F6 active tab, orange #FF9600 streak, 2 dp borders, 16 dp corners). See `app/src/main/java/com/lockitall/app/ui/Theme.kt` for the current app tokens. This document needs a refresh for the app section.

## 2. Color Palette & Roles

| Token | Hex | Role |
| --- | --- | --- |
| `ink` | `#0E0F0B` | Page and app background. |
| `panel` | `#15160F` | Cards, dialogs, input backgrounds. |
| `panel-raised` | `#1D1E15` | Selected tabs, secondary surfaces, status bar strips. |
| `line` | `#2B2D21` | Hairline dividers and card borders. |
| `line-strong` | `#3E4131` | Input borders and stronger separators. |
| `paper` | `#F3EFE1` | Primary text. |
| `muted` | `#A9A796` | Secondary text and helper copy. |
| `faint` | `#83816F` | Captions, footnotes, disabled hints. |
| `amber` | `#FFB31A` | Primary buttons, active state, focus rings, balance numbers. |
| `amber-hi` | `#FFC554` | Hover state for amber actions. |
| `on-amber` | `#1B1200` | Text on amber. |
| `win` | `#8FE05A` | Positive result and reward text. |
| `danger` | `#FF6A45` | Warnings, losses, errors, destructive actions. |

Do not use amber for large blocks of body text. Do not add a new accent colour.

## 3. Typography Rules

- **Barlow Condensed** is the display face. Use it for page titles, section titles, game names, number counters, buttons, and the brand wordmark. Use uppercase for headings and buttons.
- **System sans** is the body face. Use it for paragraphs, help text, legal copy, and form labels.
- **Monospace** is the label face. Use uppercase tracked text for eyebrow labels, tags, file hashes, sizes, dates, and API/install details.
- Keep body line length near 60 characters. Keep headings short and let them wrap naturally.
- Font files are self-hosted. Barlow Condensed is licensed under SIL OFL 1.1; keep `public/fonts/OFL.txt` with the site.

## 4. Component Stylings

### Buttons
- Primary: amber fill, dark text, 52 px minimum height, radius 8 px. One primary action per view.
- Ghost: transparent fill, paper text, 1 px `line-strong` border. Hover changes border and text to amber.
- Danger: vermilion fill, dark text, used only for destructive confirmation.
- All buttons show a clear focus ring (`2px solid amber`, offset 3 px). Disabled buttons keep a 0.5 opacity and do not move.

### Cards and panels
- Background `panel`, 1 px `line` border, radius 10–12 px.
- Use flat panels. No shadow. A highlighted/selected card uses an amber border or amber left rule.
- Trust details use the same panel, with monospace keys and values.

### Tags and status
- Small outlined rectangles, radius 4 px, monospace uppercase, 11 px.
- Use `win` for rewards and `danger` for risk. Never use pill shapes for tags.

### Inputs
- Background `ink`, 1 px `line-strong` border, radius 8 px, paper text.
- Focus uses an amber border and a soft amber outer ring.
- Error text uses `danger` and appears next to the field.

### Navigation
- Web header is sticky, ink background, 62 px minimum height, bottom hairline.
- Mobile menu toggle has a clear text label ("Menu") and `aria-expanded`.
- App bottom bar has four tabs: Block list, Habits, Arcade, Convert. The selected tab uses amber text, icon, and top indicator.
- Minimum touch target is 44 × 44 px on web and 48 dp in the app.

## 5. Layout Principles

- Base spacing unit is 4 px. Common steps: 8, 12, 16, 20, 24, 32, 40, 56, 64, 96 px.
- Web content container is 1120 px with 20 px side gutters.
- Section headings use a two-column split on desktop: small numbered kicker on the left, title and lead on the right. Collapse to one column below 960 px.
- The mobile download button is full width, at least 58 px tall.
- The website download page must show version, file name, size, release date, SHA-256, minimum Android version, and what changed.

## 6. Depth & Elevation

There is no drop shadow system. Depth comes from surface steps (`ink` → `panel` → `panel-raised`) and 1 px borders. Sticky elements may use one subtle shadow only when they overlap scrolling content (for example, the open mobile menu).

## 7. Do's and Don'ts

### Do
- Use amber for one primary action per screen.
- Show real numbers and states: "REPS 4 / 10", "BODY 174°", "SCREEN TIME 3 MIN".
- Tell the user why a permission is needed before asking for it.
- Show clear success and failure results, with a next action.
- Keep the same tokens on web and Android.

### Don't
- Don't add gradients, glow effects, glassmorphism, or stock photography.
- Don't use red for rewards or green for danger.
- Don't hide the download checksum, file size, or minimum OS.
- Don't show fake progress, fake reviews, or fake "live" counters.
- Don't add a tracker without updating the Privacy Policy first.

## 8. Responsive Behavior

| Breakpoint | Behavior |
| --- | --- |
| `< 720px` | One-column grids, full-width download button, stacked permission table, compact facts strip. |
| `< 880px` | Website nav collapses into the Menu button. |
| `< 960px` | Two-column sections collapse to one column; shield preview stops being sticky. |
| `>= 960px` | Full two-column hero, arcade, privacy, and FAQ grids. |

Respect `prefers-reduced-motion`: remove smooth scrolling and shorten all animations. The app should never rely on motion to explain a state.

## 9. Accessibility Rules

- Maintain at least 4.5:1 contrast for body text and 3:1 for large text.
- Every interactive control must be reachable by keyboard on web and have a visible focus ring.
- Use semantic HTML: one `h1` per page, `header`/`main`/`footer`, `nav` labels, `details/summary` for FAQ, table headers with `scope`.
- Give images and icons a decorative empty `alt`/`aria-hidden` when they do not carry meaning.
- Announce download state changes with `role="status"`.
- Never use colour alone to show state; add text or an icon.

## 10. Agent Prompt Guide

Use this prompt when generating a new screen:

> Build the LockItAll screen on the `ink` background. Use `panel` cards with 1 px `line` borders and 10–12 px radius. Use Barlow Condensed uppercase for headings and buttons, system sans for body, and tracked monospace for labels and numbers. Use amber only for the main action and active state, green for wins and rewards, vermilion for risk and errors. Keep touch targets at least 48 dp. Show a clear title, one sentence of explanation, the current state, and one main action. No gradients, shadows, photos, or extra accent colours.
