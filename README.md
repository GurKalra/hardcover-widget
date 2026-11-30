<div align="center">

# Hardcover Widget

**An unofficial home-screen widget for [Hardcover](https://hardcover.app) — your currently-reading books, streak and progress, right on your wallpaper.**

![Platform](https://img.shields.io/badge/platform-Android%2012%2B-3DDC84?logo=android&logoColor=white)
![Kotlin](https://img.shields.io/badge/Kotlin-native-7F52FF?logo=kotlin&logoColor=white)
![License](https://img.shields.io/badge/license-MIT-blue)
![Release](https://img.shields.io/github/v/release/GurKalra/hardcover-widget)

<img src="assets/demo.gif" width="320" alt="Hardcover Widget demo" />

</div>

---

## What it is

Hardcover has no widget, so I made one. It's a glassy, translucent card that shows what you're reading and how far along you are, without opening the app.

- **Glass look:** a translucent gradient card with only white and black type
- **Multiple books:** every "currently reading" book is scrollable inside the widget, with page-indicator dots
- **Progress ring** around the cover, plus a dotted progress bar
- **Daily streak** with a flame that grows and turns red as your streak builds
- **Billboard-style title** that scrolls slowly when it's too long
- **Small, slow animations:** the progress dots jitter now and then
- **Tap to open** the Hardcover app
- **Auto-sync** about every 15 minutes in the background

### Two sizes

| 4 × 2 | 2 × 2 |
|:---:|:---:|
| <img src="assets/widget-4x2.png" width="360" /> | <img src="assets/widget-2x2.png" width="170" /> |
| Streak, title, author, percentage, progress bar and pages | Cover with progress ring, percentage and page dots |

---

## Install

1. Download **`HardcoverWidget-v1.0.apk`** from the [latest release](https://github.com/GurKalra/hardcover-widget/releases/latest).
2. Open it on your phone. If asked, allow installs from your browser or file manager.
3. Open **Hardcover Widget** (or add the widget first, and it will ask for your token).
4. Add the widget: long-press your home screen → **Widgets** → **Hardcover**.

> Requires **Android 12 or newer** (some animations use APIs from Android 12).

### Getting your Hardcover token

1. Sign in at [hardcover.app/account/api](https://hardcover.app/account/api).
2. Copy your API token. It starts with `Bearer `.
3. Paste it into the app and tap **Save & connect**. It works with or without the `Bearer ` part.

>  Treat your token like a password. Never post it publicly. If it leaks, generate a new one on the same page.

### Updates

The app shows an **Update available** button when a new release is out. You can also use [Obtainium](https://github.com/ImranR98/Obtainium) and point it at this repo for automatic updates.

---

## Privacy

- Your token is stored **only on your device**.
- The app talks **only to `api.hardcover.app`** (to read your books) and `api.github.com` (to check for updates). Nothing else.
- No analytics, no tracking, no accounts, no ads.

---

## Build it yourself

You need Android Studio and JDK 17+.

```bash
git clone https://github.com/GurKalra/hardcover-widget.git
cd hardcover-widget
./gradlew assembleDebug
```

The APK lands in `app/build/outputs/apk/debug/`.

### How it works

- Native **Kotlin** with **RemoteViews** (not Jetpack Glance).
- Data comes from Hardcover's **GraphQL API**; progress is read from your current reads.
- **WorkManager** syncs every 15 minutes and caches covers locally.
- Custom fonts don't work in widget XML, so all text is drawn onto bitmaps with a Canvas. That also lets the progress ring, dots and flame be drawn exactly as designed.
- Animations are simple view animations on two-child flippers, which keeps the widget light on battery.

Fonts used: **SF Telegraphic**, **Kalnia** and **Times New Roman**.

---

## Roadmap

- [ ] More widget sizes
- [ ] Theme options
- [ ] "Want to read" and "recently finished" views

Ideas and bug reports are welcome. Please [open an issue](https://github.com/GurKalra/hardcover-widget/issues).

---

## License

MIT © [GurKalra](https://github.com/GurKalra). See [LICENSE](LICENSE).

*Hardcover Widget is an independent project and is **not affiliated with or endorsed by Hardcover**. Book covers and data belong to their respective owners.*
