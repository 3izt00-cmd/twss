import sys
rows, head = [], None
for line in sys.stdin:
    cells = line.strip().rstrip(',').split(',')
    if cells[0] == 'Flags': head = cells; continue
    if head and len(cells) == len(head) and cells[0].lstrip('-').isdigit(): rows.append(dict(zip(head, map(int, cells))))
spent = sorted({r['HandleInputStart']: (r['SyncStart'] - r['HandleInputStart']) / 1e6 for r in rows if r['SyncStart'] > r['HandleInputStart'] > 0}.values())
at = lambda q: spent[min(len(spent) - 1, int(len(spent) * q))]
print(f"AB {sys.argv[1]}: frames={len(spent)}" + (f" mid={at(.5):.1f}ms p90={at(.9):.1f}ms worst={spent[-1]:.0f}ms over16={sum(s > 16 for s in spent)} total={sum(spent):.0f}ms" if spent else ''))
