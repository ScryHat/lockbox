# The Lockbox

[Play The Lockbox](https://product17.github.io/lockbox/) or open
`docs/index.html` directly in a browser. The game uses plain JavaScript,
HTML Canvas and CSS. All graphics are drawn locally. There are no build steps,
network requests, external assets or Minecraft dependencies.

Set the pins from left to right. Tap the lock, click the button or press
Space while the white bar is in the green band. The hanging teal button
below the lock changes from **Start** to **Set pin** and finally **Open**.
Untimed rounds start immediately.
The bar inside the lock above the pins drains as time passes, refills with bonuses, turns amber at
10 seconds and red at 5. The lower plate shows streak diamonds, pin progress,
bonus time and remaining misses. Browser controls sit below the lock.
Escape pauses or resumes. Changing difficulty resets the round.
After the final pin, select **Open** to leave the puzzle and preview a
sample chest inventory. **Play again** starts another round.

| Difficulty | Pins | Seconds | Green band | Speed | Misses allowed | Pins lost |
| --- | ---: | ---: | --- | --- | ---: | ---: |
| Novice | 3 | Unlimited | 32–40% | 1.4× | 5 | 0 |
| Apprentice | 4 | 35 | 25–32% | 1.65× | 4 | 0 |
| Journeyman | 5 | 30 | 20–26% | 1.9× | 3 | 1 |
| Expert | 6 | 25 | 15–21% | 2.15× | 2 | 2 |
| Master | 7 | 20 | 12–17% | 2.4× | 1 | 0 |
| Custom | 5 | Unlimited | Adjustable | Adjustable | Unlimited | 0 |

Timed rounds award one second for the brighter center and five seconds
for every three consecutive new pins. A gold +5s pops above the clock
when the streak pays out. Misses clear the streak. Regaining
lost pins earns no bonus. Exceeding the miss allowance or running out of
time ends the round. Each preset varies target position, width, direction
and speed per pin. Custom keeps the original timing sliders.

Uncheck **Animated pick** to use the original artwork without restarting.
The original view is the default when your device requests reduced motion.

## Sharing

Send just `docs/index.html` for offline play. GitHub Pages serves `/docs`
from the `main` branch.
