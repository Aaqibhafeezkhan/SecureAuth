# Accessibility verification checklist

Repeatable manual checks for the TOTP screen (issue #36). Run on a device
or emulator with an account configured unless a step says otherwise.

## TalkBack
- [ ] Focus the code: reads digit by digit ("Authenticator code 0 1 2 3 4 5"),
      leading zeros preserved.
- [ ] Focus the timer: reads seconds remaining; no per-second announcements
      while it counts down.
- [ ] Wait for the 30s rollover: exactly one "New authenticator code ..."
      announcement.
- [ ] Background the app (Home / switch apps), return via Recents: while
      backgrounded the code is hidden and its content description is reset
      to "No authenticator code available" / timer to "Code hidden" (no
      stale digits in the accessibility node); on return the current code
      and timer labels are restored.
- [ ] Delete the account: code reads as unavailable.

## Large font / display scaling
- [ ] Settings > Accessibility > Font size = Largest and Display size =
      Largest (or Developer options > Smallest width reduced).
- [ ] Reopen the app: the six-digit code, countdown timer, Copy Code and
      Delete buttons remain reachable by scrolling (text sizes are in `sp`
      inside a `ScrollView`), nothing is clipped off-screen or overlapping.
- [ ] With TalkBack on at Largest scaling, focus order still reaches the
      code first, then the timer, then the buttons.
- [ ] Reset Font size / Display size to default and confirm the layout
      returns to normal.
