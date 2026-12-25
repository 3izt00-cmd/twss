// مشتركيني: بوت يسجّل المشتركين. اكتب له «محمد شهر» وهو يعطيه كود ومجموعة وتاريخ انتهاء.
import { DurableObject } from "cloudflare:workers";

const SIZE = 10, GRACE = 3, BATCH = 30;
const DUR = [[30, "شهر"], [90, "3 شهور"], [180, "6 شهور"], [365, "سنة"]];
const MENU = { reqs: "📥 الطلبات", soon: "⏰ قربوا ينتهون", groups: "👥 المجموعات", all: "📋 المشتركين", backup: "💾 نسخة احتياطية", help: "❔ مساعدة" };
const esc = (s) => String(s ?? "").replace(/[&<>]/g, (c) => ({ "&": "&amp;", "<": "&lt;", ">": "&gt;" })[c]);
const today = () => new Date(Date.now() + 108e5).toISOString().slice(0, 10);
const add = (d, n) => new Date(Date.parse(d) + n * 864e5).toISOString().slice(0, 10);
const left = (d) => Math.round((Date.parse(d) - Date.parse(today())) / 864e5);
const digits = (s) => s.replace(/[٠-٩]/g, (d) => "٠١٢٣٤٥٦٧٨٩".indexOf(d));
const rnd = (n, a = "ABCDEFGHJKMNPQRSTUVWXYZ23456789") => [...crypto.getRandomValues(new Uint32Array(n))].map((x) => a[x % a.length]).join("");
const btn = (text, callback_data) => ({ text, callback_data });
const ends = (s) => { const d = left(s.end); return s.stopped ? "موقوف" : d < 0 ? `انتهى ${s.end}` : d === 0 ? "ينتهي اليوم" : `${s.end} (باقي ${d} يوم)`; };
const light = (s) => { const d = left(s.end); return s.stopped ? "⚪️" : d < 0 ? "🔴" : d <= 3 ? "🟡" : "🟢"; };

// «محمد 3 شهور» يرجع الاسم وتاريخ الانتهاء. بدون مدة يرجع الاسم بس
export function parse(line) {
  const t = digits(line).replace(/[،,;\t]+/g, " ").replace(/\s+/g, " ").trim();
  let m = t.match(/^(.*?)\s*(\d{4})[-/](\d{1,2})[-/](\d{1,2})$/), end;
  if (m) end = [m[2], m[3], m[4]];
  else if ((m = t.match(/^(.*?)\s*(\d{1,2})[-/](\d{1,2})[-/](\d{4})$/))) end = [m[4], m[3], m[2]];
  if (end) {
    const e = end.map((x, i) => (i ? x.padStart(2, "0") : x)).join("-"), d = new Date(e + "T00:00:00Z");
    if (isNaN(d) || d.toISOString().slice(0, 10) !== e || +end[0] < 2020 || +end[0] > 2100) return { bad: true, name: m[1] };
    return { name: m[1].trim(), end: e };
  }
  m = t.match(/^(.*?)\s*(?:(?<![\d])(\d{1,4})\s*)?(يومين|يوم|أيام|ايام|أسبوعين|اسبوعين|أسبوع|اسبوع|أسابيع|اسابيع|شهرين|شهر|شهور|أشهر|اشهر|سنتين|سنة|سنه|سنوات|سنين)$/);
  if (m && (m[1] === "" || /\s$|\d$/.test(t.slice(0, t.length - m[3].length)))) {
    const u = m[3], one = u.startsWith("يوم") || u.endsWith("يام") ? 1 : /سبوع|سابيع/.test(u) ? 7 : /شهر|شهور|شهر/.test(u) ? 30 : 365;
    const days = one * (/ين$/.test(u) && u !== "سنين" ? 2 : +(m[2] || 1));
    if (days > 0 && days <= 3650) return { name: m[1].trim(), days };
  }
  return { name: t };
}

export class Store extends DurableObject {
  constructor(ctx, env) {
    super(ctx, env);
    this.q = (s, ...a) => ctx.storage.sql.exec(s, ...a).toArray();
    this.q(`CREATE TABLE IF NOT EXISTS subs(id INTEGER PRIMARY KEY AUTOINCREMENT, code TEXT UNIQUE, name TEXT, grp INTEGER, start TEXT, end TEXT, stopped INTEGER DEFAULT 0, tg INTEGER, link TEXT UNIQUE, told TEXT DEFAULT '', device TEXT DEFAULT '', kicked INTEGER DEFAULT 0)`);
    this.q(`CREATE TABLE IF NOT EXISTS rooms(n INTEGER PRIMARY KEY, chat INTEGER UNIQUE, title TEXT, link TEXT)`);
    this.q(`CREATE TABLE IF NOT EXISTS reqs(tg INTEGER PRIMARY KEY, id TEXT, step TEXT, days INTEGER, name TEXT, device TEXT, sub INTEGER, user TEXT, at INTEGER)`);
    this.q(`CREATE TABLE IF NOT EXISTS meta(k TEXT PRIMARY KEY, v TEXT)`);
    this.q(`CREATE TABLE IF NOT EXISTS seen(id INTEGER PRIMARY KEY)`);
  }
  get(k) { const r = this.q("SELECT v FROM meta WHERE k=?", k)[0]; return r ? JSON.parse(r.v) : null; }
  set(k, v) { this.q("INSERT INTO meta VALUES(?,?) ON CONFLICT(k) DO UPDATE SET v=excluded.v", k, JSON.stringify(v)); }
  sub(id) { return this.q("SELECT * FROM subs WHERE id=?", +id)[0]; }

