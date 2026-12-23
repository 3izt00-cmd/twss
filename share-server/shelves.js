// The ready folders beyond the platforms and the people: what each one is called, which films it
// holds, the scene that stands on it (a picture of TMDB's with nothing written on it), its colour and the line under its name. Change them here; the apps read them again on opening.

const row = (key, ar, en, more = {}) => ({ key, ar, en, ...more });
const years = (from, to) => ({ from: `${from}-01-01`, to: `${to}-12-31` });

const eras = [
  row("2020s", "من 2020 إلى اليوم", "The 2020s", { scene: "/fof35CgjAhyWVRcLj6vbnjCVa1W.jpg", tint: "#D98E4A", note: ["سينما اليوم", "Cinema today"], ...years(2020, 2029) }),
  row("2010s", "2010 إلى 2019", "The 2010s", { scene: "/qdqBcjf6hkimo5CvIToOVWweW5O.jpg", tint: "#4FA3C7", note: ["أحلام داخل أحلام", "Dreams inside dreams"], ...years(2010, 2019) }),
  row("2000s", "الألفينات", "The 2000s", { scene: "/sh9BzbZgVRh1BQMBz71Wk8xzu2a.jpg", tint: "#C9A24B", note: ["زمن الملاحم الكبيرة", "The age of epics"], ...years(2000, 2009) }),
  row("1990s", "التسعينات", "The 90s", { scene: "/AmyQTQsNxITitCM0Ya5l5bpYGpn.jpg", tint: "#D5483B", note: ["جيل أشرطة الفيديو", "The video tape years"], ...years(1990, 1999) }),
  row("1980s", "الثمانينات", "The 80s", { scene: "/2aFbFXuzqaBOwiG33S3bqZIn5mn.jpg", tint: "#B45CE0", note: ["نيون ومغامرات", "Neon and adventure"], ...years(1980, 1989) }),
  row("1970s", "السبعينات", "The 70s", { scene: "/mGFt6HUHF8gYMwMMTCnOnmbMmy1.jpg", tint: "#C7792E", note: ["العصر الذهبي لهوليوود الجديدة", "New Hollywood"], ...years(1970, 1979) }),
  row("1960s", "الستينات", "The 60s", { scene: "/lDIxtv4nY7oqpkMd7OPtOEWgf3i.jpg", tint: "#D8A13A", note: ["غرب وفضاء وثورة", "The west, space and revolt"], ...years(1960, 1969) }),
  row("1950s", "الخمسينات", "The 50s", { scene: "/zNbnJD4imaHl6h7nlZqm0Xqx5w1.jpg", tint: "#4DB6A5", note: ["ألوان الشاشة العريضة", "Colour goes wide"], ...years(1950, 1959), films: true }),
  row("1940s", "الأربعينات", "The 40s", { scene: "/jwJlLmNfrsqMfhgCWuEq29RqP1V.jpg", tint: "#9FB0BF", note: ["ظلال النوار", "The shadows of noir"], ...years(1940, 1949), films: true }),
  row("1930s", "الثلاثينات", "The 30s", { scene: "/t032ANXDDb0W0efhK6KnMQM2l87.jpg", tint: "#5FAF5B", note: ["بداية الصوت واللون", "Sound and colour arrive"], ...years(1930, 1939), films: true }),
  row("1920s", "العشرينات القديمة", "The 1920s", { scene: "/kr9wXRN23zLuWJIelahas1mtnYj.jpg", tint: "#C6B58A", note: ["السينما الصامتة", "The silent screen"], ...years(1920, 1929), films: true }),
];
// Asked each time: while a worker is being loaded its clock still stands at 1970.
const YEAR_TINTS = ["#E0562F", "#3FA7D6", "#D4AF37", "#B45CE0", "#5FAF5B", "#E0458C", "#4DB6A5"];
const byYear = () => {
  const now = new Date().getUTCFullYear();
  return Array.from({ length: now - 1979 }, (_, at) => String(now - at)).map((it, at) => row(it, it, it, { ...years(it, it), tint: YEAR_TINTS[at % YEAR_TINTS.length] }));
};
const kinds = [
  row("Action", "أكشن", "Action", { scene: "/gFl5ECH5yREW0jLXOMskUjij9Fn.jpg", tint: "#E0562F", note: ["انفجارات ومطاردات", "Chases and explosions"], movie: 28, series: 10759 }),
  row("Comedy", "كوميدي", "Comedy", { scene: "/nflLQX0v2QkqVxK4swaonKXCRzK.jpg", tint: "#E6A6B8", note: ["ضحك من القلب", "Laugh out loud"], movie: 35, series: 35 }),
  row("Crime", "جريمة", "Crime", { scene: "/5KrmX4LBEdsRJ0gsMyEgPsMBujv.jpg", tint: "#B23A3A", note: ["عصابات وصفقات", "Gangs and deals"], movie: 80, series: 80 }),
  row("Drama", "دراما", "Drama", { scene: "/4bZr216gYuanA1urxFC561FmsIp.jpg", tint: "#C99A5B", note: ["قصص تلامس القلب", "Stories that stay"], movie: 18, series: 18 }),
  row("Science fiction", "خيال علمي", "Science fiction", { scene: "/iolc5VLP4PFU0XvjTVRiCb80mUR.jpg", tint: "#3FA7D6", note: ["ما وراء النجوم", "Beyond the stars"], movie: 878, series: 10765 }),
  row("Horror", "رعب", "Horror", { scene: "/baKA5UY6bcBDxvDQLp0KSntFEo8.jpg", tint: "#A8232B", note: ["لا تشوفها لحالك", "Do not watch alone"], movie: 27, films: true }),
  row("Mystery", "غموض", "Mystery", { scene: "/6GvUFnmnrcpo2UARaJdWiHuTgps.jpg", tint: "#6E8FA8", note: ["من الفاعل؟", "Who did it?"], movie: 9648, series: 9648 }),
  row("Thriller", "إثارة", "Thriller", { scene: "/3PTHa6nGk3Kxod2eivqeZ4clscj.jpg", tint: "#C08A2E", note: ["على أعصابك", "On the edge"], movie: 53, films: true }),
  row("Romance", "رومانسي", "Romance", { scene: "/uVI63hi03xcJ2t34aMpXf6IlFud.jpg", tint: "#D9657F", note: ["قصص حب", "Love stories"], movie: 10749, films: true }),
  row("War", "حربي", "War", { scene: "/hLimSjxE4esVadRh9huLstmd82F.jpg", tint: "#8A8F5C", note: ["من قلب المعركة", "Inside the battle"], movie: 10752, series: 10768 }),
  row("Western", "غرب أمريكي", "Western", { scene: "/da4Hx5iOF9Ls9TpLx672fX4Y9VH.jpg", tint: "#D08A3C", note: ["رعاة البقر والصحراء", "Dust and duels"], movie: 37, series: 37 }),
  row("Animation", "أنيميشن", "Animation", { scene: "/6a6MYwY8aPCeCYoxnxp7cPnLyUz.jpg", tint: "#E0458C", note: ["عوالم مرسومة", "Drawn worlds"], movie: 16, series: 16 }),
  row("History", "تاريخي", "History", { scene: "/j3wwJ3mL37lY8F9W1KMsJrhu7gL.jpg", tint: "#B08D57", note: ["ملوك ومعارك", "Kings and battles"], movie: 36, films: true }),
  row("Documentary", "وثائقي", "Documentary", { scene: "/sNnrFJf65qCVcWVUDOmbSBFyL3C.jpg", tint: "#6BA6B8", note: ["الواقع كما هو", "The world as it is"], movie: 99, series: 99 }),
];
const SAGA_LOOKS = {
  "Harry Potter": { tint: "#6C8FBF", scene: "/ckrT93BIIYOLbnL0ZnSMisv5EVD.jpg" },
  "The Lord of the Rings": { tint: "#D9A441", scene: "/hKZN83tFoNgpj2M3Wy2UNn8I7SS.jpg" },
  "Star Wars": { tint: "#7DB7E8", scene: "/hPWPpTCy9iJoLg67sKQNYgia9Kj.jpg" },
  "The Avengers": { tint: "#7C93B8", scene: "/tqXiOD5rTyHgabO73Tpw9JDbd88.jpg" },
  "The Dark Knight": { tint: "#5C7FA3", scene: "/i2FBnh4rgO5VXKkJWGSYor8vKPm.jpg" },
  "The Godfather": { tint: "#B23A3A", scene: "/vZ3NN6LF579dAMn4ZGgb8OOv723.jpg" },
  "James Bond": { tint: "#C0392B", scene: "/fIRENDarilhpX8Fe6NOiOsunVyi.jpg" },
  "Mission: Impossible": { tint: "#E0562F", poster: ["Mission: Impossible - Fallout", 2018] },
  "The Fast and the Furious": { tint: "#D98E4A", scene: "/AdI0yBbVDQDdML14PHLPbxKUBk1.jpg" },
  "Jurassic Park": { tint: "#5FAF5B", scene: "/o5yy71JaWreHNScvSMMn5B6V9IN.jpg" },
  "The Matrix": { tint: "#3FBF6B", scene: "/nJi9yrQbInfvgVIsgoif9qDFQJi.jpg" },
  "John Wick": { tint: "#5A7BE0", scene: "/4A4PeBiSBVaPUyYxypB0C4tg2y0.jpg" },
  "Pirates of the Caribbean": { tint: "#B08D57", scene: "/iPEJfgV5qVAzfzp7qfMB8dWYAo8.jpg" },
  "Indiana Jones": { tint: "#C98B3C", scene: "/8I08lFptC6zCSDj5Edcj7dHr5Xs.jpg" },
  "Back to the Future": { tint: "#E0562F", scene: "/bzyAbJp2ExccJ7qBVWofkCEVb5K.jpg" },
  "Rocky": { tint: "#B9B2A3", scene: "/uhkkOeuAeEAJ4Pi3atT8m92xBGk.jpg" },
  "Alien": { tint: "#8BD04A", scene: "/iwndeeguJ6amMb2bJRtnV1Bldk4.jpg" },
  "The Terminator": { tint: "#D5483B", scene: "/z3SpJf8eX8amPOKSJW3KVX3Cj6K.jpg" },
  "Toy Story": { tint: "#4FA3E0", scene: "/hxRtWYzPGlxHk2zXEiw6JiSUuHu.jpg" },
  "The Hunger Games": { tint: "#E0562F", scene: "/jztqXbmgEdcVXpF2W4o78fGksXg.jpg" },
};
const sagas = [
  ["Harry Potter", "هاري بوتر"], ["The Lord of the Rings", "سيد الخواتم"], ["Star Wars", "حرب النجوم"], ["The Avengers", "أفنجرز"],
  ["The Dark Knight", "فارس الظلام"], ["The Godfather", "العراب"], ["James Bond", "جيمس بوند"], ["Mission: Impossible", "مهمة مستحيلة"],
  ["The Fast and the Furious", "فاست آند فيوريوس"], ["Jurassic Park", "جوراسيك بارك"], ["The Matrix", "ماتريكس"], ["John Wick", "جون ويك"],
  ["Pirates of the Caribbean", "قراصنة الكاريبي"], ["Indiana Jones", "إنديانا جونز"], ["Back to the Future", "العودة إلى المستقبل"], ["Rocky", "روكي"],
  ["Alien", "إيليان"], ["The Terminator", "المدمر"], ["Toy Story", "حكاية لعبة"], ["The Hunger Games", "ألعاب الجوع"],
].map(([en, ar]) => row(en, ar, en, { films: true, ...SAGA_LOOKS[en] }));
const world = [
  row("Korean", "كوري", "Korean", { scene: "/4uqTlHRi7yYX9HE8nGPVcNwK8w9.jpg", tint: "#4E9F8A", note: ["سيول وما خلفها", "Seoul and beyond"], language: "ko" }),
  row("Anime", "أنمي", "Anime", { scene: "/12fohRqoWKmgSXqIEpbjZcBp1tj.jpg", tint: "#E23D3D", note: ["عوالم اليابان المرسومة", "Japan, drawn"], language: "ja", genre: 16 }),
  row("Japanese", "ياباني", "Japanese", { scene: "/lhaS44rDx2bLl4SYGYxh01h1wpi.jpg", tint: "#B9B2A3", note: ["ساموراي وصمت", "Samurai and silence"], language: "ja", without: 16 }),
  row("Turkish", "تركي", "Turkish", { scene: "/bOth4QmNyEkalwahfPCfiXjNh1r.jpg", tint: "#C8473F", note: ["من إسطنبول", "From Istanbul"], language: "tr" }),
  row("Indian", "هندي", "Indian", { scene: "/8sUzqaFky2Gdb3Z1PUAQeaY7jFL.jpg", tint: "#E39A2D", note: ["ألوان وأغاني", "Colour and song"], language: "hi|te|ta|ml" }),
  row("Spanish", "إسباني", "Spanish", { scene: "/e4HrWGsGaTFNlN601WyrMlkwe7b.jpg", tint: "#6F9A6A", note: ["سحر وخيال", "Magic and fable"], language: "es" }),
  row("French", "فرنسي", "French", { scene: "/24zu7LGBBQDNeOMyEHO7OfjlSz6.jpg", tint: "#5E8F52", note: ["باريس والحب", "Paris and love"], language: "fr" }),
  row("Italian", "إيطالي", "Italian", { scene: "/1SfjFmFUEj89uieDerFHBXiR7F7.jpg", tint: "#C59B4E", note: ["سينما الشوارع", "Cinema of the streets"], language: "it" }),
];

