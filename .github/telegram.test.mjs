// node --test .github/telegram.test.mjs
import test from 'node:test'
import assert from 'node:assert/strict'
import { plan } from './telegram.mjs'

const buttons = (result) => result.message.reply_markup.inline_keyboard.map(([it]) => it.url.split('/').pop())
const notes = '• شيء جديد <b> & غيره'
const first = plan({ runs: ['1', '2', '', '', ''], version: '1.1.0-beta.51', notes, known: {} })

test('a new version comes with its notes and only the platforms that are out', () => {
  assert.match(first.message.text, /beta\.51/)
  assert.match(first.message.text, /شيء جديد &lt;b&gt; &amp; غيره/)
  assert.deepEqual(buttons(first), ['twss.apk', 'twss.msi'])
})

test('a platform that follows gets a short post of its own', () => {
  const next = plan({ runs: ['1', '2', '3', '', ''], version: '1.1.0-beta.51', notes, known: first.after })
  assert.doesNotMatch(next.message.text, /شيء جديد/)
  assert.deepEqual(buttons(next), ['twss.ipa'])
})

test('running again, or building the same version again, says nothing', () => {
  assert.equal(plan({ runs: ['1', '2'], version: '1.1.0-beta.51', notes, known: first.after }), null)
  assert.equal(plan({ runs: ['9', '2'], version: '1.1.0-beta.51', notes, known: first.after }), null)
})

test('the next version leaves out platforms still on the old one', () => {
  const next = plan({ runs: ['5', '2'], version: '1.1.0-beta.52', notes, known: first.after })
  assert.match(next.message.text, /شيء جديد/)
  assert.deepEqual(buttons(next), ['twss.apk'])
})

test('an Android build installed apps would refuse is not announced', () => {
  assert.equal(plan({ runs: ['7'], version: '1.1.0-beta.53', notes, known: {}, androidOffered: false }), null)
})

test('long notes stay within what Telegram takes', () => {
  const long = plan({ runs: ['1'], version: '1.1.0-beta.54', notes: 'ا'.repeat(9000), known: {} })
  assert.ok(long.message.text.length < 4096)
})