  async call(method, body, token = this.get("token")) {
    for (let i = 0; ; i++) {
      const form = body instanceof FormData;
      let r;
      try {
        r = await (await fetch(`${this.env.TG_API}/bot${token}/${method}`, { method: "POST", ...(form ? { body } : { headers: { "Content-Type": "application/json" }, body: JSON.stringify(body) }) })).json();
      } catch { return { ok: false, error_code: 0, description: "network" }; } // نص الخطأ الأصلي ممكن يحتوي التوكن
      if (r.error_code === 429 && i < 2 && (r.parameters?.retry_after ?? 99) <= 5) { await new Promise((x) => setTimeout(x, r.parameters.retry_after * 1e3 + 200)); continue; }
      if (!r.ok) console.log(method, r.error_code, r.description);
      return r;
    }
  }
  say(chat_id, text, rows, extra = {}) {
    return this.call("sendMessage", { chat_id, text: text.slice(0, 4000), parse_mode: "HTML", link_preview_options: { is_disabled: true }, ...(rows ? { reply_markup: { inline_keyboard: rows } } : {}), ...extra });
  }

  // المقاعد: المشترك يحجز مكانه لين ينتهي، ومعه مهلة 3 أيام
  seats(but = 0) {
    const m = new Map();
    for (const r of this.q("SELECT grp, COUNT(*) n FROM subs WHERE stopped=0 AND end>=? AND id<>? GROUP BY grp", add(today(), -GRACE), but)) m.set(r.grp, r.n);
    return m;
  }
  free(m) { let g = 1; while ((m.get(g) || 0) >= SIZE) g++; m.set(g, (m.get(g) || 0) + 1); return g; }
  create(list) {
    const m = this.seats(), ids = [];
    this.ctx.storage.transactionSync(() => {
      for (const { name, end } of list) {
        let code; do code = "M-" + rnd(5); while (this.q("SELECT 1 FROM subs WHERE code=?", code).length);
        ids.push(this.q("INSERT INTO subs(code,name,grp,start,end,link) VALUES(?,?,?,?,?,?) RETURNING id", code, name.slice(0, 80), end >= add(today(), -GRACE) ? this.free(m) : 1, today(), end, rnd(16))[0].id);
      }
    });
    return ids;
  }
  renew(id, days) {
    const s = this.sub(id); if (!s) return null;
    const m = this.seats(s.id), g = (m.get(s.grp) || 0) < SIZE ? s.grp : this.free(m);
    this.q("UPDATE subs SET end=?, stopped=0, told='', kicked=0, grp=? WHERE id=?", add(left(s.end) > 0 && !s.stopped ? s.end : today(), days), g, s.id);
    return this.sub(id);
  }

  client(s) { return `الاسم: ${s.name}\nكودك: ${s.code}\nالمجموعة: ${s.grp}\nينتهي: ${s.end}`; }
  card(s) { return `${light(s)} <b>${esc(s.name)}</b>\nالكود: <code>${s.code}</code>\nالمجموعة: ${s.grp}\nالانتهاء: ${ends(s)}${s.device ? `\nالجهاز: ${esc(s.device)}` : ""}${s.tg ? "\nمربوط بالبوت" : ""}`; }
  keys(s) {
    const t = `${this.client(s)}${s.tg ? "" : `\nرابط التذكير: https://t.me/${this.get("bot")}?start=s_${s.link}`}`;
    return [DUR.map(([d, n]) => btn("+ " + n, `r:${s.id}:${d}`)), [t.length <= 256 ? { text: "انسخ بياناته للعميل", copy_text: { text: t } } : btn("بيانات العميل", `t:${s.id}`)], [btn(s.stopped ? "رجّعه" : "أوقفه", `s:${s.id}`), btn("احذفه", `d:${s.id}`)]];
  }
  async edit(cb, text, rows) {
    return this.call("editMessageText", { chat_id: cb.message.chat.id, message_id: cb.message.message_id, text, parse_mode: "HTML", reply_markup: { inline_keyboard: rows || [] } });
  }
  menu(to, text) {
    const k = Object.values(MENU).map((text) => ({ text }));
    return this.say(to, text, null, { reply_markup: { keyboard: [[k[0], k[1]], [k[2], k[3]], [k[4], k[5]]], resize_keyboard: true, is_persistent: true } });
  }
  help(to) {
    return this.menu(to, "<b>التسجيل</b>\nاكتب الاسم والمدة:\n<code>محمد شهر</code>\n<code>سارة 3 شهور</code>\n<code>خالد 2027-01-15</code>\n\nعندك كثير؟ أرسلهم مرة وحدة، كل واحد في سطر.\n\n<b>اشتراك العملاء لحالهم</b>\nأعطهم رابط البوت. يكتبون «اشتراك»، وطلبهم يجيك تعتمده بضغطة.\n/pay تحفظ بيانات حسابك عشان ترسلها للعميل بنسخة وحدة.\n/auto يعتمد الطلبات لحاله بدون ما يسألك.\n\n<b>القروبات</b>\nسوّ قروب وضفني فيه كمشرف، ومعي صلاحية دعوة الأعضاء وحظرهم. أربطه بالمجموعة اللي عليها الدور لحالي.\n\n<b>البحث</b>\nاكتب الاسم أو الكود بس.\n\n<b>التعديل</b>\n<code>/name M-XXXXX الاسم الجديد</code>\n<code>/date M-XXXXX 2027-01-15</code>");
  }

