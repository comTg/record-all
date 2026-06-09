# Record All UI Design Spec

## 1. Goal

Define the visual direction, design tokens, component principles, and first-version screen prototypes for Record All.

The chosen direction is **Calm Precision**: simple, modern, clear, and quietly designed. The UI should feel like a personal life-recording tool that is pleasant to open every day, but still precise enough for timelines, calendars, reminders, and statistics.

## 2. Visual Direction

The app should avoid both heavy productivity-dashboard density and decorative journal styling. It should sit between them:

- records-first and fast to scan;
- enough whitespace to feel calm;
- restrained multi-color accents for item identity;
- crisp cards, clear numbers, light data visualization;
- minimal motion and no decorative backgrounds that compete with content.

## 3. Design System

Core colors:

- Canvas: `#F7F8F6`
- Surface: `#FFFFFF`
- Subtle surface: `#EEF3F0`
- Primary ink: `#20242A`
- Secondary ink: `#66707A`
- Subtle line: `#DDE4E0`
- Primary accent: `#2F6F5E`
- Blue accent: `#3E6FD8`
- Coral accent: `#D86F5B`
- Amber accent: `#C9912E`
- Violet accent: `#7B61C8`

Shape:

- Repeated information cards use 8dp radius.
- Small chips and heatmap cells use 4dp radius.
- Icon buttons and FABs use full radius.

Typography:

- Use Android system font.
- Use large numerals for days-since-last values.
- Keep letter spacing at zero.
- Avoid viewport-relative font sizing.

## 4. Main Screens

### Records Home

Purpose: answer “what did I last do, and how long ago?” immediately.

Primary elements:

- date and page title;
- search and overflow actions;
- monthly record count and attention count;
- item overview rows with name, last date, reminder info, and days-since-last;
- visible quick add action;
- bottom navigation.

### Item Detail

Purpose: show one item’s state, history, and lightweight stats.

Primary elements:

- item title;
- large days-since-last number;
- last occurrence text;
- “record once” primary action;
- reminder/edit secondary actions;
- metric summary;
- event timeline;
- linked notes entry point.

### Calendar

Purpose: provide a date-first view over the same event records.

Primary elements:

- month switcher;
- month grid;
- lightweight event dots;
- selected date event list;
- item filter later if needed.

### Stats

Purpose: reveal frequency, intervals, and trends without becoming a heavy analytics product.

Primary elements:

- global metrics;
- trend chart;
- heatmap;
- item ranking and recent status.

### Notes

Purpose: support short independent notes and contextual notes linked to items/events.

Primary elements:

- search;
- add action;
- note list;
- linked item/event tags;
- concise summaries.

## 5. Component Rules

- Feature modules should consume shared `core:ui` components.
- UI components should be stateless whenever practical.
- Screen composables render state; ViewModels own state transitions.
- Charts need textual summaries for accessibility.
- Color must not be the only status signal.
- Critical touch targets should be at least 48dp.

## 6. Prototype Artifact

The prototype is stored at:

```text
docs/prototypes/record-all-mobile-prototype.html
```

It shows:

- Records home.
- Item detail.
- Calendar.
- Stats.
- Notes.

The prototype is not implementation code. It is a visual reference for Compose screens and `core:ui` design tokens.

