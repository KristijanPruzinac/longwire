![Longwire. Use Claude on a Meta Quest while you are in a game](images/banner.png)

You can ask Claude something by voice, send it a picture of what you see, and read the answer in a window, without leaving the game or taking the headset off. It also works outside of games.

You do all of this with the grip buttons on the controllers. The window shows the normal Claude website, so you log in with your own account and your chats are there.

I made it because I wanted to use Claude while wearing my Quest 3S, without going back to my laptop each time.

It is a hobby project and not made or approved by Anthropic or Meta.

## Controls

![Squeeze twice to open or close the chat, twice and hold to talk, three times to send a picture](images/controls.png)

Use the grip button, the one under your middle finger. Either hand works. In a game, squeeze with the same hand each time and a little faster, so that grabbing things doesn't set it off.

If Claude asks for permission to do something, you press that button yourself in the window. Longwire never does.

## Examples

<a href="https://kristijanpruzinac.github.io/longwire/longwire.mp4"><img src="images/video.webp" width="100%" alt="In the game Shallows: the chat opens, a spoken message is written into it and sent, then a picture of the game, and Claude answers"></a>

[Watch it with sound](https://kristijanpruzinac.github.io/longwire/longwire.mp4) (24 seconds)

### Open the chat

Squeeze twice. The chat opens in front of you and the game keeps running behind it. Squeeze twice again to close it.

![The chat window open in the game](images/chat.jpg)

### Talk

Squeeze twice and hold. A small "Listening" message shows that the app hears you, and your words appear in the chat while you speak. Let go to send them. This also works while the chat is closed.

![Talking: the Listening message on the right, the spoken words at the bottom of the chat](images/talk.jpg)

### Send a picture

Squeeze three times. Claude gets a picture of what you see, without the chat window in it.

![The picture in the chat, with Claude's answer below it](images/picture.jpg)

The video and the pictures are recorded in the headset. Quest recordings black out messages like "Listening", so I drew them back in, using the size, position and text that the headset reports.

## Building VR apps from inside the headset

You can also use the window to work with Claude Code on your computer:

1. On the computer you need [Claude Code](https://claude.com/claude-code), `adb` (part of the Android platform tools), and whatever your project is built with, such as Unity, Godot or the Android SDK.
2. Set up Longwire. It keeps the headset's debugging connection open on your Wi-Fi, and your computer can use the same connection: `adb connect <headset address>:5555`. The headset asks once more if you allow this computer, because the setup page used a key of its own. Tick "Always allow".
3. Turn on Remote Control in Claude Code and open that session in the Longwire window.

Then you can try your app, say what should change, and let Claude build it and install it over Wi-Fi. You find the headset's address in its Wi-Fi settings.

I made the last fixes to Longwire this way, from a Linux laptop. I have not tried it with a game engine yet.

## Setup

You need a computer with Chrome or Edge, and a USB-C cable that carries data. You only do this once.

1. Turn on developer mode: Meta Horizon app on your phone, your headset, Headset settings, Developer mode. Meta only allows this once you have registered as a developer, and you have to be 18 or older. [Meta explains how](https://developers.meta.com/horizon/documentation/android-apps/enable-developer-mode/).
2. Connect the headset to the computer with the cable.
3. Open the **[setup page](https://kristijanpruzinac.github.io/longwire/)** and press "Connect the headset". It installs the app and gives it the permissions it needs.
4. The headset asks you to allow the connection. Tick "Always allow" each time.
5. Unplug the cable and log in to Claude.

> [!IMPORTANT]
> Log in by typing your email address. "Continue with Google" does not work inside the app.

After a restart, the app comes back by itself and shows a short message, "Ready".

To update, open the setup page and run it again. You stay logged in.

### If something doesn't work

- **The headset is not in the list, or the connection is refused.** Close programs that use the headset, such as SideQuest, Meta Quest Developer Hub or Android Studio, and plug the cable in again. On Windows you may need [Meta's USB driver](https://developers.meta.com/horizon/downloads/package/oculus-adb-drivers/). On some Linux systems you need the Android USB rules (on Ubuntu and Debian the package `android-sdk-platform-tools-common`).
- **The chat opens, but the grip buttons do nothing.** The headset probably asked for permission and the question was missed. Run the setup page again and choose "Always allow".
- **Nothing happens after a restart.** The headset has to be on the same Wi-Fi as before. If it is, run the setup page again.
- **Something else.** Open an [issue](https://github.com/KristijanPruzinac/longwire/issues) and tell me your headset, your computer and what you saw.

## What you should know first

- **I have tested it on one headset**, a Quest 3S, with one game (Shallows), and ran the setup from Linux. Other Quest models, Windows and Mac should work, but nobody has tried them yet.
- **Claude's rules.** To send your words, the app presses the Dictate and Send buttons on the Claude website for you. Anthropic's terms restrict automated access and don't mention an app like this. Decide for yourself if you are fine with that. If they ask me to take this down, I will.
- **The developer connection stays open.** Reading the grip buttons during a game is only possible through Android's debugging connection (adb). The app keeps it open on port 5555, which other devices on your Wi-Fi can reach. A new computer still has to be allowed in the headset first. Don't allow one you don't know, and don't use this on a public network.
- **After a restart it only starts on the Wi-Fi it was last used on.**
- **It depends on the Claude website.** If Anthropic changes the page, talking or sending pictures can stop working until I fix it.

Longwire has no server and collects nothing. Your words and pictures go from the headset to claude.ai, as if you had used the website. While you talk, the app also keeps a recording on the headset, so it can try again if the connection fails. It is deleted once your words are sent.

## Removing it

Uninstall Longwire in the headset and restart it. The restart also closes the developer connection. You can then turn off developer mode in the phone app.

## How it works

| File | What it does |
|---|---|
| [`Main`](app/src/lab/kp/longwire/Main.java) | The window with the Claude website |
| [`Grips`](app/src/lab/kp/longwire/Grips.java) | Reads the grip buttons and watches for new pictures. Runs outside the app, started through adb |
| [`Buttons`](app/src/lab/kp/longwire/Buttons.java) | Decides what a squeeze means |
| [`Starter`](app/src/lab/kp/longwire/Starter.java), [`Link`](app/src/lab/kp/longwire/Link.java) | Start `Grips` from inside the headset, also after a restart |
| [`Floating`](app/src/lab/kp/longwire/Floating.java), [`Mic`](app/src/lab/kp/longwire/Mic.java) | The messages, the sounds and the recording |
| [`grip.js`](app/assets/grip.js) | Presses the buttons on the website |
| [`docs/`](docs) | The setup page. It talks to the headset over USB from the browser, without any library |

To build it you need a JDK (17 or newer) and the Android SDK:

```bash
ANDROID_HOME=~/Android/Sdk ./build.sh
```

The app has no dependencies. An app you build yourself is signed with your own key, so uninstall the other one first.

I wrote it together with Claude Code.

## Licence

[GPL-3.0](LICENSE). You can use and change it. If you pass on a version of it, its source has to stay open under the same licence.

Claude is a trademark of Anthropic. Meta Quest is a trademark of Meta.
