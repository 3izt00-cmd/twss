// The door's own words. The rest of the app speaks from res/values*.
const WORDS = {
  en: {
    details: "View Details",
    enter: "Sign in", make: "Create an account", code: "Come in with a code", guest: "Without an account",
    name: "Name", password: "Password", codeField: "The code", back: "Back", wait: "One moment…",
    makeHint: "A name and a password of 8 letters or more. They open your account on every device.",
    enterHint: "The same name and password as on your phone.",
    codeHint: "The code your friend gave you.",
    wrong: "The name or the password is not right.", taken: "This name is taken.", name_: "The name needs 3 to 20 letters or digits.",
    short: "The password needs 8 letters or more.", codeWrong: "This code does not open anything.",
    devices: "Your account is open on six devices. Leave one of them first.", tries: "Too many tries. Wait a little.",
    full: "There is no room for new accounts right now.", connection: "No connection. Check the TV's internet.",
    signedIn: "Signed in as", leave: "Sign out", leaving: "Saving, then signing out…", stay: "Back to the app",
    saved: "Your addons, collections and what you watch are kept in your account."
  },
  ar: {
    details: "عرض التفاصيل",
    enter: "تسجيل الدخول", make: "إنشاء حساب", code: "الدخول بكود", guest: "بدون حساب",
    name: "الاسم", password: "كلمة السر", codeField: "الكود", back: "رجوع", wait: "لحظة…",
    makeHint: "اسم وكلمة سر من 8 خانات أو أكثر، تفتح لك حسابك على كل أجهزتك.",
    enterHint: "نفس الاسم وكلمة السر اللي بجوالك.",
    codeHint: "الكود اللي عطاك إياه خويك.",
    wrong: "الاسم أو كلمة السر غير صحيحة.", taken: "الاسم هذا محجوز.", name_: "الاسم من 3 إلى 20 حرف أو رقم.",
    short: "كلمة السر لازم 8 خانات أو أكثر.", codeWrong: "الكود هذا غير صحيح.",
    devices: "حسابك مفتوح على 6 أجهزة. اطلع من واحد منها أول.", tries: "محاولات كثيرة. انتظر شوي.",
    full: "ما فيه مكان لحسابات جديدة الحين.", connection: "ما فيه اتصال. تأكد من نت الشاشة.",
    signedIn: "داخل بحساب", leave: "تسجيل الخروج", leaving: "نحفظ ونطلع…", stay: "الرجوع للتطبيق",
    saved: "إضافاتك وكولكشناتك وكل اللي تشوفه محفوظ بحسابك."
  }
};

export function doorWords(isArabic) {
  return WORDS[isArabic ? "ar" : "en"];
}
