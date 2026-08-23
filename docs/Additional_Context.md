## Notes
 1. Does "passing" the approach cell require stepping over it mid-move, or does landing exactly on it also count?
- Landing on the Approach Cell directly counts as "passing" and it does not mean it is in the Home Stretch, it fulfills the criteria that it has passed the approach cell.

2. T-6: is "six units cumulatively" 6 total split across remaining pieces, or 6 each?
- 6 is divided by the amount of pieces moved, so 2 piece blockade -> 1 moves -> 1 divided by 6 -> 6 moved, 3 piece blockade -> 2 moves -> 6 divided by 2 -> 3 moved, 4 piece blockade -> 3 moves -> 3 divided by 6 -> 2 moved.

3. T-12: "next four rounds" — four global rounds, or four turns for that specific piece? Odd-roll halving rounds up or down?
- Basically 4 rolls for that player, not necessarily 4 global rounds.

4. Alpha/Beta/Gamma at 9th/27th/46th cell from yellow's approach — counted clockwise or counterclockwise?
- From yellow's approach cell counter clockwise.

5. Who chooses the piece "left behind" when a blockade is forced to break — is that the player's/strategy's choice, or a fixed convention (e.g. lowest piece number stays)? Each of your four player behaviors is deterministic, so this needs a rule too, not just "the player decides."
- Use a stack, what contributed to the blockade moves rather than random.

6. T-11 teleport to Base, interacting with T-9 — does a mystery-cell teleport to Base trigger the same full stat reset as being captured, or does it just relocate the piece while preserving its capture count/status effects?
- Teleport to Base trigger full stat reset.
