// The words of the door, the same as on the Android TVs. The rest of the app speaks from res/values*.
const WORDS = {
  en: {
    details: "View Details",
    enter: "Sign in", make: "Create an account", code: "Come in with a code", guest: "Without an account", open: "Open",
    submitEnter: "Sign in", submitMake: "Create the account",
    name: "Name", password: "Password", codeField: "XXXX-XXXX", back: "Back", wait: "One moment…", show: "Show the password",
    nameHint: "3 to 20 letters or numbers, no spaces.", nameFree: "This name is free.", nameTaken: "This name is taken. Pick another:",
    passwordHint: "8 characters or more. Keep it safe: nobody can bring it back.",
    enterHint: "The same name and password as on your phone.",
    wrong: "The name or the password is wrong.", taken: "This name is taken. Pick another:", name_: "3 to 20 letters or numbers, no spaces.",
    short: "8 characters or more. Keep it safe: nobody can bring it back.", codeWrong: "This code is wrong or was stopped.",
    devices: "This account is already on 6 devices. Sign out on one of them, then try again.", tries: "Too many tries. Wait a while and try again.",
    full: "No room for new accounts right now.", connection: "Could not connect. Try again.",
    signedIn: "Signed in as", leave: "Sign out", leaving: "Saving, then signing out…", stay: "Back to the app",
    saved: "Your library, addons and settings are kept in your account."
  },
  ar: {
    details: "عرض التفاصيل",
    enter: "سجّل دخول", make: "سوّ حساب جديد", code: "ادخل برمز", guest: "بدون حساب", open: "افتح",
    submitEnter: "ادخل", submitMake: "سوّ الحساب",
    name: "الاسم", password: "كلمة السر", codeField: "XXXX-XXXX", back: "رجوع", wait: "لحظة…", show: "أظهر كلمة السر",
    nameHint: "من 3 إلى 20 حرف أو رقم، بدون مسافات.", nameFree: "الاسم فاضي، خذه.", nameTaken: "الاسم مأخوذ. اختر غيره:",
    passwordHint: "8 خانات أو أكثر. لا تنساها، ما فيه طريقة ترجع.",
    enterHint: "نفس الاسم وكلمة السر اللي بجوالك.",
    wrong: "الاسم أو كلمة السر غلط.", taken: "الاسم مأخوذ. اختر غيره:", name_: "من 3 إلى 20 حرف أو رقم، بدون مسافات.",
    short: "8 خانات أو أكثر. لا تنساها، ما فيه طريقة ترجع.", codeWrong: "الرمز غلط أو موقوف.",
    devices: "الحساب مفتوح على 6 أجهزة، وهذا أقصى حد. اطلع من واحد منها وجرّب.", tries: "محاولات كثيرة. انتظر شوي وجرّب.",
    full: "ما فيه مكان لحسابات جديدة حالياً.", connection: "ما قدرنا نتصل. جرّب مرة ثانية.",
    signedIn: "داخل بحساب", leave: "اطلع من الحساب", leaving: "نحفظ ونطلع…", stay: "الرجوع للتطبيق",
    saved: "مكتبتك وإضافاتك وإعداداتك محفوظة بحسابك."
  }
};

export function doorWords(isArabic) {
  return WORDS[isArabic ? "ar" : "en"];
}
