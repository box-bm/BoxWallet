---
name: BoxWallet
description: A private, on-device money app for Central America, drawn in Material 3 Expressive with añil indigo, marigold, and money-coded jade and cochineal.
colors:
  primary: "#434DC5"
  on-primary: "#F3F1FF"
  primary-container: "#8E98FF"
  on-primary-container: "#00077E"
  secondary: "#5B5877"
  secondary-container: "#DBD6FB"
  on-secondary-container: "#4C4967"
  tertiary: "#805100"
  tertiary-container: "#FEA600"
  on-tertiary-container: "#4E3000"
  income: "#006D3E"
  income-container: "#9BF6BA"
  on-income-container: "#00210F"
  expense: "#A93441"
  expense-container: "#FFDADA"
  on-expense-container: "#40000B"
  error: "#B41340"
  error-container: "#F74B6D"
  on-error-container: "#510017"
  surface: "#F8F5FD"
  on-surface: "#2E2E34"
  on-surface-variant: "#5C5B61"
  surface-container-low: "#F2EFF8"
  surface-container: "#E9E7F0"
  surface-container-high: "#E4E1EB"
  surface-container-highest: "#DEDBE6"
  outline: "#77767D"
  outline-variant: "#AEACB3"
  inverse-surface: "#0E0E13"
typography:
  money-hero:
    fontFamily: "Roboto Flex (wdth 124, opsz 120), Roboto, sans-serif"
    fontSize: "52px"
    fontWeight: 800
    lineHeight: "56px"
    letterSpacing: "-1.5px"
    fontFeature: "tnum"
  money-large:
    fontFamily: "Roboto Flex (wdth 120, opsz 96), Roboto, sans-serif"
    fontSize: "28px"
    fontWeight: 700
    lineHeight: "34px"
    letterSpacing: "-0.5px"
    fontFeature: "tnum"
  money-medium:
    fontFamily: "Roboto Flex (wdth 116, opsz 72), Roboto, sans-serif"
    fontSize: "18px"
    fontWeight: 600
    lineHeight: "24px"
    fontFeature: "tnum"
  money-small:
    fontFamily: "Roboto Flex (wdth 112, opsz 72), Roboto, sans-serif"
    fontSize: "14px"
    fontWeight: 500
    lineHeight: "20px"
    fontFeature: "tnum"
  display:
    fontFamily: "Roboto Flex (wdth 112), Roboto, sans-serif"
    fontSize: "57px"
    fontWeight: 700
    lineHeight: "64px"
    letterSpacing: "-1.2px"
  headline-large:
    fontFamily: "Roboto Flex (wdth 112), Roboto, sans-serif"
    fontSize: "32px"
    fontWeight: 700
    lineHeight: "40px"
    letterSpacing: "-0.4px"
  headline-small:
    fontFamily: "Roboto Flex (wdth 108), Roboto, sans-serif"
    fontSize: "24px"
    fontWeight: 600
    lineHeight: "32px"
  title-large:
    fontFamily: "Roboto Flex (wdth 108), Roboto, sans-serif"
    fontSize: "22px"
    fontWeight: 600
    lineHeight: "28px"
  title-medium:
    fontFamily: "Roboto, sans-serif"
    fontSize: "16px"
    fontWeight: 600
    lineHeight: "24px"
    letterSpacing: "0.15px"
  body-large:
    fontFamily: "Roboto, sans-serif"
    fontSize: "16px"
    fontWeight: 400
    lineHeight: "24px"
    letterSpacing: "0.5px"
  body-medium:
    fontFamily: "Roboto, sans-serif"
    fontSize: "14px"
    fontWeight: 400
    lineHeight: "20px"
    letterSpacing: "0.25px"
  label-large:
    fontFamily: "Roboto, sans-serif"
    fontSize: "14px"
    fontWeight: 600
    lineHeight: "20px"
    letterSpacing: "0.1px"
rounded:
  extra-small: "4px"
  small: "8px"
  medium: "12px"
  large: "16px"
  large-increased: "20px"
  extra-large: "28px"
  extra-large-increased: "32px"
  extra-extra-large: "48px"
  group-outer: "28px"
  group-inner: "4px"
  full: "9999px"
spacing:
  xxs: "4px"
  xs: "8px"
  sm: "12px"
  md: "16px"
  lg: "20px"
  xl: "24px"
  xxl: "32px"
components:
  balance-panel:
    backgroundColor: "{colors.primary}"
    textColor: "{colors.on-primary}"
    typography: "{typography.money-hero}"
    rounded: "{rounded.extra-large-increased}"
    padding: "24px"
  transaction-row:
    backgroundColor: "{colors.surface-container}"
    textColor: "{colors.on-surface}"
    typography: "{typography.body-large}"
    rounded: "{rounded.group-inner}"
    padding: "16px"
  loan-card:
    backgroundColor: "{colors.surface-container}"
    textColor: "{colors.on-surface}"
    rounded: "{rounded.extra-large}"
    padding: "20px"
  loan-card-selected:
    backgroundColor: "{colors.secondary-container}"
    textColor: "{colors.on-secondary-container}"
    rounded: "{rounded.extra-large}"
    padding: "20px"
  amount-field:
    backgroundColor: "{colors.surface-container-high}"
    textColor: "{colors.on-surface-variant}"
    typography: "{typography.money-hero}"
    rounded: "{rounded.extra-large-increased}"
    padding: "16px 20px"
  search-field:
    backgroundColor: "{colors.surface-container-high}"
    textColor: "{colors.on-surface}"
    rounded: "{rounded.extra-large-increased}"
    height: "56px"
  settings-row:
    backgroundColor: "{colors.surface-container}"
    textColor: "{colors.on-surface}"
    typography: "{typography.body-large}"
    rounded: "{rounded.group-inner}"
  form-save-button:
    backgroundColor: "{colors.primary}"
    textColor: "{colors.on-primary}"
    typography: "{typography.title-medium}"
    rounded: "{rounded.full}"
    height: "56px"
  section-header:
    textColor: "{colors.on-surface}"
    typography: "{typography.title-large}"
    height: "48px"
