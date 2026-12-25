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
  row("1970s", "السبعينات", "The 70s", { scene: "/mGFt6HUHF8gYMwMMTCnOnmbMmy1.jpg", tint: "#C7792E", note: ["هوليوود الجديدة", "New Hollywood"], ...years(1970, 1979) }),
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
  "Spider-Man": { tint: "#E23D3D", poster: ["Spider-Man 2", 2004] }, "Rambo": { tint: "#8A8F5C", poster: ["First Blood", 1982] },
  "The Hangover": { tint: "#D98E4A", poster: ["The Hangover", 2009] }, "Despicable Me": { tint: "#F1C40F", poster: ["Despicable Me", 2010] },
  "X-Men": { tint: "#F1C40F" }, "Planet of the Apes": { tint: "#B08D57" }, "Dune": { tint: "#E39A2D" }, "Mad Max": { tint: "#E0562F" }, "The Hobbit": { tint: "#D4AF37" }, "Kill Bill": { tint: "#F1C40F" },
  "Predator": { tint: "#5FAF5B" }, "Saw": { tint: "#A8232B" }, "Scream": { tint: "#D5483B" }, "Shrek": { tint: "#8BD04A", poster: ["Shrek 2", 2004] }, "Before...": { tint: "#E39A2D", poster: ["Before Sunrise", 1995] }, "How to Train Your Dragon": { tint: "#5FAF5B" }, "Kung Fu Panda": { tint: "#E39A2D" }, "Ice Age": { tint: "#7DB7E8" }, "Ocean's": { tint: "#E23D3D" },
};
// The oldest first, by the year of the first film; the last two are the years of its first and last film.
const sagas = [
  ["James Bond", "جيمس بوند", 1962, 2021], ["Planet of the Apes", "كوكب القردة", 1968, 1973], ["The Godfather", "العراب", 1972, 1990], ["Rocky", "روكي", 1976, 2006],
  ["Star Wars", "حرب النجوم", 1977, 2019], ["Alien", "إيليان", 1979, 1997], ["Mad Max", "ماد ماكس", 1979, 2024], ["Indiana Jones", "إنديانا جونز", 1981, 2023],
  ["Rambo", "رامبو", 1982, 2019], ["The Terminator", "المدمر", 1984, 2019], ["Back to the Future", "العودة إلى المستقبل", 1985, 1990], ["Predator", "بريداتور", 1987, 2025],
  ["Die Hard", "داي هارد", 1988, 2013], ["Jurassic Park", "جوراسيك بارك", 1993, 2025], ["Toy Story", "حكاية لعبة", 1995, 2026], ["Before...", "قبل الشروق", 1995, 2013],
  ["Mission: Impossible", "مهمة مستحيلة", 1996, 2025], ["Scream", "سكريم", 1996, 2026], ["Men in Black", "رجال في ملابس سوداء", 1997, 2012], ["The Matrix", "ماتريكس", 1999, 2021],
  ["X-Men", "إكس مِن", 2000, 2019], ["Harry Potter", "هاري بوتر", 2001, 2011], ["The Lord of the Rings", "سيد الخواتم", 2001, 2003], ["The Fast and the Furious", "فاست آند فيوريوس", 2001, 2023],
  ["Ocean's", "أوشن", 2001, 2007], ["Shrek", "شريك", 2001, 2010], ["Spider-Man", "سبايدرمان", 2002, 2007], ["Bourne", "بورن", 2002, 2016],
  ["Ice Age", "العصر الجليدي", 2002, 2022], ["Pirates of the Caribbean", "قراصنة الكاريبي", 2003, 2017], ["Kill Bill", "كيل بيل", 2003, 2004], ["Saw", "سو", 2004, 2023],
  ["The Dark Knight", "فارس الظلام", 2005, 2012], ["Transformers", "المتحولون", 2007, 2017], ["Taken", "تيكن", 2008, 2014], ["Twilight", "توايلايت", 2008, 2012],
  ["Kung Fu Panda", "كونغ فو باندا", 2008, 2024], ["The Hangover", "هانق أوفر", 2009, 2013], ["How to Train Your Dragon", "كيف تروض تنينك", 2010, 2019], ["Despicable Me", "أنا الحقير", 2010, 2024],
  ["The Avengers", "أفنجرز", 2012, 2026], ["The Hunger Games", "ألعاب الجوع", 2012, 2015], ["The Hobbit", "الهوبيت", 2012, 2014], ["The Conjuring", "الشعوذة", 2013, 2025],
  ["John Wick", "جون ويك", 2014, 2023], ["Dune", "ديون", 2021, 2026],
].map(([en, ar, from, to]) => row(en, ar, en, { films: true, tint: "#8FA3B8", ...SAGA_LOOKS[en], note: [`من ${from} إلى ${to}`, `${from}–${to}`] }));
const world = [
  row("Saudi", "سعودي", "Saudi", { tint: "#2E9E5B", note: ["قصص من عندنا", "Stories from home"], country: "SA", language: "ar" }),
  row("Egyptian", "مصري", "Egyptian", { tint: "#D4AF37", note: ["هوليوود الشرق", "Hollywood of the East"], country: "EG", language: "ar" }),
  row("Kuwaiti", "كويتي", "Kuwaiti", { tint: "#2E9E5B", note: ["دراما خليجية", "Drama of the Gulf"], country: "KW", language: "ar" }),
  row("Emirati", "إماراتي", "Emirati", { tint: "#D5483B", note: ["من الإمارات", "From the Emirates"], country: "AE", language: "ar" }),
  row("Lebanese", "لبناني", "Lebanese", { tint: "#3FBF6B", note: ["من بيروت", "From Beirut"], country: "LB", language: "ar" }),
  row("Moroccan", "مغربي", "Moroccan", { tint: "#C8473F", note: ["من المغرب", "From Morocco"], country: "MA", language: "ar" }),
  row("Korean", "كوري", "Korean", { scene: "/4uqTlHRi7yYX9HE8nGPVcNwK8w9.jpg", tint: "#4E9F8A", note: ["سيول وما خلفها", "Seoul and beyond"], language: "ko" }),
  row("Anime", "أنمي", "Anime", { scene: "/12fohRqoWKmgSXqIEpbjZcBp1tj.jpg", tint: "#E23D3D", note: ["عوالم اليابان المرسومة", "Japan, drawn"], language: "ja", genre: 16 }),
  row("Japanese", "ياباني", "Japanese", { scene: "/lhaS44rDx2bLl4SYGYxh01h1wpi.jpg", tint: "#B9B2A3", note: ["ساموراي وصمت", "Samurai and silence"], language: "ja", without: 16 }),
  row("Turkish", "تركي", "Turkish", { scene: "/bOth4QmNyEkalwahfPCfiXjNh1r.jpg", tint: "#C8473F", note: ["من إسطنبول", "From Istanbul"], language: "tr" }),
  row("Indian", "هندي", "Indian", { scene: "/8sUzqaFky2Gdb3Z1PUAQeaY7jFL.jpg", tint: "#E39A2D", note: ["ألوان وأغاني", "Colour and song"], language: "hi|te|ta|ml" }),
  row("Spanish", "إسباني", "Spanish", { scene: "/e4HrWGsGaTFNlN601WyrMlkwe7b.jpg", tint: "#6F9A6A", note: ["سحر وخيال", "Magic and fable"], language: "es" }),
  row("French", "فرنسي", "French", { scene: "/24zu7LGBBQDNeOMyEHO7OfjlSz6.jpg", tint: "#5E8F52", note: ["باريس والحب", "Paris and love"], language: "fr" }),
  row("Italian", "إيطالي", "Italian", { scene: "/1SfjFmFUEj89uieDerFHBXiR7F7.jpg", tint: "#C59B4E", note: ["سينما الشوارع", "Cinema of the streets"], language: "it" }),
  row("American", "أمريكي", "American", { tint: "#5A7BE0", note: ["من هوليوود", "From Hollywood"], country: "US" }),
  row("British", "بريطاني", "British", { tint: "#D5483B", note: ["ضباب وغموض", "Fog and mystery"], country: "GB" }),
  row("Chinese", "صيني", "Chinese", { tint: "#F1C40F", note: ["فنون القتال والملاحم", "Martial arts and epics"], country: "CN", language: "zh|cn" }),
  row("Hong Kong", "هونغ كونغ", "Hong Kong", { tint: "#E23D3D", note: ["أكشن ونيون", "Action and neon"], country: "HK", language: "cn|zh" }),
  row("Thai", "تايلندي", "Thai", { tint: "#8C86C9", note: ["رعب وقتال", "Horror and fists"], country: "TH", language: "th" }),
  row("Indonesian", "إندونيسي", "Indonesian", { tint: "#E23D3D", note: ["ضرب بدون توقف", "Fights without a pause"], country: "ID", language: "id" }),
  row("Iranian", "إيراني", "Iranian", { tint: "#5FAF5B", note: ["قصص هادية وعميقة", "Quiet and deep"], country: "IR", language: "fa" }),
  row("German", "ألماني", "German", { tint: "#E8C33A", note: ["من برلين", "From Berlin"], country: "DE", language: "de" }),
  row("Russian", "روسي", "Russian", { tint: "#4F7FD9", note: ["ملاحم الشمال", "Epics of the north"], country: "RU", language: "ru" }),
  row("Swedish", "سويدي", "Swedish", { tint: "#F1C40F", note: ["بيرغمان وما بعده", "Bergman and after"], country: "SE", language: "sv" }),
  row("Danish", "دنماركي", "Danish", { tint: "#D5483B", note: ["واقعية وجرأة", "Raw and daring"], country: "DK", language: "da" }),
  row("Norwegian", "نرويجي", "Norwegian", { tint: "#6C8FBF", note: ["ثلج وتشويق", "Snow and suspense"], country: "NO", language: "no" }),
  row("Irish", "إيرلندي", "Irish", { tint: "#3FBF6B", note: ["حكايات الجزيرة", "Tales of the island"], country: "IE" }),
  row("Polish", "بولندي", "Polish", { tint: "#D9657F", note: ["سينما وارسو", "Cinema of Warsaw"], country: "PL", language: "pl" }),
  row("Mexican", "مكسيكي", "Mexican", { tint: "#3FBF6B", note: ["من المكسيك", "From Mexico"], country: "MX", language: "es" }),
  row("Brazilian", "برازيلي", "Brazilian", { tint: "#F1C40F", note: ["من ريو", "From Rio"], country: "BR", language: "pt" }),
  row("Argentine", "أرجنتيني", "Argentine", { tint: "#7DB7E8", note: ["تانغو وأسرار", "Tango and secrets"], country: "AR", language: "es" }),
  row("Canadian", "كندي", "Canadian", { tint: "#E0562F", note: ["من الشمال", "From up north"], country: "CA" }),
  row("Australian", "أسترالي", "Australian", { tint: "#5A7BE0", note: ["صحراء ومغامرات", "Outback adventure"], country: "AU" }),
];

