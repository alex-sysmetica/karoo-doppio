<picture>
  <source media="(prefers-color-scheme: dark)" srcset="docs/images/readme-hero-dark.webp">
  <img src="docs/images/readme-hero-light.webp" width="880" alt="A double shot of data: Doppio for Karoo 3, two numbers in one data field. A bike computer with a map and four Doppio fields stands beside Doppio's icon, a glass of espresso in front of a mountain. Above them a cyclist rides towards a café, with a city further on.">
</picture>

# Karoo Doppio

**Doppio is a free extension for the [Hammerhead Karoo 3](https://www.hammerhead.io/) that puts two numbers in one data field.** Your speed with your average. Your arrival time with the sunset. Fewer pages to swipe through, and your eyes are back on the road sooner.

*Doppio* is Italian for double, and how you order two shots of espresso in one cup.

[doppiocycling.com](https://doppiocycling.com) · [Download](#-download) · [What it does](#-two-numbers-one-field) · [House blends](#-house-blends-each-with-a-reason) · [Set it up](#-set-it-up) · [What's next](#-whats-next) · [Help build it](#-help-build-doppio)

<br>

## 📲 Download

Free, and for the Karoo 3 only. All it takes is your phone with Hammerhead's Companion app. Have the Karoo on Wi-Fi, with no ride recording.

<p><a href="../../releases/latest"><picture>
  <source media="(prefers-color-scheme: dark)" srcset="docs/images/readme-button-dark.webp">
  <img src="docs/images/readme-button-light.webp" width="300" alt="Download for Karoo 3">
</picture></a></p>

1. Open the [latest release](../../releases/latest) in your phone's browser and find `doppio.apk`. That one file is all of Doppio.
2. Press and hold it, then share the link with the Companion app.
3. An install screen opens on your Karoo. Confirm it there.

That's it. Now [set it up](#-set-it-up).

At a computer, with adb: `adb install doppio.apk`.

<br>

## ✨ Two numbers, one field

A ride page on the Karoo is made of data fields, and most of them show one number. A Doppio field shows two that belong together. The main one stays big. The second one rides along beside it.

<picture>
  <source media="(prefers-color-scheme: dark)" srcset="docs/images/readme-field-dark.webp">
  <img src="docs/images/readme-field-light.webp" width="880" alt="One Doppio field with its parts named. The main value is 27.8, your speed right now. The second value is 21.5, your average, smaller and grey beside it. Each has an icon at the top left, and the name, Speed, is at the top right.">
</picture>

- **Ten fields to fill.** Blend 1 to Blend 10. Use as many as you like, next to the Karoo's own.
- **80 values to pick from.** Speed, power, heart rate, climbs, laps, the next café, the sunset, the battery. Your sensors stay paired with the Karoo. Follow a route, and you also see how far the finish is and when you'll be there.
- **Native design.** Same lettering, same lines, same light and dark as the Karoo's own fields. You'd think it came with the Karoo.
- **Read the icon, skip the label.** Every value has an icon. The shape says what it is, the small mark says which one: a double arrow is the average, an arrow up the maximum.
- **One number is enough?** Leave the second one out. A single shot wears the same style and colour as its neighbours.

<br>

## ☕ House blends, each with a reason

A house blend is a pair picked for you, ready to pour. There are 44, and each answers something you really ask yourself on a ride.

<picture>
  <source media="(prefers-color-scheme: dark)" srcset="docs/images/readme-blends-dark.webp">
  <img src="docs/images/readme-blends-light.webp" width="880" alt="Four house blends and what they answer. ETA with sunset: do I need the lights? To POI with the ascent on the way: a hill before the coffee? Ascent remaining with the distance to the top: is this the last climb? Time to destination with battery left: will the battery make it?">
</picture>

Names get short on a field: *To climb* is the ascent remaining, *Arrive in* the time to destination.

Pour a blend into a field, then swap either half if you know better. Or brew your own from the 80 values, in the order you like. Only the zones, heart rate and power, always ride second.

<details>
<summary><b>All 44 house blends</b></summary>

**🚴 Speed**

| Main value | Second value | What it shows |
|---|---|---|
| Speed | Avg speed | Now against the whole ride |
| Lap avg speed | Avg speed | This lap against the whole ride |
| Lap avg speed | Last lap speed | This lap against the last one |
| Speed | Max speed | Now, and the ride’s top speed |

**⚡ Power**

| Main value | Second value | What it shows |
|---|---|---|
| 3s power | Avg power | Now against the whole ride |
| 3s power | Power zone | Power with its zone |
| 3s power | W/kg | Power to weight |
| Lap avg power | Last lap power | This lap against the last one |
| 10s power | Lap avg power | A steadier now against the lap |
| Power | Max power | Now, and the ride’s peak |
| 3s power | Target power | On target? In a workout |

**❤️ Heart rate**

| Main value | Second value | What it shows |
|---|---|---|
| Heart rate | Avg HR | Now against the whole ride |
| Heart rate | HR zone | Heart rate with its zone |
| Lap avg HR | Last lap HR | This lap against the last one |
| Heart rate | Target HR | On target? In a workout |

**🔄 Cadence**

| Main value | Second value | What it shows |
|---|---|---|
| Cadence | Avg cadence | Now against the whole ride |

**⛰️ Climb**

| Main value | Second value | What it shows |
|---|---|---|
| Ascent remaining | Ascent | Still to climb, and climbed so far |
| Ascent remaining | To top | The day’s climbing left, and this climb’s top |
| Ascent remaining | Descent remaining | Climbing and descending left on the route |
| To top | Height to top | What is left of this climb |
| To top | ETA at top | This climb’s top, and when you reach it |
| Grade | To top | How steep, and how far to the top |
| Grade | VAM | How steep, and how fast you climb |
| Elevation | Ascent | Where you are, and what you climbed |

**🗺️ Trip**

| Main value | Second value | What it shows |
|---|---|---|
| Distance | To destination | Done, and still to ride |
| To destination | Distance | Still to ride, and done |
| To destination | ETA | Still to ride, and when you get there |

**📍 POI, a point of interest on your route**

| Main value | Second value | What it shows |
|---|---|---|
| To POI | ETA at POI | The next stop, and when you reach it |
| To POI | Time to POI | The next stop: how far, and how long |
| To POI | Ascent to POI | The next stop, and the climbing on the way |
| Ascent to POI | Descent to POI | Up and down to the next stop |
| Ascent to POI | Ascent remaining | Climbing to the next stop, and to the finish |
| To POI | To destination | The next stop, and the finish |
| Time to POI | Time to destination | The next stop and the finish, in time |

**⏱️ Time**

| Main value | Second value | What it shows |
|---|---|---|
| Lap time | Ride time | This lap and the whole ride |
| Lap time | Last lap time | This lap against the last one |
| Total time | Time to destination | Out so far, and still to ride |
| Total time | Paused time | Out so far, and how long stopped |
| ETA | Sunset | Home before dark? |
| Time to sunset | Time to destination | Daylight left against riding left |
| Interval time left | Interval | In a workout: this rep, and which one |

**🔋 Battery**

| Main value | Second value | What it shows |
|---|---|---|
| Battery | Battery left | How full, and how many hours it lasts |
| Battery | Drain | How full, and how fast it empties |
| Time to destination | Battery left | Will the Karoo last to the finish? |

</details>

<details>
<summary><b>All 80 values, in 11 groups</b></summary>

| Group | Values |
|---|---|
| 🚴 Speed | Speed, Avg speed, Max speed |
| ⚡ Power | Power, 3s power, 10s power, Avg power, Max power, W/kg, Power zone |
| ❤️ Heart rate | Heart rate, Avg HR, HR zone |
| 🔄 Cadence | Cadence, Avg cadence |
| ⛰️ Climb | Grade, Grade to top, Climb height, Time to top, ETA at top, Elevation, Ascent, Ascent remaining, Descent remaining, To top, Height to top, VAM |
| 📏 Distance | Distance |
| ⏱️ Time | Ride time, Total time, Paused time, Time of day, Sunrise, Sunset, Time to sunrise, Time to sunset |
| 🧭 Navigation | To destination, Time to destination, ETA, To POI, Time to POI, ETA at POI, Ascent to POI, Descent to POI |
| 🔋 Battery | Battery, Battery left, Drain |
| 🏋️ Workout | Target power, Target HR, Interval time left, Interval |
| 🏁 Lap | Lap avg speed, Lap max speed, Last lap speed, Lap avg power, Lap max power, Lap NP, Lap W/kg, Last lap power, Last lap NP, Last lap W/kg, Lap avg HR, Lap max HR, Last lap HR, Lap avg cadence, Lap max cadence, Last lap cadence, Lap VAM, Lap ascent, Lap descent, Lap min elevation, Lap max elevation, Lap avg elevation, Last lap ascent, Last lap descent, Lap distance, Last lap distance, Lap time, Last lap time, Lap number |

</details>

<br>

## 🎨 However you take it

Two styles and twelve colours, with six presets if you'd rather ride than fiddle. One choice dresses all ten fields, so they always match.

<picture>
  <source media="(prefers-color-scheme: dark)" srcset="docs/images/readme-style-dark.webp">
  <img src="docs/images/readme-style-light.webp" width="880" alt="The two styles, each with speed 27.8 and average speed 21.5. Baseline: one beside the other. Header: one above the other. Under them the twelve colours as dots.">
</picture>

- **Two ways to pour.** *Baseline* sets the second value beside the main one. *Header* tucks it under the name, above the main one.
- **In your colours.** Twelve of them, to go with your kit. Heart rate and power zones can wear yours too, or the scale you know from the Karoo.
- **As strong as you like.** The second value small or large, both values slim or bold.
- **The big number stays big.** When a ride gets long, the second value gives up its decimals to leave the main one room.

**Light roast, dark roast.** Your fields follow the Karoo's ride page, and every colour comes twice: a deep one for the sun, and a bright one that glows on black.

<img src="docs/images/readme-day.webp" width="880" alt="A row of three fields on a ride page, light on one side and dark on the other: total time, power and distance, each with a second value.">

<br>

## 📱 The app matters too

You set it all up on the Karoo itself, in an app that looks and works like the rest of it. Less of a chore, more like picking your coffee.

<picture>
  <source media="(prefers-color-scheme: dark)" srcset="docs/images/readme-app-dark.webp">
  <img src="docs/images/readme-app-light.webp" width="880" alt="Three pages of the app: Fields, a list of the ten fields. Home, with a cyclist riding towards a café and the rows Fields, Style and Settings. And Blend 1, where you pick a house blend, a main value, a second value and what a tap does.">
</picture>

- **Buttons or touch.** Gloves on, rain on the screen? The buttons reach every setting.
- **What you see is what you ride.** The previews are drawn by the same code that draws your fields on the ride.
- **A tap can do something.** You choose what, field by field: change what's in it, change how it looks, or ring the bell.
- **Talks like a café, in five languages.** English, Deutsch (German), Polski (Polish), Українська (Ukrainian) and 日本語 (Japanese).

<br>

## 🚲 Set it up

With pictures, and an example for a long day: [Set up your first data field, step by step](https://doppiocycling.com/blog/set-up-data-fields).

### Put a field on a ride page

1. On the Karoo, open Profiles, then a profile and a data page.
2. Tap the field you want to swap.
3. Choose Doppio, then one of its ten fields, Blend 1 to Blend 10.

### Fill it

1. Open Apps, then Extensions, and press **OPEN** next to Doppio. The first time, it shows you round and helps you pick a style.
2. Go to Fields.
3. Pick the field you added.
4. Pour a house blend, or choose a main value and a second one.

In a hurry? Tap the empty field on your ride page. It opens its own page in Doppio.

### Update or remove

The Karoo shows one card for each new release. It leads to Doppio's page on the Karoo, where **UPDATE** installs it. Do that after the ride, not during it. Rather not see the cards? Switch off Update notices in Doppio's Settings.

That page is always there: open Apps, then Extensions, and tap Doppio. Not your cup? **Uninstall** is on it too. No hard feelings.

<br>

## 🆕 What's new

### 1.0.0 • Foundation

- **Ten fields to fill.** Put them on any ride page, in between the Karoo's own.
- **44 house blends.** Ready to pour, or a start for your own.
- **Two styles, twelve colours.** Baseline or Header, in the colour of your kit.
- **Five languages.** English, German, Polish, Ukrainian and Japanese.

[![All releases](https://img.shields.io/badge/All_releases-%E2%86%92-129A5E?style=for-the-badge&labelColor=000000)](CHANGELOG.md)

<br>

## 🔜 What's next

No dates, just what's being made.

- Wind: how strong, and from where
- AXS gears, as a ratio
- Tyre pressure, and more of the Karoo's own values
- Route graphs
- Fields that switch by themselves: ascent to descent, sunrise to sunset
- Dark mode for the app
- Faster still, with smoother animations
- Plugins
- Companion iOS app

**Your order?** Which number do you keep looking for on a ride? [Open an issue](../../issues/new/choose) and order it.

<br>

---

## 🔩 How it's made

By a team of one, and Claude. Hi, I'm Alex, and Doppio is my gift to the people I share the road with. I decide what it should be, on the screen and under it, review the code and test it on a real Karoo 3. Claude, Anthropic's AI, writes the code, draws the pictures, translates the app and runs the tests.

A number makes five stops on its way to your handlebar. The **Karoo** reads the sensor. The **hub** asks for each number once, however many fields want it. The **order** adds your setup: which pair, which style, how large the field is. The **engine** decides where everything goes. The **painter** draws it.

The code is Kotlin, in eight parts:

| Part | What it does | |
|---|---|---|
| [`app`](app) | Starts it all and puts it together | Android |
| [`app-core`](app-core) | The engine: values, house blends, layout and texts | Plain Kotlin |
| [`app-shell`](app-shell) | The app's pages, as plain data | Plain Kotlin |
| [`app-field`](app-field) | The painter: draws the fields | Android |
| [`karoo-doppio-ui`](karoo-doppio-ui) | Buttons, focus and lists, as plain rules | Plain Kotlin |
| [`karoo-doppio-ui-android`](karoo-doppio-ui-android) | The same, on the Karoo's screen | Android |
| [`karoo-doppio-kit`](karoo-doppio-kit) | Paces the fields, keeps the log and checks for updates | Android |
| [`karoo-ext`](karoo-ext) | Hammerhead's own library, the way into the Karoo | Android |

The plain Kotlin parts hold most of Doppio's own code. They have never heard of Android, so a laptop can test them: every house blend, in every size a ride page has.

<br>

## 🧰 Help build Doppio

- 🐞 **Found a bug?** [Open an issue](../../issues/new/choose) from its template, or let your AI assistant write it with the [`doppio-issue`](.claude/skills/doppio-issue/SKILL.md) skill. An issue without either is closed without review: [how to write one](CONTRIBUTING.md#-report-an-issue).
- 💡 **Have an idea?** [Open an issue](../../issues/new/choose) first, in the same way, so it is agreed before anyone writes code.
- 🔀 **Want to help build it?** Open a pull request into `main` that links its issue, with a description from its template or from the [`doppio-pull-request`](.claude/skills/doppio-pull-request/SKILL.md) skill. One without either is closed without review.

📖 Read the [full guide](CONTRIBUTING.md) before you start: the rules for branches, commits and pull requests, and the check to run on your machine.

<br>

## 🔒 Privacy

No account, no ads, no tracking. The only thing Doppio sends is an update check to GitHub, and you can switch it off in Settings.

<br>

## 👨🏻‍💻 Credits

- Built on Hammerhead's [karoo-ext](https://github.com/hammerheadnav/karoo-ext) SDK.
- The native look of [karoo-mountaineer](https://github.com/Dubadai/karoo-mountaineer) and [karoo-betterintervals](https://github.com/Dubadai/karoo-betterintervals) set the bar.
- The map in the top picture: © [OpenStreetMap](https://www.openstreetmap.org/copyright) contributors.

<br>

## 🏷️ Not affiliated

Doppio is an independent project. It is not affiliated with Hammerhead or SRAM. Karoo, Hammerhead and AXS are trademarks of SRAM.

<br>

## 📄 Licence

Doppio's own code is open: you can read it, use it, change it and share it for any noncommercial purpose, under the [PolyForm Noncommercial License 1.0.0](LICENSE). Selling it, or any other commercial use, needs the copyright holder's permission. Hammerhead's karoo-ext SDK, which Doppio carries as the `:karoo-ext` module, keeps its own Apache License 2.0. [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md) lists every third-party part and its licence.
