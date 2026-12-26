# TWSS handoff

Written 26 Dec 2026, 18:30 Riyadh time. Everything that was live or in progress at 17:20 that day is kept on the branch [`snapshot/2026-12-26`](https://github.com/3izt00-cmd/twss/tree/snapshot/2026-12-26). The full audit, with diagrams, is in the owner's Claude doc ["TWSS — Snapshot, Architecture & Audit"](https://claude.ai/artifact/BTQesZyukQ6fCc5ZJwENZW), which only people he shares it with can open.

## الخلاصة بالعربي

- **وين كل شي:** كود التطبيقات كلها في هذا المستودع `3izt00-cmd/twss`، وكل نسخة في فرع: `android` لأندرويد والآيفون وسيرفر المشاركة، و`windows` لويندوز والماك، و`smart` لشاشات LG وسامسونج. بوت المشتركين في مستودع خاص لحاله: `3izt00-cmd/mushtarikeen-bot`.
- **اللي نازل الحين:** أندرويد والآيفون beta.54، وويندوز وماك Intel على 1.1.51، وماك M على 1.1.50، وLG وسامسونج على 2.0.4.
- **النشر:** تكتب رقم البناء في ملف `.github/tv-release` (أو `.github/smart-release` للشاشات) وتدفعه، والنشر يرفع الملفات ويعرض التحديث داخل التطبيقات ويعلن في قناة «التحديثات twss» لحاله.
- **أهم الخطوات الجاية:** نسخة احتياطية يومية كاملة للبيانات، وتجربة beta.54 على آيفون حقيقي، وتشغيل كل الاختبارات مع كل تعديل، ودمج فرعي android وwindows في فرع واحد.
- **قواعد صاحب المشروع:** كل تحديث ينعلن في القناة، وما يطلع للناس أي شي فيه اسم Nuvio، والحقوق تبقى في ملف NOTICE، وما تنحذف الإصدارات القديمة.

## 1. What TWSS is

TWSS is a film and series app for Android phones and TVs, iPhone and iPad, Windows, Mac, and LG and Samsung TVs. One Kotlin Multiplatform app covers everything except LG and Samsung, which run a separate JavaScript app. A Cloudflare Worker (the share server) carries accounts, friends, watch-together rooms and share codes. A Telegram bot sells subscriptions, and a Telegram channel announces every release.

The code started as a fork of an open-source GPL-3.0 app. Its authors are credited in `NOTICE`, and the code keeps the original package names (`com.nuvio.app`, Gradle properties `nuvio.*`). The installed app's id is `com.twss.app` on Android and iOS: never change it, or installed apps stop receiving updates.

## 2. Where everything lives

| Repository or branch | Holds | Builds |
| --- | --- | --- |
| `twss` → `android` | Kotlin app, iOS shell (`iosApp/`), share server (`share-server/`), release files | Android phones and TV, iPhone and iPad, share server |
| `twss` → `windows` | The same Kotlin app with the desktop layer and native mpv bridges | Windows, Mac Intel, Mac Apple chips |
| `twss` → `smart` | JavaScript TV app (`js/`, `services/`) and the TV installer (`installer/`) | LG (webOS) and Samsung (Tizen) |
| `twss` → `main` | GitHub's front page: README, NOTICE, this file | Nothing runs on a push |
| `twss` → `snapshot/2026-12-26` | One commit pointing at every live and newest commit of 26 Dec | Nothing |
| `twss` → Releases | Every installer, at fixed links | — |
| `mushtarikeen-bot` (private) → `main` | The subscribers bot | Deployed by Cloudflare on every push |

Other branches in `twss`, all safe to leave alone:

- **Test walks:** `rooms-walk` and `smart-walk` run emulator walks of the Android app. `audit/android` and `audit/windows` run every Kotlin test once.
- **Old work:** `check`, `intel`, `intel2`, `intel3`, `pc-look`, `downloads-fix`, `ratings-downloads`, `unzipped`.
- **`mushtarikeen-bot`:** an older copy of the bot. The bot README's "Deploy to Cloudflare" button still points at it, so update the button before deleting it.

A tag is also named `windows`, so always push with the full branch name: `git push origin HEAD:refs/heads/windows`.

## 3. What is live

| Platform | Version | Download (never changes) | Published (Riyadh) |
| --- | --- | --- | --- |
| Android phones and TV | 1.1.0-beta.54 | [tv/twss.apk](https://github.com/3izt00-cmd/twss/releases/download/tv/twss.apk) | 26 Dec 13:06 |
| iPhone and iPad | 1.1.0-beta.54 | [iphone/twss.ipa](https://github.com/3izt00-cmd/twss/releases/download/iphone/twss.ipa) | 26 Dec 13:07 |
| Windows | 1.1.51 | [windows/twss.msi](https://github.com/3izt00-cmd/twss/releases/download/windows/twss.msi) | 26 Dec 04:03 |
| Mac, Intel | 1.1.51 | [mac/twss.dmg](https://github.com/3izt00-cmd/twss/releases/download/mac/twss.dmg) | 26 Dec 04:33 |
| Mac, Apple chips | 1.1.50 | [mac/twss-m.dmg](https://github.com/3izt00-cmd/twss/releases/download/mac/twss-m.dmg) | 25 Dec 20:03 |
| LG and Samsung | 2.0.4 | [release 2.0.4](https://github.com/3izt00-cmd/twss/releases/tag/2.0.4) (`.ipk`, `.wgt`) | 26 Dec 12:22 |
| TV installer | — | [tv-installer release](https://github.com/3izt00-cmd/twss/releases/tag/tv-installer): helpers for Android, iPhone, Mac and Windows that put the TV app on an LG or Samsung TV | 26 Dec 01:11 |

iPhone and iPad customers install the IPA through the "تطبيقات بلس" signing service, which they pay for separately.

Built but not published:

- **`android`:** beta.55, which lets a person bring their own font for the whole app (Android and iPhone builds pass; never seen working on a device). Since then, builds fall back to the share server's address when the Cloudflare step fails.
- **`windows`:** 1.1.52 with Automatic play, 4K and the own-font option. The Windows, Mac Intel and Mac Apple-chip builds passed before the font change; only the compile check has run since.

## 4. How the parts fit

| Part | Code | Size | Job |
| --- | --- | --- | --- |
| Shared Kotlin code (`composeApp/src/commonMain`) | Kotlin 2.4.10, Compose Multiplatform 1.13.0, Ktor 3.4.1 | 1,023 files, 219k lines | Screens, player logic, sources, downloads, rooms, tracking, settings |
| Android layer (`androidMain`) | Kotlin | 220 files, 30k lines | ExoPlayer and mpv engines, downloads, notifications |
| iOS layer (`iosMain`, `iosApp/`) | Kotlin, Swift | 149 files, 15k lines | mpv drawn with Metal, background downloads |
| Desktop layer (`desktopMain`, windows branch) | Kotlin, C++, Objective-C | 216 files, 38k lines | Native mpv bridge, menus, installers |
| TV web app (smart branch) | JavaScript | 995 files, 256k lines | Its own screens, player, sources and rooms |
| Share server (`share-server/`) | JavaScript, Cloudflare Workers, Durable Objects | 7 files, 2.8k lines | See section 7 |
| Subscribers bot (`mushtarikeen-bot`) | JavaScript, Cloudflare Workers, SQLite Durable Object | 1 file, 689 lines | See section 8 |

Both apps call the same outside services for films: Stremio-style addons, TMDB, Trakt, Simkl, MDBList, OMDb, debrid services, OpenSubtitles, IntroDB and AniSkip. The original account server (Supabase) points at `no-account-server.invalid` and is off; TWSS accounts live on the share server instead.

The most connected piece of code is the player settings store (`PlayerSettingsStorage`), with one shared copy and one per platform, so nearly every screen depends on it. The busiest areas are the Kotlin player (230 files), the TV web app's screens (410 files) and settings (113 files). These numbers come from a [graphify](https://pypi.org/project/graphifyy/) code map of all branches: 2,669 files, 37,830 symbols, 109,019 links.

## 5. Building

| What | Workflow | How it starts | Notes |
| --- | --- | --- | --- |
| Android APK | Build APK (`android-apk.yml`) | Any push to `android`, except test and release files | Also redeploys the share server |
| iPhone IPA | Build IPA (`ios-test-build.yml`) | By hand: `gh api -X POST repos/3izt00-cmd/twss/actions/workflows/ios-test-build.yml/dispatches -f ref=android -f "inputs[configuration]=Release"` | About 50 minutes. The `macos-26-intel` job makes the IPA; the `macos-15-intel` job is usually cancelled, so the run shows "failure" even though the IPA is there |
| Windows | Build Windows app (`windows.yml`) | Change `.github/windows-build` on `windows` | |
| Mac Intel | Build Mac app (`mac.yml`) | Change `.github/mac-build` on `windows` | The x86_64 job makes the Intel app; cancelled arm64 jobs make the run show "failure" |
| Mac Apple chips | Build Mac app for Apple chips (`mac-m.yml`), then Finish the Mac app for Apple chips (`mac-m-swap.yml`) | Change `.github/mac-m-build`, then `.github/mac-m-swap`, on `windows` | Never opened on a real Apple-chip Mac |
| Windows compile check | Windows code check (`compile-check.yml`) | Any push to `windows` | Runs only 2 test classes (see section 10) |
| LG and Samsung | Build LG and Samsung apps (`smart-tv.yml`) | Push to `smart`, except installer and release files | |
| TV installer | Build the TV installer (`smart.yml`) | Push to `smart` touching `installer/` | |
| Share server | Server (`server.yml`) | Push to `android` touching `share-server/` | |

Version numbers live in:

- **Android and iPhone:** `iosApp/Configuration/Version.xcconfig` on `android`, in `MARKETING_VERSION` (for example `1.1.0-beta.55`) and `CURRENT_PROJECT_VERSION` (the build number, which must go up every release).
- **Windows and Mac:** `composeApp/Configuration/DesktopVersion.properties` on `windows`, in `VERSION_NAME` and `VERSION_CODE`.
- **LG and Samsung:** `package.json` and `appinfo.json` on `smart`.

## 6. Publishing a release

1. Build what you want to publish and note each run's number.
2. Write the release notes, in Arabic, in `.github/release-notes.txt` on `android`.
3. Put the run numbers in `.github/tv-release` on `android`, one per line, in this order: APK, Windows, IPA, Mac Intel, Mac Apple chips. A blank line skips that platform.
4. Push. **Publish TV APK** (`tv-release.yml`) then does the rest:
   - refuses to go on if the share server has no owner yet;
   - uploads the files to the fixed releases;
   - offers the update to installed apps, but only for a build signed with the owner's key;
   - posts the notes to the Telegram channel «التحديثات twss» with `.github/telegram.mjs`.
5. For LG and Samsung, put the "Build LG and Samsung apps" run number in `.github/smart-release` on `smart` and push. **Publish LG and Samsung apps** uploads it and tells the channel.

`announced.json`, kept in the `tv` release, records what the channel has already been told, so nothing is announced twice. Old releases are never deleted. Release titles and descriptions can only be edited by the owner on GitHub.

## 7. Share server

A Cloudflare Worker named `twss-share` at <https://twss-share.f6j2b4msvy.workers.dev>. The apps learn its address at build time from `SHARE_SERVER_URL`, which now falls back to this address.

| Path | Does |
| --- | --- |
| `/vault` | Accounts. Each account is one parcel the app locks with the password before sending, so the server cannot read it. Up to 6 devices per account and 3,000 accounts |
| `/social` | Friends, what friends watched, comments on titles, private messages, scenes people marked to skip |
| `/party` | Watch-together rooms with a six-letter code, a live line and chat |
| `/shares`, `/g/<code>`, `/a/<code>/…` | Share codes: a friend watches through someone's addons without ever seeing the addons' addresses, which often hold account keys |
| `/addon/…` | TWSS's own catalogs: trending, sagas in story order, platforms with their own covers, ready folders |
| `/p/<token>` | Hands a friend's player a shared stream through a sealed link that expires |
| `/speed/<bytes>` | Random bytes for Automatic play's speed check |

Whoever makes the first share code becomes the server's owner, which is why publishing checks for an owner first. All of the server's data (accounts, friends, messages, rooms, codes, the owner key) exists only inside Cloudflare, with no backup.

To test it: `cd share-server && npm i --no-save miniflare@4`, then run each `*.test.mjs` with Node. All 6 test files passed on 26 Dec.

## 8. Subscribers bot

The bot lives in the private repo `3izt00-cmd/mushtarikeen-bot`, in a single file, `src/index.js`. It runs as a Cloudflare Worker with one SQLite Durable Object (`Store`), and Cloudflare deploys it on every push to `main`.

- **Setup:** open the Worker's address, paste the BotFather token, then press the claim link. The token is kept in Cloudflare, never in code.
- **Customers:** order a month or a year, choose a device, and pay. iPhone (30 SAR) and iPad (20 SAR) orders also show the "تطبيقات بلس" price and the total; renewals don't. After payment is approved, the customer gets a code, a subscribers group and download steps. The Android link is read from GitHub Releases.
- **Owner and admins:** the menu buttons for requests, ending soon, groups, all subscribers and 💾 backup, plus `/price`, `/pay`, `/dl`, `/contact`, `/admin`, `/code`, `/kick`, `/block` and `/csv`. Blocking a person stops them from subscribing, renewing or joining groups.
- **Every day at 14:00 UTC:** reminders for subscriptions about to end, and a count of waiting requests.
- **Backup:** the 💾 button sends a CSV of subscribers to the owner. It leaves out Telegram ids, blocked people, requests and prices, and nothing runs it automatically.
- **Tables:** users, subs, reqs, rooms (Telegram groups), seen, blocked, meta.

To test it, run the bot with fake Telegram and `node:sqlite` before pushing, because every push to `main` goes live.

## 9. Secrets

Set in `twss` → Settings → Secrets and variables → Actions. Values never go in code.

| Name | Used for |
| --- | --- |
| `TWSS_ANDROID_KEYSTORE_BASE64`, `TWSS_ANDROID_KEYSTORE_PASSWORD` | Signing the APK; installed apps only accept updates signed with this key, so never lose or change it |
| `TMDB_API_KEY`, `MDBLIST_API_KEY`, `OMDB_API_KEY` | Film data, built into the apps |
| `CLOUDFLARE_API_TOKEN` | Deploying the share server |
| `TELEGRAM_BOT_TOKEN`, `TELEGRAM_CHANNEL` | Announcing releases |
| `NUVIO_LOCAL_PROPERTIES_BASE64` | Build settings for the iPhone build |

A scan of every branch and the bot on 26 Dec found no secrets in the code.

## 10. Tests

| Suite | Where | How to run | Result on 26 Dec |
| --- | --- | --- | --- |
| Kotlin, Android | `android` | `./gradlew :composeApp:testAndroidHostTest --continue -Pnuvio.android.distribution=full -Pnuvio.ios.distribution=appstore` (Java 17) | 3,271 of 3,278 pass; 4 test files no longer compile |
| Kotlin, desktop | `windows` | `./gradlew :composeApp:desktopTest -x buildLinuxPlayerBridge --continue` (Java 25, plus `libmpv-dev`, `libgtk-3-dev`, GStreamer dev packages) | 2,421 of 2,438 pass; 13 test files no longer compile |
| LG and Samsung | `smart` | `node --test` on every `*.test.mjs` under `js/` and `services/` | 1,587 of 1,627 pass |
| Share server | `android/share-server` | See section 7 | All 6 files pass |
| Bot | `mushtarikeen-bot` | A fake-Telegram harness | Passes |

Almost every failure is a test written for the original app's screens, labels, icons or updater. Four look real and are worth fixing:

- three tests say custom posters are lost when opening a recommendation;
- one says the parental guide can bring up the player's controls.

Also check MDBList progress: the app posts to `/v2/scrobble` while its own tests expect `/scrobble`.

No workflow runs the Kotlin tests on `android`, and the Windows check runs only 2 test classes. The `audit/android` and `audit/windows` branches show how to run everything in CI.

Emulator walks of the real app run from the `rooms-walk` and `smart-walk` branches, and save pictures in the run's log. The latest walk could not open the font sheet, so beta.55's own-font feature has not been seen working.

## 11. The owner's standing rules

- Every published update is announced in the Telegram channel «التحديثات twss».
- Nothing people see may mention the original app's name. Its authors' credit stays in `NOTICE`, as the GPL requires.
- Old releases are never deleted.
- What is ready gets published; what is not gets fixed first, then published.
- Subscriptions are a month or a year only.

## 12. What to do next

Scored Impact × Urgency, 1 to 25.

| Priority | Score | What | Why |
| --- | --- | --- | --- |
| P0 | 16 | Back up the bot and share server data every day, automatically and in full | Only a manual subscribers CSV exists; accounts, friends, messages, codes and the owner key have no copy outside Cloudflare |
| P0 | 16 | Try beta.54 on a real iPhone | The download fix and the play choice have never run on a real iPhone |
| P1 | 12 | Run every test on every push | Regressions reach people unseen |
| P1 | 12 | Merge `android` and `windows` into one branch | 261 shared files already differ, and each branch has 75 to 85 commits the other lacks, so every fix is made twice |
| P1 | 12 | Turn on crash reports | Sentry is built in but switched off (`io.sentry.auto-init` is false), so crashes are invisible |
| P1 | 9 | Bring the Apple-chip Mac app up to date and try it on a real M Mac | It serves 1.1.50, and a friend reported stutter on a Mac |
| P1 | 9 | Check and publish Windows and Mac 1.1.52 | Computers lack Automatic play |
| P1 | 9 | See the own font working, then publish beta.55 | Builds pass, but nobody has seen it work |
| P1 | 9 | Fix LG and Samsung subtitles and room chat | Subtitles are cut at the bottom edge, and TV rooms have no chat |
| P1 | 9 | Decide whether Plus is charged on renewals | Needs to know how long a Plus subscription lasts |
| P2 | 6 | Release to a few people first | Every release reaches everyone at once |
| P2 | 4 | Tidy the branches | See section 2 |
| P2 | 4 | Remove the original app's name from the repo description and the 2.0.0, 2.0.1 and tv-installer release pages | Only the owner can edit these |
| P2 | 4 | Pay down risky code | 132 catch-all error handlers also swallow cancellation, 47 `!!`, 61 blocking calls in shared code (47 only read text), files up to 3,855 lines |

Fixed on 26 Dec: a build whose Cloudflare step failed used to ship with no share server address, which silently broke rooms, share codes and the speed check (`android` 54cb2a9, `windows` 1866684).

## 13. History

| Date | Version | What changed |
| --- | --- | --- |
| 26 Dec | beta.55 (not published) | A font the person brings, for the whole app |
| 26 Dec | beta.54 | Automatic play picks the source by line speed and device strength, with 4K when both allow; warmer words while a film starts; cinema-camera copies recognised by every name |
| 26 Dec | beta.53 | iPhone downloads that iOS cannot hand over are saved by the app itself |
| 26 Dec | beta.51–52, Windows 1.1.51 | Watch together on TWSS's own server with a room code and no account; the TV remote reaches Join |
| 25 Dec | beta.50, Mac 1.1.50 | The app is called TWSS; opening animation; Mac app for Apple chips; every release announced on Telegram; dates in Arabic digits no longer close the app |
| 25 Dec | beta.49 | Collections as rows with studio signs and story order; platforms with their own signs; every rating source; downloads with Arabic subtitles; iPhone downloads continue while locked |
| 24 Dec | beta.41–46 | Skip a scene in any film or episode; TV fixes for the remote and search; episode ratings, friends' comments and what they watched, six devices per account |
| 25–26 Dec | LG and Samsung 2.0.0–2.0.4 | The TV app and its installer; 2.0.4 brought Automatic play |

## 14. Gotchas

- **Two copies of the shared code:** `android` and `windows` each hold their own copy, so a change to the shared code has to be made on both.
- **Version numbers:** raise `CURRENT_PROJECT_VERSION` every release; Android refuses to install a build with a lower number over a higher one.
- **Server deploys:** a push that touches `share-server/` goes live at once through the Server workflow, and every Android build deploys it again. Server changes reach people without any app release.
- **Bot pushes:** a push to the bot's `main` goes live as soon as Cloudflare deploys it, so test first.
- **Release pages:** GitHub release pages can't be edited from automated sessions (403); the owner edits them by hand.
