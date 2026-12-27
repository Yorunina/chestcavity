import argparse
import json
import re
from pathlib import Path


def layout(identifier):
    if not re.fullmatch(r'[a-z0-9_.-]+:[a-z0-9_./-]+', identifier):
        raise ValueError(f'Expected namespace:path, got {identifier}')
    namespace, name = identifier.split(':')
    if any(part in ('', '.', '..') for part in [namespace, *name.split('/')]):
        raise ValueError(f'Invalid layout path: {identifier}')
    path = Path(namespace, 'cc_inventory_types', name + '.json')
    slots = json.loads(path.read_text(encoding='utf-8-sig'))['slotDefinitions']
    coords = [(s['x'], s['y']) for s in slots]
    if not coords or len(set(coords)) != len(coords):
        raise ValueError(f'Empty layout or duplicate coordinates: {identifier}')
    return coords


def expand(source, target, moves):
    old, new = layout(source), layout(target)
    if len(old) > len(new):
        raise ValueError('Cannot shrink a chest cavity')
    dest = {xy: i for i, xy in enumerate(new)}
    overrides = {}
    for move in moves:
        a, b = map(int, move.split(':'))
        if a in overrides or not (0 <= a < len(old) and 0 <= b < len(new)):
            raise ValueError(f'Duplicate source or invalid slot: {move}')
        overrides[a] = b
    slots = [overrides.get(i, dest.get(xy)) for i, xy in enumerate(old)]
    missing = [i for i, slot in enumerate(slots) if slot is None]
    if missing:
        raise ValueError(f'No matching coordinates for old slots {missing}; specify OLD:NEW')
    if len(set(slots)) != len(old):
        raise ValueError(f'Two old slots point to the same destination: {slots}')
    power = dict(type='chestcavity:init_chest_cavity', mode='expand',
                 from_inventory_type=source, inventory_type=target)
    if slots != list(range(len(old))):
        power['slot_map'] = slots
    return power


if __name__ == '__main__':
    parser = argparse.ArgumentParser(description='Run in data/ to print an expand Power. No files are changed.')
    parser.add_argument('source')
    parser.add_argument('target')
    parser.add_argument('moves', metavar='OLD:NEW', nargs='*')
    args = parser.parse_args()
    try:
        power = expand(args.source, args.target, args.moves)
    except (OSError, ValueError, KeyError, TypeError) as error:
        parser.error(str(error))
    print('{\n' + ',\n'.join(f'    "{key}": {json.dumps(value)}' for key, value in power.items()) + '\n}')
