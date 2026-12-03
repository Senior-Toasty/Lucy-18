# UX DESIGN MASTERY

## From Junior to Staff Level Thinking

A practical guide to designing apps and interfaces that users actually love, based on before/after breakdowns of food delivery screens, filter systems, and six psychology principles. Use this document as a reference while redesigning a product.

## Key Topics

- Designing discovery and list screens (Junior → Staff progression)
- Building intelligent filter experiences
- Smart Defaults and Decision Fatigue
- Goal Gradient Effect in onboarding
- Reciprocity before the ask
- IKEA / Endowment Effect for investment
- Loss Aversion and Status Quo Bias
- Contrast Effect in pricing

## Table of Contents

1. [Core Philosophy](#1-core-philosophy-design-for-how-people-actually-think)
2. [Food Delivery List Screens](#2-case-study-1--food-delivery-list-screens)
3. [Real Estate Filters](#3-case-study-2--real-estate-filters)
4. [Six Psychology Principles](#4-six-psychology-principles-that-change-everything)
5. [Actionable Redesign Checklist](#5-actionable-redesign-checklist)
6. [Final Principles](#6-final-principles-to-live-by)

---

## 1. Core Philosophy: Design for How People Actually Think

Most apps fail not because they look bad, but because they ignore how people actually think. The best designers don’t just push pixels — they understand psychology. Users are not logical decision machines. They are influenced by defaults, progress, ownership, fear of loss, relative comparisons, and the desire to reciprocate value.

Use these principles as a diagnostic lens when reviewing every screen.

> **Key insight:** Copying a beautiful screen only gets you that one screen. Understanding *why* a staff designer made each decision is what you can apply everywhere else.

## 2. Case Study 1 — Food Delivery List Screens

Four versions of the same “Open near you” restaurant list used the same photos, meals, and information. The difference was the experience level of the designer.

### Junior Version — Common Mistakes

- Photos were only ~56 px tall: enough to identify a bowl, not create appetite.
- Six restaurants were forced above the fold. More above the fold is not automatically better.
- Filters and sort were buried inside two dropdowns containing 17 hidden options.
- No visual hierarchy: restaurant name at 13 px, everything else at 11.5 px, same colour and weight.
- Inconsistent shape language (4 px card corners plus circular category images).

Showing food photos instead of restaurant logos was the right choice: a logo tells users who is selling; a photo tells them what they are choosing.

### Mid Version — Clear Improvements

- Photos became wider rectangles and the largest element on each card.
- Consistent, larger corner radius across the screen.
- Better spacing, more white space and more careful colour use.
- Clear hierarchy: restaurant name is prominent, rating gets a star and emphasis, secondary information recedes.
- Filters became visible tappable chips instead of hidden dropdowns.

### Senior Version — Strategic Decisions

- Photos became full-width and dominated the card.
- Category row switched to a quieter custom icon set so small category images did not compete with large meal photos.
- Quick filter chips remained, alongside dedicated Filters and Sort controls.
- A live count (“640 places”) showed the scale of results.
- A card/compact-list layout switch gave users control when there was no single best layout for everyone.

### Staff Version — Polished & User-Centric

- Search placeholder explains what can be searched (“places, dishes or cuisines”) rather than saying only “Search”.
- Category icons and backgrounds are quieter.
- The top card carries a “Best Match” label only when based on known user preferences.
- Name and key numbers sit below the photo, not overlaid, keeping cards consistent regardless of uploaded imagery.

> **Important caveat:** No screen is permanently finished. The goal is progressive refinement based on clear principles, not perfection on the first try.

## 3. Case Study 2 — Real Estate Filters

A user looking for a home in Portland has rough criteria (budget, 3+ bedrooms, 2 bathrooms) and 1,500+ listings. The filter should help users narrow a large set while they are still discovering what they want. Requirements can trade off against each other.

### Junior Filter Approach

- Each filter (price, bedrooms, bathrooms, home type) lived on its own full-screen page.
- Setting two basic filters required ~7 taps.
- While choosing bathrooms, users could no longer see bedroom or price choices already made.
- Opening filters completely hid the homes being considered.
- The primary button said only “Show homes”; users did not know whether the settings returned 41, 4 or zero matches.

> **Lesson:** Making an interface look simpler is not the same as making a decision easier.

### Mid-Level Improvements

- Filters opened as a bottom sheet over results so context remained visible.
- All filters lived in one scrollable view.
- Price had both a slider for exploration and manual inputs for precision.
- The apply button showed a live result count (“Show 41 homes”).

Bedrooms and bathrooms should not rely only on steppers. Steppers are useful for nudging known quantities but slow and hide options when users already know they want “3+”.

### Senior-Level Thinking

- Price slider sat above a histogram showing the distribution of available homes.
- Bedrooms and bathrooms became visible chips (Studio, 1+, 2+, 3+, 4+). Choosing “3+” correctly retains 4-bedroom homes.
- An “exact number” toggle supported users who need it.
- Home types received icons for faster scanning.

### Staff-Level Sophistication

- Histogram showed useful context, e.g. “3+ bed homes · median $568K” and “459 of 1,557 homes currently match.”
- A mortgage calculator used deposit, comfortable monthly payment and interest rate to estimate a realistic price range.
- Each bedroom/bathroom option showed how many homes would remain and the change from the current selection.
- Bedrooms allowed range selection (e.g. 2–4).

> **Trade-off:** More information makes an interface busier. Show data that helps decisions, not data that is merely noise.

## 4. Six Psychology Principles That Change Everything

### 4.1 Smart Defaults

Blank forms force users to make decisions before anything happens, creating decision fatigue. The guide cites a Columbia University jam study: 24 flavours produced a 3% purchase rate, while 6 flavours produced 30%.

The guide also notes that 70–90% of users never change defaults and often treat them as recommendations.

**Rule:** Pre-select the most common or sensible choice for each field. Do not make users think when a safe, useful default is already known.

**Apply it:** Pre-fill dates, times, guest counts and popular options. Show how many results the defaults return. Make the primary action reflect reality (“Search 12 available tables”).

### 4.2 Goal Gradient Effect

A car-wash loyalty-card study described in the guide found that customers given a 10-stamp card with 2 stamps already filled completed the remaining 8 washes at nearly twice the rate of customers given an 8-stamp empty card.

People move faster as completion feels closer.

**Rule:** Do not make users feel they are starting from nothing. Recognise genuine work already completed and show it as progress.

**Apply it:** If a user has already completed a real first step, count it. Reframe account creation as part of a journey rather than an isolated hurdle. Never fabricate progress.

### 4.3 Reciprocity

Products often ask for email, signup or payment before providing value. Reciprocity suggests giving genuine value first, then making the ask.

**Rule:** Give users something useful before asking them for something.

**Apply it:** Let users run an analysis, see a score or receive partial results before asking them to create an account. Offer a genuinely useful free portion.

### 4.4 IKEA Effect & Endowment Effect

People often value things they build themselves more than identical things made by someone else. A feeling of ownership can also increase perceived value.

**Rule:** Let users create or personalise something meaningful before an account wall, where practical.

**Apply it:** Allow users to choose a name, colour palette, card style, language or goals before signup. Preserve their work safely and explain what account creation enables.

### 4.5 Loss Aversion & Status Quo Bias

The guide describes research associated with Daniel Kahneman: losses can feel more powerful than equivalent gains.

**Rule:** When asking users to act, explain real consequences of inaction, not only possible benefits.

**Apply it:** Use real data to explain what could be lost, such as unsaved changes. Never invent losses, countdowns or threats to pressure users.

### 4.6 Contrast Effect

People evaluate information relative to what they saw immediately before. The same price can feel different depending on its comparison.

**Rule:** Do not show costs in isolation when a meaningful comparison would help understanding.

**Apply it:** Show totals, relative percentages, alternatives and context. Comparisons must be honest and must not hide the true cost.

## 5. Actionable Redesign Checklist

### Discovery / List Screens

- [ ] Are photos large enough to create desire, not just identification?
- [ ] Is there clear visual hierarchy?
- [ ] Are important filters and sort options visible?
- [ ] Does the screen show the scale of results?
- [ ] Can users switch between visual richness and fast comparison?
- [ ] Are category icons quiet enough not to compete with primary content?
- [ ] Does search explain what can be searched?

### Filter Experiences

- [ ] Do filters stay in context in a sheet or side panel?
- [ ] Can users see and adjust related criteria together?
- [ ] Does the primary action show a live result count?
- [ ] Do numeric ranges support both quick exploration and precise input?
- [ ] Are discrete options visible as chips rather than buried lists or steppers?
- [ ] Does each option reveal its impact on result count?
- [ ] Can the product translate real user constraints into useful values?

### Onboarding & Conversion

- [ ] Are safe, sensible defaults used?
- [ ] Does progress recognise genuine completed work?
- [ ] Do users receive real value before signup or payment?
- [ ] Can users personalise something before an account wall?
- [ ] Are real consequences explained without pressure?
- [ ] Are prices and costs presented with honest context?

### General Polish

- [ ] Consistent shape language and corner radii?
- [ ] Enough white space?
- [ ] Secondary information recedes behind primary content?
- [ ] Does every interactive element look and feel like a control?

## 6. Final Principles to Live By

1. **Users are not purely logical decision-makers.** Defaults feel like recommendations. The first number sets an anchor. Building something can create ownership. Real progress creates motivation.
2. **The goal is not merely to look simple.** Make decisions easier. Sometimes this means removing friction; sometimes it means showing more useful information.
3. **Appetite and emotion matter.** In visual discovery, imagery must be large enough to create desire, not just recognition.
4. **Context is everything.** Keep users oriented and show how current choices affect available options.
5. **When there is no single correct default, give users control.** Offer layout choices and flexible ranges.
6. **Progressive refinement beats one-shot perfection.** Ship, learn and improve.

## Application Note for Lucy

Use this guide as a design decision framework when redesigning Lucy. Apply each principle where it genuinely improves clarity, usability and user control.

Psychology must never be used to manipulate users into financial decisions, spending, account creation, excessive engagement or sharing personal information. Do not manufacture urgency, fabricate losses, invent progress, or make users feel guilty for skipping optional steps.

For financial features, present accurate costs, risks, balances and comparisons transparently. Smart defaults must be safe, explainable and easy to change. Progress indicators must reflect real progress.

The goal is to make Lucy easier to understand and use, not harder to leave.
