---
name: doppio-issue
description: Write a GitHub issue to the maintainer of Karoo Doppio in the only format that gets read, at a glance first and then the details. Use when someone wants to report a bug in Doppio, report a wrong line of its text or suggest an idea, or has notes, a photo or a complaint about a Doppio field that should become an issue. Not for changing Doppio's code or texts in a clone of the repository.
---

# Write an issue for Doppio

Doppio is an extension for the Hammerhead Karoo 3 that shows two values in one field. Its issues are written like its pull requests: a few lines that tell it at a glance, then the details.

**An issue without this format is closed without review.** This skill makes one that gets read.

## 1. Does it belong here?

- It is about Doppio. For the Karoo itself or a Hammerhead account, Hammerhead's support is the place; for another extension, its author.
- It is about a Karoo 3. Doppio runs on no other device.
- It is one thing. Two bugs are two issues.

If it does not belong here, say so and stop. If you cannot tell yet, ask in step 4.

## 2. Is it new?

Search the open and the closed issues with two or three different words: <https://github.com/alex-sysmetica/karoo-doppio/issues?q=is%3Aissue>, or

```bash
gh issue list --repo alex-sysmetica/karoo-doppio --state all --search "<words>"
```

If it is there already, show it and offer to write a comment for that issue instead.

For an idea, read the values and the house blends in the [README](https://raw.githubusercontent.com/alex-sysmetica/karoo-doppio/main/README.md) too. It also says what is on its way. If Doppio has it, tell the person where.

## 3. Take the template

| What it is | Template |
|---|---|
| Something is off, a line of text too | [`bug.md`](https://raw.githubusercontent.com/alex-sysmetica/karoo-doppio/main/.github/ISSUE_TEMPLATE/bug.md) |
| An idea | [`idea.md`](https://raw.githubusercontent.com/alex-sysmetica/karoo-doppio/main/.github/ISSUE_TEMPLATE/idea.md) |

In a clone of the repository they are in `.github/ISSUE_TEMPLATE/`. Read the template before you write. Keep its headings, their emoji and their order. Leave out the block between the `---` lines at its top and every comment.

## 4. Ask for what is missing

Go through the template section by section and ask the person, in one message, for everything it needs and they have not said yet. Never guess it, and never fill in what is only likely. At the least:

- **For a bug:** the Karoo software version, the Doppio version (on Doppio's Home page), the field's main and second value, its style, whether it is on a ride page or in a drawer over it (climb, lap, workout), how many fields the ride page has, what they did, what they expected, how often it happens, the sensors that take part, and whether the Karoo's own field for the same value shows the same fault.
- **For a bug you can see:** a screenshot or a photo of the Karoo that shows it, and whether the ride theme was light or dark. Without one the issue is closed. If there is none yet, tell the person to take one first.
- **For a line of text:** the language, the line as it is, and the line as it should be.
- **For an idea:** when on a ride they would look at it, what they do today instead, the main and the second value, and what to show when there is no number.

The style, if they do not know its name: in **Baseline** the second value stands beside the main value; in **Header** it stands on top, under the field's name.

If an answer is still open, ask once more. What stays open is written as "not known", and goes under "🕳️ Not sure about", or "🕳️ Open questions" for an idea.

## 5. Write it

Write as the person, with "I", in English. Everything in it comes from them.

**The title** starts with the template's sign and then says what is off, or gives the idea as an order. About 64 characters at most, no full stop, and none of the template's brackets left.

**⚡ At a glance** is the part that is always read. Four bullets, one line each, with the thing itself and not a promise of it. The two examples are made up: take their form, not their words.

```markdown
🐞 Sunset shows yesterday's time

## ⚡ At a glance

- 🐞 What is off: Sunset shows yesterday's time until the first stop of the ride
- 📍 Where: Sunset with ETA, Header, on a page of eight fields
- 🔁 How often: every morning, 5 of 5
- 📱 Seen on: Karoo 3, software 1.674, Doppio 1.0.0
```

```markdown
💡 Add core temperature for hot rides

## ⚡ At a glance

- 💡 The idea: core temperature from a body sensor, beside heart rate
- 🚴 When I would look at it: on long climbs in summer, to slow down in time
- 🔄 What I do today: open the sensor's app on my phone when I stop
- 👀 Seen before in: the app of the sensor
```

**The details** follow under the template's headings:

- Short, plain sentences. The person's own words where they say it well.
- What was seen, apart from what is only guessed. A guess at the cause goes under "🕳️ Not sure about".
- Numbers and dates instead of "often", "slow" or "yesterday".
- "none" where a section or a cell has nothing. No section is left out.
- No praise, no apology, no text that only fills the page.

## 6. Take out what is private

No ride files and no debug logs (they hold the numbers of a ride), no maps, no names of places, no e-mail addresses, no serial numbers, no paths from a computer. Tell the person to crop their pictures before they add them. If they have a debug log, the issue only says so.

Under "🔒 Before you send it", tick a box only when it is true, and leave the one about personal data to the person: only they have seen the pictures.

## 7. Show it, and let the person send it

Show the whole issue, title first, and ask if it is right. The issue is public and carries the person's name, so **they send it, not you**:

1. Give them the link of the template. GitHub opens with its title and text filled in, and sets the label:
   - Something is off: <https://github.com/alex-sysmetica/karoo-doppio/issues/new?template=bug.md>
   - An idea: <https://github.com/alex-sysmetica/karoo-doppio/issues/new?template=idea.md>
2. They put your title in place of the title there, and your text in place of the text.
3. They drop their pictures under "🖼️ Pictures", tick the last box, and send it.
