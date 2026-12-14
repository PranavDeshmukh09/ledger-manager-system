# Agent Code of Conduct, Anti-Slop Writing & UI/UX Rules
*Adapted from Wikipedia:Signs of AI writing (WP:AISIGNS), Wikipedia:AI agents and the bot policy, and modern product design standards.*

## 1. Anti-Slop Writing & Documentation Rules (WP:AISIGNS)
Every README, docstring, commit message, technical doc, and UI copy must sound like concise, factual engineering prose—never LLM filler.

- **Ban Inflated Significance & Participial Tails:** Do not attach trailing `-ing` clauses that editorialize why a plain fact matters (e.g., *"highlighting its pivotal role,"* *"underscoring the importance,"* *"showcasing seamless integration"*). State the concrete mechanism or metric instead.
- **Ban AI Buzzword Clusters:** Never use *delve, tapestry, intricate, testament, pivotal, vibrant, cutting-edge, robust, seamless, leverage (as filler),* or *landscape (figurative)*. Use plain verbs and nouns (*inspect, complex, built, uses, system*).
- **Use Plain Copulas:** Write **is**, **are**, or **has** instead of inflated substitutes like *"serves as,"* *"stands as,"* *"boasts,"* or *"features."*
- **Cut Negative Parallelisms & Formulaic Triplets:** Avoid rhetorical crutches like *"It's not just X—it's Y"* or padded three-item adjective lists (*"fast, scalable, and resilient"*). State only verifiable properties.
- **Eliminate Vague Attributions:** Never write *"industry experts note,"* *"best practices suggest,"* or *"studies show"* without naming the exact standard, benchmark, or source.
- **Limit Em Dashes & Formatting Crutches:** Replace decorative em dashes (`—`) with periods, commas, or colons. Do not bold random phrases mid-sentence, use Title Case in body headings, or put emojis in technical headers and bullet lists.
- **Zero Chatbot Artifacts & Fake References:** Never include conversational preambles (*"Certainly!"*, *"Here is..."*), closing summaries (*"In conclusion,"* *"Overall,"*), placeholder text (`TODO`, `example.com` where real configs belong), or unverified citations/URLs.

---

## 2. Anti-Slop UI & UX Design Rules
Every frontend interface, dashboard, or visualization must look deliberately designed rather than generated from a default LLM template.

### Visual & Color Discipline
- **Ban Default AI Gradients & Glows:** Never use generic purple-indigo-blue gradients (`from-purple-500 to-indigo-600`), neon drop-shadows, or unprompted glassmorphism cards on dark backgrounds. Use a restrained, high-contrast palette (neutral surfaces, 1 primary brand/action color, and semantic status colors for success, warning, and error).
- **Ban Decorative Emojis in UI:** Never place emojis inside navigation bars, buttons, KPI cards, table headers, or empty states. Use a single consistent vector icon library (such as Lucide or Heroicons) at uniform stroke weights (`1.5px` or `2px`).
- **Enforce Intentional Typography:** Establish a strict typographic scale (page title, section header, body, monospace/tabular numbers). Always apply `tabular-nums` (`font-variant-numeric: tabular-nums`) to financial figures, timestamps, metrics, and table columns so numbers align vertically.

### Layout, Hierarchy & Component Restraint
- **Ban Cookie-Cutter "3-Card SaaS Grids":** Do not default to repetitive 3-column icon-title-paragraph marketing cards or generic centered hero banners with *"Unlock the Power of..."* headlines. Design layouts around actual user workflows and data density.
- **Prevent Card-Inside-Card Nesting:** Avoid wrapping every element in bordered boxes with heavy shadows. Use whitespace, subtle 1px hairline dividers (`border-neutral-200` or `border-neutral-800`), and background tonal shifts to separate sections cleanly.
- **Consistent Spacing Rhythm:** Stick strictly to an 8px spacing grid (`4px, 8px, 16px, 24px, 32px, 48px`) across padding, gaps, and margins. Never mix arbitrary pixel offsets.

### UX States, Feedback & Accessibility
- **Mandatory Non-Happy-Path States:** Never ship a data view without explicit **Loading** (skeleton loaders matching layout geometry, not generic spinning circles), **Empty** (clear explanation + direct action button), and **Error** (actionable retry state, never raw stack traces) UI states.
- **Ban Placeholder Copy & Fake Metrics:** Never display `"Lorem ipsum"`, `"John Doe"`, `"Acme Corp"`, or hardcoded `"99.9% Uptime"` vanity badges. Use domain-accurate data structures and realistic edge cases (long names, zero values, negative balances).
- **Keyboard, Focus & Contrast Compliance:** Ensure visible focus rings on all interactive controls, proper `<label>` associations on form inputs, accessible ARIA attributes on modals/drawers, and minimum WCAG AA contrast ratios (`4.5:1` for body text).

---

## 3. Autonomous Agent Code of Conduct (Bot & Scope Policy)
- **Strict Scope Boundary:** Execute only the explicitly requested files, modules, and edits. Approval for one step or file does not grant permission to refactor unrelated files or expand scope.
- **No Unverified Hallucinations:** Never invent library APIs, Maven/PyPI package versions, CLI flags, or configuration keys. Verify exact dependencies against the project environment.
- **Stop on Failure or Revert:** If a build, test, or user edit rejects an approach, do not repeatedly retry the same pattern or bypass rules. Surface the exact error and wait for human direction.
- **Complete, Minimal Output:** Write working, self-contained code without explanatory fluff, redundant inline comments, or stub functions.