/** Chosen one by one: a mood is not something TMDB can be asked for. */
const moods = [
  row("mind", "يلحس المخ", "Mind-bending", { films: true, tint: "#3FA7D6", note: ["تخلص وأنت تفكر فيها", "You will still be thinking"], poster: ["Inception", 2010], titles: [["Inception", 2010], ["Memento", 2000], ["Shutter Island", 2010], ["The Prestige", 2006], ["Interstellar", 2014], ["Primer", 2004], ["Donnie Darko", 2001], ["Mulholland Drive", 2001], ["Coherence", 2013], ["Predestination", 2014], ["Fight Club", 1999], ["The Matrix", 1999], ["Arrival", 2016], ["Enemy", 2013], ["Tenet", 2020], ["Triangle", 2009], ["Paprika", 2006], ["Perfect Blue", 1997], ["Eternal Sunshine of the Spotless Mind", 2004], ["Synecdoche, New York", 2008], ["Source Code", 2011], ["The Butterfly Effect", 2004], ["Dark City", 1998], ["2001: A Space Odyssey", 1968], ["Annihilation", 2018], ["Looper", 2012], ["Oldboy", 2003], ["The Machinist", 2004], ["Being John Malkovich", 1999], ["Everything Everywhere All at Once", 2022]] }),
  row("calm", "راحة البال", "Peace of mind", { films: true, tint: "#5FAF5B", note: ["لطيفة وهادية", "Gentle and quiet"], poster: ["My Neighbor Totoro", 1988], titles: [["Amélie", 2001], ["My Neighbor Totoro", 1988], ["Paterson", 2016], ["Little Forest", 2018], ["The Secret Life of Walter Mitty", 2013], ["Midnight in Paris", 2011], ["Chef", 2014], ["Paddington 2", 2017], ["Kiki's Delivery Service", 1989], ["Perfect Days", 2023], ["About Time", 2013], ["Begin Again", 2014], ["Julie & Julia", 2009], ["The Hundred-Foot Journey", 2014], ["Whisper of the Heart", 1995], ["Finding Neverland", 2004], ["The Peanut Butter Falcon", 2019], ["Sing Street", 2016], ["Before Sunrise", 1995], ["Our Little Sister", 2015], ["The Intern", 2015], ["Moonrise Kingdom", 2012], ["Lost in Translation", 2003], ["Ratatouille", 2007]] }),
  row("tears", "جهّز المناديل", "Bring tissues", { films: true, tint: "#6C8FBF", note: ["تبكّيك غصب", "They will make you cry"], poster: ["Grave of the Fireflies", 1988], titles: [["The Green Mile", 1999], ["Hachi: A Dog's Tale", 2009], ["Life Is Beautiful", 1997], ["Grave of the Fireflies", 1988], ["Miracle in Cell No. 7", 2013], ["Schindler's List", 1993], ["A Star Is Born", 2018], ["Coco", 2017], ["Up", 2009], ["The Pursuit of Happyness", 2006], ["Manchester by the Sea", 2016], ["The Boy in the Striped Pyjamas", 2008], ["Me Before You", 2016], ["The Fault in Our Stars", 2014], ["Marley & Me", 2008], ["Bridge to Terabithia", 2007], ["Room", 2015], ["My Sister's Keeper", 2009], ["Atonement", 2007], ["The Notebook", 2004], ["Lion", 2016], ["Aftersun", 2022], ["Dancer in the Dark", 2000], ["Capernaum", 2018]] }),
  row("laugh", "ضحك من القلب", "Laugh out loud", { films: true, tint: "#F1C40F", note: ["وسّع صدرك", "For a good mood"], poster: ["The Mask", 1994], titles: [["Superbad", 2007], ["The Hangover", 2009], ["Step Brothers", 2008], ["Dumb and Dumber", 1994], ["Airplane!", 1980], ["Monty Python and the Holy Grail", 1975], ["Hot Fuzz", 2007], ["Shaun of the Dead", 2004], ["Borat", 2006], ["Anchorman: The Legend of Ron Burgundy", 2004], ["Bridesmaids", 2011], ["21 Jump Street", 2012], ["The Mask", 1994], ["Liar Liar", 1997], ["Home Alone", 1990], ["Mrs. Doubtfire", 1993], ["White Chicks", 2004], ["Rush Hour", 1998], ["Tropic Thunder", 2008], ["The Nice Guys", 2016], ["Game Night", 2018], ["What We Do in the Shadows", 2014], ["Palm Springs", 2020], ["Groundhog Day", 1993]] }),
  row("edge", "على أعصابك", "On the edge", { films: true, tint: "#D5483B", note: ["ما ترمش فيها", "Do not blink"], poster: ["No Country for Old Men", 2007], titles: [["Se7en", 1995], ["Prisoners", 2013], ["No Country for Old Men", 2007], ["Gone Girl", 2014], ["Zodiac", 2007], ["Sicario", 2015], ["The Silence of the Lambs", 1991], ["Nightcrawler", 2014], ["Uncut Gems", 2019], ["Whiplash", 2014], ["Buried", 2010], ["Searching", 2018], ["The Guilty", 2018], ["Phone Booth", 2003], ["Panic Room", 2002], ["Don't Breathe", 2016], ["A Quiet Place", 2018], ["Parasite", 2019], ["Memories of Murder", 2003], ["The Chaser", 2008], ["Wind River", 2017], ["Hell or High Water", 2016], ["Good Time", 2017], ["Rear Window", 1954]] }),
  row("night", "سهرة لحالك", "Late at night", { films: true, tint: "#B45CE0", note: ["نيون وليل طويل", "Neon and long nights"], poster: ["Drive", 2011], titles: [["Drive", 2011], ["Blade Runner", 1982], ["Blade Runner 2049", 2017], ["Collateral", 2004], ["Taxi Driver", 1976], ["Heat", 1995], ["Nightcrawler", 2014], ["Joker", 2019], ["The Batman", 2022], ["Only God Forgives", 2013], ["Thief", 1981], ["Chungking Express", 1994], ["Fallen Angels", 1995], ["Lost in Translation", 2003], ["Her", 2013], ["Eyes Wide Shut", 1999], ["After Hours", 1985], ["Baby Driver", 2017], ["John Wick", 2014], ["Enter the Void", 2009], ["Under the Skin", 2013], ["Sin City", 2005]] }),
  row("hope", "ترفع المعنويات", "Lifts you up", { films: true, tint: "#E39A2D", note: ["تطلع منها بطاقة", "You will leave with energy"], poster: ["Rocky", 1976], titles: [["The Shawshank Redemption", 1994], ["Rocky", 1976], ["Forrest Gump", 1994], ["The Pursuit of Happyness", 2006], ["Dead Poets Society", 1989], ["Good Will Hunting", 1997], ["Hidden Figures", 2016], ["Ford v Ferrari", 2019], ["Rush", 2013], ["Remember the Titans", 2000], ["The Blind Side", 2009], ["Slumdog Millionaire", 2008], ["Billy Elliot", 2000], ["Cinderella Man", 2005], ["Hacksaw Ridge", 2016], ["The Intouchables", 2011], ["CODA", 2021], ["Moneyball", 2011], ["Creed", 2015], ["October Sky", 1999], ["Dangal", 2016], ["Soul", 2020], ["The King's Speech", 2010], ["Green Book", 2018]] }),
  row("family", "مع العائلة", "With the family", { films: true, tint: "#4FA3E0", note: ["للكبار والصغار", "For all ages"], poster: ["The Lion King", 1994], titles: [["Toy Story", 1995], ["Finding Nemo", 2003], ["The Lion King", 1994], ["Coco", 2017], ["Paddington", 2014], ["Home Alone", 1990], ["Harry Potter and the Philosopher's Stone", 2001], ["Back to the Future", 1985], ["E.T. the Extra-Terrestrial", 1982], ["The Incredibles", 2004], ["Shrek", 2001], ["How to Train Your Dragon", 2010], ["Spider-Man: Into the Spider-Verse", 2018], ["Jumanji", 1995], ["Night at the Museum", 2006], ["Zootopia", 2016], ["Inside Out", 2015], ["Moana", 2016], ["Kung Fu Panda", 2008], ["Matilda", 1996], ["Hugo", 2011], ["The Wizard of Oz", 1939], ["Klaus", 2019], ["Puss in Boots: The Last Wish", 2022]] }),
];
const themes = [
  row("true", "قصص حقيقية", "True stories", { films: true, tint: "#D98E4A", note: ["صارت على أرض الواقع", "They really happened"], words: "based on true story", poster: ["Hacksaw Ridge", 2016] }),
  row("books", "روايات وكتب", "Books", { films: true, tint: "#C9A24B", note: ["من الورق إلى الشاشة", "From page to screen"], words: "based on novel or book", poster: ["The Lord of the Rings: The Return of the King", 2003] }),
  row("comics", "كوميكس", "Comics", { films: true, tint: "#E23D3D", note: ["أبطال وأشرار", "Heroes and villains"], words: "based on comic", poster: ["The Dark Knight", 2008] }),
  row("games", "ألعاب الفيديو", "Video games", { films: true, tint: "#5FAF5B", note: ["من اليد إلى الشاشة", "From the controller"], words: "based on video game", poster: ["The Super Mario Bros. Movie", 2023] }),
  row("manga", "مانجا", "Manga", { films: true, tint: "#E0458C", note: ["من صفحات اليابان", "From the pages of Japan"], words: "based on manga", poster: ["Ghost in the Shell", 1995] }),
  row("plays", "مسرحيات", "The stage", { films: true, tint: "#B45CE0", note: ["من خشبة المسرح", "From the theatre"], words: "based on play or musical", poster: ["Amadeus", 1984] }),
  row("space", "الفضاء", "Space", { films: true, tint: "#3FA7D6", note: ["بين النجوم", "Among the stars"], words: "space", poster: ["Gravity", 2013] }),
  row("time", "السفر عبر الزمن", "Time travel", { films: true, tint: "#4DB6A5", note: ["ارجع أو تقدّم", "Back or forward"], words: "time travel", poster: ["Terminator 2: Judgment Day", 1991] }),
  row("heist", "سرقات", "Heists", { films: true, tint: "#D4AF37", note: ["خطة محكمة", "The perfect plan"], words: "heist", poster: ["Heat", 1995] }),
  row("spies", "جواسيس", "Spies", { films: true, tint: "#8FA3B8", note: ["لا تثق بأحد", "Trust no one"], words: "spy", poster: ["Tinker Tailor Soldier Spy", 2011] }),
  row("zombies", "زومبي", "Zombies", { films: true, tint: "#8BD04A", note: ["اركض", "Run"], words: "zombie", poster: ["28 Days Later", 2002] }),
  row("killers", "قتلة متسلسلين", "Serial killers", { films: true, tint: "#A8232B", note: ["عقول مظلمة", "Dark minds"], words: "serial killer", poster: ["The Silence of the Lambs", 1991] }),
  row("survival", "صراع البقاء", "Survival", { films: true, tint: "#6BA6B8", note: ["أنت والطبيعة", "You against nature"], words: "survival", poster: ["The Revenant", 2015] }),
  row("end", "نهاية العالم", "End of the world", { films: true, tint: "#E0562F", note: ["بعد ما خرب كل شي", "After it all fell apart"], words: "post-apocalyptic future", poster: ["I Am Legend", 2007] }),
  row("sports", "رياضة", "Sports", { films: true, tint: "#E39A2D", note: ["دموع وعرق", "Sweat and tears"], words: "sports", poster: ["Raging Bull", 1980] }),
  row("music", "موسيقى", "Music", { films: true, tint: "#B45CE0", note: ["قصص على الإيقاع", "Stories to a beat"], words: "musician", poster: ["Bohemian Rhapsody", 2018] }),
];
const studios = [
  row("Pixar", "بيكسار", "Pixar", { films: true, tint: "#4FA3E0", logo: "/1TjvGVDMYsj6JBxOAkUHpPEwLf7.png", company: "3", poster: ["WALL·E", 2008] }),
  row("Studio Ghibli", "استوديو جيبلي", "Studio Ghibli", { films: true, tint: "#5FAF5B", logo: "/uFuxPEZRUcBTEiYIxjHJq62Vr77.png", company: "10342", poster: ["Howl's Moving Castle", 2004] }),
  row("Marvel Studios", "مارفل", "Marvel Studios", { films: true, tint: "#E23D3D", logo: "/mIkZDuulwMPzESbzF9lg3rD8CcO.png", company: "420", isInOrder: true, poster: ["Iron Man", 2008] }),
  row("DC", "دي سي", "DC", { films: true, tint: "#5A7BE0", logo: "/mmA3RLq0x55dDNeP4iY5RHQGV4i.png", company: "429|128064|184898", poster: ["Joker", 2019] }),
  row("A24", "A24", "A24", { films: true, tint: "#D9D2C3", logo: "/1ZXsGaFPgrgS6ZZGS37AqD5uU12.png", company: "41077", poster: ["The Lighthouse", 2019] }),
  row("Disney Animation", "ديزني أنيميشن", "Disney Animation", { films: true, tint: "#8FB8F0", logo: "/tzsMJBJZINu7GHzrpYzpReWhh66.png", company: "6125", poster: ["Frozen", 2013] }),
  row("DreamWorks Animation", "دريم ووركس", "DreamWorks Animation", { films: true, tint: "#3FA7D6", logo: "/3BPX5VGBov8SDqTV7wC1L1xShAS.png", company: "521", poster: ["How to Train Your Dragon", 2010] }),
  row("Illumination", "إليومنيشن", "Illumination", { films: true, tint: "#F1C40F", logo: "/xte4JnhtBJfHSR5jqtHQwvyLgk0.png", company: "6704", poster: ["Despicable Me 2", 2013] }),
  row("Warner Bros.", "وارنر براذرز", "Warner Bros.", { films: true, tint: "#C9A24B", logo: "/ky0xOc5OrhzkZ1N6KyUxacfQsCk.png", company: "174", poster: ["The Matrix", 1999] }),
  row("Universal", "يونيفرسال", "Universal", { films: true, tint: "#6BA6B8", logo: "/8lvHyhjr8oUKOOy2dKXoALWKdp0.png", company: "33", poster: ["Jaws", 1975] }),
  row("Paramount", "باراماونت", "Paramount", { films: true, tint: "#5A7BE0", logo: "/mMr8s78RBL5nzBzkvak9YtwjWQO.png", company: "4", poster: ["Titanic", 1997] }),
  row("Columbia", "كولومبيا", "Columbia", { films: true, tint: "#D98E4A", logo: "/71BqEFAF4V3qjjMPCpLuyJFB9A.png", company: "5", poster: ["Lawrence of Arabia", 1962] }),
  row("20th Century", "توينتيث سينتشري", "20th Century", { films: true, tint: "#D4AF37", logo: "/nM2MfoMqzJQRiSynsDabOtFKetD.png", company: "25|127928", poster: ["Alien", 1979] }),
  row("Lionsgate", "لايونزقيت", "Lionsgate", { films: true, tint: "#E0562F", logo: "/cisLn1YAUuptXVBa0xjq7ST9cH0.png", company: "1632", poster: ["John Wick: Chapter 4", 2023] }),
  row("Blumhouse", "بلومهاوس", "Blumhouse", { films: true, tint: "#A8232B", logo: "/rzKluDcRkIwHZK2pHsiT667A2Kw.png", company: "3172", poster: ["Get Out", 2017] }),
  row("Legendary", "ليجندري", "Legendary", { films: true, tint: "#4DB6A5", logo: "/5UQsZrfbfG2dYJbx8DxfoTr2Bvu.png", company: "923", poster: ["Godzilla", 2014] }),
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
  moods: { tint: "#B45CE0", note: ["وش جوّك اليوم؟", "How do you feel today?"], ar: "حسب مزاجك", en: "By mood", poster: ["La La Land", 2016], rows: moods },
  themes: { tint: "#D98E4A", note: ["قصص حقيقية وألعاب وفضاء", "True stories, games, space"], ar: "مواضيع", en: "Themes", poster: ["The Martian", 2015], rows: themes },
  studios: { tint: "#4FA3E0", note: ["بيكسار ومارفل وجيبلي", "Pixar, Marvel, Ghibli"], ar: "الاستوديوهات", en: "Studios", poster: ["Up", 2009], rows: studios },
};
export const shelfRow = (group, key) => (key === "" ? SHELVES[group] : SHELVES[group]?.rows.find((it) => it.key === key));

/** What TMDB's discover is asked for a folder: the best known first, leaving out what people did not like. */
export function askedOf(group, it, type) {
  const date = type === "movie" ? "primary_release_date" : "first_air_date";
  const values = { sort_by: "vote_count.desc", include_adult: "false", "vote_average.gte": "6" };
  if (it.from) Object.assign(values, { [date + ".gte"]: it.from, [date + ".lte"]: it.to });
  if (group === "kinds") values.with_genres = it[type];
  if (it.language) values.with_original_language = it.language;
  if (it.country) values.with_origin_country = it.country;
  // Few people vote on these; the usual bar would leave the folder half empty.
  if (["SA", "KW", "AE", "LB", "MA"].includes(it.country)) values["vote_average.gte"] = "5";
  if (it.company) values.with_companies = it.company;
  // One story told over many films: all of them, from the first, and not only the loved ones.
  if (it.isInOrder) {
    delete values["vote_average.gte"];
    Object.assign(values, { sort_by: "primary_release_date.asc", "primary_release_date.gte": "2008-04-01", "vote_count.gte": "100", "with_runtime.gte": "60", without_genres: "16" });
  }
  if (it.genre) values.with_genres = it.genre;
  if (it.without) values.without_genres = it.without;
  return values;
}
