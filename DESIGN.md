---
name: Dekko
version: "alpha"
description: A warm, clear visual identity for an educational skin-image research prototype.
colors:
  background: "#FFF9F0"
  surface: "#FFFFFF"
  surface-soft: "#F1F0E9"
  border: "#E3E5DC"
  blue: "#28628F"
  blue-light: "#407DAB"
  blue-soft: "#DCECF2"
  blue-deep: "#174767"
  green: "#059669"
  green-soft: "#DCFCE7"
  green-dark: "#065F46"
  coral: "#E11D48"
  coral-soft: "#FFE4E6"
  coral-dark: "#9F1239"
  amber: "#D97706"
  amber-soft: "#FEF3C7"
  amber-dark: "#92400E"
  text-primary: "#0F172A"
  text-secondary: "#475569"
  text-muted: "#64748B"
typography:
  display-small: { fontFamily: sans-serif, fontSize: 34px, fontWeight: 700, lineHeight: 40px, letterSpacing: -0.5px }
  headline-medium: { fontFamily: sans-serif, fontSize: 26px, fontWeight: 700, lineHeight: 32px, letterSpacing: -0.3px }
  headline-small: { fontFamily: sans-serif, fontSize: 22px, fontWeight: 700, lineHeight: 28px }
  title-large: { fontFamily: sans-serif, fontSize: 19px, fontWeight: 700, lineHeight: 25px }
  title-medium: { fontFamily: sans-serif, fontSize: 16px, fontWeight: 600, lineHeight: 22px }
  title-small: { fontFamily: sans-serif, fontSize: 14px, fontWeight: 600, lineHeight: 20px }
  body-large: { fontFamily: sans-serif, fontSize: 16px, fontWeight: 400, lineHeight: 24px }
  body-medium: { fontFamily: sans-serif, fontSize: 14px, fontWeight: 400, lineHeight: 21px }
  body-small: { fontFamily: sans-serif, fontSize: 13px, fontWeight: 400, lineHeight: 18px }
  label-large: { fontFamily: sans-serif, fontSize: 14px, fontWeight: 600, lineHeight: 20px }
  label-medium: { fontFamily: sans-serif, fontSize: 12px, fontWeight: 600, lineHeight: 16px }
  label-small: { fontFamily: sans-serif, fontSize: 11px, fontWeight: 500, lineHeight: 15px }
rounded:
  small: 12px
  medium: 18px
  large: 24px
  extra-large: 28px
motion:
  tab-transition: { duration: 180ms }
  focus-map-transition: { duration: 220ms }
---

# Dekko design system

## Overview

Dekko is a private, on-device skin check prototype for exploring skin images with an offline model. Its identity is friendly and curious, with calm, direct treatment of results. Use the gecko and rounded forms to make exploration approachable; keep model output, limitations, and next steps clear and serious. Never imply that the app diagnoses cancer or replaces a clinician.

The Android implementation in [theme](android/app/src/main/java/com/farrelad/dekko/ui/theme/) and [components](android/app/src/main/java/com/farrelad/dekko/ui/components/) is the source of truth for what ships. This file describes the current light theme and guidance for future work. When changing design values or patterns, update this document and the corresponding Compose code together.

The specification uses `px` because its dimensions are CSS-style values. The numeric typography values represent Android **sp**, while rounded values represent **dp**; they are not physical pixels or automatic conversion instructions. Respect Android density and user font scaling. Android's `FontFamily.SansSerif` resolves to the device system sans-serif; no custom font is bundled.

## Colors and typography

Warm cream is the canvas, white is the main card surface, and dark navy carries primary text. Clinical blue anchors the brand, primary actions, selected navigation, and focus-map controls. Use the soft colors for supporting surfaces, with dark text that remains legible. Coral and green distinguish model classes, while labels and explanations carry meaning independently of color. Amber highlights research notices and unverified-model cautions. The actual semantic mappings live in `Theme.kt`.

Use the token names above for the Compose styles in `Type.kt`: display and headline for major hierarchy, titles for sections, body for explanations, and labels for controls. Prefer the existing styles over ad hoc sizes; ensure text can wrap and scale. Small labels are not a substitute for readable explanatory text.

## Brand and imagery

