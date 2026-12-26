// A friend without a phone: opens a room on the server for a film, and says what it hears from the app.
import { writeFileSync } from 'node:fs'
const server = process.env.ROOMS || 'https://twss-share.f6j2b4msvy.workers.dev', me = 'walk-friend-' + Math.random().toString(36).slice(2)
const rpc = async (name, body = {}) => (await fetch(`${server}/party/rpc/watch_party_${name}`, { method: 'POST', body: JSON.stringify({ p_device_id: me, ...body }), headers: { 'Content-Type': 'application/json' } })).json()
const key = 'movie|tt0458352||', began = Date.now()
const media = { type: 'movie', meta_id: 'tt0458352', meta_type: 'movie', video_id: 'tt0458352', title: 'The Devil Wears Prada' }
let now = { seq: 1, paused: false, position_ms: 20000, rate: 1, at: Date.now(), media_key: key, waiting: false }
const { party, member_id } = await rpc('create', { p_display_name: 'Khalid', p_media: media, p_playback: now })
writeFileSync('code.txt', party.code); const log = (...it) => console.log(((Date.now() - began) / 1000).toFixed(1) + 's', ...it); log('ROOM', party.code)
const line = new WebSocket(`${server.replace('http', 'ws')}/party/live/${party.id}/websocket?apikey=${me}&vsn=1.0.0`), topic = 'realtime:watch-party:' + party.id
const send = (event, payload, on = topic) => line.send(JSON.stringify({ topic: on, event, payload, ref: '1', join_ref: '1' }))
const say = (event, payload) => send('broadcast', { type: 'broadcast', event, payload })
const where = () => now.paused ? now.position_ms : now.position_ms + (Date.now() - now.at)
const play = (paused, position = where()) => { now = { ...now, seq: now.seq + 1, member_id, paused, waiting: false, position_ms: Math.round(position), at: Date.now() }; say('state', now); log('I', paused ? 'pause' : 'play', now.position_ms) }
line.onopen = () => { send('phx_join', { config: {} }); setTimeout(() => { const seat = { member_id, status: 'ready', media_key: key }; send('presence', { type: 'presence', event: 'track', payload: seat }); say('status', seat) }, 800) }
line.onmessage = ({ data }) => {
  const { event, payload } = JSON.parse(data); if (event !== 'broadcast') return
  const said = payload.payload
  if (payload.event === 'state') { if (said.seq > now.seq) now = said; log('HEARD state', JSON.stringify(said)) } else log('HEARD', payload.event, JSON.stringify(said).slice(0, 200))
  if (payload.event === 'state_request') { say('state', now); say('status', { member_id, status: 'ready', media_key: key }) }
}
setInterval(() => send('heartbeat', {}, 'phoenix'), 15000)
for (const [name, paused] of [['SIGUSR1', true], ['SIGUSR2', false]]) try { process.on(name, () => play(paused)) } catch {}
setTimeout(async () => { await rpc('end', { p_party_id: party.id }); process.exit(0) }, 9 * 60000)
