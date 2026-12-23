"""Counts where the main thread was found: by function alone, and by everything it was called from."""
import collections, sys
self_, whole, total, lines = collections.Counter(), collections.Counter(), 0, []
def close():
    global total
    if not lines or not is_main: return
    total += 1
    self_[lines[0]] += 1
    for name in set(lines): whole[name] += 1
is_main = False
for raw in open(sys.argv[1], errors="replace"):
    line = raw.strip()
    if line.startswith("sample:"): close(); lines = []; is_main = False
    elif line.startswith("thread_id:"): is_main = line.split(":")[1].strip() == sys.argv[2]
    elif line.startswith("symbol:"): lines.append(line.split(":", 1)[1].strip()[:170])
close()
print("SAMPLES", total)
for name, count in self_.most_common(60): print(f"SELF {count * 100 / max(total, 1):5.1f}% {name}")
for name, count in whole.most_common(230): print(f"MAIN {count * 100 / max(total, 1):5.1f}% {name}")