  list(kind, page = 0) {
    const N = 20, w = kind === "soon" ? "stopped=0 AND end BETWEEN ? AND ?" : "1=1", a = kind === "soon" ? [add(today(), -GRACE), add(today(), 3)] : [];
    const n = this.q(`SELECT COUNT(*) n FROM subs WHERE ${w}`, ...a)[0].n;
    const l = this.q(`SELECT * FROM subs WHERE ${w} ORDER BY stopped, end<?, end, id LIMIT ? OFFSET ?`, ...a, kind === "soon" ? "" : today(), N, page * N);
    const rows = l.map((s) => [btn(`${light(s)} ${s.name.slice(0, 28)}، ${s.stopped ? "موقوف" : left(s.end) < 0 ? "منتهي" : left(s.end) === 0 ? "اليوم" : left(s.end) + " يوم"}`, `o:${s.id}`)]);
    const nav = []; if (page) nav.push(btn("السابق", `l:${kind}:${page - 1}`)); if ((page + 1) * N < n) nav.push(btn("التالي", `l:${kind}:${page + 1}`));
    if (nav.length) rows.push(nav);
    return [n ? `<b>${kind === "soon" ? "ينتهون خلال 3 أيام، أو انتهوا قريب" : "كل المشتركين"}: ${n}</b>\nاضغط الاسم عشان تجدد له.` : kind === "soon" ? "ما فيه أحد قرب ينتهي ✅" : "ما فيه مشتركين للحين. اكتب مثلًا: <code>محمد شهر</code>", rows];
  }

  // القروبات: طلب الانضمام ينقبل فقط لمن اشتراكه فعّال في نفس المجموعة
  room(n) { return this.q("SELECT * FROM rooms WHERE n=? AND chat IS NOT NULL", n)[0]; }
  async invite(s) {
    if (!s?.tg || s.stopped || left(s.end) < 0) return;
    const g = this.room(s.grp);
    if (g?.link) return this.say(s.tg, `مجموعتك جاهزة. اضغط الزر واطلب الانضمام، وبندخلك على طول.`, [[{ text: "ادخل المجموعة", url: g.link }]]);
    const k = "need" + s.grp;
    if (!this.get(k)) { this.set(k, 1); await this.say(this.get("owner"), `المجموعة ${s.grp} ما لها قروب للحين. سوّ قروب جديد وضفني فيه كمشرف، وأنا أرسل الرابط لأعضائها.`); }
  }
  async kick(s) { // يطلعه من القروب بدون حظر دائم، عشان يقدر يرجع إذا جدد
    const g = this.room(s.grp);
    if (!g || !s.tg || this.q("SELECT 1 FROM subs WHERE tg=? AND grp=? AND id<>? AND stopped=0 AND end>=?", s.tg, s.grp, s.id, add(today(), -GRACE)).length) return true;
    const b = await this.call("banChatMember", { chat_id: g.chat, user_id: s.tg });
    if (b.ok) await this.call("unbanChatMember", { chat_id: g.chat, user_id: s.tg, only_if_banned: true });
    return b.ok || b.error_code === 400;
  }
  async member(m) { // انضاف البوت لقروب، أو انطرد منه
    const own = this.get("owner"), c = m.chat, n = m.new_chat_member || {};
    if (c.type !== "group" && c.type !== "supergroup") return;
    const cur = this.q("SELECT * FROM rooms WHERE chat=?", c.id)[0];
    if (n.status === "left" || n.status === "kicked") { if (cur) { this.q("DELETE FROM rooms WHERE chat=?", c.id); await this.say(own, `انفصل القروب «${esc(cur.title)}» عن المجموعة ${cur.n}.`); } return; }
    if (!cur && m.from.id !== own) return this.call("leaveChat", { chat_id: c.id });
    if (n.status !== "administrator" || !n.can_invite_users || !n.can_restrict_members) return this.say(own, `دخلت «${esc(c.title)}»، بس أحتاج أكون مشرف ومعي صلاحية دعوة الأعضاء وصلاحية حظرهم.`);
    if (cur?.link) return;
    const l = await this.call("createChatInviteLink", { chat_id: c.id, name: "مشتركيني", creates_join_request: true });
    if (!l.ok) return this.say(own, `ما قدرت أسوي رابط لقروب «${esc(c.title)}». تأكد من صلاحياتي.`);
    let i = cur?.n || 1; if (!cur) while (this.room(i)) i++;
    this.q("INSERT INTO rooms VALUES(?,?,?,?) ON CONFLICT(n) DO UPDATE SET chat=excluded.chat, title=excluded.title, link=excluded.link", i, c.id, c.title || "", l.result.invite_link);
    this.set("need" + i, null);
    const w = this.q("SELECT * FROM subs WHERE grp=? AND tg IS NOT NULL AND stopped=0 AND end>=?", i, today());
    await this.say(own, `ربطت «${esc(c.title)}» بالمجموعة ${i} ✅${w.length ? ` وأرسلت الرابط لـ${w.length} من أعضائها.` : ""}`);
    for (const s of w) await this.invite(s);
  }
  async join(j) {
    const g = this.q("SELECT * FROM rooms WHERE chat=?", j.chat.id)[0]; if (!g) return;
    const ok = this.q("SELECT 1 FROM subs WHERE tg=? AND grp=? AND stopped=0 AND end>=?", j.from.id, g.n, today()).length;
    await this.call(ok ? "approveChatJoinRequest" : "declineChatJoinRequest", { chat_id: j.chat.id, user_id: j.from.id });
  }

