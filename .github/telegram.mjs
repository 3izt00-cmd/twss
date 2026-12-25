// Tells the Telegram channel about a new version for LG and Samsung TVs, the way .github/telegram.mjs on
// the android branch does for the other apps. announced-smart.json remembers what the channel knows.
//   node .github/telegram.mjs [--dry-run]
import { existsSync, readFileSync, writeFileSync } from 'node:fs'
import { pathToFileURL } from 'node:url'

const FILES = 'https://github.com/3izt00-cmd/twss/releases/download/tv-installer/TWSS-TV-Installer-'
// The TV cannot fetch the app by itself: what people download is the program that puts it there.
const INSTALLERS = [
  ['💻 برنامج التركيب: ويندوز', 'Windows.exe'],
  ['🖥 برنامج التركيب: ماك M1 وأحدث', 'Mac-arm64.dmg'],
  ['🖥 برنامج التركيب: ماك Intel', 'Mac-x64.dmg'],
  ['📱 برنامج التركيب: جوال أندرويد', 'Android.apk'],
]
const escape = (text) => text.replace(/&/g, '&amp;').replace(/</g, '&lt;').replace(/>/g, '&gt;')

export function plan({ version, notes, known }) {
  if (known.version === version) return null
  const text = `📺 <b>TWSS لشاشات LG وسامسونج: ${escape(version)}</b> (نسخة تجريبية)\n\n<b>وش الجديد:</b>\n${escape(notes.trim().slice(0, 2500))}

<b>طريقة التركيب:</b>
1. نزّل برنامج التركيب على جهاز على نفس واي فاي الشاشة.
2. شغّل وضع المطور بالشاشة:
<b>LG:</b> نزّل تطبيق Developer Mode من متجر الشاشة، وادخل بحساب مطور LG (مجاني)، وشغّل Dev Mode وKey Server.
<b>سامسونج:</b> افتح Apps واكتب 12345، وشغّل Developer Mode، وحط IP الجهاز اللي عليه البرنامج، ثم طفّ الشاشة وشغّلها.
3. افتح البرنامج، اختر شاشتك، واضغط Install.

⬇️ حمّل برنامج التركيب:`
  return {
    message: {
      text,
      parse_mode: 'HTML',
      link_preview_options: { is_disabled: true },
      reply_markup: { inline_keyboard: INSTALLERS.map(([label, file]) => [{ text: label, url: FILES + file }]) },
    },
    after: { version },
  }
}

async function main() {
  const { VERSION, TELEGRAM_BOT_TOKEN: token, TELEGRAM_CHANNEL: channel } = process.env
  if (!VERSION) throw new Error('VERSION is not set')
  const read = (file) => (existsSync(file) ? readFileSync(file, 'utf8') : '')
  const result = plan({ version: VERSION, notes: read('.github/release-notes.txt'), known: JSON.parse(read('announced-smart.json') || '{}') })
  if (!result) return console.log('::notice::telegram: nothing new to tell')
  if (process.argv.includes('--dry-run')) return console.log(JSON.stringify(result, null, 2))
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
  writeFileSync('announced-smart.json', JSON.stringify(result.after, null, 2))
  console.log('::notice::telegram: the channel was told')
}

if (process.argv[1] && import.meta.url === pathToFileURL(process.argv[1]).href) {
  main().catch((error) => {
    console.log(`::error::telegram: ${error.message}`)
    process.exitCode = 1
  })
}
