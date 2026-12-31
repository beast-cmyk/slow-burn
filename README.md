# Slow Burn

A romance mod for Minecraft Java 1.20.1 (Forge). Ten people live in Lantern Bay, a small town by the sea. Get to know them, and see what happens.

It needs only Forge. Put the jar in your `mods` folder.

## How to begin

1. You're given a letter the first time you join a world. Use it, then click **Go to Lantern Bay** in the chat. The town takes a few seconds to build.
2. Right-click somebody to talk. What they say comes up in the chat.
3. With the AI on (see below), type whatever you like. Without it, click an answer in the chat or press its number.

## Keys

| Key | What it does |
| --- | --- |
| T | Say something (with the AI on, the line opens by itself) |
| 1 to 9 | Pick an answer (without the AI) |
| Space | Read faster. When you're about to kiss: kiss |
| W A S D or arrows | Dance steps |
| J | Your diary (people, clothes, AI) |
| F5 | During a kiss, a hug, a dance or a date: through your own eyes, or from outside |
| Backspace | Step back from a kiss, let go, or leave a scene |

## Getting closer

* Talk, flirt, bring flowers, and learn what each of them likes. The hearts at the top of the screen show how it's going.
* Ask them out. Where you can go depends on the hour and the weather: a picnic, the stars, a dance in the square, one umbrella in the rain, a candle on the terrace, the watchtower until sunrise.
* When you step closer, wait until their eyes drop to your mouth, and then press Space. Too soon, and they'll turn their head.
* After a kiss, you can say that you don't want to do this with anybody else. Later there's a ring (two gold, one diamond on top), a wedding with the whole town, and a home.
* You can also be jealous, fight, make up, break up, and find a letter under your door.

## Through your own eyes

Kisses, hugs, dances and dates are in first person: you see their face come closer, your own hands, and the dark when your eyes close. Move the mouse to look round a little. Press F5 to see it from outside instead; the mod remembers which you like.

## Talk freely (AI)

With an AI key there's nothing to pick. When it's your turn a line to type on opens by itself, and you say whatever you like. Press Esc to close it, and T to open it again; walk away to leave. They answer what you said, in their own way, and remember what has really happened between you. Things happen because you say them: "hold my hand", "come and watch the stars with me", "kiss me", "this is for you" (with a gift in your hand), "I'm sorry", "marry me" (with a ring in your hand).

1. Press **J** and open the **AI** tab.
2. Press **Get a key**. Groq's site opens; make a free account there and create an API key.
3. Copy the key, press **Paste**, then **Save and try it**.
4. Talk to somebody.

Without a key, or while the free limit is used up, there's nobody to understand what you type, so you get answers to pick from instead.

Good to know:

* The key stays on your computer, in `config/slowburn-ai.txt`. It isn't sent to the server or written to the log. Don't share that file.
* What you type to people goes to Groq, together with your player name and what has happened in the game. Don't type private things.
* Groq's free plan has a limit for every minute and every day. When it's reached, you get answers to pick from until the AI is back, which happens by itself.
* On an evening out you can also press Space, to say nothing and let it go on.
* If you don't want the line to open by itself, write `open=false` in that file.
* The mod uses the largest model Groq offers for this and moves on to others when that one is busy. To choose one yourself, write its name after `model=` in the file. Other services that work the same way as OpenAI's can be used with `url=`.
* The same limits hold for the AI as for the rest of the mod: a kiss is as far as it goes. If you say that you're under 18, everybody in town is your friend and nothing more.

## With another player

Sneak and right-click them with an empty hand. You can hold hands, dance, hug, sit together or ask for a kiss, and nothing happens unless they say yes. With a ring in your hand you can propose.

## Commands

* `/slowburn go` takes you to the town.
* `/slowburn find mira` tells you where somebody is.
* `/slowburn love mira 500` (cheats on) sets how somebody feels, from 0 to 1000.

Settings are in `config/slowburn-common.toml`: how fast people fall for you, how fast they talk, the letter, and whether players can romance each other.

Everything in it (skins, hair, clothes, movements, writing and music) was made for this mod. Everybody in it is an adult.
