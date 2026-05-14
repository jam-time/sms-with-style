# SMS with Style

An Android SMS replacement app that renders Markdown in messages. Bold,
italics, code, quotes, lists, and links all render inline. Formatting
buttons in the composer insert the right syntax. Long-press a message to
reply with a clickable link back to it.

## Install

Each push to the development branch produces a debug-signed APK that
GitHub publishes as a prerelease tagged
`latest-claude/android-markdown-sms-app-7QJJg`.

1. Go to the repo's **Releases** page on GitHub.
2. Open the latest prerelease.
3. Download the `.apk` to your Android phone.
4. Open it. Android will ask you to allow "Install unknown apps" for the
   browser or file manager that handled the download — grant that, then
   confirm the install.
5. Launch *SMS with Style*. It will prompt you to:
   - grant SMS, Contacts, and (on Android 13+) notifications permissions,
   - become the default SMS app.

> **Note:** debug-signed builds aren't suitable for daily-driver use on a
> phone you care about. Treat this as a side-loaded preview.

To build locally instead:

```sh
gradle wrapper --gradle-version 8.10.2
./gradlew :app:assembleDebug
# APK appears at app/build/outputs/apk/debug/app-debug.apk
```

You need JDK 17 and the Android SDK installed (Android Studio gives you
both).

## Features

- **Markdown rendering** on every message bubble: `**bold**`, `*italic*`,
  `` `code` ``, `~~strike~~`, `# headings`, `> quotes`, `- bullets`,
  `1. numbered`, ` ``` ` fenced code, `[text](url)` links, http(s)
  autolinks, and the custom `msg://<id>` scheme for in-thread references.
- **Composer toolbar** for bold, italic, code, quote, and link.
  Selection-aware: wraps the current selection or inserts a placeholder
  if nothing is selected. The link button opens a dialog.
- **Reply linking**: long-press any message in the thread to start a
  reply. The composed message will be prefixed with a quote that's a
  tappable `msg://` link back to the original. Tapping that link in any
  rendered message scrolls the thread to it.
- **Notifications** for incoming SMS.

## Architecture

The domain layer is intentionally transport-agnostic. `MessageTransport`
is the seam:

```
data/
  Model.kt            -- Transport, Address, Conversation, Message
  Transport.kt        -- MessageTransport interface
  sms/SmsTransport.kt -- SMS implementation via ContentResolver + SmsManager
  local/ReplyLink.kt  -- Room DB: persists reply-link backrefs between
                        message IDs that survive the system SMS store
```

UI binds to the interface, not the SMS implementation. Adding an Email
transport later means:

1. New `EmailTransport : MessageTransport` (IMAP/SMTP, JMAP, or a vendor
   SDK).
2. New auth/onboarding flow for mailbox setup.
3. `App.kt` exposes both transports; a transport-aggregator merges
   `conversations()` flows.
4. UI gets a transport filter / unified inbox toggle.

There's nothing in `MarkdownText`, `Composer`, `ThreadScreen`, or
`ConversationListScreen` that knows about SMS specifically — they all
talk to `Message`/`Conversation`/`Address`.

### Why a custom markdown parser?

Markdown-in-Compose libraries exist, but they vary on whether they emit
`AnnotatedString` (so links can be intercepted by the surrounding code)
and on how they handle custom URI schemes. The parser here is small
(under 200 lines), produces `AnnotatedString` with `LinkAnnotation`s,
and lets the renderer rewrap each link with our own
`LinkInteractionListener` — which is how `msg://` scroll-to works.

## Default SMS app contract

To take over from the system messaging app, Android requires four
components, all declared in `AndroidManifest.xml`:

- `SmsReceiver` listening for `SMS_DELIVER` (writes incoming SMS into the
  system store, then notifies),
- `MmsReceiver` listening for `WAP_PUSH_DELIVER` (stub: required for the
  role grant but doesn't yet render MMS),
- `HeadlessSmsSendService` for `RESPOND_VIA_MESSAGE` (stub),
- An activity with `SENDTO` intent filters for `sms`/`smsto`/`mms`/`mmsto`.

The app then either calls `RoleManager.createRequestRoleIntent(ROLE_SMS)`
(Android 10+) or the legacy `ACTION_CHANGE_DEFAULT` intent to ask the
user to make it the default.

## Roadmap

- MMS group threads and attachments (currently received but not
  rendered).
- Contact name resolution via `ContactsContract`.
- New-message screen with recipient picker.
- Search across messages.
- **Email transport** (wishlist). Domain model is already
  transport-agnostic; the work is the email stack itself (IMAP/SMTP or
  JMAP), an account-setup flow, and a unified-inbox UI mode.

## License

MIT — see `LICENSE`.
