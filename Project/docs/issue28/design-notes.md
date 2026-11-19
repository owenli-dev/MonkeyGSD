# Issue 28 — local visual proposal

Status: implementation prepared for merge-request review. The two device sizes
still need team agreement; independent testing and review remain pending.

## Review and direction

The original task list uses similar emphasis for description, deadline, category,
and status, with a wallpaper-dependent default palette. This proposal gives students
an ordered notebook: one highlighted next action, followed by quiet task cards.
Apple's foundations are applied to Compose; Android controls and sentence case stay.
This is a design judgment grounded in the app's aim of reducing procrastination.

References read from the Apple Design skill:
- `layout.md > Visual hierarchy`: "Order content by relative importance."
- `typography.md > Conveying hierarchy`: size and weight express importance.
- `accessibility.md > Vision`: support enlarged text and sufficient contrast.
- `buttons.md > Style`: reserve prominent styling for the primary action.
- `search-fields.md > Best practices`: preserve immediate search and filtering.
- `dark-mode.md > Best practices`: follow the system appearance.

The signature is the “One thing at a time” Next up card. No decorative statistics,
custom gestures, glass effects, external font downloads, or new dependencies.
Native Material controls retain labels, press states, and touch targets.

## Tokens

| Role | Light | Dark |
|---|---|---|
| Background | #F4F6F2 | #141D18 |
| Card surface | #FCFDF9 | #1D2821 |
| Main text | #202B25 | #E1EAE2 |
| Secondary text | #526057 | #BBCBBF |
| Action | #215C46 | #A1D5B6 |
| Focus card | #DDEDE3 | #244D38 |

Computed WCAG contrast: main text/card 14.34:1 light, 12.39:1 dark;
secondary text/card 6.49:1 light, 9.01:1 dark; primary button labels
7.82:1 light and 7.87:1 dark. Completion retains written status and strikethrough;
delete retains its text label as well as destructive colour.

System sans-serif: heading 32/38sp bold; task title 18/24sp semibold;
deadline 16/24sp medium; metadata 14/20sp regular. Text respects system scale.
Spacing: 4/8/12/16/20/24dp; cards 16dp radius; focus card 20dp;
shared form fields 12dp radius and 12dp vertical gaps.

## Layout

Compact: brand/title → focus card → search/date filters → scrolling task list.
At enlarged text or short height, the header scrolls separately to keep all controls
reachable. Rows grow with text; a dedicated bottom Add action avoids covering row actions.
Regular: the same hierarchy uses a bounded 840dp reading column.

```text
compact                     regular
┌─────────────────────┐     ┌─────────────────────────────────┐
│ MonkeyGSD / All tasks│     │        bounded task column      │
│ Next up             │     │        Next up                  │
│ Search / day filters│     │        Search / day filters     │
│ Task / due / details│     │        Task / due / details      │
│ Task / due / details│     │        Bottom Add task action   │
└─────────────────────┘     └─────────────────────────────────┘
```

## Review evidence

Screenshots provide evidence for MR review: `before.png`, `after-light.png`,
`add-dialog.png`, `large-text.png`, `compact-large-text.png`, and
`dark-compact-large-text.png`, and `compact-add-dialog.png`. They use the existing sample task data.

Visual checks use the existing emulator at 1080×2400 and 945×1680 physical pixels,
including 150% font size. These are proposed device sizes, not team-approved ones.
The emulator's original resolution, font scale, and light appearance are restored.
TalkBack and physical-device testing remain for independent testing.

## AI use

Qixuan: Codex read issue 28 and the Apple Design skill/references, proposed the
visual direction, implemented Compose styling, measured colour contrast, captured
previews, and ran local verification. Team approval and independent testing are
not implied by these implementation checks.

## Final checks

No new JVM unit tests were added: this change styles Compose screens and introduces
no new business logic. Existing unit tests cover the unchanged core behavior;
Android regression tests and visual checks validate the affected interface.

Final branch verification: 62 JVM tests and 130 Android tests passed, with zero
failures, errors, or skips. Debug builds and Android lint passed. The unchanged
date-filter suite also passed after task metadata was compacted into a wrapping
line. All checks used a disposable test emulator; review-emulator tasks remain intact.