---

# Design System: BoxWallet

## Overview

**Creative North Star: "The Indigo Ledger"**

BoxWallet is Material 3 Expressive played straight: the platform's own components, motion springs, shape morphs and flexible app bars, committed to fully rather than skinned over. It is a working money app first. Every screen leads with a number, and every number is set in a wide, heavy, tabular Roboto Flex cut so columns of money line up and the balance reads from across a table. Expressiveness lives in three places only: the indigo balance slab, the category shape tokens, and the springs that move them. Everything else is calm tonal surfaces in indigo-tinted neutrals.

Density is moderate and touch-first: 48px minimum targets, 56px fields and primary buttons, lists built as connected groups rather than separated cards. The system refuses the category default of a grey list with a green accent and a hero card where every surface weighs the same; here the balance panel is the single heaviest object on Home, and lists sit visibly lower in the tonal stack.

The brand palette is the default look. Material You dynamic color is an opt-in that swaps the scheme roles; every component reads scheme roles, so the system survives the swap, while the money roles (income, expense) stay brand-fixed in both modes. The theme also honors Android's system contrast setting with medium and high contrast variants of both the scheme and the money roles.

**Key Characteristics:**
- Roboto Flex numerals, wide and heavy with tabular figures, for every amount.
- One indigo slab per screen at most; everything else is tonal surface-container layering, no custom shadows.
- Categories are identified by a stable MaterialShapes silhouette and tone, which relaxes to a circle on press.
- Income and expense are their own semantic roles (jade and cochineal), always signed with + or −.
- The Material 3 corner scale (4 to 48px, cards at 28) and connected list groups with round outer and tight inner corners.
- Content sits straight on the surface body in contained groups and cards, under one search bar; only the supporting pane of a two-pane layout gets a container.
- Adaptive by width class: short navigation bar and FAB menu when compact; navigation rail when wide; two panes from Expanded width.

## Colors

An añil-indigo shell with a marigold attention color, indigo-tinted neutrals, and two money roles that sit outside Material's scheme. Values below are the light standard-contrast scheme; dark and contrast variants are generated from the same HCT seeds (see the sidecar).

### Primary
- **Añil Indigo** (primary): the shell and selection color. Fills the balance panel slab, the form Save button, active loan progress, the selected category ring, the text cursor, settings group titles and selected menu values.
- **Periwinkle Wash** (primary-container): FAB container, one of the four category tones.

### Secondary
- **Lilac Mist** (secondary-container): selection backgrounds (selected loan card, active navigation indicator), settings icon circles, empty-state polygons, one category tone.

### Tertiary
- **Marigold** (tertiary-container): attention without alarm. The "Next payment" label in loan detail, one category tone. Never a money direction.

### Money roles
- **Jade** (income / income-container): income amounts, the income share of the balance proportion bar, the "Paid" status label, paid loan progress, the income line in the monthly trend chart.
- **Cochineal** (expense / expense-container): expense amounts, the expense share of the proportion bar, the expense line in the monthly trend chart.

### Neutral
- **Lavender Paper** (surface): the body of every screen, in every window size: tabs, secondary pages, full-screen forms and sheets. Navigation (bar and rail) sits one step up on surface-container, the same on phone and tablet.
- **Ink Plum** (on-surface): primary text and neutral amounts. **Slate Plum** (on-surface-variant) carries secondary text, labels and unfilled placeholder amounts.
- **Surface container family** (surface-container-low through -highest): the depth system. Low for a contained pane (the detail or editor pane beside a list in two-pane layouts); base for the navigation bar and rail and for cards, list rows and groups on the body (`BoxTheme.cardColor`); high for form rows, the amount field, the search field and for cards inside a contained pane; highest for progress tracks and the neutral category tone. Surface-container-lowest is not used.
- **Outline Variant**: chart grid lines only.

### Named Rules
**The Spending Is Not An Error Rule.** Expenses use the cochineal expense role, never `error`. `error` is reserved for genuine faults and overdue loans, which are a real problem state.

**The Sign Carries It Rule.** Every directional amount carries a + or − (true minus, U+2212) and, where space allows, a trend icon. Color is the third signal, never the only one; on the indigo slab, amounts drop to on-primary and the sign alone carries direction.

**The One Slab Rule.** Primary as a filled surface is reserved for the Home balance panel. Other containers use the surface-container family or a container role.

## Typography

