<picture>
  <source media="(prefers-color-scheme: dark)" srcset="docs/images/readme-hero-dark.webp">
  <img src="docs/images/readme-hero-light.webp" width="880" alt="A double shot of data: Doppio for Karoo 3. Get more out of your Karoo. A bike computer with a map and four Doppio fields, one of them with a bar of heart rate zones, stands beside Doppio's icon, a glass of espresso in front of a mountain. Above them a cyclist rides past a café towards Warsaw, with its towers and the fountain with its mermaid.">
</picture>

# Karoo Doppio

**Doppio is a free extension for the [Hammerhead Karoo 3](https://www.hammerhead.io/) that puts two numbers in one data field.** Your speed with your average. Your arrival time with the sunset. Or six numbers in one wide field. Fewer pages to swipe through, and your eyes are back on the road sooner.

*Doppio* is Italian for double, and how you order two shots of espresso in one cup.

[doppiocycling.com](https://doppiocycling.com) · [Download](#-download) · [What it does](#-two-numbers-one-field) · [House blends](#-house-blends-each-with-a-reason) · [Specialty fields](#-specialty-fields) · [Set it up](#-set-it-up) · [What's new](#-whats-new) · [What's next](#-whats-next) · [Help build it](#-help-build-doppio)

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

- **Twenty fields to fill.** Fifteen are called Blend and show two values each. Five are [specialty fields](#-specialty-fields) and do more. Use as many as you like, next to the Karoo's own.
- **89 values to pick from.** Speed, power, heart rate, climbs, laps, the next café, the sunset, the battery. Your sensors stay paired with the Karoo. Follow a route, and you also see how far the finish is and when you'll be there.
- **Native design.** Same lettering, same lines, same light and dark as the Karoo's own fields. You'd think it came with the Karoo.
- **Read the icon, skip the label.** Every value has an icon. The shape says what it is, the small mark says which one: a double arrow is the average, an arrow up the maximum.
- **One number is enough?** Leave the second one out. A single shot wears the same style and colour as its neighbours.

<br>

## ☕ House blends, each with a reason

A house blend is a pair picked for you, ready to pour. There are 48, and each answers something you really ask yourself on a ride.

<picture>
  <source media="(prefers-color-scheme: dark)" srcset="docs/images/readme-blends-dark.webp">
  <img src="docs/images/readme-blends-light.webp" width="880" alt="Four house blends and what they answer. ETA with sunset: do I need the lights? To POI with the climb on the way: a hill before the coffee? What is left to climb, with the distance to the top: is this the last climb? Time to destination with battery left: will the battery make it?">
</picture>

Names get short on a field: *To climb* is the climbing left on your route, *Arrive in* the time to destination.

Pour a house blend into a field, then swap either half if you know better. Or brew your own from the 89 values, in the order you like. Only the zones, heart rate and power, always ride second.

<details>
<summary><b>All 48 house blends</b></summary>

🔁 [switches by itself](#-fields-that-switch-by-themselves).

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
| 10s power | Lap avg power | Steadier power against the lap |
| Power | Max power | Now, and the ride’s peak |
| 3s power | Target power | In a workout: are you on target? |

**❤️ Heart rate**

| Main value | Second value | What it shows |
|---|---|---|
| Heart rate | Avg HR | Now against the whole ride |
| Heart rate | HR zone | Heart rate with its zone |
| Lap avg HR | Last lap HR | This lap against the last one |
| Heart rate | Target HR | In a workout: are you on target? |

**🔄 Cadence**

| Main value | Second value | What it shows |
|---|---|---|
| Cadence | Avg cadence | Now against the whole ride |
| Lap avg cadence | Last lap cadence | This lap against the last one |

**⛰️ Climb**

| Main value | Second value | What it shows |
|---|---|---|
| Climb / descend to destination 🔁 | Ascent | Climb or descent left, and climbed so far |
| Climb / descend to destination 🔁 | To top | Climb or descent left, and this climb’s top |
| Ascent remaining | Ascent | Still to climb, and climbed so far |
| Climb number | Ascent remaining | Which climb it is, and what is left to climb |
| To top | Climb number | This climb’s top, and which climb it is |
| To top | Height to top | What is left of this climb |
| To top | ETA at top | This climb’s top, and when you reach it |
| Grade | To top | How steep, and how far to the top |
| Grade | Grade to top | How steep now, and how steep to the top |
| Grade | Climb number | How steep, and which climb it is |
| Grade | VAM | How steep, and how fast you climb |
| Speed | Climb avg speed | Now against the whole climb |

**🗺️ Trip**

| Main value | Second value | What it shows |
|---|---|---|
| Distance | To destination | Done, and still to ride |
| To destination | ETA | Still to ride, and when you get there |

**📍 POI, a point of interest on your route**

| Main value | Second value | What it shows |
|---|---|---|
| To POI / destination 🔁 | Distance | To the stop or the finish, and done |
| To POI | ETA at POI | The next stop, and when you reach it |
| To POI | Time to POI | The next stop: how far, and how long |
| To POI | Climb / descend to POI 🔁 | The next stop, and the climb or descent there |
| Climb / descend to POI 🔁 | Climb / descend to destination 🔁 | Climb or descent to the stop, and to the finish |
| To POI | To destination | The next stop, and the finish |
| Time to POI | Time to destination | The next stop and the finish, in time |

**⏱️ Time**

| Main value | Second value | What it shows |
|---|---|---|
| Lap time | Ride time | This lap and the whole ride |
| Lap time | Last lap time | This lap against the last one |
| Total time | Time to destination | Out so far, and still to ride |
| Total time | Paused time | Out so far, and how long stopped |
| ETA | Sunset / sunrise 🔁 | Home in daylight? |
| To sunset / sunrise 🔁 | Time to destination | Enough daylight to reach the finish? |
| Interval time left | Interval | Time left in this rep, and which one |

**🔋 Battery**

| Main value | Second value | What it shows |
|---|---|---|
| Battery | Battery left | How full, and how many hours it lasts |
| Battery | Drain | How full, and how fast it empties |
| Time to destination | Battery left | Will the Karoo last to the finish? |

</details>

<details>
<summary><b>All 89 values, in 11 groups</b></summary>

🔁 [switches by itself](#-fields-that-switch-by-themselves).

| Group | Values |
|---|---|
| 🚴 Speed | Speed, Avg speed, Max speed |
| ⚡ Power | Power, 3s power, 10s power, Avg power, Max power, NP, W/kg, Power zone |
| ❤️ Heart rate | Heart rate, Avg HR, HR zone |
| 🔄 Cadence | Cadence, Avg cadence |
| ⛰️ Climb | Grade, Grade to top, Climb height, Time to top, ETA at top, Elevation, Ascent, Climb / descend to destination 🔁, Ascent remaining, Descent remaining, To top, Height to top, Climb number, VAM, Climb avg speed |
| 📏 Distance | Distance |
| ⏱️ Time | Ride time, Total time, Paused time, Time of day, Sunset / sunrise 🔁, To sunset / sunrise 🔁, Sunrise, Sunset, Time to sunrise, Time to sunset |
| 🧭 Navigation | To POI / destination 🔁, To destination, Time to destination, ETA, To POI, Time to POI, ETA at POI, Climb / descend to POI / destination 🔁, Climb / descend to POI 🔁, Ascent to POI, Descent to POI |
| 🔋 Battery | Battery, Battery left, Drain |
| 🏋️ Workout | Target power, Target HR, Interval time left, Interval |
| 🏁 Lap | Lap avg speed, Lap max speed, Last lap speed, Lap avg power, Lap max power, Lap NP, Lap W/kg, Last lap power, Last lap NP, Last lap W/kg, Lap avg HR, Lap max HR, Last lap HR, Lap avg cadence, Lap max cadence, Last lap cadence, Lap VAM, Lap ascent, Lap descent, Lap min elevation, Lap max elevation, Lap avg elevation, Last lap ascent, Last lap descent, Lap distance, Last lap distance, Lap time, Last lap time, Lap number |

</details>

<br>

## 🔁 Fields that switch by themselves

Some numbers are only useful until something happens. At the top of the last climb there's nothing left to climb, so the field shows the descent. After the last café, the distance to it becomes the distance to your destination. And after sunset you'll want to know about the sunrise.

<picture>
  <source media="(prefers-color-scheme: dark)" srcset="docs/images/readme-switch-dark.webp">
  <img src="docs/images/readme-switch-light.webp" width="880" alt="Three fields before and after they switch. Over the top: 640 metres left to climb become 780 metres left to descend. After the café: 12.4 kilometres to the next point of interest become 40.3 to the destination. After sunset: sunset at 19:42 becomes sunrise at 06:24.">
</picture>

Seven house blends do it. In the app, look for the tag *Auto-switch*. Want only the sunset, or only the climbing? Those values are in the list too.

<br>

## ⭐ Specialty fields

Five of the twenty fields do more than show a pair. Each can be Heart rate, Power or a Trio.

<picture>
  <source media="(prefers-color-scheme: dark)" srcset="docs/images/readme-specialty-dark.webp">
  <img src="docs/images/readme-specialty-light.webp" width="880" alt="The three specialty fields. Heart rate: 152 now, 141 on average, in zone 3 of 5. Power over 3 seconds: 232, 198 on average, in zone 3 of 7. And a Trio, one wide field with three pairs: distance with what is left, the climbing left with the climbing done, and the arrival time with the sunset.">
</picture>

- **Heart rate and Power.** The number now, its average, and a bar of your zones. The bar fills up as you go, so you see how far into a zone you are. For Power, pick the number of right now or a calmer one, the average over 3 or 10 seconds.
- **Trio.** Three pairs side by side, in one field as wide as your screen. Six numbers take one row, and the rest of the page is free for something else.
- **Ten ready Trios.** For a workout, a long climb or the way home. You find them under House blend on the page of the Trio. Or pick the three pairs yourself.

<details>
<summary><b>All ten ready Trios</b></summary>

🔁 [switches by itself](#-fields-that-switch-by-themselves).

| Trio | Left | Middle | Right |
|---|---|---|---|
| Everyday | 3s power + Avg power | Speed + Avg speed | Heart rate + Avg HR |
| Without a power meter | Heart rate + Avg HR | Speed + Avg speed | Cadence + Avg cadence |
| In the zones | Heart rate + HR zone | Speed + Avg speed | 3s power + Power zone |
| Workout | 3s power + Target power | Interval time left + Interval | Heart rate + Avg HR |
| Lap by lap | Lap avg power + Last lap power | Lap time + Last lap time | Lap avg HR + Last lap HR |
| On the climb | Grade + Grade to top | To top + Height to top | 3s power + W/kg |
| Climbing day | Climb / descend to destination 🔁 + Ascent | Grade + To top | Heart rate + HR zone |
| The route | Distance + To destination | Speed + Avg speed | Total time + Time to destination |
| Next stop | To POI + To destination | Time to POI + Time to destination | Climb / descend to POI 🔁 + Climb / descend to destination 🔁 |
| Home before dark | ETA + Sunset / sunrise 🔁 | To destination + Distance | Battery + Battery left |

</details>

### ⚡ A power bar in the colour of your zone

<picture>
  <source media="(prefers-color-scheme: dark)" srcset="docs/images/readme-power-bar-dark.webp">
  <img src="docs/images/readme-power-bar-light.webp" width="880" alt="The Power field on a ride. The watts go up and down, and a bar with seven parts fills up with them, from light green in zone 1 over yellow and orange to purple in zone 7. The average, 198, stands beside the watts.">
</picture>

On the field's page, under Zone colours, pick **Karoo**. All that's filled then takes the colour of the zone you're in, the one you know from the Karoo's own fields. The bar for heart rate does it, too. Or stay with the colour of your jersey.

A bar along the edge of the screen is more your thing? [How do I get a power bar on the Karoo?](https://doppiocycling.com/blog/karoo-power-bar) has both ways, step by step.

<br>

## 🧗 Room in the drawer

The Karoo has a climb drawer and a lap drawer that slide over your ride page. All your Doppio fields work there too, and take on the colour of the drawer.

<img src="docs/images/readme-drawer.webp" width="880" alt="Doppio's fields in the blue of the climb drawer. A Trio with power, speed and heart rate. Under it, 2.4 kilometres and 186 metres up to the top, and a grade of 7.4 percent on climb 3 of 8.">

In the page editor they don't have that colour yet. On a ride they do.

<br>

## 🎨 However you take it

Two styles and twelve colours, with six presets if you'd rather ride than fiddle. One choice dresses all your fields, so they go together.

<picture>
  <source media="(prefers-color-scheme: dark)" srcset="docs/images/readme-style-dark.webp">
  <img src="docs/images/readme-style-light.webp" width="880" alt="The two styles, each with speed 27.8 and average speed 21.5. Baseline: one beside the other. Header: one above the other. Under them the twelve colours as dots.">
</picture>

- **Two ways to pour.** *Baseline* sets the second value beside the main one. *Header* tucks it under the name, above the main one.
- **In your colours.** Twelve of them, to go with your kit. Heart rate and power zones can wear yours too, or the Karoo's own zone colours.
- **Let one field stand out.** Any field can have a style of its own.
- **As strong as you like.** The second value small or large, both values slim or bold.
- **The big number stays big.** When a ride gets long, the second value gives up its decimals to leave the main one room.

**Light roast, dark roast.** Your fields follow the Karoo's ride page, and every colour comes twice: a deep one for the sun, and a bright one that glows on black.

<img src="docs/images/readme-day.webp" width="880" alt="A row of three fields on a ride page, light on one side and dark on the other: total time with the time paused, heart rate with a zone bar, and distance with what is left.">

<br>

## 📱 The app matters too

You set it all up on the Karoo itself, in an app that looks and works like the rest of it. Less of a chore, more like picking your coffee.

<picture>
  <source media="(prefers-color-scheme: dark)" srcset="docs/images/readme-app-dark.webp">
  <img src="docs/images/readme-app-light.webp" width="880" alt="Three pages of the app: Fields, a list of the blends. Home, with a cyclist riding towards a café and the rows Fields, Specialty fields, Style and Settings. And Blend 1, where you pick a house blend, a main value and a second value.">
</picture>

- **Buttons or touch.** Gloves on, rain on the screen? The buttons reach every setting.
- **What you see is what you ride.** The previews are drawn by the same code that draws your fields on the ride.
- **Light or dark.** The app goes dark with your ride pages, and after sunset when no ride is active. Or keep it always light, or always dark.
- **A tap can do something.** Open its settings, ring a bell, take a screenshot or record a video of your ride page: you choose what, field by field, with a default for the rest.
- **Barista or mechanic.** Doppio talks like a café. Too much coffee? The mechanic keeps it plain, and calls a house blend a *Ready-made pair*.
- **Seven languages.** English, Deutsch (German), Français (French), Italiano (Italian), Polski (Polish), Українська (Ukrainian) and 日本語 (Japanese).

<br>

## 🚲 Set it up

With pictures, and an example for a long day: [Set up your first data field, step by step](https://doppiocycling.com/blog/set-up-data-fields).

### Put a field on a ride page

1. On the Karoo, open Profiles, then a profile and a data page.
2. Tap the field you want to swap.
3. Choose Doppio, then one of its fields: Blend 1 to 15, or Specialty 1 to 5.

### Fill it

1. Open Apps, then Extensions, and press **OPEN** next to Doppio. The first time, it shows you round and helps you pick a style.
2. Go to Fields, or to Specialty fields.
3. Pick the field you added.
4. In a blend, pour a house blend or choose the values yourself. In a specialty field, first pick Heart rate, Power or a Trio.

In a hurry? Tap the empty field on your ride page. It opens its own page in Doppio.

### Take a screenshot or a video

1. In Doppio, open a field, then **On tap**. Choose Take a screenshot or Record a video.
2. On the ride page, tap that field. A little camera marks where.
3. This first tap of a ride only asks. Android wants to know: *Start recording or casting with Doppio?* It uses the same words for a single picture. Press **Start now**.
4. From the next tap on, every tap captures at once. A tick on the field and a short beep tell you it is saved. A second tap stops a video sooner.

Tap once before you set off, and the question is behind you.

Android's text mentions passwords and payment details, as it does for every app that can record a screen. Doppio captures only when you tap, and it records no sound.

Pressed **Cancel**? The field shows a yellow triangle. Tap it, and Android asks again.

All your captures are on Doppio's Home page, under **Screenshots**. A QR code there takes them to your phone.

### Update or remove

The Karoo shows one card for each new release. It leads to Doppio's page on the Karoo, where **UPDATE** installs it. Do that after the ride, not during it. Rather not see the cards? Switch off Update notices in Doppio's Settings.

That page is always there: open Apps, then Extensions, and tap Doppio. Not your cup? **Uninstall** is on it too. No hard feelings.

<br>

## 🆕 What's new

### 1.1.1 • Extra bolts after assembly

- **Zones in the setup.** The first setup now has all the zone settings, with the large zone bar to try them on.
- **The introduction in Polish.** On the second page, the title no longer covers the text below it.

### 1.1.0 • Mechanic notes

- **Twenty fields.** Fifteen blends instead of ten, and five specialty fields. Each of those can be Heart rate, Power or a Trio.
- **Heart rate and Power.** Now, average and your zone, in one field.
- **Trio.** Three pairs side by side, six numbers in one wide field.
- **Zones as a bar.** It shows how far into a zone you are.
- **Fields that switch by themselves.** Climb to descent, sunset to sunrise, the last café to your destination.
- **Climb and lap drawers.** Your fields work in both.
- **48 house blends, 89 values.** New: normalised power (NP) for the whole ride, which climb you're on, and your average speed on it.
- **A style for one field.** The others keep theirs.
- **A dark app.** With your ride pages, after sunset, or always.
- **More to tap for.** A better bell in eight steps, screenshots and videos.
- **Barista or mechanic.** Doppio talks like a café, or keeps it plain.
- **Seven languages.** French and Italian are new.
- **A big round of fixes.** The distance to your next stop includes a detour, and it keeps counting while the Karoo looks for a new route.

[![All releases](https://img.shields.io/badge/All_releases-%E2%86%92-129A5E?style=for-the-badge&labelColor=000000)](CHANGELOG.md)

<br>

## 🔜 What's next

No dates, just what's being made.

- Wind: how strong, and from where
- AXS gears, as a ratio
- Tyre pressure, and more of the Karoo's own values
- A climb graph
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

No account, no ads, no tracking. The only thing Doppio sends over the internet is an update check to GitHub, and you can switch it off in Settings.

Your screenshots and videos stay on the Karoo, until you show their QR code to your phone. Then they go straight to it over your Wi-Fi, with no server in between, and only while that page is open. Where there is no Wi-Fi, the Karoo can make its own. Android asks for your location before that: Doppio needs the permission for the Wi-Fi only.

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
