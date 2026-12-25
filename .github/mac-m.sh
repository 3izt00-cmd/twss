#!/usr/bin/env bash
# Makes the app for Apple's own chips on an Intel Mac: the parts that depend on the chip are swapped for theirs.
set -euo pipefail
app="$1"; java="$2"; work="$(mktemp -d)"
base="https://api.adoptium.net/v3"
name="$(curl -fsSL "$base/info/release_names?architecture=aarch64&os=mac&image_type=jmods&release_type=ga&page_size=1&sort_order=DESC&version=%5B$java,$((java + 1)))" | python3 -c 'import json,sys; print(json.load(sys.stdin)["releases"][0])')"
echo "Java $name"
get() { mkdir -p "$work/$1"; curl -fsSL --retry 4 "$base/binary/version/$(printf %s "$name" | sed 's/+/%2B/')/mac/$2/$3/hotspot/normal/eclipse" | tar xz -C "$work/$1" --strip-components 1; }
get host x64 jdk; get jmods aarch64 jmods
jmods="$(dirname "$(find "$work/jmods" -name java.base.jmod | head -1)")"; host="$work/host/Contents/Home"
old="$app/Contents/runtime/Contents"; cat "$old/Home/release"
modules="$(sed -n 's/^MODULES="\(.*\)"/\1/p' "$old/Home/release" | tr ' ' ',')"
"$host/bin/jlink" --module-path "$jmods" --add-modules "$modules" --strip-java-debug-attributes --strip-native-commands --no-man-pages --no-header-files --output "$work/home"
rm -rf "$old/Home" && cp -R "$work/home" "$old/Home"
rm -f "$old/MacOS/libjli.dylib" && cp "$old/Home/lib/libjli.dylib" "$old/MacOS/libjli.dylib"
"$host/bin/jmod" extract --dir "$work/jp" "$jmods/jdk.jpackage.jmod"
exe="$(ls "$app/Contents/MacOS/"* | head -1)"
cp "$(find "$work/jp" -name jpackageapplauncher | head -1)" "$exe.new" && mv "$exe.new" "$exe" && chmod 755 "$exe"
# The drawing library lies beside the app; the one for these chips comes from where the build gets it.
skiko="$(ls "$app/Contents/app/" | sed -n 's/^skiko-awt-\([0-9][0-9.]*[0-9]\)-.*/\1/p' | head -1)"; echo "skiko $skiko"
curl -fsSL --retry 4 -o "$work/skiko.jar" "https://repo1.maven.org/maven2/org/jetbrains/skiko/skiko-awt-runtime-macos-arm64/$skiko/skiko-awt-runtime-macos-arm64-$skiko.jar"
unzip -l "$work/skiko.jar"
rm -f "$app/Contents/app/"libskiko-macos-x64.dylib*
unzip -o -j -q "$work/skiko.jar" 'libskiko-macos-arm64.dylib*' -d "$app/Contents/app"
# Nothing of the other chip may be left where the app needs it, and each piece needs its own seal here.
bad=0; count=0
while IFS= read -r f; do
  file -b "$f" | grep -q "Mach-O" || continue
  count=$((count + 1)); lipo -archs "$f" | grep -q arm64 || { echo "::error::not for this chip: ${f#"$app"/}"; bad=1; }
  codesign --force --sign - "$f" 2>/dev/null || { echo "::error::could not seal ${f#"$app"/}"; bad=1; }
done < <(find "$app/Contents" -type f \( -name '*.dylib' -o -perm -100 \))
echo "::notice::$count pieces, all for Apple's chips: $([ $bad = 0 ] && echo yes || echo no)"
ls "$app/Contents/app" | grep -i skiko; ls "$app/Contents/app" | grep -qi "skiko.*arm64" || { echo "::error::the drawing library is not there"; bad=1; }
grep -v classpath "$app/Contents/app/"*.cfg
[ $bad = 0 ]
