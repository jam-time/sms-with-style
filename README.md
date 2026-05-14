# SMS with Style

An Android SMS app that renders Markdown in messages. Built as a fork of
[Fossify Messages](https://github.com/FossifyOrg/Messages) with a markdown
renderer (Markwon) grafted into the message bubble and conversation-list
snippet binding sites.

## Install

Each push to `master`/`main` produces a debug-signed APK that GitHub
publishes as a prerelease tagged `latest-main`.

1. Open the latest prerelease at the repo's **Releases** page.
2. Download the `.apk` to your Android phone.
3. Open it. Allow "install unknown apps" for the browser/file manager
   that handled the download, then confirm the install.
4. The APK installs as `org.fossify.messages.debug` so it sits alongside
   any other build, including the official Fossify Messages.
5. Launch the app and follow the setup wizard: grant SMS / Contacts /
   Notifications permissions, then make it your default SMS app. On
   Android 13+ you may need to flip **Allow restricted settings** on for
   the app at Settings → Apps → SMS with Style → ⋮ before the role
   chooser will let you select it (Play Protect blocks sideloaded apps
   from sensitive roles by default).

## Markdown support

Message bodies render with [Markwon](https://noties.io/Markwon/):

- `**bold**`, `*italic*`, `~~strike~~`, `` `code` ``
- Headings `# H1` through `###### H6`
- Bulleted and numbered lists
- Block quotes `> ...`
- Fenced code blocks
- `[text](url)` links and autolinks (http/https)

Plain-text messages render unchanged.

## Building locally

JDK 21 and the Android SDK (Android Studio installs both):

```sh
gradle wrapper --gradle-version 8.14.3
./gradlew :app:assembleFossDebug
# APK at app/build/outputs/apk/foss/debug/app-foss-debug.apk
```

## License

GPL-3.0 — see `LICENSE`. Inherits from Fossify Messages (GPL-3.0).
