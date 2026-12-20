# Break

Break is a free Android app that puts a small pause between you and the apps that eat your time.

## What this is and why I made it

I made Break because I kept losing whole evenings to endless scrolling. I'd open an app "for one second" and look up an hour later. Willpower alone wasn't working, so I wanted something that adds a little friction at the exact moment I reach for the app.

Break does three main things:

- **Pauses before distracting apps open.** Pick the apps you want to slow down. Break shows a short countdown before you can use them.
- **Stops endless scrolling on Reels and Shorts.** On Instagram Reels and YouTube Shorts, Break steps in once you've scrolled too far. You can still DM people and watch long-form videos. Only the infinite short-video scroll is blocked. Details are in [docs/FEATURES.md](docs/FEATURES.md#reels-and-shorts-only-the-infinite-scroll-is-blocked).
- **Blocks certain websites until you pause.** You can choose sites to block in Break's built-in browser. Before you continue, it asks you to write a short reflection.

The full list of features is in [docs/FEATURES.md](docs/FEATURES.md).

Break is built for personal use. It's not trying to sell you anything, and it doesn't track you.

## How it works (and what it doesn't do)

**Everything happens on your phone.** Break has no account, no login, and no server. Nothing about your usage is uploaded anywhere.

- **Your settings** (which apps to pause, your timers, your modes) are saved only on your phone.
- **Your usage** is read from Android's own usage stats, on your phone, while the app runs.
- **Feed detection** uses Android's accessibility service to recognize Reels and Shorts on your screen. What it sees is used right away to decide whether to step in. It is never saved or sent off the phone.
- **Website reflections** are saved in a private database on your phone. Only the blocked site's domain is stored. The full web addresses you try to open are never saved.
- **The built-in browser** connects to the websites you choose to open, just like any browser would. Break itself doesn't send anything to us.

Break asks for a few Android permissions to do this job: Usage Access, Accessibility, and "display over other apps." Each one is explained in the app during setup. Break only uses them for the features described above. Full details are in [docs/PRIVACY.md](docs/PRIVACY.md).

## How to install and use it

### Install the app

There's no app store version yet. You build and install it from source, which takes a computer and a phone with USB debugging on. The steps are in the next section.

Once it's installed, open Break and follow the setup screens. It will ask for:

- **Usage Access**, so it knows which apps you're using
- **Accessibility**, so it can recognize Reels, Shorts and blocked websites
- **Display over other apps**, so it can show the pause screen

Then pick the apps you want to slow down and set your timers.

If Android says Accessibility is "restricted," it's a normal Android 13+ safety step for apps installed outside the store. Open Android Settings → Apps → Break → ⋮ → **Allow restricted settings**, then try again. More install notes are in [docs/INSTALLATION.md](docs/INSTALLATION.md).

### Optional: "Keep protection on"

Reels and Shorts detection only works while Break's accessibility access is on, so turning it off is the easiest way around Break. "Keep protection on" makes that a bit harder:

- Opening Break's accessibility settings shows a 60-second pause first.
- Break tries to turn its accessibility access back on if it gets switched off.
- If it can't, Break reminds you (about once a day).
- While accessibility is off, Break pauses your apps more often.

It adds friction, not a lock. You can always turn it off in Break after a 5-minute wait. It's off by default. The details, including the optional computer command, are in [docs/FEATURES.md](docs/FEATURES.md#keep-protection-on-optional) and [docs/INSTALLATION.md](docs/INSTALLATION.md#3-optional-let-break-turn-its-accessibility-service-back-on).

### Build it yourself (for developers)

```bash
npm install
npm start          # in one terminal
npm run android    # in a second terminal, with a phone or emulator connected
```

Setup, requirements, and tests are in [docs/DEVELOPMENT.md](docs/DEVELOPMENT.md).

## Documentation

| If you want to... | Read |
|-------------------|------|
| Install and remove the app | [docs/INSTALLATION.md](docs/INSTALLATION.md) |
| Know everything Break does | [docs/FEATURES.md](docs/FEATURES.md) |
| Know what data stays on your phone | [docs/PRIVACY.md](docs/PRIVACY.md) |
| Understand the restricted-site reflection gate | [docs/REFLECTIONS.md](docs/REFLECTIONS.md) |
| Understand how it's built | [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md) |
| Set up for development | [docs/DEVELOPMENT.md](docs/DEVELOPMENT.md) |
| Debug with logs | [docs/LOGGING.md](docs/LOGGING.md) |

## License, contributing, and credit

This is a public project with **no license**. That means you're free to look at it, fork it, change it, and share it. Here's what I ask:

- **Give credit.** If you make changes or share a version of Break, credit the original project and me (OmRanAlot) somewhere visible.
- **Don't sell it.** Please don't use Break commercially or try to make money from it, whether directly or by repackaging it.
- **Make it better.** If you change it and share your version, I'd love to hear about it.

I don't maintain this repo constantly. I check in now and then and make updates that suit me. So if you want a change, the best way is to **fork it and build it the way you want.** A coding agent (Claude Code, Cursor, Copilot, or similar) can help you get set up and make changes quickly. Make it yours.

If you want to share something back, open a pull request or an issue. I may not respond quickly, and I may not merge everything, but I'll read it.

## Questions or feedback?

I'm happy to answer questions about the development process and the high-level architecture and design decisions. For example, why it's split into React Native and Android services, or how the monitoring and intervention pieces fit together.

I'm not able to help with detailed, line-by-line debugging or setup questions. For those, a coding agent working in your own fork will do a better job.

You can reach me by opening an issue at [github.com/OmRanAlot/Break/issues](https://github.com/OmRanAlot/Break/issues) or through my [GitHub profile](https://github.com/OmRanAlot).
