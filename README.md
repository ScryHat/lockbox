# The Lockbox

[Play The Lockbox](https://product17.github.io/lockbox/) or open
`docs/index.html` directly in a browser. The game uses plain JavaScript,
HTML Canvas and CSS. All graphics are drawn locally. There are no build steps,
network requests, external assets or Minecraft dependencies.

Set the pins from left to right. Tap the lock, click the button or press
Space while the white bar is in the green band. Timed rounds wait for Start.
The bar set into the lock's top plate drains as time passes, refills with bonuses, turns amber at
10 seconds and red at 5. The lower plate shows streak diamonds, pin progress,
bonus time and remaining misses. Browser controls sit below the lock.
Escape pauses or resumes. Changing difficulty resets the round.

| Difficulty | Pins | Seconds | Green band | Speed | Misses allowed | Pins lost |
| --- | ---: | ---: | --- | --- | ---: | ---: |
| Novice | 3 | Unlimited | 32–40% | 0.7× | Unlimited | 0 |
| Apprentice | 4 | 35 | 25–32% | 0.85× | 5 | 0 |
| Journeyman | 5 | 30 | 20–26% | 1× | 3 | 1 |
| Expert | 6 | 25 | 15–21% | 1.15× | 2 | 2 |
| Master | 7 | 20 | 12–17% | 1.3× | 0 | First miss ends play |
| Custom | 5 | Unlimited | Adjustable | Adjustable | Unlimited | 0 |

Timed rounds award one second for the brighter center and five seconds
for every three consecutive new pins. Misses clear the streak. Regaining
lost pins earns no bonus. Exceeding the miss allowance or running out of
time ends the round. Each preset varies target position, width, direction
and speed per pin. Custom keeps the original timing sliders.

Uncheck **Animated pick** to use the original artwork without restarting.
The original view is the default when your device requests reduced motion.

## Sharing

Send just `docs/index.html` for offline play. GitHub Pages serves `/docs`
from the `main` branch.