  reqText(q) { return `<b>${q.sub ? "طلب تجديد" : "طلب اشتراك جديد"}</b>\nرقم الطلب: <code>${this.ref(q)}</code>\nالاسم: ${esc(q.name)}\nالجهاز: ${esc(q.device || "ما كتب")}\nالمدة: ${DUR.find(([d]) => d === q.days)?.[1]}\nالحساب: ${q.user ? "@" + esc(q.user) : `<a href="tg://user?id=${q.tg}">افتح محادثته</a>`}`; }
  ref(q) { return "R-" + q.id.slice(0, 5); }
  payText(q) { return `${this.get("pay") || ""}\nرقم طلبك: ${this.ref(q)}\nالمدة: ${DUR.find(([d]) => d === q.days)?.[1]}\nاكتب رقم الطلب في ملاحظة التحويل.`.trim(); }
  reqKeys(q) { const t = this.payText(q); return [...(this.get("pay") && t.length <= 256 ? [[{ text: "انسخ رسالة الدفع", copy_text: { text: t } }, ...(q.user ? [{ text: "افتح محادثته", url: `https://t.me/${q.user}` }] : [])]] : []), [btn("✅ وصل التحويل، اعتمد", `ok:${q.id}`), btn("ارفض", `no:${q.id}`)]]; }
  async submit(tg) {
    this.q("UPDATE reqs SET step='wait', at=? WHERE tg=?", Date.now(), tg);
    const q = this.q("SELECT * FROM reqs WHERE tg=?", tg)[0];
    if (this.get("auto")) return this.accept(q);
    const o = this.get("contact");
    await this.say(tg, `وصل طلبك ✅\nرقمه: <code>${this.ref(q)}</code>\n${o ? "تواصل مع صاحب المتجر عشان الدفع، وبعدها يتفعّل اشتراكك هنا." : "صاحب المتجر بيتواصل معك عشان الدفع، وبعدها يتفعّل اشتراكك هنا."}`, o ? [[{ text: "تواصل للدفع", url: `https://t.me/${o}?text=${encodeURIComponent(`السلام عليكم، أبي أدفع لطلب ${this.ref(q)}`)}` }]] : undefined);
    await this.say(this.get("owner"), this.reqText(q), this.reqKeys(q));
  }
  async accept(q) {
    this.q("DELETE FROM reqs WHERE tg=?", q.tg);
    let s = q.sub ? this.renew(q.sub, q.days) : null;
    if (!s) { const id = this.create([{ name: q.name, end: add(today(), q.days) }])[0]; this.q("UPDATE subs SET tg=?, device=? WHERE id=?", q.tg, q.device || "", id); s = this.sub(id); }
    await this.say(q.tg, `${q.sub ? "تجدد" : "تفعّل"} اشتراكك ✅\n\n${esc(this.client(s))}`);
    await this.invite(s);
    if (this.get("auto")) await this.say(this.get("owner"), `${q.sub ? "تجديد" : "اشتراك جديد"} انعتمد لحاله:\n` + this.card(s), this.keys(s));
    return s;
  }

