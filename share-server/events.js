// The order in which things happen in a world, where it is not the order the films came out in.
// English titles, as TMDB writes them. A film that is not named here comes after the rest, by its date.
export const EVENTS = {
  "Marvel Studios": [
    "Captain America: The First Avenger", "Captain Marvel", "Iron Man", "Iron Man 2", "The Incredible Hulk", "Thor", "The Avengers",
    "Thor: The Dark World", "Iron Man 3", "Captain America: The Winter Soldier", "Guardians of the Galaxy", "Guardians of the Galaxy Vol. 2",
    "Avengers: Age of Ultron", "Ant-Man", "Captain America: Civil War", "Black Widow", "Black Panther", "Spider-Man: Homecoming",
    "Doctor Strange", "Thor: Ragnarok", "Ant-Man and the Wasp", "Avengers: Infinity War", "Avengers: Endgame",
    "Shang-Chi and the Legend of the Ten Rings", "Spider-Man: Far From Home", "Eternals", "Spider-Man: No Way Home",
    "Doctor Strange in the Multiverse of Madness", "Black Panther: Wakanda Forever", "Thor: Love and Thunder",
    "Ant-Man and the Wasp: Quantumania", "Guardians of the Galaxy Vol. 3", "The Marvels", "Deadpool & Wolverine",
    "Captain America: Brave New World", "Thunderbolts*", "The Fantastic 4: First Steps",
  ],
  "Star Wars": [
    "Star Wars: Episode I - The Phantom Menace", "Star Wars: Episode II - Attack of the Clones", "Star Wars: Episode III - Revenge of the Sith",
    "Star Wars", "The Empire Strikes Back", "Return of the Jedi", "Star Wars: The Force Awakens", "Star Wars: The Last Jedi", "Star Wars: The Rise of Skywalker",
  ],
  "The Fast and the Furious": [
    "The Fast and the Furious", "2 Fast 2 Furious", "Fast & Furious", "Fast Five", "Fast & Furious 6", "The Fast and the Furious: Tokyo Drift",
    "Furious 7", "The Fate of the Furious", "Fast & Furious Presents: Hobbs & Shaw", "F9", "Fast X",
  ],
  "X-Men": ["X-Men: First Class", "X-Men: Days of Future Past", "X-Men: Apocalypse", "Dark Phoenix", "X-Men", "X2", "X-Men: The Last Stand"],
  "Indiana Jones": [
    "Indiana Jones and the Temple of Doom", "Raiders of the Lost Ark", "Indiana Jones and the Last Crusade",
    "Indiana Jones and the Kingdom of the Crystal Skull", "Indiana Jones and the Dial of Destiny",
  ],
  "Mad Max": ["Mad Max", "Mad Max 2", "Mad Max Beyond Thunderdome", "Furiosa: A Mad Max Saga", "Mad Max: Fury Road"],
  "Predator": ["Prey", "Predator", "Predator 2", "Predators", "The Predator", "Predator: Badlands"],
  "Saw": ["Saw", "Saw X", "Saw II", "Saw III", "Saw IV", "Saw V", "Saw VI", "Saw 3D", "Jigsaw", "Spiral: From the Book of Saw"],
};

const plain = (it) => (it || "").toLowerCase().normalize("NFD").replace(/[^a-z0-9]+/g, " ").trim();

/** [titleOf] gives a film's English title; films keep their order among themselves where nothing is said of them. */
export function byEvents(key, films, titleOf) {
  const order = (EVENTS[key] || []).map(plain);
  const placeOf = (it) => { const at = order.indexOf(plain(titleOf(it))); return at < 0 ? order.length : at; };
  return films.map((it, at) => [it, placeOf(it), at]).sort((a, b) => a[1] - b[1] || a[2] - b[2]).map(([it]) => it);
}
