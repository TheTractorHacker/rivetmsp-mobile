# RivetMSP Android redesign: design

**Why:** the owner wants the app to look better; today's screens are stacks of same-weight grey boxes.

**Goal:** every Android screen matches the approved mockups (option B: navy header, white rounded cards). Approved 2026-12-25.

**The mockups are the spec.** 81 screens: https://claude.ai/artifact/CcknY8zkzukmek566gWFMG (private).
Local copy: `/home/sysadmin/rivetmsp-mobile-scratch/redesign-mockups/png/<Name>.png` (source in `../project/`).

**Non-goals:** new features, server or API changes, iOS (separate plan later), the home screen widget.

**Anti-goals:** a screen that looks right but loses a field, button or state the current screen has.

## Approaches
1. New shared components, then move screens over in groups. Consistent, reviewable in pieces. **Chosen.**
2. Change only theme colours and shapes. Cheap, but cannot produce the header or card layout.
3. Rewrite the UI layer. Matches exactly, but risks timer, offline and draft behaviour just fixed in 1.34/1.35.
OpenUI (thesysdev/openui) was considered and set aside: it renders model-generated UI, not fixed screens.

## Rules
- Mockup data is invented. Show what the app has today; never add a field the server does not send.
- Where a mockup and today's screen differ in content (not looks), keep today's content and report it to the owner.

## Calls made where the mockups are silent or wrong (owner may overrule)
- Header colour follows the chosen accent (table in the plan); Rivet Blue is the mockup's navy.
- The company logo stays in the Home header when the server provides one.
- The Alerts button stays in root headers, next to the bell (the Home mockup omits it).
- Client tabs keep their order and scroll to the selected one (the mockup moves it first).
- The running-timer bar is not drawn: it becomes a card above the bottom bar.
- The bottom bar becomes flat and white, as drawn, replacing the floating one.
