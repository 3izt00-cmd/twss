// Runs the app's own addon against a pretend TMDB and MDBList: npx --yes -p miniflare@4 node addon.test.mjs
import assert from "node:assert/strict";
import { fileURLToPath } from "node:url";
import { Miniflare, Response } from "miniflare";
import { EVENTS, byEvents } from "./events.js";
import { SHELVES } from "./shelves.js";

let asked = [], isDown = false;
const film = (id, more = {}) => ({ id, title: "فيلم " + id, original_title: "Film " + id, original_language: "en", poster_path: "/p.jpg", backdrop_path: "/b.jpg", overview: "", release_date: "2026-01-02", genre_ids: [28], vote_count: 100 + id, ...more });
const korean = (ar) => (ar ? { title: "기생충", original_title: "기생충", original_language: "ko" } : { title: "Parasite", original_title: "기생충", original_language: "ko" });
const answers = (url) => {
  const ar = url.searchParams.get("language") === "ar-SA", path = url.pathname.slice(2);
  if (url.host === "query.wikidata.org") {
    const one = (award, en, awardLabel, date, workLabel) => ({ award: { value: award }, en: { value: en }, awardLabel: { value: awardLabel }, date: date && { value: date + "-01-01T00:00:00Z" }, workLabel: workLabel && { value: workLabel } });
    return { results: { bindings: [one("Q3", "Some Honour", "Q3"), one("Q1", "BAFTA Award for Best Film", "بافتا أفضل فيلم", "2011", "بداية"), one("Q2", "Academy Award for Best Director", "أوسكار أفضل مخرج", "2024", "أوبنهايمر"), one("Q2", "Academy Award for Best Director", "أوسكار أفضل مخرج", "2024", "أوبنهايمر")] } };
  }
  if (url.host === "api.agregarr.org") return url.searchParams.getAll("id").map((id) => ({ imdbId: id, rating: { tt0000777: 8.8, tt0000001: 7.1 }[id] ?? null, votes: 5 }));
  if (url.pathname === "/imdb/show/tt0000099/") return { ratings: [{ source: "imdb", value: 9.5, score: 95 }, { source: "tomatoes", value: 96, score: 96 }, { source: "trakt", value: null }], keywords: [{ name: "certified-fresh" }, { name: "chemistry" }] };
  if (url.pathname.startsWith("/imdb/")) return {};
  if (url.host === "api.mdblist.com") return { movies: Array.from({ length: 30 }, (_, i) => ({ rank: 30 - i, imdb_id: "tt00001" + String(30 - i).padStart(2, "0") })), shows: [] };
  if (url.host === "www.omdbapi.com") return url.searchParams.get("Season") === "1" ? { Episodes: [{ Episode: "1", imdbRating: "9.1" }, { Episode: "2", imdbRating: "N/A" }, { Episode: "3", imdbRating: "7" }] } : { Response: "False" };
  if (path.endsWith("/external_ids")) return { imdb_id: path.includes("/3/") ? null : "tt00000" + path.split("/")[2] };
  if (path === "/find/tt0000099") return { tv_results: [{ id: 99 }], movie_results: [] };
  if (path === "/find/tt0000001") return { movie_results: [{ id: 1 }] };
  if (path.startsWith("/find/tt00001")) return { movie_results: [film(Number(path.slice(-2)), path.endsWith("02") ? korean(true) : {})] };
  if (path.startsWith("/find/")) return { movie_results: [], tv_results: [] };
  if (path === "/movie/1") return { ...film(1), runtime: 120, credits: { cast: [{ name: "A" }], crew: [{ job: "Director", name: "D" }] }, genres: [{ id: 18, name: "Drama" }], translations: { translations: [{ iso_639_1: "en", data: { overview: "English story" } }] } };
  if (path === "/movie/2") return film(2, korean(false));
  if (path === "/search/person") return { results: [{ id: 7, name: url.searchParams.get("query"), known_for_department: "Writing" }, { id: 8, name: url.searchParams.get("query"), known_for_department: "Directing", profile_path: "/n.jpg" }] };
  if (path === "/person/8/movie_credits") return { crew: [{ ...film(5), job: "Director" }, { ...film(6), job: "Director" }, { ...film(9), job: "Producer" }, { ...film(5), job: "Director" }], cast: [] };
  if (path.startsWith("/watch/providers/")) return { results: [{ provider_id: 8, provider_name: "Netflix", logo_path: "/netflix.jpg" }, { provider_id: 1796, provider_name: "Netflix basic with Ads" }, { provider_id: 337, provider_name: "Disney Plus" }] };
  if (path === "/tv/99") {
    const season = { episodes: [{ season_number: 1, episode_number: 1, name: ar ? "الحلقة 1" : "Pilot", air_date: "2020-01-01", vote_average: 8.456, vote_count: 12 }, { season_number: 1, episode_number: 2, name: ar ? "الوداع" : "Bye", air_date: "2020-01-08" }] };
    if (url.searchParams.get("append_to_response").includes("episode/2/external_ids")) return { "season/1/episode/2/external_ids": { imdb_id: "tt0000777" } };
    return { id: 99, name: "مسلسل", original_name: "Show", original_language: "en", first_air_date: "2020-01-01", last_air_date: "2021-01-01", status: "Ended", seasons: [{ season_number: 1 }], ...(url.searchParams.get("append_to_response").includes("season/1") ? { "season/1": season } : {}) };
  }
  return { results: [film(1), film(2, korean(ar)), film(3), film(4, { poster_path: null })] };
};
const mf = new Miniflare({
  modules: true, scriptPath: fileURLToPath(new URL("./worker.js", import.meta.url)), modulesRules: [{ type: "ESModule", include: ["**/*.js"] }],
  compatibilityDate: "2025-09-01", kvNamespaces: ["SHARES"], bindings: { TMDB_KEY: "0123456789abcdef", MDBLIST_KEY: "mdb-secret-key", OMDB_KEY: "omdb-secret-key" },
  durableObjects: { VAULT: { className: "Vault", useSQLite: true }, SHELF: { className: "Shelf", useSQLite: true } },
  outboundService: (request) => {
    const url = new URL(request.url);
    asked.push(url.pathname + url.search);
    return isDown ? new Response("no", { status: 500 }) : Response.json(answers(url));
  },
});
const get = (path) => mf.dispatchFetch("https://s.example" + path, { redirect: "manual" });
const read = async (path) => {
  const answer = await get(path);
  assert.equal(answer.status, 200, path);
  return answer.json();
};
const seen = [];

