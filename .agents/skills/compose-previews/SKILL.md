---
name: compose-previews
description: >
  Where Compose previews live in Messages Minus and the rules PreviewCoverageTest
  and PreviewPlacementTest enforce. Read before adding or renaming a visual
  composable.
---

# Compose previews

- Previews live in `app/src/debug/java/com/redpantyhose/messages_minus/ui/previews/`, never next to the code: `ui-tooling-preview` is an `implementation` dependency, so a preview in `src/main` compiles into the release APK. `PreviewPlacementTest` holds that line.
- `PreviewCoverageTest` fails when a visual composable in `src/main` has no preview that **calls** it. An unused import or a name in a comment is not a preview: write a real one.
- Composables that draw nothing of their own (providers, effects, `remember…` helpers) go into the test's `notVisual` list; route screens that need a ViewModel go into its exempt list.
- Use `@PreviewLightDark`, not a hand-made light/dark provider, and leave `MessagesTheme` on `mode = "system"` (the `Stage { }` helper does this).
- A ViewModel-taking screen can't be previewed: split it into a stateful wrapper and a stateless composable with plain parameters, and preview the stateless one. Never a fake ViewModel.
- To preview a `private` composable, widen it to `internal` (same Gradle module).
- Demo data comes from `SampleData.kt` (`.agents/skills/privacy`).
