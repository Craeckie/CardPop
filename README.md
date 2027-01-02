<h1 align="center">
  <a href="https://github.com/mhss1/MyBrain">
    <img alt="CardPop" src="fastlane/metadata/android/en-US/images/icon.png" width="180" />
  </a>
  <br>
  CardPop
</h1>

<h3 align="center">Passive learning with your phone! 📱</h3>

> **This is a fork of [FloFla Cards](https://github.com/flofladev/cardpop) by [flofladev](https://github.com/flofladev).**  
> The original idea and base implementation are theirs. Using Claude, I implemented significant new features on top of their work.

## What is CardPop?

CardPop helps you learn **passively** while using your phone. Flashcards will appear on top of other apps at intervals you choose – so you can memorize words, formulas, or definitions while scrolling, chatting, or browsing.No extra effort. Just daily learning in the background.

### With CardPop, you can: 
- Learn new words daily while scrolling social media 
- Revise definitions before a test 
- Practice foreign languages without opening a book 
- Build your own library of flashcards for any subject

### Perfect for: 
- Students and high schoolers preparing for exams 
- Language learners who want to expand vocabulary 
- Anyone who wants tolearn on the go

### Why CardPop? 
- Unlike other flashcard apps, CardPop **doesn’t** require you to open it every time. It gently reminds you of what you want to learn while you’re already using your phone. Simple,effective, and distraction-free.📌 
- Privacy first: CardPop works fully offline. We do notcollect, store, or share any personal data. No ads, no analytics, no hidden costs – just learning. Start learning passively today and turn your screen time into studytime! 🚀

## Features
- 📂 Create your own categories and flashcards
- ⏰ Set the interval for how often cards appear
- 📐 Adjust the size and opacity so they don’t disturb you
- 🔒 100% offline – no internet, no accounts, no data collection
- 💡 Learn languages, prepare for exams, or memorize anything
- 🎉 Completely free, no ads, no tracking

### Added in this fork
- 🧠 **FSRS v6 spaced repetition** — cards are scheduled using [FSRS](https://github.com/open-spaced-repetition/fsrs4anki), the algorithm that powers the newest Anki scheduler. Intervals adapt to your performance, with configurable target retention (80–95 %, default 90 %).
- 🌅 **Daily new-card limit & morning front-loading** — cap how many brand-new cards are introduced per day (Settings → Scheduling) to prevent review pile-up, and optionally front-load new cards earlier in the day while reserving the evening for reviews of existing cards.
- 📦 **Anki import** — import `.apkg` decks from Anki Web
- 📤 **Share to import** — share a CSV/TSV file, or CSV lines selected in a chat or notes app, to CardPop (or use “Open with”) and the import preview opens; nothing is saved before you tap Import
- 📇 **Pleco import** — import flashcards exported as XML from the [Pleco](https://www.pleco.com/) dictionary app; simplified headword → front, pinyin (converted to tone marks) + every sense of the definition → back
- 📊 **More statistics** — review history chart (last 30 days) and rating distribution chart
- 💾 **Backup includes settings** — every card change is immediately backed up as a JSON file (including app settings) via Android’s Storage Access Framework
- 🗂️ **Backup controls in the settings** — see which folder is used and when the last backup succeeded or why it failed, back up now, restore, change the folder (you are asked before an existing backup there is touched), or share a fresh backup with another app.
- 😴 **Snooze** — pause the overlay for a configurable number of minutes
- 🚫 **App blocklist** — suppress the overlay while specific apps are in the foreground
- 👆 **Swipe to rate** — opt-in mode (Settings → Appearance) that replaces the rating buttons with directional swipes: ← Again, → Easy, ↑ Good, ↓ Hard. The overlay fades to the rating colour as you pull; release past the threshold to submit.
- 🔀 **Choice cards** — end the front of a card with a line like `[right | wrong]` (two to four options, the right one first; `【…｜…】` works too). The options stand at the card's edges in a new order each time: swipe towards one, or tap it, then see whether it was right and rate the card yourself as usual. Good for forms that are easy to mix up. Being part of the front's text, the options survive import, export and backup.
- 🔍 **Pleco lookup** — tap a button on the overlay to look up the front side in the Pleco dictionary app (for a front with a gap `＿＿` or without Chinese, the first Chinese line of the back; 🔊 does the same)
- 🖋️ **Custom question font** — load any TTF or OTF font file from your device (Settings → Flashcard Font → Load font file). Applied to the flashcard question only; the answer always uses the system font. A font with Chinese characters applies to the Chinese parts of the question only, at the question size; English, pinyin and digits are set in the system font at the answer size (never larger than the question). Suggestions for Chinese study:
  - **LXGW WenKai** — open-source 楷书 font, available at [github.com/lxgw/LxgwWenKai](https://github.com/lxgw/LxgwWenKai/releases) (SIL OFL 1.1 license)
  - **Gukai** — the handwriting font bundled with the [Hanping Chinese Dictionary](https://hanping.app/) app; extract it from the APK and load it here
- 🌍 **Translations** — English, Polish, German


---
## License
This project is licensed under the GNU General Public License v3.0.
<details>
<summary><b>Click here to see the license</b></summary>
<br>

[License](https://github.com/flofladev/cardpop/blob/main/LICENSE)
</details>