**Display Font:** Roboto Flex (variable; bundled), width-axis tuned per weight, falling back to Roboto
**Body Font:** system Roboto
**Numerals:** Roboto Flex at wide widths (112 to 124) with optical size and tabular figures

**Character:** Roboto Flex pushed wide and heavy gives headings and money a confident, almost poster-like voice; plain system Roboto keeps reading text native and quiet. The contrast between the two is the type system.

### Hierarchy
- **Money Hero** (800, 52px/56px, -1.5px, tnum): the Home balance and the amount being typed in a form. Auto-sizes down to 28px rather than wrapping or truncating.
- **Money Large** (700, 28px/34px, tnum): income and expense tiles, loan remaining amounts, the currency symbol beside a hero amount.
- **Money Medium** (600, 18px/24px, tnum): the default amount in list rows.
- **Money Small** (500, 14px/20px, tnum): secondary amounts (loan totals, category breakdown, the month's net).
- **Display / Headline** (Roboto Flex, 700 bold with negative tracking; headline-small and title-large at 600): screen titles in flexible app bars, sheet headers (headline-small), section headers (title-large).
- **Title Medium / Small** (Roboto, 600): card titles, settings group titles.
- **Body** (Roboto, 400, 16px and 14px): list row titles and supporting lines.
- **Label Large** (Roboto, 600, 14px): chip text, field labels, stat captions.

### Named Rules
**The Tabular Money Rule.** Any amount is rendered through AmountText or a MoneyType style; never set money in a body or title style.

**The Font Scale Rule.** Every size is sp and honors system font scale; amounts survive 130% by auto-sizing, not by clipping.

## Layout

Layout is driven by the window size, not the device or its orientation: there is no orientation lock. Three width classes, from the M3 breakpoints: Compact (under 600dp), Medium (600 to 839dp), Expanded (840dp and up). Phones in portrait and folded foldables are Compact. A phone in landscape rotates into the rail and panes rather than stretching the portrait layout: small phones land in Medium, Pixel-class phones are wide enough for Expanded and get two panes. Unfolded foldables and tablets are Expanded. Under 480dp of height (phone landscape) nothing may depend on a tall window: the collapsed rail drops its labels (the icons keep the names for accessibility), takes a small FAB and scrolls only if its destinations still don't fit.

- **Window and panes:** the whole window is surface; the navigation bar and rail are surface-container. Content is laid out in panes (`PaneRow`) that blend into the body: they set margins and widths but paint nothing. Margins are 16px on Compact and 24px on Medium and wider, applied once, with a 24px spacer between two panes. A fixed pane is 360dp beside a flexible one; otherwise two panes split 50/50. In two-pane layouts only the supporting pane is contained (`AppPane`: surface-container-low, 32px corners): the editor in Movements and the page in Settings. Home's two columns and Reports stay uncontained. Back only appears in single-pane layouts; selection is only shown in two-pane layouts, and an empty detail pane shows a placeholder.
- **Compact:** one pane, a ShortNavigationBar, and a FloatingActionButtonMenu at bottom-end whose action is contextual (Movements adds a movement, Loans a loan, Home asks between movement, transfer and loan). Lists end with a 96px spacer to clear the FAB, which hides while scrolling down (`rememberHideOnScroll`).
- **Medium:** one pane beside a collapsed WideNavigationRail with the FAB in its header.
- **Expanded:** the rail plus two panes where the screen has them; the rail is expanded (labels beside icons, extended FAB) at 1200dp and above.
- **Secondary destinations** (Settings and its pages, Search, a loan opened on its own, currency detail, the movement and loan forms) hide the navigation: the rail on wide windows and the bottom bar on compact, with a back button in their place. The navigation's FAB shows only on Home, Movements and Loans, in the bar layout and in the rail header alike; a page that creates something or has a main action brings its own, in the same corner. Wherever no bottom bar sits under them (rail layouts, secondary destinations), content ends above the system navigation bar.

| Screen | Compact | Medium | Expanded |
|---|---|---|---|
| Home | 1 pane: balance, accounts, budgets, three recent movements | 1 pane | 2 panes 50/50: balance, accounts and budgets \| recent movements |
| Movements | 1 pane, filters in a bottom sheet behind Tune; a tapped movement opens the full-screen form | same | list 360dp \| editor pane for the selected movement, placeholder with no selection, selected row highlighted; filters in the same sheet |
| Loans | open totals by direction, then the list; a card opens the loan on its own (`loan_detail`) | same | same: one pane, no list-detail and no selection |
| Budgets (opened from Home) | list of cards | same | the cards in as many columns as fit; the global budget and the archived ones take the full width |
| Budget detail | 1 pane: progress, chart, movements | 1 pane | 2 panes 50/50: progress and chart \| movements |
| Reports | 1 pane | 1 pane | 1 pane with its two inner columns |
| Settings | list, then the page with back | same | list-detail: sections 360dp \| page (Currencies, Categories, Theme, Backup, Data) |
| Search | full screen | same | same, results up to 720dp |

A loan opened from Loans, Home, an account, Search or Reports is its own destination (`loan_detail`) and back returns to where it came from. Currency detail and changing the main currency stay full destinations over Settings. Folding, unfolding or rotating keeps the selection (detail in one pane if something was selected, the list if not) and the scroll position.

- **Readable measure:** settings pages and similar single-column content cap at 720dp and center.
- **Rhythm:** a 4px base with 8, 12, 16, 20, 24 and 32 as the working steps. 16px is the default gap between content blocks and the window margin on compact; 24px separates settings groups and panes and is the margin on wider windows; 20px is card padding.

## Elevation & Depth

The system is flat and tonal. No component declares a shadow; depth comes from the surface-container stack and from the single primary slab. A contained pane is set apart from the surface body by tone, not by a shadow. The only shadows are the stock Material elevations on FABs, menus and bottom sheets.

**The Tonal Stack Rule.** The stack is surface (body), surface-container-low (contained pane), surface-container (cards, rows, navigation), surface-container-high (fields, cards inside a contained pane), surface-container-highest (chips, neutral badges). To raise something, step it one level up; never add a shadow or a border to lift it. Cards read their tone from `BoxTheme.cardColor`, which steps up by itself inside a contained pane.

## Shapes

Expressive and soft, on the Material 3 corner scale token for token: extra-small 4, small 8, medium 12, large 16, large-increased 20, extra-large 28, extra-large-increased 32, extra-extra-large 48px. Loan cards, report sections and form surfaces use extra-large (28); the balance panel, the amount field, detail cards and the contained pane use extra-large-increased (32). Chips and buttons are full pills.

**The Optical Roundness Rule.** A nested container never repeats its parent's radius: inner radius = outer radius − padding (the income and expense tiles inside the 28px report summary use 12px).

Lists are connected groups: rows are separated by Material's segmented gap and share outer corners of the group (28px outer, 4px inner for form groups and the Loans totals tiles; Material segmented shapes for list items), so a group reads as one object. A lone row keeps the large outer radius instead of collapsing to small corners.

Category badges are MaterialShapes polygons (Cookie9Sided, Clover4Leaf, Sunny, Cookie6Sided, Gem, Flower, SoftBurst, Pentagon, Puffy, Arch), chosen stably per category. Empty states sit inside a 112px Cookie9Sided polygon on secondary-container.

**The Shape Is Identity Rule.** A category keeps one silhouette and one tone (its chosen color's container pair, or by default primary-, tertiary-, secondary-container or surface-container-highest) everywhere: lists, pickers, chart legends, loan cards. Do not reassign shapes per screen or use them decoratively for things that are not categories (empty states and onboarding excepted).

## Components

### Balance Panel (signature)
The heaviest object in the app. A primary slab straight on the surface body, with 32px corners and 24px padding: a title-medium "Total Balance" caption at 86% on-primary, the balance in Money Hero, then the month's net (signed) and a 14px two-segment proportion bar (income-container | expense-container, 4px gap, outer ends 7px round, inner ends 3px). Below it, two flow tiles: a 10px color dot, a trend icon and label, and a signed Money Large amount in on-primary. The bar and share animate on the slow spatial spring.

### Category Badge (signature)
A 44px polygon (40px in charts) clipped from the category's MaterialShapes silhouette, filled with its tone, icon at 48% size. While pressed or selected it morphs to a circle on the fast spatial spring. Uncategorized movements fall back to a circle in the money container color with a trend icon.

### Lists and Rows
- **Transaction row:** a SegmentedListItem on surface-container; category badge leading; title one line; supporting line "Category · date" plus 14px icons for recurring, reminder and scheduled; signed Money Medium amount trailing in jade or cochineal.
- **Settings row:** SegmentedListItem on surface-container with a 40px tonal circle icon (secondary-container), chevron for navigation, switch for toggles; the whole row toggles and the row tint never changes with state.
- **Form rows:** 64px minimum rows on surface-container-high using the 28/4 group shape.

### Cards
- **Loan card:** the card tone (surface-container), 28px corners, 20px padding, 14px internal rhythm. Badge, title and, only when overdue or paid, the status label; remaining amount in Money Large; a LinearWavyProgressIndicator colored by status (primary active, jade paid, error overdue) on the `progressTrack` tone, whose wave flattens when paid; next due date (error when overdue) and "n/m paid". Selected cards turn secondary-container.

### Chips
- **Status label:** an 18px icon and label-large text in the state's color, with no container (`LoanStatusLabel`, `PendingLabel`): overdue in error, paid in jade, next payment in tertiary, not paid yet in tertiary. A loan on time shows none. It informs and can't be tapped, so it never looks like a chip.
- **Filter chip:** `CheckFilterChip`; one for a category or an account keeps its icon beside the label and shows the check at the end when selected.

### Inputs / Fields
- **Amount field:** the amount is the point of the form. Nothing shares its box but the label: the account and the currency are form rows right under it (`AccountAndCurrencyRows`), each with its icon, its value and a picker arrow; a currency set by the account is the same row without the arrow. Surface-container-high, 32px corners, typed at Money Hero size and centered, currency symbol in Money Large before it; the ink animates from on-surface-variant (empty, "0.00") to the direction's money color. Error adds a 2px error border and error label.
- **Top search bar:** each tab opens with a collapsed M3 SearchBar on the surface body, above the content, in place of a top app bar and its search action: a 56px pill on surface-container-high, a leading search icon, the placeholder "Search BoxWallet" and one trailing action per screen. Home: Settings (the only way into Settings). Movements: Tune with a badge counting the active filters. Reports: Export. Search is global, so the bar belongs to the window: it spans the full content width in every tab, across both panes. It does not collapse on scroll; tapping it opens Global search. The tabs have no titles; "BoxWallet" lives only in the placeholder, and the Movements count ("N movements") is a line at the top of its list.
- **Global search:** one search for the whole app, opened from the top search bar. A full screen with a 56px pill TextField on surface-container-high (no indicator line), All / Movements / Loans scope chips, and results grouped into Loans and Movements. Matching ignores case and accents and also covers category names and amounts.
- **Choice rows:** connected ToggleButton groups (the Expressive replacement for segmented buttons); unselected on surface-container-highest. The income/expense choice in forms takes the money container colors.
- **Category picker:** a horizontal row of category badges; the chosen one morphs to a circle and gets a 2px primary ring.

### Buttons
- **Form Save:** a full-width filled button with Expressive morphing shapes pinned at the bottom of the form. It is never disabled: saving an incomplete form reports what is missing in line.
- **Destructive:** in a detail, delete is the last icon of the top bar. In a form it is a text button in the error color with a delete icon, centered at the foot of the fields. Both ask first; confirm-delete dialogs use a filled error button.
- **FAB:** `ActionFabMenu`, a ToggleFloatingActionButton opening a FloatingActionButtonMenu with the most used action nearest the button (Home and an account: movement, transfer, loan; a card: new installment purchase, transfer). On short windows and in the rail it opens a dropdown menu instead. A page with one action uses an extended FAB (Accounts: new account; Budgets: new budget; a loan: record payment).

### Navigation and Chrome
ShortNavigationBar (compact) and WideNavigationRail (wide) with filled icons on the active destination and outlined icons otherwise. Destinations are Home, Movements (receipt), Loans (handshake) and Reports (insights). Tapping a tab always switches to it, even from a secondary destination; tapping the selected tab returns to its root and then scrolls it to the top. The product calls every income or expense a **movement / movimiento**; never "transaction" or "record" in UI copy. Tabs start with the top search bar instead of an app bar; settings pages and a standalone loan detail use large flexible app bars that collapse on scroll. Section headers are title-large with a text-button action at 48px height. Loading uses the Expressive LoadingIndicator.

### Forms
Creating or editing a movement or a loan is a full-screen form (M3 full-screen dialog pattern) on its own navigation destination (`transaction_form?id=`, `loan_form?id=`), opened from the FAB or rail header, from any movement row (Home, Movements, Search, Reports) and from a loan's edit action (in the Loans pane or on its own). It hides the navigation like any secondary destination.
- **Top bar:** ✕ (labelled "Close") at the start, and the title ("New movement" / "Edit movement", "New loan" / "Edit loan").
- **Save:** a full-width 56px filled button pinned at the bottom, right above the keyboard while typing, always enabled. On a short window (phone landscape) it goes to the top bar, because there it would leave no room for the fields. When editing, delete sits at the foot of the form as an error text button.
- **In a pane:** on two-pane windows the Movements tab shows the same movement form as its editor pane (`embedded`): transparent on the contained pane, no ✕ (the list selection closes it). Choosing another row with unsaved edits asks "Discard changes?" first; saving or deleting returns the pane to its placeholder; folding carries the movement on in the full-screen form.
- **Body:** the form's fields in a scrolling column on surface (Lavender Paper), capped at 640dp and centered on wide windows, with the window margin at the sides. The form pads itself above the keyboard (the activity resizes rather than pans), so the focused field scrolls into view and Save stays on screen. A failed save is reported in error text above the fields, announced politely, and the form scrolls back to it.
- **Leaving:** Save and a confirmed delete return to where the form was opened, once. ✕ and system back close straight away when nothing changed (back then uses the predictive-back animation); after an edit they ask "Discard changes?" (Keep editing / Discard).
- **Motion:** the form enters by rising an eighth of its height while fading in, and leaves the same way.

### Categories
The Categories settings page opens with the **default category card**: a Panel (card tone, 28px corners, 20px padding) with the default's 56px badge (a circle with the category icon when there is none), a label-large "Default category" caption over its name in title-large ("None" in on-surface-variant), a tonal "Change" button and one line saying it is selected automatically on every new movement. "Change" opens a picker sheet: "None" and every category as a segmented group, the current one checked and its badge morphed to a circle; a tap picks and closes. Below the card, the categories as a segmented group (badge, name, description); a tap opens the category sheet. The page's own FAB is a standard FloatingActionButton with "+" only (labelled "New category"), with no extended text and no hide-on-scroll; the list ends with a spacer that clears it.
- **Category sheet:** creating and editing a category is a ModalBottomSheet that opens fully expanded, not a full-screen form. Header: headline-small "New category" / "Edit category", and when editing a delete icon button that asks with the usual confirm-delete dialog. A centered 72px live badge with the name under it (the "Name" placeholder in on-surface-variant) springs in on the fast spatial spring and fades on the default effects spec whenever the icon or color changes, never while typing. A new category previews as a circle (it has no silhouette until saved), in the neutral fallback tone (surface-container-highest / on-surface-variant) on the automatic color or in its chosen color's pair; an edit shows its own silhouette and tone. Then the name (required) and description (optional) fields at 28px corners, a "Color" grid of the twelve 48px color tokens (the selected one checked and ringed; Default shows the tone the category would get on its own, neutral while it is new, so it reads as automatic) and an "Icon" grid whose selected token takes the category's tone. A full-width 56px "Create" / "Save" is pinned at the bottom above the keyboard while the fields scroll; without a name it marks the field and says what is missing. Swiping the sheet away discards the edits.

### Card detail
Under the used amount and the limit bar, one line per currency: its code, what is left of the statement with "Pay by" under it, and Pay (filled while something is due, tonal otherwise). Then three movements, the installment purchases, and the options at the foot (edit, use as default, archive, delete).

### Loans
A loan's direction is always said in words, never as "expense" or "income": "I owe" / "Owed to me" on the form, "Left to pay" / "Left to collect" on cards, rows and detail, "Total paid" / "Total collected" in detail and on a settled loan, which shows what it came to and never a zero. The loans list opens with what is outstanding by direction ("You owe" / "Owed to you", never netted), as two connected tiles in the card tone with the amounts in Money Large. Progress shows what has been settled, so it stays primary and never turns red; overdue is carried by the status label and the due-date line. Installments in detail use the same paid / open / overdue rule as Reports (`installmentState`): overdue rows sit on the error container with "Overdue since", and "Next payment" marks the first installment still ahead. An account lists its loans as one-line rows (`LoanRow`); full cards live on the Loans tab, and Home has none, where paid-off loans fold into "Completed (n)".

### Budgets
A budget's state is said by words and color together: under 80% of the limit it is primary with "left"; from 80% tertiary with a warning icon; from 100% the expense role with an alert icon and "over", never `error`. When what is committed doesn't fit in what is left, it says by how much it will go over instead of "left", with the near state's icon and color. The bar (`BudgetLimitBar`) is flat, full from 100% on. What is scheduled ("committed") is a separate figure and a second, hollow segment after the spent one, never added to it; the month-end projection is the current pace plus what is committed. A budget's badge is always a circle in its chosen color, because the other silhouettes belong to categories. Home shows the three closest to their limit as a connected group, or one card inviting to create the first. The detail's chart draws spent as bars with a line at each month's own limit. In the movement form the budget of the chosen category is one line of text under the picker; it never blocks the save.

### Reports
The period selector is a connected toggle group where only the selected period is filled with primary; the period navigator under it is quiet (a surface-container-high pill for the date, plain icon buttons for previous and next). Two time scopes, never mixed: everything above the "Last 12 months" divider follows the period selector (summary with a one-line verdict, categories, spending pattern, largest expenses, installments due); everything below it always covers the last 12 months (cash flow, savings-rate ring, income/expense trend). Insights sit as one-line notes inside the section they explain, not in a card of their own. A trend with an empty half-window reads "Not enough history", never 0.0%. While the selected period is still in progress, "vs previous" compares the same number of elapsed days of the previous period and says so ("vs same point last month"); a partial period is never set against a full one. On wide layouts the period sections are split between two columns by measured height, so the columns end level. The Daily view drops shares, rankings and day-over-day changes and lists the day's movements instead. Yearly shows net per month as diverging bars (saved above the line, overspent below), so it never repeats the 12-month cash flow. The summary label carries the direction ("Net Savings" or "Overspent"). Installments never add money the user owes to money owed to them: "To pay" and "To collect" stay separate, and progress is a count of installments, one pill each, coloured by its own state (paid, open, overdue). Unpaid installments are listed once per loan ("3 open · 2 overdue since Oct 1"). A focused category offers "See <category> movements", which opens the Movements tab filtered to that category and the period on screen. The savings ring is captioned with what it measures, and the trend values say what they compare. Inside a section, stats are plain label/value pairs, not nested tiles.

### Charts
De-emphasised series (unselected months or days) are mixed toward the card surface, never made transparent, so income and expense keep their hue in dark theme.

Charts grow in on the slow spatial spring (or appear at once when animations are off), and you tap or drag them to inspect a value; the readout above the plot shows the value being inspected.
- **Cash flow:** paired round-topped income/expense bars per month in their money roles, on a compact-labelled axis (`$2.5k`) with a solid baseline and dashed outline-variant guides. The inspected month sits on a surface-container-highest column, and the other months take the `mutedOn` tone.
- **Spending pattern:** expense per day as round-topped cochineal bars with a dashed daily-average line and its value in a pill. Days that have not happened yet show as 3px stubs. One or two days far above the rest (`chartCap`) are cut by a slanted gap with their amount on top, so the other days keep their shape.
- **Expenses by category:** a donut from the largest slice to the smallest, each in its category's own color (`Category.chartColor()`: the hue of its badge at 3:1 with the card; "Other" in outline) with the total in its hole. Below it, a ranked legend in the same colors where each category keeps its shape badge and name, so hue never carries identity alone. Any other chart by category uses the same colors. The top seven categories show and the rest fold into "Other".

### Motion
MaterialExpressiveTheme with the expressive motion scheme. Fast spatial springs for touch feedback (badge morph), slow spatial for data (proportion bar, loan progress, category bars), default effects for color changes, fast effects for exits. Lock and onboarding screens check Remove-animations and drop their decorative motion.

## Do's and Don'ts

### Do:
- **Do** set every amount through AmountText or a MoneyType style, with tabular figures and a + or − for directional money.
- **Do** read colors from scheme roles and `BoxTheme.money`, so dynamic color, dark mode and system contrast all keep working.
- **Do** build lists as connected segmented groups on surface-container, using segmentShapes or GroupShapes for corners.
- **Do** give every category its CategoryBadge wherever the category appears.
- **Do** branch layout on `BoxTheme.layout` (width class, navigation kind, two panes, margin): the rail when wide, two panes from Expanded, the short bar and FAB menu when compact.
- **Do** put content straight on the surface body through `PaneRow`, in contained groups and cards; contain only the supporting pane of a two-pane layout with `AppPane`.
- **Do** take card and row containers from `BoxTheme.cardColor`.
- **Do** pair status color with an icon and a label.

### Don't:
- **Don't** use `error` or red for ordinary spending; expenses use the cochineal expense role.
- **Don't** add shadows or borders to lift a surface; step up the surface-container stack instead.
- **Don't** wrap a whole screen in a container or use surface-container-lowest; a pane on a phone is the body itself.
- **Don't** nest a container with the same radius as its parent.
- **Don't** fill a second surface with primary on the same screen as the balance panel.
- **Don't** tell categories apart by hue alone in charts; use the shape badge and name.
- **Don't** hard-code hex colors in screens or view models; all color lives in the theme.
- **Don't** set money in Roboto body or title styles, or let amounts clip at large font scales; auto-size them.

## New Screen Recipe

Start here for any new screen, then go through the Review Checklist. Pick the kind of screen and use its pieces; if none fits, extend a shared component instead of drawing a new one.

| Kind | Top | Content, in this order | Bottom |
|---|---|---|---|
| Tab | `AppSearchBar` with one trailing action | summary, then the list | navigation bar and its floating button |
| List page | `PageTopBar` with back | summary, active items, archived ones folded | one extended floating button to create |
| Detail | `PageTopBar`; `EditAction`, `PageAction`, `DeleteAction` | the number, three latest movements, what hangs from it, its options | floating button: one action extended, several in `ActionFabMenu` with `createActions` |
| Form | `FullScreenForm`: ✕ and the title | the amount alone in its box, then what has to be chosen each time (the category), then account and currency as rows, then the rest | Save, above the keyboard |
| Quick choice or small edit | `ModalBottomSheet` with `SheetHeader` | the options or fields | its button |

Before drawing it, answer three questions:
1. **What does the user come here to do?** That is the one main action and it goes at the bottom. The rest goes in the top bar or at the foot of the content.
2. **Does another screen already do this?** Then it has the same name, icon, order and place here.
3. **Can it be tapped?** If so it looks like a button, a row with an arrow or a chip. If not, it is plain text with its icon or label.

## Review Checklist

Every new or changed screen is checked against these before its PR. Each rule comes from a defect that shipped once.

### Usability
- **The One Truth Rule.** Two screens never give different totals for the same period. Totals add only what the balances count (`COUNTED` in `AccountDao`, `getCountedBetweenDates`); what is scheduled or pending is shown beside them with its own label, never inside.
- **The It Counts Rule.** What the user writes down changes the balance. A new movement is paid (or received) when its date is today or earlier and pending when it is later, until the user says otherwise. One whose day came without being marked says "Not paid" on its row, with the button that marks it (`pending` and `onSettle` in `TransactionItem`).
- **The Rows Add Up Rule.** When a header totals its rows, each row shows the same kind of amount the header adds: pending under pending. A bar beside a percentage is as long as that percentage.
- **The Honest Copy Rule.** Text about data (delete, back up, restore) names exactly what the code touches and what stays. When the code changes, the text changes in the same PR, in both languages.
- **The Solid Bar Rule.** When a list scrolls behind a top bar (its height is the list's content padding), the bar is opaque: `solidTopBarColors()`. Transparent bars are only for content that is laid out below them.
- **The Nothing Under The Button Rule.** A floating button hides on the way down and returns on the way up. No amount or action may be reachable only under it.
- **The Reachable Options Rule.** A set of options that grows with the user's data (categories, accounts) scrolls. It goes in a bottom sheet, never in a fixed panel.
- **The Way Out Rule.** A sheet that filters keeps its two buttons at the foot while the options scroll: "Clear", and the main one, which says how many results are waiting ("Show 179 movements").
- **The Today First Rule.** "Recent" ends today. What comes later sits under "Upcoming".
- **The Signed Debt Rule.** Money owed carries "−" wherever it sits beside money the user has.
- **The Above The Keyboard Rule.** What the user has to choose every time is on screen while the keyboard is open. What usually comes right on its own (account, currency, date) goes below.
- **The Likely Choice Rule.** Pickers of the user's own items start with the ones used last, and the current choice is in view when they open.
- **The Point Of View Rule.** Copy takes the user's side: a card's installments are "pending", never "to collect".
- **The Thumb Rule.** What the user comes to do is at the bottom of the screen: Save, the floating button, the navigation. The top bar is for what is done now and then.
- **The No Hidden Menu Rule.** Edit, adjust, archive and delete are direct icon buttons in the detail's top bar (`EditAction`, `PageAction`, `DeleteAction`, in that order, delete last and always confirmed), never behind "⋮". A card's adjust button opens one sheet with a field per currency. A screen with more actions than that puts them in one floating menu (`ActionFabMenu`), the most used nearest the button, without repeating a button already on screen such as Pay.
- **The Same Place Rule.** Creating something always starts from the floating button, never from a button among the content, and its menu comes from `createActions`: same names, icons and order on every screen (movement, transfer, loan). `DesignRulesTest` fails on a "⋮" menu or on a floating menu built by hand. The exceptions are an empty state, which may offer its first step, and the accounts list beside an open account, whose pane already has the floating button.
- **The Chips Are For Tapping Rule.** A chip filters, picks or removes. A state or a fact (overdue, default, the account of a loan) is an icon with text or a label with its value, with no container behind it. A control that opens a picker looks like a row with its value and an arrow.

### Visual Hierarchy
- **The One Main Action Rule.** A screen has one main action, the thing done most often (pay a card, transfer, save), and it is the one that stands out. Two different actions that look equal side by side mean neither was chosen.
- **The Quiet Attention Rule.** Marigold marks a state on its label, never on a whole row: a row that shouts hides the amounts next to it.
- **The Content First Rule.** A summary tile is as tall as its text. On a phone, Home's first screen shows the balance, the accounts and the start of the next section.
- **The Named Majority Rule.** "Other" must not be the largest slice by design: show enough categories for it to be a remainder.
- **The Short Preview Rule.** Home and an account's detail show three movements (`RECENT_MOVEMENTS`) and a link to the rest. On a wide window Home gives them their own column and shows eight (`RECENT_MOVEMENTS_WIDE`), so it isn't left empty. A detail goes: the number, its latest movements, what hangs from it (loans, installments), its options.
- **The Edge To Edge Rule.** A row that scrolls sideways runs over the page margin (`Modifier.bleed`), with the margin as its content padding, so nothing is cut in mid-air.
- **The Readable Scale Rule.** One outlier never flattens a chart. Cut the bar, mark the cut and write its value.

### Consistency

**The One Date Rule.** Every date and time on screen comes from `DateFormats`, which keeps the order of the user's language ("30 dic", "Dec 30"). Never write a pattern in a screen. `DesignRulesTest` fails when one appears.

**The Sentence Case Rule.** Titles, buttons and labels capitalize only the first word and proper names, in every language. A new proper name goes in the list in `DesignRulesTest`. Labels agree in gender with what they name ("Todas" for categories and accounts).

**The One Title Rule.** A page opened from another one uses `PageTopBar`: a large title that collapses on scroll. Only full-screen forms and screens that host two panes use a small bar.

**The Shared Control Rule.** The same job uses the same component: `PeriodSwitcher` or `MonthSwitcher` to move through time, `LabelledFab` for a page's labelled action. If a shared component falls short, extend it instead of drawing a second one.

**The One Word Rule.** One thing has one name everywhere. A menu row and the page it opens share the same string. A loan's balance is "Por cobrar" / "Por pagar", its next installment "Próximo pago", and "Vence" is only for the final date. Deleting is "Borrar", never "Eliminar" (`DesignRulesTest`). Installments read "Cuota 1/12" in loans and cards.

**The Same Frame Rule.** A page's title sits at the same height on every screen and its list scrolls under the navigation bar: `contentWindowInsets = WindowInsets.safeDrawing`, with the bottom inset in the list's content padding. On wide windows the title and the floating button line up with the content's margin.

**The Honest Arrow Rule.** An arrow on a row means something opens. A row that acts on the spot has none.

**The Category Icon Rule.** A category always comes with its icon: in lists, pickers, filters and legends. In a filter chip the icon stays beside the name and the check goes at the end.

**The Answering Button Rule.** A form's save button is never disabled. Pressing it with something missing marks the field, says what it needs and brings it into view.

### Accessibility

**The Measured Contrast Rule.** Text needs 4.5:1 with its background and a graphic that carries meaning needs 3:1, in the six schemes. `ContrastTest` measures every pair: a new pair goes in the test before it goes on a screen. Never soften text with alpha; use `on-surface-variant`. Soften a chart color with `mutedOn`, which stops where it would stop being visible.

**The Shape Before Shade Rule.** Two states of the same thing differ by shape, sign, icon or text, not only by tone: committed spending is hollow, spent is solid. A progress track is quiet on purpose, so a dot marks its end and the value is written beside it.

**The Named Choice Rule.** Every icon and color a user can pick has a name in each language that says what it shows ("Carrito", "Rojo"), never an internal key or a number. `ChoiceNamesTest` fails when one is missing or repeated.

**The Named Button Rule.** Every button reaches TalkBack with a name. Material hides the text of an extended floating button, so those come from `LabelledFab`, which names the icon; `DesignRulesTest` fails on the original.

**The Large Font Rule.** At 130% font size no name, time or amount is cut. Names the user wrote get two lines, a pair that doesn't fit side by side wraps (`FlowRow`), and a fixed height scales with the font. Check the screen at 130% before opening the PR.

**The 48dp Rule.** Everything that can be tapped measures at least 48 by 48dp, including small icons and chips.
