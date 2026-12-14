"""Partition the full named Android suite before any emulator starts."""
import re
from pathlib import Path


def partition(names):
    flow = 'com.frame.eclipse.DeviceFlowTest#'
    isolated = {
        flow + 'videoSurvivesLandscapeAndRestoresPortrait': 'rotation',
        flow + 'measureTwentyTabTransitions': 'navigation',
        flow + 'homeAndLibraryAtFourWidthsWithLargeText': 'viewport',
    }
    groups = {key: [] for key in ('core-tests', 'flows', *isolated.values())}
    if len(set(names)) != len(names):
        raise ValueError('Duplicate device scenario')
    for name in names:
        if not re.fullmatch(r'com\.frame\.eclipse\.\w+Test#\w+', name):
            raise ValueError(f'Invalid device scenario {name!r}')
        key = isolated.get(name, 'flows' if name.startswith(flow) else 'core-tests')
        groups[key].append(name)
    for key, group in groups.items():
        if not group:
            raise ValueError(f'Missing mandatory Android group: {key}')
    return groups


if __name__ == '__main__':
    names = [line for path in ('tools/baseline-device-tests.txt', 'tools/core-device-tests.txt')
             for line in Path(path).read_text().splitlines()]
    groups = partition(names)
    out = Path('evidence')
    out.mkdir(exist_ok=True)
    (out / 'required-tests.txt').write_text(''.join(name + '\n' for name in names))
    for key, group in groups.items():
        print(key, len(group))
        (out / f'{key}-required.txt').write_text(''.join(name + '\n' for name in group))
