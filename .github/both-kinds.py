"""Puts the 32-bit libraries into the 64-bit app, so one file installs on every TV and phone."""
import sys, zipfile

main, other, out = sys.argv[1:]
with zipfile.ZipFile(main) as a, zipfile.ZipFile(other) as b, zipfile.ZipFile(out, "w") as o:
    def copy(source, item):
        # Android opens some files straight from the app, so each stays packed the way it was.
        fresh = zipfile.ZipInfo(item.filename, item.date_time)
        fresh.compress_type = item.compress_type
        fresh.external_attr = item.external_attr
        o.writestr(fresh, source.read(item))
    signature = lambda n: n.startswith("META-INF/") and n.rsplit(".", 1)[-1] in ("RSA", "SF", "MF", "EC", "DSA")
    for item in a.infolist():
        if not signature(item.filename):
            copy(a, item)
    libraries = [i for i in b.infolist() if i.filename.startswith("lib/armeabi-v7a/")]
    assert libraries, "no 32-bit libraries"
    for item in libraries:
        copy(b, item)
    print(len(libraries), "libraries added")
