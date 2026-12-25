import { I18n } from "../i18n/index.js";

export function whoWords() {
  return I18n.isRtl()
    ? { title: "مين يشاهد؟", manage: "إدارة الملفات", done: "تم" }
    : { title: "Who's watching?", manage: "Manage Profiles", done: "Done" };
}
