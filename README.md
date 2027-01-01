# Learn Arabic or Suffer

A Minecraft mod with a strict teacher. She says what you do in Arabic while you play, then quizzes you on it. Right answers help you, wrong ones bring trouble.

**[Website](https://learn-arabic-or-suffer.pages.dev/)** · **[Download](https://github.com/KyuWa/learn-arabic-or-suffer/releases/latest)** · Discord: **kyowa**

![The game with an Arabic sentence and the teacher](docs/game.png)

## Install
1. Use Minecraft 1.21.1 with [Fabric Loader](https://fabricmc.net/use/installer/) and [Fabric API](https://modrinth.com/mod/fabric-api).
2. Put the `.jar` from the [latest release](https://github.com/KyuWa/learn-arabic-or-suffer/releases/latest) in your `mods` folder.

Don't use it together with Learn or Die: both use the same keys.

## Features
- 1,614 spoken phrases in Modern Standard Arabic, at normal and slow speed
- Questions you answer by choosing, listening, typing, drawing or speaking, plus 20-question exams
- Rewards and penalties you can change or turn off
- No questions while monsters are near or you are busy
- Works in multiplayer

![An exam result, 16 of 20 right](docs/exam.png)

## Keys
| Key | |
|---|---|
| I | Settings |
| J | Your phrases |
| K | Slow speech |
| M | Sound on/off |
| N | Teacher on/off |
| V | Name what you look at |
| U | Guide |
| B (hold) | Answer out loud |
| Right Shift (hold) | Show the pronunciation |

## Answer out loud (optional, Windows)
The voice helper is a separate program. Get it from the [website](https://learn-arabic-or-suffer.pages.dev/#voice), start it before you play and keep its window open. It needs Python 3.10 to 3.13 and downloads about 640 MB the first time. Your voice never leaves your computer. Its source is in [`voice-helper`](voice-helper).

## Build
With Java 21 or newer and Gradle 9.2: `gradle build`. The file appears in `build/libs`.

## Credits
- Inspired by the mod Learn or Die. This is an independent mod. It is not made or endorsed by its author and contains none of its files.
- The voice recordings were made with [Supertonic 3](https://huggingface.co/Supertone/supertonic-3) by Supertone (OpenRAIL-M).
- The code and the drawings were made with the help of AI.

## License
[MIT](LICENSE). The voice recordings also follow the use restrictions of Supertonic 3 (OpenRAIL-M).

Not an official Minecraft product. Not approved by or associated with Mojang or Microsoft.
