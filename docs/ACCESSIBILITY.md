# Accessibility audit

Run before every release. The app targets WCAG 2.1 AA for the flows below, and the two
system settings that matter most — TalkBack and large font — are checked on a physical
device, not only on the emulator.

## What is in place

| Area | Behaviour |
| --- | --- |
| Review cards | `ReviewCard` merges its descendants into one node and exposes a spoken summary: reviewer, rating out of five, and status (needs attention / handled / replied / low rating / new). |
| Rating stars | `RatingStars` sets a content description on the row, so the five star icons are not read one by one. |
| Source chips | Google and Facebook are labelled by text ("Google", "Recommended"), never by colour alone. |
| Bottom navigation | Each destination has a visible text label; the icon is decorative. |
| Inbox celebration | `CelebrationState` announces its title and message once through semantics instead of animating silently, and respects reduced motion. |
| Haptics | Every haptic call is best effort; a device without haptics does nothing and nothing is blocked. |
| Touch targets | All `IconButton`s and chips are at least 48 dp. |
| Colour contrast | Text uses `onSurface`/`onSurfaceVariant` on `surface`/`surfaceContainerLow` tokens, which clear 4.5:1 in both themes. Status is never colour-only. |

## TalkBack checklist

- [ ] The bottom navigation reads "Home", "Inbox", "Settings" and announces the selected tab.
- [ ] Opening the inbox reads the connection banner (if offline), the search field, the filter chips, then each review as one summary node.
- [ ] Swiping a review reads "handled" through the swipe-to-dismiss background label.
- [ ] Opening a review reads the reviewer, rating, date, location, comment and the reply status.
- [ ] Sending a reply announces progress ("Sending") and then the success state.
- [ ] Deleting an account announces the confirmation dialog title, message and both actions.
- [ ] The inbox-zero celebration is announced exactly once when the last review is handled.

## Large font checklist (1.3x and 2.0x)

- [ ] No text is clipped in the inbox subtitle, review cards, the reply action bar, the
      accounts list, the billing plans or the settings rows.
- [ ] The reply button keeps a 56 dp minimum height and grows with its label.
- [ ] Filter chips scroll horizontally instead of overflowing.
- [ ] The delete-account dialog remains scrollable at 2.0x.
- [ ] The weekly summary and quiet-hours rows wrap rather than truncate.

## Reduced motion

`ReviewHubMotion.prefersReducedMotion` is true when accessibility services are enabled and
touch exploration is on. `CelebrationState`, `Skeleton`, `CountUpNumber`, `RatingTrendChart`
and `TypingRevealText` all short-circuit their animations in that case.