  // صاحب المتجر
  async owner(to, raw) {
    const text = raw.trim(), key = Object.keys(MENU).find((k) => MENU[k] === text);
    if (!text) return this.help(to);
    if (key === "help" || text === "/start" || text === "/help") return this.help(to);
    if (key === "reqs") {
      const l = this.q("SELECT * FROM reqs WHERE step='wait' ORDER BY at LIMIT 15");
      if (!l.length) return this.say(to, "ما فيه طلبات جديدة.");
      for (const q of l) await this.say(to, this.reqText(q), this.reqKeys(q));
      return;
    }
    if (text === "/pay" || text.startsWith("/pay ") || text.startsWith("/pay\n")) {
      const v = text.slice(4).trim();
      if (!v) return this.say(to, `${this.get("pay") ? `رسالة الدفع الحالية:\n${esc(this.get("pay"))}\n\n` : ""}اكتب بيانات حسابك بعد الأمر، مثال:\n<code>/pay الراجحي: رقم الآيبان\nبرق: رقم الجوال\nالاسم: اسمك</code>\nتطلع لك جاهزة للنسخ مع كل طلب، وما يشوفها أحد غيرك في البوت.`);
      if (v.length > 170) return this.say(to, "اختصرها إلى 170 حرف عشان يشتغل زر النسخ.");
      this.set("pay", v); return this.say(to, "انحفظت رسالة الدفع ✅");
    }
    if (text === "/auto") { const a = !this.get("auto"); this.set("auto", a); return this.say(to, a ? "صرت أعتمد كل الطلبات لحالي. انتبه: أي أحد يكلم البوت يتفعّل له اشتراك بدون ما تتأكد من دفعه.\nاكتب /auto مرة ثانية عشان توقفها." : "رجعت أسألك قبل كل اشتراك."); }
    if (key === "soon" || key === "all") return this.say(to, ...this.list(key));
    if (key === "groups") {
      const m = [...this.seats()].sort((a, b) => a[0] - b[0]);
      return this.say(to, m.length ? "<b>المجموعات</b>\n" + m.map(([g, n]) => `${g}. ${"●".repeat(n)}${"○".repeat(Math.max(0, SIZE - n))} ${n} من ${SIZE}${this.room(g) ? "" : " (بدون قروب)"}`).slice(0, 90).join("\n") : "ما فيه مجموعات للحين.", Array.from({ length: Math.ceil(Math.min(m.length, 90) / 5) }, (_, i) => m.slice(i * 5, i * 5 + 5).map(([g]) => btn(String(g), `g:${g}`))));
    }
    if (key === "backup") return this.backup(to);
    let c = text.match(/^\/(name|date)\s+(\S+)\s+(.+)$/);
    if (c) {
      const s = this.q("SELECT * FROM subs WHERE code=?", c[2].toUpperCase())[0];
      if (!s) return this.say(to, "ما لقيت هالكود.");
      if (c[1] === "name") this.q("UPDATE subs SET name=? WHERE id=?", c[3].slice(0, 80), s.id);
      else {
        const p = parse("x " + c[3]); if (!p.end) return this.say(to, "اكتب التاريخ كذا: 2027-01-15");
        const m = this.seats(s.id);
        this.q("UPDATE subs SET end=?, told='', grp=? WHERE id=?", p.end, (m.get(s.grp) || 0) < SIZE ? s.grp : this.free(m), s.id);
      }
      const n = this.sub(s.id); return this.say(to, "تعدّل ✅\n" + this.card(n), this.keys(n));
    }
    if (text.startsWith("/")) return this.help(to);

    const L = text.split("\n").map((x) => x.trim()).filter(Boolean).map((x) => ({ raw: x, ...parse(x) }));
    const bad = L.filter((x) => x.bad || !x.name);
    if (bad.length) return this.say(to, `ما سجّلت شي. عدّل هالأسطر وأرسلها كلها مرة ثانية:\n${bad.slice(0, 10).map((x) => esc(x.raw)).join("\n")}\n\nمثال: <code>محمد شهر</code>`);
    const end = (x) => x.end || (x.days ? add(today(), x.days) : null);
    if (L.length === 1 && !end(L[0])) { // اسم أو كود بدون مدة: بحث، ومعه خيار التسجيل
      const s = L[0].name, hit = this.q("SELECT * FROM subs WHERE code=? OR instr(lower(name || ' ' || device), lower(?))>0 ORDER BY stopped, end DESC LIMIT 8", s.toUpperCase(), s);
      if (hit.length === 1 && hit[0].code === s.toUpperCase()) return this.say(to, this.card(hit[0]), this.keys(hit[0]));
      if (/^m-/i.test(s)) return this.say(to, "ما لقيت هالكود.");
      return this.ask(to, L, hit);
    }
    if (L.some((x) => !end(x))) return this.ask(to, L, []);
    return this.register(to, L.map((x) => ({ name: x.name, end: end(x) })));
  }
  ask(to, L, hit) {
    const id = rnd(6);
    this.set("pend", [...(this.get("pend") || []).slice(-9), { id, list: L.map((x) => ({ name: x.name, end: x.end || (x.days ? add(today(), x.days) : null) })) }]);
    const n = L.filter((x) => !x.end && !x.days).length, rows = hit.map((s) => [btn(`${light(s)} ${s.name.slice(0, 28)}، ${s.code}`, `o:${s.id}`)]);
    rows.push(DUR.map(([d, t]) => btn(t, `n:${id}:${d}`)));
    return this.say(to, L.length === 1 ? `${hit.length ? "لقيت هالأسماء. اضغط واحد منهم، أو سجّل" : "كم مدة"} <b>${esc(L[0].name)}</b>${hit.length ? " كمشترك جديد:" : "؟"}` : `كم مدة اللي ما كتبت لهم مدة؟ عددهم ${n}`, rows);
  }
  async register(to, list) {
    const ids = this.create(list);
    if (ids.length === 1) { const s = this.sub(ids[0]); return this.say(to, "تسجّل ✅\n" + this.card(s), this.keys(s)); }
    const l = ids.map((i) => this.sub(i)), g = [...new Set(l.map((s) => s.grp))].sort((a, b) => a - b);
    await this.say(to, `تسجّل ${l.length} مشترك ✅\nالمجموعات: ${g.length > 20 ? `${g[0]} إلى ${g.at(-1)}` : g.join("، ")}\n\n` + l.slice(0, 40).map((s) => `<code>${s.code}</code> ${esc(s.name)}، م${s.grp}`).join("\n") + (l.length > 40 ? `\nوغيرهم ${l.length - 40}. الأكواد كلها في الملف.` : ""));
    if (l.length > 40) await this.backup(to);
  }
  async backup(to) {
    const l = this.q("SELECT * FROM subs ORDER BY id"), c = (v) => { v = String(v ?? ""); if (/^[=+\-@]/.test(v)) v = "'" + v; return `"${v.replace(/"/g, '""')}"`; };
    const f = new FormData(); f.set("chat_id", String(to)); f.set("caption", `${l.length} مشترك`);
    f.set("document", new File(["\ufeff" + [["الاسم", "الكود", "المجموعة", "البداية", "الانتهاء", "الجهاز", "الحالة"], ...l.map((s) => [s.name, s.code, s.grp, s.start, s.end, s.device, s.stopped ? "موقوف" : left(s.end) < 0 ? "منتهي" : "فعّال"])].map((r) => r.map(c).join(",")).join("\r\n")], `mushtarikeen-${today()}.csv`, { type: "text/csv" }));
    return this.call("sendDocument", f);
  }