try {
  const manifest = await read("/addon/ar/manifest.json");
  seen.push(manifest);
  assert.equal(manifest.name, "That's What She Said");
  const home = manifest.catalogs.filter((it) => it.showInHome !== false && !it.extra.some((one) => one.isRequired)).map((it) => it.type + ":" + it.id);
  assert.deepEqual(home, ["movie:imdb", "movie:letterboxd", "movie:trending", "series:imdb", "series:trending"]);
  assert.ok(!manifest.resources.includes("stream"));

  assert.equal((await get("/addon/ar/manifest.json")).headers.get("Access-Control-Allow-Origin"), "*");
  assert.equal((await mf.dispatchFetch("https://s.example/addon/ar/manifest.json", { method: "OPTIONS" })).headers.get("Access-Control-Allow-Origin"), "*");
  const marks = await read("/addon/en/ratings/tt0000099.json");
  seen.push(marks);
  assert.deepEqual(marks.episodes, [[1, 1, "2020-01-01", 9.1, 8.5], [1, 2, "2020-01-08", 8.8, null], [1, 3, null, 7, null]]);
  assert.equal((await get("/addon/en/ratings/nope.json")).status, 404);
  assert.equal((await get("/addon/en/ratings/tt0000098.json")).status, 404);

  const scores = await read("/addon/en/scores/series/tt0000099.json");
  assert.deepEqual(scores, { ratings: [{ source: "imdb", value: 9.5, score: 95 }, { source: "tomatoes", value: 96, score: 96 }], keywords: [{ name: "certified-fresh" }] });
  assert.deepEqual((await read("/addon/en/scores/movie/tt0000001.json")).ratings, [{ source: "imdb", value: 7.1 }]);
  assert.equal((await get("/addon/en/scores/movie/tt0000002.json")).status, 404);
  assert.equal((await get("/addon/en/scores/other/tt0000001.json")).status, 404);

  const asks = () => asked.filter((it) => it.startsWith("/imdb/show/tt0000099")).length;
  await read("/addon/en/scores/series/tt0000099.json");
  assert.equal(asks(), 1); // MDBList is asked once for everybody

  const top = (await read("/addon/ar/catalog/movie/imdb.json")).metas;
  assert.equal(top.length, 20);
  assert.deepEqual(top.slice(0, 3).map((it) => [it.id, it.name]), [["tt0000101", "Film 1"], ["tt0000102", "Parasite"], ["tt0000103", "Film 3"]]);
  assert.equal((await read("/addon/ar/catalog/movie/imdb/skip=20.json")).metas.length, 10);
  assert.equal(asked.filter((it) => it.includes("/items")).length, 1); // the list itself is read once

  const { metas } = await read("/addon/ar/catalog/movie/trending.json");
  assert.deepEqual(metas.map((it) => [it.id, it.name]), [["tt000001", "Film 1"], ["tt000002", "Parasite"]]);
  assert.deepEqual(metas[0].genres, ["أكشن"]);
  const before = asked.length;
  await read("/addon/ar/catalog/movie/trending.json");
  assert.equal(asked.length, before); // kept

  const nolan = (await read("/addon/ar/catalog/movie/directors/genre=Christopher%20Nolan.json")).metas;
  assert.deepEqual(nolan.map((it) => it.id), ["tt000006", "tt000005"]); // best known first, once each, only what he directed
  assert.equal((await get("/addon/ar/catalog/movie/directors.json")).status, 404);
  assert.equal((await get("/addon/ar/catalog/movie/directors/genre=Nobody.json")).status, 404);
  assert.equal((await get("/addon/ar/face/directors/0")).headers.get("Location"), "https://image.tmdb.org/t/p/w500/n.jpg");

  await read("/addon/ar/catalog/movie/platforms/genre=Netflix.json");
  assert.ok(asked.some((it) => it.startsWith("/3/discover/movie") && it.includes("with_watch_providers=8&") && it.includes("watch_region=SA")));
  await read("/addon/ar/catalog/series/platforms/genre=Netflix.json");
  assert.ok(asked.some((it) => it.startsWith("/3/discover/tv") && it.includes("with_networks=213")));
  for (const way of ["Disney%2B", "Disney+"]) assert.ok((await read(`/addon/ar/catalog/movie/platforms/genre=${way}.json`)).metas.length);

  assert.equal((await read("/addon/ar/collections.json")).length, 3);
  const whole = await read("/addon/ar/collections.json?v=2");
  const shelves = whole.find((it) => it.id === "twss-shelves").folders;
  assert.deepEqual(shelves.map((it) => it.id), Object.keys(SHELVES).map((it) => "twss-shelves-" + it));
  assert.equal(shelves.find((it) => it.id === "twss-shelves-years").folders[0].title, String(new Date().getUTCFullYear()));
  assert.equal((await get("/addon/ar/poster/sagas")).status, 302);
  // From 3 on every collection is a row of its own, and nothing stands inside anything else.
  const flat = await read("/addon/ar/collections.json?v=3");
  assert.deepEqual(flat.map((it) => it.id.slice(5)), ["platforms", "tops", "kinds", "moods", "sagas", "world", "studios", "themes", "eras", "years", "directors", "actors"]);
  assert.ok(flat.every((it) => it.folders.every((one) => !one.folders)));
  const rowOf = (id) => flat.find((it) => it.id === "twss-" + id).folders;
  assert.equal(rowOf("sagas")[0].title, "جيمس بوند");
  assert.ok(rowOf("studios").every((it) => it.titleLogoUrl.startsWith("https://image.tmdb.org/t/p/w500")));
  for (const it of [rowOf("studios")[2], rowOf("sagas").find((it) => it.title === "حرب النجوم")]) assert.deepEqual(it.sources.map((one) => one.title), ["ترتيب الإصدار", "ترتيب الأحداث"]);
  assert.equal(rowOf("sagas")[0].sources.length, 1);
  for (const key of Object.keys(EVENTS)) assert.ok(key === "Marvel Studios" || SHELVES.sagas.rows.some((it) => it.key === key), key);
  const wars = ["Star Wars", "The Empire Strikes Back", "Prequel nobody named", "Star Wars: Episode I - The Phantom Menace"];
  assert.deepEqual(byEvents("Star Wars", wars, (it) => it), [wars[3], wars[0], wars[1], wars[2]]);
  await read("/addon/ar/catalog/movie/events/genre=Marvel%20Studios.json");
  assert.ok(asked.some((it) => it.includes("with_companies=420") && it.includes("sort_by=primary_release_date.asc") && !it.includes("vote_average.gte")));
  const offered = new Map(manifest.catalogs.map((it) => [it.type + ":" + it.id, it.extra.find((one) => one.name === "genre")?.options]));
  for (const one of [...whole, ...flat].flatMap((it) => it.folders).flatMap((it) => it.folders || [it])) for (const from of one.sources) {
    assert.ok(offered.has(from.type + ":" + from.catalogId), from.catalogId);
    if (from.genre) assert.ok(offered.get(from.type + ":" + from.catalogId).includes(from.genre), from.genre);
  }
  const looks = (await read("/addon/ar/pictures/platforms/0.json")).pictures;
  assert.equal(looks.length, 8);
  for (const one of looks.slice(1)) assert.equal((await get(new URL(one).pathname)).headers.get("Content-Type"), "image/jpeg");
  assert.equal((await get("/addon/ar/cover/sign/5.svg")).status, 200); // no sign of its own: the icon
  assert.ok((await read("/addon/ar/pictures/directors/0.json")).pictures[0].startsWith("https://image.tmdb.org/t/p/w500/"));
  assert.equal((await get("/addon/ar/pictures/years/1999.json")).status, 200);
  assert.equal((await get("/addon/ar/pictures/platforms/99.json")).status, 404);
  assert.equal((await get("/addon/ar/pictures/sagas/nothing.json")).status, 404);
  assert.equal((await get("/addon/ar/poster/years/1999")).headers.get("Location"), "https://image.tmdb.org/t/p/w500/p.jpg");
  assert.equal((await get("/addon/ar/poster/world/Turkish")).headers.get("Content-Type"), "image/jpeg");
  assert.equal((await get("/addon/ar/poster/eras/nothing")).status, 404);
  assert.ok((await read("/addon/ar/catalog/movie/eras/genre=1970s.json")).metas.length);
  assert.ok(asked.some((it) => it.startsWith("/3/discover/movie") && it.includes("primary_release_date.gte=1970-01-01") && it.includes("vote_average.gte=6")));
  assert.ok((await read("/addon/ar/catalog/series/kinds/genre=War.json")).metas.length);
  assert.ok(asked.some((it) => it.startsWith("/3/discover/tv") && it.includes("with_genres=10768")));
  assert.equal((await get("/addon/ar/look.html")).status, 200);
  const folders = await read("/addon/ar/collections.json");
  seen.push(folders);
  assert.deepEqual(folders.map((it) => [it.title, it.folders.length]), [["المنصات", 10], ["المخرجين", 20], ["الممثلين", 20]]);
  for (const folder of folders.flatMap((it) => it.folders)) {
    for (const source of folder.sources) {
      const catalog = manifest.catalogs.find((it) => it.type === source.type && it.id === source.catalogId);
      assert.ok(catalog.extra[0].options.includes(source.genre), folder.title);
    }
  }
  for (const style of ["colour", "dark", "light", "line"]) {
    for (let i = 0; i < 10; i++) assert.match(await (await get(`/addon/ar/cover/${style}/${i}.svg`)).text(), /^<svg .*<\/svg>$/);
  }
  assert.equal((await get("/addon/ar/cover/pink/0.svg")).status, 404);
  assert.equal((await get("/addon/ar/cover/logo/0.svg")).headers.get("Location"), "https://image.tmdb.org/t/p/original/netflix.jpg");
  assert.match(await (await get("/addon/ar/cover/logo/5.svg")).text(), /^<svg/); // no sign known: its name

  await read("/addon/ar/catalog/series/search/search=" + encodeURIComponent("طاش ما طاش") + ".json");
  assert.ok(asked.some((it) => it.startsWith("/3/search/tv") && decodeURIComponent(it.replaceAll("+", " ")).includes("طاش ما طاش")));

  const page = (await read("/addon/ar/meta/movie/tt0000001.json")).meta;
  assert.deepEqual([page.name, page.description, page.runtime, page.director[0], page.genres[0]], ["Film 1", "English story", "120 min", "D", "دراما"]);
  const show = (await read("/addon/ar/meta/series/tt0000099.json")).meta;
  assert.deepEqual(show.videos.map((it) => [it.id, it.title]), [["tt0000099:1:1", "Pilot"], ["tt0000099:1:2", "الوداع"]]);
  assert.equal(show.releaseInfo, "2020-2021");
  assert.equal((await get("/addon/ar/meta/movie/tt7777777.json")).status, 404);
  assert.equal((await get("/addon/fr/manifest.json")).status, 404);

  const won = await read("/addon/ar/awards/525.json");
  assert.deepEqual(won.groups.map((it) => [it.title, it.won.map((one) => [one.name, one.year, one.work])]), [["الأوسكار", [["أوسكار أفضل مخرج", 2024, "أوبنهايمر"]]], ["بافتا", [["بافتا أفضل فيلم", 2011, "بداية"]]], ["جوائز ثانية", [["Some Honour", 0, ""]]]]);
  assert.equal((await get('/addon/ar/awards/1".json')).status, 404);
  const scenes = (await read("/addon/en/scenes/tt0068646.json")).scenes;
  assert.ok(scenes.length >= 2 && scenes.length % 2 === 0 && scenes.every((it, i) => !i || it >= scenes[i - 1]));
  assert.deepEqual((await read("/addon/en/scenes/tt0000000.json")).scenes, []);
  assert.equal((await read("/addon/en/scenes/tt0944947:1:1.json")).scenes[0], 1823);
  assert.deepEqual((await read("/addon/en/scenes/tt0944947%3A1%3A1.json")), await read("/addon/en/scenes/tt0944947:1:1.json"));

  // Through a friend's code: this server asks itself.
  const code = (await (await mf.dispatchFetch("https://s.example/shares", { method: "POST", headers: { "X-Owner-Key": "k".repeat(43) }, body: JSON.stringify({ addons: ["https://s.example/addon/ar/manifest.json"] }) })).json()).code;
  const [shared] = (await read("/g/" + code)).addons;
  assert.equal((await read(new URL(shared).pathname)).name, "That's What She Said");
  assert.equal((await read(new URL(shared).pathname.replace("manifest.json", "catalog/movie/trending.json"))).metas.length, 2);

  isDown = true;
  assert.equal((await get("/addon/ar/catalog/movie/letterboxd.json")).status, 502);
  assert.equal((await read("/addon/ar/catalog/movie/trending.json")).metas.length, 2);
  assert.ok(!/0123456789abcdef|mdb-secret-key/.test(JSON.stringify([seen, metas, page, show])));
  console.log("addon: all good");
} finally {
  await mf.dispose();
}
