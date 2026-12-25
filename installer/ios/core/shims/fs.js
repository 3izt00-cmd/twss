// Only readFileSync of the Samsung CA files is reached; they are injected by the host.
globalThis.__twssFiles = globalThis.__twssFiles || {};
module.exports = {
  readFileSync(p) { const k = String(p).split("/").pop(); if (!(k in globalThis.__twssFiles)) throw new Error("Missing " + k); return globalThis.__twssFiles[k]; },
  existsSync() { return true; }, mkdirSync() {}, writeFileSync() {}
};
