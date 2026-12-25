# TWSS for LG and Samsung TVs

The TWSS app for TVs that are not Android: LG webOS 3 and newer, Samsung Tizen 3 and newer. It is built on
[NuvioTVSmart](https://github.com/NuvioMedia/NuvioTVSmart) (GPL-3.0) and carries the look, the account and the ready
lists of the TWSS apps on the `android` and `windows` branches. `installer/` is
[NuvioTVSmart-Installer](https://github.com/NuvioMedia/NuvioTVSmart-Installer) (GPL-3.0), set up to put this app on a TV.

- `js/twss/`: the door, the account (the same one as on the phones), the menu along the top.
- `css/twss.css`: the look.
- `npm run package:webos`, `npm run package:tizen`: the packages. `.github/workflows/smart.yml` builds everything.
