# PayLink frontend design

## Direction

The wallet is an operational product for registering a demo customer, checking an EGP balance, and paying bills. The design gives each flow a clear entry point and reserves detailed activity for the person who needs it.

Four prototypes explored a balance-led layout, an activity-led layout, a centered workspace with top navigation, and an inset workspace. Yehia chose the fourth direction after reviewing desktop and phone views in both themes. Mailwart informed the relationship between the sidebar and inset pane. PayLink uses its own wordmark, spacing, and content hierarchy.

## Layout and navigation

- Desktop uses a fixed-height shell with a persistent left sidebar and an inset content pane. Breadcrumbs and the theme switch sit outside the pane in a fixed toolbar. The sidebar collapses to a labeled icon rail and remembers its setting for the browser session.
- On phones the sidebar becomes a drawer, and the pane fills the screen below the toolbar. The toolbar retains breadcrumbs and the theme switch. The drawer has focus confinement and can be dismissed by keyboard.
- The document stays within the visible viewport. The pane owns page scrolling, and open dialogs or the navigation drawer may scroll independently. Scrollbars use thin, rounded neutral thumbs. The pane supports keyboard scrolling.

## Visual system

- Dark mode defaults to neutral gray surfaces. The surround is #111111, the pane is #202020, and raised surfaces are #2b2b2b.
- The chosen light mode has a white workspace with cream surroundings (#f2f0e9) and cream panels (#f5f3ed). Both themes pair a high-contrast primary button with neutral secondary controls.
- Plus Jakarta Sans is bundled locally with its license. The PayLink wordmark is typography only. Tabular numerals align amounts and fees.
- Surface contrast and spacing separate regions. Modest rounding softens buttons and panels. Recent activity uses a single background with quiet separators and consistent row spacing. On phones, dates move below transaction names.
- Components use shadcn-style source ownership and Radix dialog primitives. Styles are adapted to PayLink’s neutral theme. Icons support labels and carry accessible names when used alone.

## Product states

- Available balance and held funds are separate. The server supplies all fees, totals, and status. Amounts remain decimal strings across the UI.
- Focused forms keep the registration, top-up, verification, inquiry, and payment steps clear. After an uncertain write, retry keeps the original reference or idempotency key and payload.
- Preview mode clearly identifies synthetic data. It demonstrates TopUpNet outcomes and refund status without posting live writes. Staff features remain follow-up work. Pending live payments show their reference and allow status refresh.

## Review

Review the shell at 320, 390, 768, 1024, and 1440 px in both themes. Verify fixed chrome, keyboard scrolling in the pane, keyboard navigation, visible focus, and payment or refund status with text. Capture wallet and payment screenshots through Playwright and check core pages with axe.