  async tap(cb) {
    const to = cb.from.id, [k, a, b] = (cb.data || "").split(":");
    let note = "";
    const show = async (s, t = "") => { note = t; await this.edit(cb, this.card(s), this.keys(s)); };
    if (k === "n") {
      const all = this.get("pend") || [], p = all.find((x) => x.id === a);
      if (!p || !DUR.some(([d]) => d === +b)) note = "هالطلب قديم. اكتب الاسم مرة ثانية.";
      else { this.set("pend", all.filter((x) => x !== p)); await this.edit(cb, "تم ✅"); await this.register(to, p.list.map((x) => ({ name: x.name, end: x.end || add(today(), +b) }))); }
    } else if (k === "ok" || k === "no") {
      const q = this.q("SELECT * FROM reqs WHERE id=? AND step='wait'", a)[0];
      if (!q) note = "هالطلب انتهى من قبل.";
      else if (k === "ok") { const s = await this.accept(q); await this.edit(cb, "انعتمد ✅\n" + this.card(s), this.keys(s)); }
      else { this.q("DELETE FROM reqs WHERE tg=?", q.tg); await this.edit(cb, `انرفض طلب ${esc(q.name)}.`); await this.say(q.tg, "ما انعتمد طلبك. تواصل مع صاحب المتجر."); }
    } else if (k === "l") { const [t, r] = this.list(a === "soon" ? "soon" : "all", Math.max(0, +b || 0)); await this.edit(cb, t, r); }
    else if (k === "g") {
      const l = this.q("SELECT * FROM subs WHERE grp=? AND stopped=0 AND end>=? ORDER BY end", +a, add(today(), -GRACE));
      await this.say(to, `<b>مجموعة ${+a}</b>، ${l.length} من ${SIZE}`, l.map((s) => [btn(`${light(s)} ${s.name.slice(0, 28)}، ${left(s.end)} يوم`, `o:${s.id}`)]));
    } else {
      const s = this.sub(a);
      if (!s) note = "المشترك محذوف.";
      else if (k === "o") await this.say(to, this.card(s), this.keys(s));
      else if (k === "t") await this.say(to, `<pre>${esc(this.client(s))}</pre>${s.tg ? "" : `\nhttps://t.me/${this.get("bot")}?start=s_${s.link}`}`);
      else if (k === "r" && DUR.some(([d]) => d === +b)) { const n = this.renew(a, +b); await show(n, `تجدد إلى ${n.end}${n.grp !== s.grp ? `، ومجموعته صارت ${n.grp}` : ""}`); if (n.tg) { await this.say(n.tg, "تجدد اشتراكك ✅\n\n" + esc(this.client(n))); if (s.kicked || s.stopped || n.grp !== s.grp || left(s.end) < 0) await this.invite(n); } }
      else if (k === "s") {
        const m = this.seats(s.id);
        this.q("UPDATE subs SET stopped=?, grp=? WHERE id=?", s.stopped ? 0 : 1, s.stopped && (m.get(s.grp) || 0) >= SIZE ? this.free(m) : s.grp, s.id);
        if (s.stopped) { this.q("UPDATE subs SET kicked=0 WHERE id=?", s.id); await this.invite(this.sub(a)); } else { await this.kick(s); this.q("UPDATE subs SET kicked=1 WHERE id=?", s.id); }
        await show(this.sub(a), s.stopped ? "رجع الاشتراك" : "توقف، وصار مكانه فاضي");
      } else if (k === "d") await this.edit(cb, `متأكد تحذف <b>${esc(s.name)}</b>؟ ما يرجع بعد الحذف.`, [[btn("إيه، احذفه", `x:${s.id}`), btn("لا", `c:${s.id}`)]]);
      else if (k === "x") { await this.kick(s); this.q("DELETE FROM subs WHERE id=?", s.id); await this.edit(cb, `انحذف ${esc(s.name)}.`); }
      else if (k === "c") await show(s);
    }
    await this.call("answerCallbackQuery", { callback_query_id: cb.id, ...(note ? { text: note.slice(0, 190) } : {}) });
  }

  // العميل: يشوف اشتراكه فقط، ويوصله التذكير
  async customer(u, text) {
    const k = text.match(/^\/start s_(\w+)$/);
    if (k) { const h = this.q("UPDATE subs SET tg=?, link=? WHERE link=? AND tg IS NULL RETURNING *", u.id, rnd(16), k[1])[0]; if (h) await this.invite(h); }
    const q = this.q("SELECT * FROM reqs WHERE tg=?", u.id)[0];
    if (q && !text.startsWith("/")) {
      if (q.step === "wait") return this.say(u.id, "طلبك وصل، وننتظر اعتماده.", [[btn("ألغِ الطلب", "cx")]]);
      if (!text) return this.say(u.id, "اكتبها كتابة لو سمحت.");
      if (q.step === "name") { this.q("UPDATE reqs SET name=?, step='device' WHERE tg=?", text.slice(0, 60), u.id); return this.say(u.id, "وش جهازك؟ مثال: iPhone 15"); }
      if (q.step === "device") { this.q("UPDATE reqs SET device=? WHERE tg=?", text.slice(0, 80), u.id); return this.submit(u.id); }
    }
    const l = this.q("SELECT * FROM subs WHERE tg=? AND stopped=0 ORDER BY end DESC LIMIT 5", u.id);
    if (!l.length) return this.say(u.id, "حياك الله 👋\nتبي تشترك؟ اختر المدة:", [DUR.map(([d, n]) => btn(n, `q:0:${d}`))]);
    for (const s of l) { const g = this.room(s.grp); await this.say(u.id, `كودك: <code>${s.code}</code>\nالمجموعة: ${s.grp}\nالانتهاء: ${ends(s)}\n\nتبي تجدد؟ اختر المدة:`, [DUR.map(([d, n]) => btn(n, `q:${s.id}:${d}`)), ...(g?.link && left(s.end) >= 0 ? [[{ text: "ادخل المجموعة", url: g.link }]] : [])]); }
  }
  async customerTap(cb) {
    const u = cb.from, [k, a, b] = (cb.data || "").split(":");
    await this.call("answerCallbackQuery", { callback_query_id: cb.id });
    if (k === "cx") { this.q("DELETE FROM reqs WHERE tg=?", u.id); return this.say(u.id, "تلغى الطلب."); }
    if (k !== "q" || !DUR.some(([d]) => d === +b)) return;
    if (this.q("SELECT 1 FROM reqs WHERE tg=? AND step='wait'", u.id).length) return this.say(u.id, "طلبك السابق للحين ينتظر الاعتماد.", [[btn("ألغِ الطلب", "cx")]]);
    const s = +a ? this.sub(a) : null; if (+a && s?.tg !== u.id) return;
    this.q("INSERT OR REPLACE INTO reqs VALUES(?,?,?,?,?,?,?,?,?)", u.id, rnd(10), "name", +b, s?.name || "", s?.device || "", s?.id || null, u.username || "", Date.now());
    return s ? this.submit(u.id) : this.say(u.id, "وش اسمك؟");
  }

  async update(u, secret) {
    if (!secret || secret !== this.get("secret")) return false;
    if (this.q("SELECT 1 FROM seen WHERE id=?", u.update_id).length) return true;
    this.q("INSERT INTO seen VALUES(?)", u.update_id); this.q("DELETE FROM seen WHERE id<?", u.update_id - 500);
    const own = this.get("owner");
    if (u.callback_query) { if (u.callback_query.from.id === own && u.callback_query.message) await this.tap(u.callback_query); else if (own && u.callback_query.from.id !== own) await this.customerTap(u.callback_query); return true; }
    if (u.my_chat_member) { if (own) await this.member(u.my_chat_member); return true; }
    if (u.chat_join_request) { await this.join(u.chat_join_request); return true; }
    if (u.message?.migrate_to_chat_id) { // القروب ترقّى وتغيّر رقمه، ورابطه القديم ما عاد يشتغل
      const c = u.message.migrate_to_chat_id, g = this.q("SELECT * FROM rooms WHERE chat=?", u.message.chat.id)[0];
      if (g && !this.q("SELECT 1 FROM rooms WHERE chat=?", c).length) { const n = await this.call("createChatInviteLink", { chat_id: c, name: "مشتركيني", creates_join_request: true }); this.q("UPDATE rooms SET chat=?, link=? WHERE n=?", c, n.ok ? n.result.invite_link : null, g.n); }
      return true;
    }
    const m = u.message;
    if (!m || m.chat.type !== "private" || !m.from) return true;
    const t = (m.text || "").trim();
    if (!own && t === "/start own_" + this.get("claim")) { this.set("owner", m.from.id); this.set("claim", null); this.set("contact", m.from.username || null); await this.help(m.from.id); return true; }
    if (m.from.id === own && (m.from.username || null) !== this.get("contact")) this.set("contact", m.from.username || null);
    if (m.from.id === own) await this.owner(own, t); else if (own) await this.customer(m.from, t);
    return true;
  }

  async daily() {
    const own = this.get("owner"); if (!own) return;
    const [t, r] = this.list("soon"); if (r.length) await this.say(own, t, r);
    const w = this.q("SELECT COUNT(*) n FROM reqs WHERE step='wait'")[0].n; if (w) await this.say(own, `عندك ${w} طلب ينتظر الاعتماد. اضغط «${MENU.reqs}».`);
    await this.alarm();
  }
  // التذكيرات على دفعات، عشان ما نتعدى حدود الطلبات
  async alarm() {
    const out = this.q("SELECT * FROM subs WHERE tg IS NOT NULL AND kicked=0 AND stopped=0 AND end<? ORDER BY id LIMIT 10", add(today(), -GRACE));
    for (const s of out) {
      if (!(await this.kick(s))) { await this.ctx.storage.setAlarm(Date.now() + 6e5); return; }
      this.q("UPDATE subs SET kicked=1 WHERE id=?", s.id);
      await this.say(s.tg, "انتهى اشتراكك وطلعناك من المجموعة. تبي ترجع؟ اختر المدة:", [DUR.map(([d, n]) => btn(n, `q:${s.id}:${d}`))]);
    }
    if (out.length) { await this.ctx.storage.setAlarm(Date.now() + 2e3); return; }
    const l = this.q("SELECT * FROM subs WHERE tg IS NOT NULL AND stopped=0 AND end IN (?,?,?) AND told<>? ORDER BY id LIMIT ?", today(), add(today(), 1), add(today(), 3), today(), BATCH);
    for (const s of l) {
      const d = left(s.end), r = await this.say(s.tg, `${d ? `باقي ${d} يوم على نهاية اشتراكك.` : "اشتراكك ينتهي اليوم."}\nكودك: <code>${s.code}</code>\nتبي تجدد؟ اختر المدة:`, [DUR.map(([x, n]) => btn(n, `q:${s.id}:${x}`))]);
      if (r.error_code === 0 || r.error_code === 429 || r.error_code >= 500) { await this.ctx.storage.setAlarm(Date.now() + 6e5); return; }
      this.q("UPDATE subs SET told=?, tg=? WHERE id=?", today(), r.error_code === 403 ? null : s.tg, s.id);
    }
    if (l.length === BATCH) await this.ctx.storage.setAlarm(Date.now() + 2e3);
  }

  state() { return this.get("owner") ? "ready" : this.get("token") ? "claim" : "new"; }
  async setup(token, origin) {
    token = token.trim();
    if (!/^\d+:[\w-]{30,}$/.test(token)) return { error: "التوكن ناقص. انسخه كامل من BotFather." };
    const old = this.get("token");
    if (this.get("owner") && old.split(":")[0] !== token.split(":")[0]) return { error: "الصفحة مربوطة ببوت ثاني." };
    const me = await this.call("getMe", {}, token);
    if (!me.ok) return { error: me.error_code === 401 || me.error_code === 404 ? "التوكن غير صحيح." : "ما قدرنا نوصل لتيليقرام. جرّب مرة ثانية." };
    const secret = rnd(40), h = await this.call("setWebhook", { url: origin + "/tg", secret_token: secret, allowed_updates: ["message", "callback_query", "my_chat_member", "chat_join_request"], drop_pending_updates: !old }, token);
    if (!h.ok) return { error: "ما قدرنا نربط البوت. جرّب مرة ثانية." };
    this.set("token", token); this.set("secret", secret); this.set("bot", me.result.username);
    if (this.get("owner")) return { done: true };
    const claim = rnd(20); this.set("claim", claim);
    return { link: `https://t.me/${me.result.username}?start=own_${claim}` };
  }
}

const page = (body) => new Response(`<!DOCTYPE html><html lang="ar" dir="rtl"><meta charset="utf-8"><meta name="viewport" content="width=device-width,initial-scale=1"><meta name="robots" content="noindex"><title>مشتركيني</title><style>*{box-sizing:border-box}body{margin:0;min-height:100vh;display:grid;place-items:center;background:#f1f4fb;color:#1f2638;font:17px/1.7 system-ui,sans-serif;padding:20px}main{background:#fff;border-radius:24px;padding:26px;max-width:440px;width:100%;display:grid;gap:14px}h1,p{margin:0}h1{font-size:26px}form{display:grid;gap:12px}input,button,a{font:inherit;min-height:52px;border-radius:14px;width:100%}input{border:1px solid #cdd5e8;padding:0 14px}button,a{border:0;background:#3454b4;color:#fff;font-weight:600;display:grid;place-items:center;text-decoration:none}.e{color:#b3261e;font-weight:600}</style><main><h1>مشتركيني</h1>${body}</main></html>`, { headers: { "Content-Type": "text/html; charset=utf-8", "Cache-Control": "no-store", "Referrer-Policy": "no-referrer", "Content-Security-Policy": "default-src 'none'; style-src 'unsafe-inline'; form-action 'self'; frame-ancestors 'none'" } });
const FORM = `<p>ألصق توكن البوت اللي عطاك إياه BotFather.</p><form method="post"><input name="token" type="password" autocomplete="off" aria-label="توكن البوت" required><button>اربط البوت</button></form>`;

export default {
  async fetch(req, env) {
    const u = new URL(req.url), db = env.STORE.get(env.STORE.idFromName("main"));
    if (u.pathname === "/tg" && req.method === "POST") {
      const b = await req.json().catch(() => null);
      if (!b || typeof b.update_id !== "number") return new Response("bad", { status: 400 });
      return (await db.update(b, req.headers.get("X-Telegram-Bot-Api-Secret-Token"))) ? new Response("ok") : new Response("forbidden", { status: 403 });
    }
    if (u.pathname !== "/") return new Response("not found", { status: 404 });
    if (req.method === "POST") {
      const r = await db.setup(String((await req.formData()).get("token") || ""), u.origin);
      if (r.error) return page(`<p class="e">${r.error}</p>${FORM}`);
      return page(r.done ? "<p>تحدّث التوكن، والبوت شغّال ✅</p>" : `<p>انربط البوت ✅ باقي خطوة: اضغط الزر، ثم اضغط «ابدأ» في تيليقرام عشان يعرف إنك صاحبه.</p><a href="${r.link}">افتح البوت</a>`);
    }
    return page((await db.state()) === "ready" ? "<p>البوت شغّال ✅ كل شيء من تيليقرام.</p>" : FORM);
  },
  async scheduled(_, env) { await env.STORE.get(env.STORE.idFromName("main")).daily(); },
};
