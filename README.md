# TWSS for LG and Samsung TVs

The TWSS app for TVs that are not Android: LG webOS 3 and newer, Samsung Tizen 3 and newer. It carries the
look, the account and the ready lists of the TWSS apps on the `android` and `windows` branches.
`installer/` puts it on a TV from a computer or a phone on the same network.

- `js/twss/`: the door, the account (the same one as on the phones), the menu along the top.
- `css/twss.css`: the look.
- `npm run package:webos`, `npm run package:tizen`: the packages. `.github/workflows/smart.yml` builds everything.

GPL-3.0. Who wrote what: [NOTICE](NOTICE).