The [D mark](docs/branding/dermascan-mark.svg) uses cream and mint on blue and is mirrored by the Android launcher foreground and monochrome assets. The in-app wordmark combines that mark with “Dekko”. Preserve proportions and allow breathing room; do not crop the mark or place it on a low-contrast background. Check launcher masks and small sizes when changing the icon.

Use the [gecko](docs/branding/dermascan-gecko.png) and [pose guidance](docs/branding/mascot-poses/README.md) for introductions, learning, and empty states. Keep transparent backgrounds and proportions intact. Never use celebratory or reassuring expressions to suggest a medical assessment. Sample lesion images are research examples and should be labeled as such.

## Layout and components

The Compose shape scale is 12, 18, 24, and 28 dp. Common cards use a 24 dp radius, 18 dp internal padding, a subtle border and elevation. The home hero uses a 30 dp radius and 24 dp padding. Spacing varies by context rather than being a fully tokenized scale; 4, 8, 12, 16, 20, and 24 dp recur throughout.

Home prioritizes camera and gallery actions with a research notice and labeled example images. Its actions have a 52 dp minimum height. The bottom navigation bar uses a white `DermaSurface` container with a top border divider, navigation-bar insets, rounded Material icons, four tabs (Home, Learn, Models, Settings) at a 68 dp minimum height, and a center circular clinical-blue Camera action button; the active tab uses clinical blue with a 3.5 dp top indicator bar and a subtle vertical gradient wash. Selection must remain visible and exposed to accessibility services. Use Material interaction primitives with visible feedback and preserve predictable back behavior.

Analysis opens as a focused workspace without the bottom navigation; Back returns to Home, which offers the current session result when available. Onboarding presents short, revisitable steps with a skip option. Explain that ordinary photos may not suit a model trained on dermoscopic images before camera or gallery selection. Results show the analyzed crop, model output, limitations, and focus map; percentages are model scores, not personal risk estimates. A heatmap indicates areas influencing an output, not proof of a diagnosis. The research area groups model selection, dataset metrics, benchmarking and optional reporting; explain what data is shared and retain opt-in controls.

Provide understandable loading, empty and error feedback, and a way to retry. Analysis errors, permission denial, and benchmark copy confirmation use a dark navy branded snackbar; more persistent recovery guidance is a future improvement. Keep research notices and optional telemetry descriptions accurate to the actual behavior.

## Organizing Compose UI

Compose small, focused pieces into screen sections. Keep colors, type, and shapes in `ui/theme`; place shared elements in `ui/components` in files named for their purpose, such as cards, notices, guides, and comparison bars. Keep sections used by only one screen private and close to that screen. Extract a shared component when it has a real reuse case, consistent behavior, or a clear testing need; do not create folders solely to classify atoms, molecules, or organisms. Screen entry points receive state and callbacks, while the ViewModel continues to own analysis and navigation state. Update this guide when a shared pattern changes.

## Overlays and feedback

Image suitability uses a cream, rounded dialog with stacked primary and secondary actions; the research notice and ABCDE guide use rounded cream sheets over a navy scrim. Keep the dismissal and system Back behavior, allow long content to scroll, and preserve the research limitations. Use the branded dark snackbar for brief app-owned feedback. Research switches use soft green tracks and dark green thumbs; the heatmap slider uses blue with an accessible opacity label. Keep system-owned permission prompts, camera apps, and pickers unchanged.

## Adaptation, accessibility and motion

Current home content uses at least 20 dp side gutters; result and research screens use at least 18 dp and increase gutters for wide displays. Home examples switch to one column below 360 dp or at font scale 1.3 and above. Preserve safe drawing and system navigation insets and per-tab state. Validate new layouts on narrow and wide windows, landscape, and large font sizes; current adaptive behavior is not a complete tablet or foldable design.

Aim for at least 48 dp touch targets, readable contrast, descriptive labels, visible focus, and information that does not depend on color. These are requirements for new work, not a claim that every existing control has been audited. Test with screen readers and large text. Current tab and focus-map crossfades are 180 ms and 220 ms; other components have their own animations. Respect reduced-motion settings in new work; comprehensive reduced-motion handling remains to be verified. The shipped theme is light only; do not imply a dark theme is implemented.
