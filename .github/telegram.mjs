// Tells the Telegram channel about what was just published: what is new, and where to get it.
// Platforms are often published one after another, so announced.json remembers what the channel
// already knows: the first ones of a version come with its notes, later ones with a short post.
//
//   node .github/telegram.mjs            sends, then updates announced.json
//   node .github/telegram.mjs --dry-run  only shows the message
import { existsSync, readFileSync, writeFileSync } from 'node:fs'
import { pathToFileURL } from 'node:url'

const FILES = 'https://github.com/3izt00-cmd/twss/releases/download'

// In the order of the lines of .github/tv-release.
const PLATFORMS = [
  { id: 'android', button: '📱 أندرويد وتلفزيون', name: 'الأندرويد والتلفزيون', url: `${FILES}/tv/twss.apk` },
  { id: 'windows', button: '💻 ويندوز', name: 'الويندوز', url: `${FILES}/windows/twss.msi` },
  { id: 'iphone', button: '🍏 آيفون', name: 'الآيفون', url: `${FILES}/iphone/twss.ipa` },
  { id: 'mac', button: '🖥 ماك Intel', name: 'الماك (Intel)', url: `${FILES}/mac/twss.dmg` },
  { id: 'mac-m', button: '🖥 ماك M1 وأحدث', name: 'الماك (M1 وأحدث)', url: `${FILES}/mac/twss-m.dmg` },
]

const escape = (text) => text.replace(/&/g, '&amp;').replace(/</g, '&lt;').replace(/>/g, '&gt;')

// `known` maps a platform to the build and version last announced for it.
export function plan({ runs, version, notes, known, androidOffered = true }) {
  const fresh = PLATFORMS.filter(({ id }, line) => {
    const run = runs[line]
    if (!run || (id === 'android' && !androidOffered)) return false
    // The same version built again is not news.
    return known[id]?.run !== run && known[id]?.version !== version
  })
  if (!fresh.length) return null

  const short = version.replace(/^1\.1\.0-/, '')
  const firstOfVersion = !Object.values(known).some((it) => it.version === version)
  let text
  if (firstOfVersion) {
    // Telegram takes 4096 characters at most.
    const news = notes.trim().length > 3000 ? `${notes.trim().slice(0, 3000)}…` : notes.trim()
    text = `🎬 <b>تحديث جديد: TWSS ${escape(short)}</b>`
    if (news) text += `\n\n<b>وش الجديد:</b>\n${escape(news)}`
    text += '\n\n⬇️ حمّله من هنا:'
  } else {
    text = `✅ <b>TWSS ${escape(short)}</b> نزل الحين على ${fresh.map((it) => it.name).join(' و')}\n\n⬇️ حمّله من هنا:`
  }

  const after = { ...known }
  for (const it of fresh) after[it.id] = { run: runs[PLATFORMS.indexOf(it)], version }
  return {
    message: {
      text,
      parse_mode: 'HTML',
      link_preview_options: { is_disabled: true },
      reply_markup: { inline_keyboard: fresh.map((it) => [{ text: it.button, url: it.url }]) },
    },
    after,
  }
}

async function main() {
  const dryRun = process.argv.includes('--dry-run')
  const { VERSION, ANDROID_OFFERED, TELEGRAM_BOT_TOKEN: token, TELEGRAM_CHANNEL: channel } = process.env
  if (!VERSION) throw new Error('VERSION is not set')
  const read = (file) => (existsSync(file) ? readFileSync(file, 'utf8') : '')
  const result = plan({
    runs: read('.github/tv-release').split(/\r?\n/).map((line) => line.trim()),
    version: VERSION,
    notes: read('.github/release-notes.txt'),
    known: JSON.parse(read('announced.json') || '{}'),
    androidOffered: ANDROID_OFFERED !== 'no',
  })
  if (!result) return console.log('::notice::telegram: nothing new to tell')
  if (dryRun) return console.log(JSON.stringify(result, null, 2))

  let answer
  try {
    const response = await fetch(`https://api.telegram.org/bot${token}/sendMessage`, {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({ chat_id: channel, ...result.message }),
      signal: AbortSignal.timeout(30_000),
    })
    answer = await response.json()
  } catch (error) {
    // The address holds the bot's key, so only the kind of error is shown.
    throw new Error(`could not reach Telegram (${error.name})`)
  }
  if (!answer.ok) throw new Error(`Telegram said: ${answer.description}`)
  writeFileSync('announced.json', JSON.stringify(result.after, null, 2))
  console.log('::notice::telegram: the channel was told')
}

if (process.argv[1] && import.meta.url === pathToFileURL(process.argv[1]).href) {
  main().catch((error) => {
    console.log(`::error::telegram: ${error.message}`)
    process.exitCode = 1
  })
}
