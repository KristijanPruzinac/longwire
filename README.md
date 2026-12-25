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

Claude doesn't know your headset or Longwire by itself. Start with this message, so it reads the notes at the bottom of this page:

```text
Read "For AI agents" at the bottom of https://github.com/KristijanPruzinac/longwire and work with my headset that way. Its address is <headset address>.
```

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

## For AI agents

Notes for Claude Code, or another coding agent, that builds an app for a Quest while the user is wearing it. The user probably reads your answers in the Longwire window, inside a game.

All of this comes from building Longwire on one Quest 3S with Horizon OS 2.10. Other headsets and versions can behave differently, so check before you rely on it.

**Connect**

- `adb connect <headset address>:5555`, then `adb devices`. If it says `unauthorized`, ask the user to allow this computer in the headset.
- If there is no connection, the headset is usually asleep, switched off or on another Wi-Fi. Ask the user to put it on, then connect again.
- After a restart Longwire opens port 5555 again by itself, but only on the Wi-Fi it was last used on. The headset may first ask about the boundary, and only the user can answer that.
- If more than one device is listed, use `adb -s <headset address>:5555` for every command.

**Install, start, read the logs**

- Install a new version over the old one: `adb install -r app.apk`. If the signature doesn't match, the old version has to be uninstalled first. That deletes its data, so ask before you do it.
- Start it: `adb shell am start -n <package>/<activity>`.
- Read the logs: `adb logcat -d`, filtered by the app's tag. Look there first when something doesn't work, before you ask the user to describe it.

**Check before you install, start or stop anything**

What is open in the headset:

```bash
adb shell am stack list | grep visible=true
```

The headset's own windows start with `com.oculus.` or `com.meta.shell.env`, and the chat is `lab.kp.longwire`. [`room.txt`](app/assets/room.txt) has the full list. Treat anything else as a running game. If one is running, wait or ask. Check again right before the install, because a game can start in the meantime.

Whether the user is talking to you:

```bash
adb shell "logcat -d -v raw -s LongwireGrips:I Longwire:I" | grep -E '^(talk|done|prepare|toggle|picture|watching|sent|not sent)' | tail -1
```

`talk` or `prepare` means they are talking. `done` means they let go and the message is on its way, which takes up to 15 seconds. Wait until the last line is something else. An install in between can lose the message.

**See what the headset shows**

This takes a picture without putting it into the user's chat. The first command tells Longwire to skip the next picture, and it only counts for 15 seconds.

```bash
adb shell touch /data/local/tmp/longwire-look
adb shell am startservice -n com.oculus.metacam/.capture.CaptureService -a TAKE_SCREENSHOT
adb shell "ls -t /sdcard/Oculus/Screenshots | head -1"
adb pull /sdcard/Oculus/Screenshots/<file> .
```

- Wait until a new file name appears and its size stops growing, then pull it. If no new file appears, the headset is probably asleep.
- Tell the user that you take pictures this way, and ask before the first one. In passthrough the picture shows their real room.
- The picture stays on the headset. Don't upload or publish it without asking.
- The headset's own messages, such as "Listening", come out as a black box. That is not a bug in the app.

**Things that cost us time**

- While an overlay window (`SYSTEM_ALERT_WINDOW`) was attached, the headset hid all other windows and its menus. Show one only for a few seconds, or use a normal notification. It needed the highest priority to pop up during a game.
- An overlay got 500 x 200 pixels at most, wherever we asked for more.
- When the last normal window closes, the headset opens its own menu.
- A normal window has to be opened after the game has started. Starting a game hides it.
- Controller buttons don't reach a normal Android app while a game is in front. An accessibility service didn't get them either. Longwire reads them from `/dev/input` with adb's rights, see [`Grips.java`](app/src/lab/kp/longwire/Grips.java).
- `pm enable` on an app that is already enabled closes it.
- Once the user's view got stuck to their head in a game, after many quick window changes. We went back to the previous version and restarted the game, and it was normal again. We don't know which of the two helped. If that happens, stop, go back to the last version that worked, and add the changes again one at a time.
- Change one thing at a time and keep the last working APK, so you can always go back.
- Keep the signing key. Without it you can't update the installed app. Never commit it.

**The user is wearing the headset**

- Ask before you install, start, stop or restart anything. It can throw the user out of a game or cut off what they are saying.
- Say when a new version is ready and what to try. Ask for one thing at a time.
- Keep answers short. Long texts, tables and code are hard to read in the headset.
- The user can send you a picture too: they squeeze the grip button three times and it arrives in the chat.
- Don't take over the chat window or press approvals for the user.
- Say what you tested on the headset and what you didn't.

**Leave Longwire running**

- The chat window and the grip buttons depend on the headset's debugging connection on port 5555. Don't run `adb usb`, `adb tcpip` or `adb reboot`, and don't turn off developer mode, unless the user agrees. They can lose the chat.
- Don't stop or uninstall `lab.kp.longwire`, or the process `lab.kp.longwire.Grips`.
- Every new picture in the headset's screenshot folder is put into the user's chat. For your own checks, use the commands above.
- Don't connect to other devices on the network, and don't change headset settings that the task doesn't need.
