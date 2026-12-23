// The ready folders beyond the platforms and the people: what each one is called, which films it
// holds and whose poster stands on it. Change them here; the apps read them again on opening.

const row = (key, ar, en, more = {}) => ({ key, ar, en, ...more });
const years = (from, to) => ({ from: `${from}-01-01`, to: `${to}-12-31` });

const eras = [
  row("2020s", "من 2020 إلى اليوم", "The 2020s", { tint: "#D98E4A", note: ["سينما اليوم", "Cinema today"], ...years(2020, 2029), poster: ["Dune", 2021] }),
  row("2010s", "2010 إلى 2019", "The 2010s", { tint: "#4FA3C7", note: ["أحلام داخل أحلام", "Dreams inside dreams"], ...years(2010, 2019), poster: ["Inception", 2010] }),
  row("2000s", "الألفينات", "The 2000s", { tint: "#C9A24B", note: ["زمن الملاحم الكبيرة", "The age of epics"], ...years(2000, 2009), poster: ["Gladiator", 2000] }),
  row("1990s", "التسعينات", "The 90s", { tint: "#D5483B", note: ["جيل أشرطة الفيديو", "The video tape years"], ...years(1990, 1999), poster: ["Pulp Fiction", 1994] }),
  row("1980s", "الثمانينات", "The 80s", { tint: "#B45CE0", note: ["نيون ومغامرات", "Neon and adventure"], ...years(1980, 1989), poster: ["Back to the Future", 1985] }),
  row("1970s", "السبعينات", "The 70s", { tint: "#C7792E", note: ["العصر الذهبي لهوليوود الجديدة", "New Hollywood"], ...years(1970, 1979), poster: ["The Godfather", 1972] }),
  row("1960s", "الستينات", "The 60s", { tint: "#D8A13A", note: ["غرب وفضاء وثورة", "The west, space and revolt"], ...years(1960, 1969), poster: ["The Good, the Bad and the Ugly", 1966] }),
  row("1950s", "الخمسينات", "The 50s", { tint: "#4DB6A5", note: ["ألوان الشاشة العريضة", "Colour goes wide"], ...years(1950, 1959), poster: ["12 Angry Men", 1957], films: true }),
  row("1940s", "الأربعينات", "The 40s", { tint: "#9FB0BF", note: ["ظلال النوار", "The shadows of noir"], ...years(1940, 1949), poster: ["Casablanca", 1942], films: true }),
  row("1930s", "الثلاثينات", "The 30s", { tint: "#5FAF5B", note: ["بداية الصوت واللون", "Sound and colour arrive"], ...years(1930, 1939), poster: ["Modern Times", 1936], films: true }),
  row("1920s", "العشرينات القديمة", "The 1920s", { tint: "#C6B58A", note: ["السينما الصامتة", "The silent screen"], ...years(1920, 1929), poster: ["Metropolis", 1927], films: true }),
];
// Asked each time: while a worker is being loaded its clock still stands at 1970.
const byYear = () => {
  const now = new Date().getUTCFullYear();
  return Array.from({ length: now - 1979 }, (_, at) => String(now - at)).map((it) => row(it, it, it, years(it, it)));
};
const kinds = [
  row("Action", "أكشن", "Action", { tint: "#E0562F", note: ["انفجارات ومطاردات", "Chases and explosions"], movie: 28, series: 10759, poster: ["Mad Max: Fury Road", 2015] }),
  row("Comedy", "كوميدي", "Comedy", { tint: "#E6A6B8", note: ["ضحك من القلب", "Laugh out loud"], movie: 35, series: 35, poster: ["The Grand Budapest Hotel", 2014] }),
  row("Crime", "جريمة", "Crime", { tint: "#B23A3A", note: ["عصابات وصفقات", "Gangs and deals"], movie: 80, series: 80, poster: ["GoodFellas", 1990] }),
  row("Drama", "دراما", "Drama", { tint: "#C99A5B", note: ["قصص تلامس القلب", "Stories that stay"], movie: 18, series: 18, poster: ["Forrest Gump", 1994] }),
  row("Science fiction", "خيال علمي", "Science fiction", { tint: "#3FA7D6", note: ["ما وراء النجوم", "Beyond the stars"], movie: 878, series: 10765, poster: ["Interstellar", 2014] }),
  row("Horror", "رعب", "Horror", { tint: "#A8232B", note: ["لا تشوفها لحالك", "Do not watch alone"], movie: 27, poster: ["The Shining", 1980], films: true }),
  row("Mystery", "غموض", "Mystery", { tint: "#6E8FA8", note: ["من الفاعل؟", "Who did it?"], movie: 9648, series: 9648, poster: ["Shutter Island", 2010] }),
  row("Thriller", "إثارة", "Thriller", { tint: "#C08A2E", note: ["على أعصابك", "On the edge"], movie: 53, poster: ["Se7en", 1995], films: true }),
  row("Romance", "رومانسي", "Romance", { tint: "#D9657F", note: ["قصص حب", "Love stories"], movie: 10749, poster: ["Titanic", 1997], films: true }),
  row("War", "حربي", "War", { tint: "#8A8F5C", note: ["من قلب المعركة", "Inside the battle"], movie: 10752, series: 10768, poster: ["Saving Private Ryan", 1998] }),
  row("Western", "غرب أمريكي", "Western", { tint: "#D08A3C", note: ["رعاة البقر والصحراء", "Dust and duels"], movie: 37, series: 37, poster: ["Django Unchained", 2012] }),
  row("Animation", "أنيميشن", "Animation", { tint: "#E0458C", note: ["عوالم مرسومة", "Drawn worlds"], movie: 16, series: 16, poster: ["Spider-Man: Into the Spider-Verse", 2018] }),
  row("History", "تاريخي", "History", { tint: "#B08D57", note: ["ملوك ومعارك", "Kings and battles"], movie: 36, poster: ["Braveheart", 1995], films: true }),
  row("Documentary", "وثائقي", "Documentary", { tint: "#6BA6B8", note: ["الواقع كما هو", "The world as it is"], movie: 99, series: 99, poster: ["Free Solo", 2018] }),
];
const sagas = [
  ["Harry Potter", "هاري بوتر"], ["The Lord of the Rings", "سيد الخواتم"], ["Star Wars", "حرب النجوم"], ["The Avengers", "أفنجرز"],
  ["The Dark Knight", "فارس الظلام"], ["The Godfather", "العراب"], ["James Bond", "جيمس بوند"], ["Mission: Impossible", "مهمة مستحيلة"],
  ["The Fast and the Furious", "فاست آند فيوريوس"], ["Jurassic Park", "جوراسيك بارك"], ["The Matrix", "ماتريكس"], ["John Wick", "جون ويك"],
  ["Pirates of the Caribbean", "قراصنة الكاريبي"], ["Indiana Jones", "إنديانا جونز"], ["Back to the Future", "العودة إلى المستقبل"], ["Rocky", "روكي"],
  ["Alien", "إيليان"], ["The Terminator", "المدمر"], ["Toy Story", "حكاية لعبة"], ["The Hunger Games", "ألعاب الجوع"],
].map(([en, ar]) => row(en, ar, en, { films: true }));
const world = [
  row("Korean", "كوري", "Korean", { tint: "#4E9F8A", note: ["سيول وما خلفها", "Seoul and beyond"], language: "ko", poster: ["Parasite", 2019] }),
  row("Anime", "أنمي", "Anime", { tint: "#E23D3D", note: ["عوالم اليابان المرسومة", "Japan, drawn"], language: "ja", genre: 16, poster: ["Akira", 1988] }),
  row("Japanese", "ياباني", "Japanese", { tint: "#B9B2A3", note: ["ساموراي وصمت", "Samurai and silence"], language: "ja", without: 16, poster: ["Seven Samurai", 1954] }),
  row("Turkish", "تركي", "Turkish", { tint: "#C8473F", note: ["من إسطنبول", "From Istanbul"], language: "tr", poster: ["Miracle in Cell No. 7", 2019] }),
  row("Indian", "هندي", "Indian", { tint: "#E39A2D", note: ["ألوان وأغاني", "Colour and song"], language: "hi|te|ta|ml", poster: ["3 Idiots", 2009] }),
  row("Spanish", "إسباني", "Spanish", { tint: "#6F9A6A", note: ["سحر وخيال", "Magic and fable"], language: "es", poster: ["Pan's Labyrinth", 2006] }),
  row("French", "فرنسي", "French", { tint: "#5E8F52", note: ["باريس والحب", "Paris and love"], language: "fr", poster: ["Amélie", 2001] }),
  row("Italian", "إيطالي", "Italian", { tint: "#C59B4E", note: ["سينما الشوارع", "Cinema of the streets"], language: "it", poster: ["Cinema Paradiso", 1988] }),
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
  tops: { tint: "#D4AF37", note: ["الأفضل على الإطلاق", "The best of all time"], ar: "توب 250 والجوائز", en: "Top 250 and awards", poster: ["The Godfather", 1972], rows: [
    row("imdb", "توب 250 فيلم IMDb", "IMDb top 250 films", { tint: "#F5C518", note: ["تقييم الجمهور", "Rated by everyone"], lists: [["movie", "imdb"]], poster: ["The Shawshank Redemption", 1994] }),
    row("imdb-series", "توب 250 مسلسل IMDb", "IMDb top 250 series", { tint: "#6FA84A", note: ["أعلى المسلسلات", "The highest series"], lists: [["series", "imdb"]], show: ["Breaking Bad", 2008] }),
    row("letterboxd", "توب 250 ليتربوكسد", "Letterboxd top 250", { tint: "#40BCF4", note: ["اختيار عشاق السينما", "The film lovers' list"], lists: [["movie", "letterboxd"]], poster: ["Harakiri", 1962] }),
    row("oscars", "أوسكار أفضل فيلم", "Best Picture winners", { tint: "#D4AF37", note: ["الفائزين كل سنة", "The winner of each year"], lists: [["movie", "oscars"]], poster: ["Oppenheimer", 2023] }),
  ] },
  eras: { tint: "#9FB0BF", note: ["من الصامتة إلى اليوم", "From silence to today"], ar: "أعمال كل حقبة", en: "Every era", poster: ["Casablanca", 1942], rows: eras },
  years: { tint: "#3FA7D6", note: ["كل سنة وأفضل ما فيها", "The best of each one"], ar: "أعمال كل سنة", en: "Every year", poster: ["Interstellar", 2014], get rows() { return byYear(); } },
  kinds: { tint: "#E0562F", note: ["على حسب مزاجك", "For every mood"], ar: "الأنواع", en: "Genres", poster: ["Mad Max: Fury Road", 2015], rows: kinds },
  sagas: { tint: "#5FAF5B", note: ["عوالم ما تنتهي", "Worlds without end"], ar: "السلاسل", en: "Sagas", poster: ["The Lord of the Rings: The Fellowship of the Ring", 2001], rows: sagas },
  world: { tint: "#E23D3D", note: ["سينما بكل لغة", "Cinema in every tongue"], ar: "من كل بلد", en: "Around the world", poster: ["Spirited Away", 2001], rows: world },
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