/** Films that won Best Picture, newest first, by the year they came out. */
export const WINNERS = [
  ["One Battle After Another", 2025], ["Anora", 2024], ["Oppenheimer", 2023], ["Everything Everywhere All at Once", 2022], ["CODA", 2021],
  ["Nomadland", 2021], ["Parasite", 2019], ["Green Book", 2018], ["The Shape of Water", 2017], ["Moonlight", 2016], ["Spotlight", 2015],
  ["Birdman or (The Unexpected Virtue of Ignorance)", 2014], ["12 Years a Slave", 2013], ["Argo", 2012], ["The Artist", 2011], ["The King's Speech", 2010],
  ["The Hurt Locker", 2008], ["Slumdog Millionaire", 2008], ["No Country for Old Men", 2007], ["The Departed", 2006], ["Crash", 2005],
  ["Million Dollar Baby", 2004], ["The Lord of the Rings: The Return of the King", 2003], ["Chicago", 2002], ["A Beautiful Mind", 2001], ["Gladiator", 2000],
  ["American Beauty", 1999], ["Shakespeare in Love", 1998], ["Titanic", 1997], ["The English Patient", 1996], ["Braveheart", 1995],
  ["Forrest Gump", 1994], ["Schindler's List", 1993], ["Unforgiven", 1992], ["The Silence of the Lambs", 1991], ["Dances with Wolves", 1990],
  ["Driving Miss Daisy", 1989], ["Rain Man", 1988], ["The Last Emperor", 1987], ["Platoon", 1986], ["Out of Africa", 1985],
  ["Amadeus", 1984], ["Terms of Endearment", 1983], ["Gandhi", 1982], ["Chariots of Fire", 1981], ["Ordinary People", 1980],
  ["Kramer vs. Kramer", 1979], ["The Deer Hunter", 1978], ["Annie Hall", 1977], ["Rocky", 1976], ["One Flew Over the Cuckoo's Nest", 1975],
  ["The Godfather Part II", 1974], ["The Sting", 1973], ["The Godfather", 1972], ["The French Connection", 1971], ["Patton", 1970],
  ["Midnight Cowboy", 1969], ["Oliver!", 1968], ["In the Heat of the Night", 1967], ["A Man for All Seasons", 1966], ["The Sound of Music", 1965],
  ["My Fair Lady", 1964], ["Tom Jones", 1963], ["Lawrence of Arabia", 1962], ["West Side Story", 1961], ["The Apartment", 1960],
  ["Ben-Hur", 1959], ["Gigi", 1958], ["The Bridge on the River Kwai", 1957], ["Around the World in Eighty Days", 1956], ["Marty", 1955],
  ["On the Waterfront", 1954], ["From Here to Eternity", 1953], ["The Greatest Show on Earth", 1952], ["An American in Paris", 1951], ["All About Eve", 1950],
];

