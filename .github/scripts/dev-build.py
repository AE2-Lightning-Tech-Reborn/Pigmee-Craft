"""Prepare pinned build APIs and validate the distributable development JAR."""

import argparse
from datetime import datetime, timezone
import hashlib
import json
import os
from pathlib import Path
import re
import shutil
import tomllib
from zipfile import ZipFile


ROOT = Path(__file__).resolve().parents[2]


def properties(root):
    return dict(line.strip().split('=', 1) for line in
                (root / 'gradle.properties').read_text(encoding='utf-8').splitlines()
                if '=' in line and not line.lstrip().startswith('#'))


def metadata():
    props = properties(ROOT)
    sha = os.environ['GITHUB_SHA']
    if not re.fullmatch(r'[0-9a-f]{40}', sha):
        raise ValueError('Invalid build commit')
    run = os.environ['GITHUB_RUN_NUMBER']
    attempt = os.environ['GITHUB_RUN_ATTEMPT']
    if not run.isdigit() or not attempt.isdigit():
        raise ValueError('Invalid workflow run number or attempt')
    version = f"{props['mod_version']}-dev.{run}.{attempt}.{sha[:7]}"
    with open(os.environ['GITHUB_OUTPUT'], 'a', encoding='utf-8') as output:
        output.write(f'version={version}\n')


def package():
    version = os.environ['DEV_VERSION']
    source = ROOT / 'build/libs' / f'pigmee-craft-{version}.jar'
    with ZipFile(source) as jar:
        names = jar.namelist()
        mods = tomllib.loads(jar.read('META-INF/neoforge.mods.toml').decode('utf-8'))['mods']
        if not any(mod['modId'] == 'pigmeecraft' and mod['version'] == version for mod in mods):
            raise ValueError('Unexpected Pigmee Craft version in development JAR')
        for entry in ('com/moakiee/pigmeecraft/PigmeeCraft.class',
                      'pigmeecraft-migration.json',
                      'META-INF/LICENSE', 'META-INF/THIRD_PARTY_NOTICES.md'):
            if entry not in names:
                raise ValueError(f'Missing required JAR entry: {entry}')
        if any(name.startswith(('com/moakiee/pigmeecraft/debug/',
                                'com/moakiee/pigmeecraft/command/Ae2ltDevCommands', 'com/moakiee/ae2lt/',
                                'com/moakiee/thunderbolt/')) for name in names):
            raise ValueError('Development probes or optional dependencies are bundled in the JAR')
    destination = ROOT / '.ci/dev-release'
    destination.mkdir(parents=True, exist_ok=True)
    jar = destination / 'pigmee-craft-dev.jar'
    shutil.copyfile(source, jar)
    checksum = hashlib.sha256(jar.read_bytes()).hexdigest()
    (destination / 'SHA256SUMS').write_text(f'{checksum}  {jar.name}\n', encoding='utf-8')
    repository = os.environ['GITHUB_REPOSITORY']
    sha = os.environ['GITHUB_SHA']
    props = properties(ROOT)
    info = {'version': version, 'commit': sha,
            'built_at': datetime.now(timezone.utc).isoformat(),
            'run_url': f'https://github.com/{repository}/actions/runs/{os.environ["GITHUB_RUN_ID"]}',
            'minecraft': props['minecraft_version'], 'loader': 'NeoForge',
            'lightning_tech_version': props['lt_version'],
            'thunderbolt_version': props['thunderbolt_version'], 'sha256': checksum}
    (destination / 'build-info.json').write_text(json.dumps(info, indent=2) + '\n', encoding='utf-8')
    notes = (f'Latest successful development build from `alpha`.\n\n'
             f'- Version: `{version}`\n- Minecraft: {info["minecraft"]} / NeoForge\n'
             f'- Commit: [{sha[:7]}](https://github.com/{repository}/commit/{sha})\n'
             f'- Built at: {info["built_at"]}\n- [Build and tests]({info["run_url"]})\n\n'
             'Download `pigmee-craft-dev.jar` and replace the previous Pigmee Craft JAR in `mods`. '
             'AE2, Lightning Tech and Thunderbolt are optional integrations and are not bundled.\n\n'
             'Development builds may contain unfinished changes. Back up worlds before updating.\n')
    (destination / 'release-notes.md').write_text(notes, encoding='utf-8')
    print(f'Validated {jar.name}: {version} ({checksum})')


if __name__ == '__main__':
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('command', choices=('metadata', 'package'))
    command = parser.parse_args().command
    {'metadata': metadata, 'package': package}[command]()
