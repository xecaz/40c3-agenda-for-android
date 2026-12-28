#!/usr/bin/env python3
"""Builds assets/rooms.json: Fahrplan room name -> [c3nav location slug, where it is].

    curl -o schedule.json https://api.events.ccc.de/congress/2026/schedule.json
    curl -H 'X-API-Key: anonymous' -o locations.json 'https://40c3.c3nav.de/api/v2/map/locations/?searchable=true'
    python3 -I tools/rooms.py schedule.json locations.json > assets/rooms.json

A room is matched by its Fahrplan GUID (c3nav lists it as a search word), then by its name, then by the
GUID of the assembly it belongs to. Rooms that match nothing are printed on stderr and left out.
"""
import json
import re
import sys

GUID = r'[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}'
SLUG = re.compile(r'^[a-z0-9][a-z0-9:_-]*$')
GRID = re.compile(r'^\d+[A-Z](-\d+[A-Z])?$')

# Picked by hand: the names differ too much to match.
BY_HAND = {
    'B4/1_Workshop Space 1': 'a:1034',
    'B4/1_Workshop Space 2': 'a:1033',
    'B4/1_Workshop Space 2_round table': 'a:1032',
    'Chill Floor': '34-chill-floor',
    'Einhorn': 'kidspace-einhorn',
    'DIDay table': 'diday',
    'House of Tea workshop space': 'hot-ws',
    'B&B Workshop Room 1': 'workshop-bits-baume',
    'B&B Workshop Room 2': 'workshop-bits-baume',
    'B&B Workshop Room 1 + 2': 'workshop-bits-baume',
}
# Names from the schedule of 26 December (the one built into the app) that were renamed later.
OLD = {
    'Speakers’ Corner': 'B&B Speakers’ Corner',
    'Workshop Room 1': 'B&B Workshop Room 1',
    'Workshop Room 2': 'B&B Workshop Room 2',
    'Workshop Room 1 + 2': 'B&B Workshop Room 1 + 2',
    'DIDay c-tage': 'c-tage',
    'Fediverse c-tage': 'c-tage',
}


def norm(s):
    return re.sub(r'\s+', ' ', (s or '').lower().replace('’', "'")).strip()


def place(subtitle):
    parts = [p.strip() for p in (subtitle or '').split(',')][1:]
    # Two typing mistakes in the map's own texts.
    return ', '.join(p for p in parts if p and not GRID.match(p)).replace('Gound', 'Ground').replace('Flor,', 'Floor,')


def main():
    rooms = json.load(open(sys.argv[1], encoding='utf-8'))['schedule']['conference']['rooms']
    locs = [l for l in json.load(open(sys.argv[2], encoding='utf-8'))
            if l.get('locationtype') != 'locationgroup' and SLUG.match(l.get('effective_slug') or '')]
    by_slug, by_guid, by_name = {}, {}, {}
    for l in locs:
        by_slug[l['effective_slug']] = l
        words = l.get('add_search') or ''
        for g in re.findall(GUID, words):
            by_guid.setdefault(g, l)
        by_name.setdefault(norm(l.get('title')), l)
        rest = norm(re.sub(GUID, '', words))
        if rest:
            by_name.setdefault(rest, l)
    out, missing = {}, []
    for r in rooms + [{'name': n} for n in BY_HAND]:
        name = r.get('name') or ''
        if name in out:
            continue
        hit = by_slug.get(BY_HAND.get(name)) or by_guid.get(r.get('guid')) or by_name.get(norm(name)) \
            or by_guid.get((r.get('assembly') or {}).get('guid'))
        if hit:
            out[name] = [hit['effective_slug'], place(hit.get('subtitle'))]
        else:
            missing.append(name)
    for old, new in OLD.items():
        if new in out:
            out.setdefault(old, out[new])
    json.dump(out, sys.stdout, ensure_ascii=False, indent=0, sort_keys=True, separators=(',', ':'))
    sys.stdout.write('\n')
    print('%d rooms on the map, not found: %s' % (len(out), ', '.join(missing) or 'none'), file=sys.stderr)


main()