/**
 * One tile each on the home page; inside it stand its own folders. tops open on whole lists of their own,
 * the others all share one list that is told which folder it is for.
 */
export const SHELVES = {
  tops: { scene: "/i7JAPxMH0Q5fUWialX9Jqk7ZFyY.jpg", tint: "#D4AF37", note: ["الأفضل على الإطلاق", "The best of all time"], ar: "توب 250 والجوائز", en: "Top 250 and awards", rows: [
    row("imdb", "توب 250 فيلم IMDb", "IMDb top 250 films", { scene: "/u5hLebzUOBGbnPikIyxI1159lhc.jpg", tint: "#F5C518", note: ["تقييم الجمهور", "Rated by everyone"], lists: [["movie", "imdb"]] }),
    row("imdb-series", "توب 250 مسلسل IMDb", "IMDb top 250 series", { scene: "/bMSbEx9vXCSGN4NEktjVIEuibn2.jpg", tint: "#6FA84A", note: ["أعلى المسلسلات", "The highest series"], lists: [["series", "imdb"]] }),
    row("letterboxd", "توب 250 ليتربوكسد", "Letterboxd top 250", { scene: "/frEFsM4fBDs1wiVQ4vDMUjNxIqp.jpg", tint: "#40BCF4", note: ["اختيار عشاق السينما", "The film lovers' list"], lists: [["movie", "letterboxd"]] }),
    row("oscars", "أوسكار أفضل فيلم", "Best Picture winners", { scene: "/j4KO91h5R4jrXHu3yWw1xBnPmyG.jpg", tint: "#D4AF37", note: ["الفائزين كل سنة", "The winner of each year"], lists: [["movie", "oscars"]] }),
  ] },
  eras: { scene: "/xaldXbk4rGAFDZJ296vawnyZ7Py.jpg", tint: "#9FB0BF", note: ["من الصامتة إلى اليوم", "From silence to today"], ar: "أعمال كل حقبة", en: "Every era", rows: eras },
  years: { scene: "/zGfb1jSM8UiLqrTuIOb7LKM0tw5.jpg", tint: "#3FA7D6", note: ["كل سنة وأفضل ما فيها", "The best of each one"], ar: "أعمال كل سنة", en: "Every year", get rows() { return byYear(); } },
  kinds: { scene: "/dJlitHyniEguSN9eZLZOBbPTKuo.jpg", tint: "#E0562F", note: ["على حسب مزاجك", "For every mood"], ar: "الأنواع", en: "Genres", rows: kinds },
  sagas: { scene: "/m287YG5elS0sfuo9eun59l3tp3k.jpg", tint: "#5FAF5B", note: ["عوالم ما تنتهي", "Worlds without end"], ar: "السلاسل", en: "Sagas", rows: sagas },
  world: { scene: "/b1h8uxUY46g8G1k6FmliMZW1ZK0.jpg", tint: "#E23D3D", note: ["سينما بكل لغة", "Cinema in every tongue"], ar: "من كل بلد", en: "Around the world", rows: world },
};
export const shelfRow = (group, key) => (key === "" ? SHELVES[group] : SHELVES[group]?.rows.find((it) => it.key === key));

/** What TMDB's discover is asked for a folder: the best known first, leaving out what people did not like. */
export function askedOf(group, it, type) {
  const date = type === "movie" ? "primary_release_date" : "first_air_date";
  const values = { sort_by: "vote_count.desc", include_adult: "false", "vote_average.gte": "6" };
  if (it.from) Object.assign(values, { [date + ".gte"]: it.from, [date + ".lte"]: it.to });
  if (group === "kinds") values.with_genres = it[type];
  if (it.language) values.with_original_language = it.language;
  if (it.genre) values.with_genres = it.genre;
  if (it.without) values.without_genres = it.without;
  return values;
}
